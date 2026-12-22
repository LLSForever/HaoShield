package com.haoshield.data.audio

import android.content.Context
import com.haoshield.domain.audio.SessionMusic
import com.haoshield.domain.practice.PracticeLinks
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The phone's private copy of Pudu, so a practice-path session can play it without the network.
 *
 * Like the reader's books and the exercise music, it lives in the app's no-backup folder: it is
 * never sent to a cloud backup, and it is gone when the app is uninstalled.
 */
@Singleton
class SessionMusicCache @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val directory = File(context.noBackupFilesDir, "session-music")
    private val mutex = Mutex()

    fun puduFile(): File = File(directory, SessionMusic.PUDU_FILE_NAME)

    fun isPuduKept(): Boolean {
        val file = puduFile()
        if (!file.isFile) return false
        val header = ByteArray(3)
        val read = file.inputStream().use { it.read(header) }
        return read > 0 && SessionMusic.looksLikePudu(file.length(), header.copyOf(read))
    }

    /**
     * Downloads Pudu once. A copy already on the phone is left alone. A failed or partial
     * download is thrown away, so the next attempt starts clean and playback can fall back.
     */
    suspend fun keepPudu(): Boolean = mutex.withLock {
        if (isPuduKept()) return true
        withContext(Dispatchers.IO) {
            directory.mkdirs()
            val partial = File(directory, "${SessionMusic.PUDU_FILE_NAME}.part")
            try {
                download(SessionMusic.PUDU_URL, partial)
                val header = ByteArray(3)
                val read = partial.inputStream().use { it.read(header) }
                if (read <= 0 || !SessionMusic.looksLikePudu(partial.length(), header.copyOf(read))) {
                    throw IOException("The file was not the Pudu recording")
                }
                val kept = puduFile()
                if (kept.exists()) kept.delete()
                if (!partial.renameTo(kept)) {
                    partial.copyTo(kept, overwrite = true)
                    partial.delete()
                }
                isPuduKept()
            } catch (_: Exception) {
                partial.delete()
                false
            }
        }
    }

    private fun download(url: String, target: File) {
        if (!SessionMusic.isPuduUrl(url)) throw IOException("Not the Pudu recording")
        val connection = URL(url).openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.useCaches = false
            val code = connection.responseCode
            val landed = connection.url.toString()
            if (!PracticeLinks.mayFollow(url, landed) ||
                !PracticeLinks.isPresetHost(landed) ||
                !PracticeLinks.isPlayable(landed)
            ) {
                throw IOException("Redirected away from the music host")
            }
            if (code !in 200..299) throw IOException("The site answered $code")
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_BYTES) throw IOException("Recording too large")
                        output.write(buffer, 0, read)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 60_000
        const val BUFFER = 16 * 1024
        const val MAX_BYTES = 50L * 1024 * 1024
    }
}
