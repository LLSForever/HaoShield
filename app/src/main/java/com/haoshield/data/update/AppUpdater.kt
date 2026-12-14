package com.haoshield.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.pm.PackageInfoCompat
import com.haoshield.BuildConfig
import com.haoshield.domain.di.ApplicationScope
import com.haoshield.domain.update.TestBuild
import com.haoshield.domain.update.UpdatePolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where an update stands. One at a time, shared by Home and Settings. */
sealed interface UpdateState {
    /** Nothing looked at yet since the app opened. */
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val latest: TestBuild?) : UpdateState
    data class Available(val build: TestBuild) : UpdateState
    data class Downloading(val build: TestBuild, val fraction: Float) : UpdateState

    /** Android needs "Install unknown apps" allowed for Hǎo Shield first. */
    data class NeedsInstallPermission(val build: TestBuild) : UpdateState

    /** Android's own install screen is up, or about to be. */
    data class Installing(val build: TestBuild) : UpdateState

    /** Signed with another key than this copy, so Android won't put it over the top. */
    data class SignedDifferently(val build: TestBuild) : UpdateState

    data class Failed(val message: String, val build: TestBuild?) : UpdateState
}

/**
 * The test build updater: looks at the "Latest debug build" release, downloads a newer APK,
 * checks it, and hands it to Android's package installer, which asks you to confirm.
 *
 * Only builds made by CI have it ([BuildConfig.TEST_BUILD_UPDATES]); a build made on a computer
 * has no build number to compare. Nothing about you is sent: two plain downloads from GitHub.
 */
