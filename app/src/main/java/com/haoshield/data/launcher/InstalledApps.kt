package com.haoshield.data.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.Collator
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** One app the home screen can open: its name, and which profile it lives in. */
data class LaunchableApp(
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    val isWork: Boolean,
) {
    val packageName: String get() = component.packageName

    /** Stable across reloads, and distinct for the same app in a work profile. */
    val key: String get() = "${component.flattenToShortString()}#$user"
}

/**
 * The apps a home screen lists, read through Android's launcher service so that work-profile
 * apps come too, and kept current as apps are installed, updated or removed. Only apps with a
 * launcher icon are seen, which is all the manifest's package-visibility query asks for.
 */
@Singleton
class InstalledApps @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    /** Every launchable app but Hǎo Shield itself, in alphabetical order, updated as apps change. */
    fun observe(): Flow<List<LaunchableApp>> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) { trySend(Unit) }
            override fun onPackageAdded(packageName: String?, user: UserHandle?) { trySend(Unit) }
            override fun onPackageChanged(packageName: String?, user: UserHandle?) { trySend(Unit) }
            override fun onPackagesAvailable(
                packageNames: Array<out String>?,
                user: UserHandle?,
                replacing: Boolean,
            ) { trySend(Unit) }
            override fun onPackagesUnavailable(
                packageNames: Array<out String>?,
                user: UserHandle?,
                replacing: Boolean,
            ) { trySend(Unit) }
        }
        trySend(Unit)
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        awaitClose { launcherApps.unregisterCallback(callback) }
    }
        .conflate()
        .map { load() }
        .flowOn(Dispatchers.IO)

    /** Opens the app as a launcher would. False if it has gone or cannot be opened. */
    fun open(app: LaunchableApp): Boolean = runCatching {
        launcherApps.startMainActivity(app.component, app.user, null, null)
    }.isSuccess

    /** The phone's own page for the app, where it can be stopped, cleared or uninstalled. */
    fun openDetails(app: LaunchableApp): Boolean = runCatching {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
    }.isSuccess

    /** Asks Android to uninstall the app. The person still confirms on the system screen. */
    fun requestUninstall(app: LaunchableApp): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }.isSuccess

    private fun load(): List<LaunchableApp> {
        val me = Process.myUserHandle()
        val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
        return userManager.userProfiles
            .flatMap { user ->
                // A paused work profile lists nothing rather than failing the whole list.
                runCatching { launcherApps.getActivityList(null, user) }.getOrDefault(emptyList())
                    .map { info ->
                        LaunchableApp(
                            label = info.label?.toString()?.trim().orEmpty()
                                .ifEmpty { info.componentName.packageName },
                            component = info.componentName,
                            user = user,
                            isWork = user != me,
                        )
                    }
            }
            .filterNot { it.packageName == context.packageName }
            .distinctBy { it.key }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
    }
}
