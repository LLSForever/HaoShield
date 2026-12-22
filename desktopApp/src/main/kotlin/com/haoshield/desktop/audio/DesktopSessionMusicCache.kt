package com.haoshield.desktop.audio

import com.haoshield.domain.audio.SessionMusic
import com.haoshield.domain.practice.PracticeLinks
import java.io.File
import java.io.IOException
import java.net.URI
import javax.net.ssl.HttpsURLConnection

/**
 * The desktop's private copy of Pudu, kept beside the other Hao Shield files so a later session
 * can play it without the network.
 */
class DesktopSessionMusicCache(directory: File) {

    private val folder = File(directory, "session-music")

    fun puduFile(): File = File(folder, SessionMusic.PUDU_FILE_NAME)

    fun isPuduKept(): Boolean {
        val file = puduFile()
        if (!file.isFile) return false
        val header = ByteArray(3)
        val read = file.inputStream().use { it.read(header) }
        return read > 0 && SessionMusic.looksLikePudu(file.length(), header.copyOf(read))
    }

    fun keepPudu(): Boolean {
        if (isPuduKept()) return true
        folder.mkdirs()
        val partial = File(folder, "${SessionMusic.PUDU_FILE_NAME}.part")
        return try {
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

    private fun download(url: String, target: File) {
        if (!SessionMusic.isPuduUrl(url)) throw IOException("Not the Pudu recording")
        val connection = URI(url).toURL().openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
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
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > 50L * 1024 * 1024) throw IOException("Recording too large")
                        output.write(buffer, 0, read)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