@Singleton
class AppUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: UpdatePreferences,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    val enabled: Boolean get() = BuildConfig.TEST_BUILD_UPDATES
    val installedVersionCode: Long get() = BuildConfig.VERSION_CODE.toLong()
    val installedVersionName: String get() = BuildConfig.VERSION_NAME

    private var work: Job? = null

    init {
        if (enabled) {
            // What the last look found, so Settings can offer it again without asking GitHub.
            scope.launch {
                val known = preferences.lastBuildInfo()?.let(TestBuild::parse)
                if (known != null && _state.value == UpdateState.Idle &&
                    UpdatePolicy.isNewer(installedVersionCode, known)
                ) {
                    _state.value = UpdateState.Available(known)
                }
            }
            scope.launch { InstallResults.flow.collect(::onInstallResult) }
        }
    }

    /** On opening the app: looks if you allow it and it's been a while. */
    fun checkIfDue() {
        if (!enabled || work?.isActive == true) return
        scope.launch {
            if (!preferences.autoCheck()) return@launch
            if (!UpdatePolicy.isDue(System.currentTimeMillis(), preferences.lastCheckedMillis())) return@launch
            look(quietOnFailure = true)
        }
    }

    /** "Look now" in Settings. */
    fun checkNow() {
        if (!enabled || work?.isActive == true) return
        scope.launch { look(quietOnFailure = false) }
    }

    private suspend fun look(quietOnFailure: Boolean) {
        val before = _state.value
        _state.value = UpdateState.Checking
        try {
            val text = withContext(Dispatchers.IO) {
                String(fetchSmall(TestBuildRelease.BUILD_INFO_URL), Charsets.UTF_8)
            }
            val build = TestBuild.parse(text) ?: throw IOException("The release has no build details yet")
            preferences.recordCheck(System.currentTimeMillis(), text)
            _state.value = if (UpdatePolicy.isNewer(installedVersionCode, build)) {
                UpdateState.Available(build)
            } else {
                UpdateState.UpToDate(build)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.value = if (quietOnFailure) {
                // A failed look on opening isn't worth a word; Settings can try again.
                before.takeUnless { it == UpdateState.Checking } ?: UpdateState.Idle
            } else {
                val reason = when (e) {
                    is java.net.UnknownHostException,
                    is java.net.ConnectException,
                    is java.net.SocketTimeoutException,
                    -> "Couldn't reach GitHub. Check the connection and look again."
                    else -> e.message ?: "Couldn't look for a newer build."
                }
                UpdateState.Failed(reason, null)
            }
        }
    }

    /** "Not now" on Home: that build isn't offered there again. */
    fun setAside(build: TestBuild) {
        scope.launch { preferences.setAside(build.versionCode) }
    }

    fun observeSetAside() = preferences.observeSetAside()
    fun observeAutoCheck() = preferences.observeAutoCheck()
    fun setAutoCheck(on: Boolean) {
        scope.launch { preferences.setAutoCheck(on) }
    }

    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Android's "Install unknown apps" page for Hǎo Shield. */
    fun installPermissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    fun releasePageIntent(): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(TestBuildRelease.PAGE_URL))

    /** Back from Android's settings: carry on if install permission was just given. */
    fun onResume() {
        val waiting = _state.value as? UpdateState.NeedsInstallPermission ?: return
        if (canInstall()) update(waiting.build)
    }

    /** Download, check and hand to Android's installer. */
    fun update(build: TestBuild) {
        if (!enabled || work?.isActive == true) return
        if (!UpdatePolicy.sameSigner(installedSigners(), build.signerSha256)) {
            _state.value = UpdateState.SignedDifferently(build)
            return
        }
        if (!canInstall()) {
            _state.value = UpdateState.NeedsInstallPermission(build)
            return
        }
        work = scope.launch {
            try {
                val apk = download(build)
                val archive = withContext(Dispatchers.IO) { readArchive(apk) }
                    ?: throw IOException("The download isn't a readable app")
                if (archive.packageName != context.packageName) throw IOException("The download is another app")
                if (PackageInfoCompat.getLongVersionCode(archive) <= installedVersionCode) {
                    throw IOException("The download is no newer than this build")
                }
                if (!UpdatePolicy.sameSigner(installedSigners(), archiveSigner(archive))) {
                    apk.delete()
                    _state.value = UpdateState.SignedDifferently(build)
                    return@launch
                }
                _state.value = UpdateState.Installing(build)
                withContext(Dispatchers.IO) { handToInstaller(apk) }
            } catch (e: IOException) {
                _state.value = UpdateState.Failed(e.message ?: "The download failed", build)
            } catch (e: SecurityException) {
                _state.value = UpdateState.Failed("Android refused the install: ${e.message.orEmpty()}", build)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UpdateState.Failed("The update stopped: ${e.message.orEmpty()}", build)
            }
        }
    }

    private fun onInstallResult(result: InstallResult) {
        val build = when (val s = _state.value) {
            is UpdateState.Installing -> s.build
            is UpdateState.Available -> s.build
            else -> null
        }
        _state.value = when (result) {
            InstallResult.Installed -> UpdateState.UpToDate(build)
            InstallResult.Cancelled -> build?.let { UpdateState.Available(it) } ?: UpdateState.Idle
            InstallResult.SignedDifferently ->
                build?.let { UpdateState.SignedDifferently(it) }
                    ?: UpdateState.Failed("The new build is signed with another key.", null)
            is InstallResult.Failed -> UpdateState.Failed(result.reason, build)
        }
    }

    private suspend fun download(build: TestBuild): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "haoshield-${build.versionCode}.apk")
        _state.value = UpdateState.Downloading(build, 0f)
        val connection = open(TestBuildRelease.APK_URL)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            var lastShown = -1
            connection.inputStream.use { input ->
                target.outputStream().use { out ->
                    val buffer = ByteArray(BUFFER)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > build.sizeBytes || total > MAX_APK_BYTES) {
                            throw IOException("The download is larger than the release says")
                        }
                        digest.update(buffer, 0, read)
                        out.write(buffer, 0, read)
                        val percent = (total * 100 / build.sizeBytes).toInt()
                        if (percent != lastShown) {
                            lastShown = percent
                            _state.value = UpdateState.Downloading(build, percent / 100f)
                        }
                    }
                }
            }
            if (total != build.sizeBytes) throw IOException("The download stopped part way")
            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            if (hex != build.sha256) {
                // Most often the release was replaced while downloading. Look again for the new one.
                throw IOException("The download didn't match the release. A newer build may have just come out; try again")
            }
            target
        } catch (e: IOException) {
            target.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }

    private fun handToInstaller(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
        }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite("haoshield.apk", 0, apk.length()).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                val result = Intent(context, UpdateInstallReceiver::class.java)
                    .setAction(UpdateInstallReceiver.ACTION)
                    .setPackage(context.packageName)
                // Mutable: the installer adds its status to it. Explicit, so nothing else can catch it.
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pending = PendingIntent.getBroadcast(context, sessionId, result, flags)
                session.commit(pending.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(sessionId) }
            if (e is IOException || e is SecurityException) throw e
            throw IOException(e.message ?: "Android's installer refused the build", e)
        }
    }

    private fun fetchSmall(url: String): ByteArray {
        val connection = open(url)
        try {
            connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (out.size() + read > MAX_INFO_BYTES) throw IOException("The build details are too large")
                    out.write(buffer, 0, read)
                }
                return out.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }

    /** Opens an address on GitHub's release hosts, checked before and after redirects. */
    private fun open(url: String): HttpsURLConnection {
        if (!TestBuildRelease.isAllowed(url)) throw IOException("Not a release address")
        val connection = URL(url).openConnection() as HttpsURLConnection
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.instanceFollowRedirects = true
        connection.useCaches = false
        val code = connection.responseCode
        if (!TestBuildRelease.isAllowed(connection.url.toString())) {
            connection.disconnect()
            throw IOException("Redirected away from GitHub")
        }
        if (code == HttpsURLConnection.HTTP_NOT_FOUND) {
            connection.disconnect()
            throw IOException("No test build is published right now")
        }
        if (code !in 200..299) {
            connection.disconnect()
            throw IOException("GitHub answered $code")
        }
        return connection
    }

    @Suppress("DEPRECATION")
    private fun readArchive(apk: File): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return context.packageManager.getPackageArchiveInfo(apk.absolutePath, flags)
    }

    private fun archiveSigner(info: PackageInfo): String? = signersOf(info).firstOrNull()

    @Suppress("DEPRECATION")
    private fun installedSigners(): Set<String> = try {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        signersOf(context.packageManager.getPackageInfo(context.packageName, flags)).toSet()
    } catch (_: PackageManager.NameNotFoundException) {
        emptySet()
    }

    @Suppress("DEPRECATION")
    private fun signersOf(info: PackageInfo): List<String> {
        val signatures: Array<Signature>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo
            // The certificates the APK's contents are signed with now, rotation or not.
            signing?.apkContentsSigners
        } else {
            info.signatures
        }
        return signatures.orEmpty().map { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val BUFFER = 64 * 1024
        const val MAX_INFO_BYTES = 16 * 1024
        const val MAX_APK_BYTES = 300L * 1024 * 1024
    }
}
