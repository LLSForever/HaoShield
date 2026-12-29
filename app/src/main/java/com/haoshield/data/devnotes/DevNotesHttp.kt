package com.haoshield.data.devnotes

import java.io.IOException
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * HTTPS POST of one JSON body. Redirects are not followed, so the Authorization header cannot
 * be replayed onto another host. Failures are reported as outcomes; the address, the key, and
 * the body are never logged.
 */
@Singleton
class DevNotesHttp @Inject constructor() : DevNotesTransport {

    override suspend fun send(url: String, key: String, body: String): DevNotesSendOutcome =
        withContext(Dispatchers.IO) {
            val target = DevNotesUrl.normalize(url) ?: return@withContext DevNotesSendOutcome.FAILED
            val connection = try {
                (URL(target).openConnection() as HttpsURLConnection)
            } catch (_: Exception) {
                return@withContext DevNotesSendOutcome.FAILED
            }
            try {
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setRequestProperty("Authorization", "Bearer $key")
                connection.setRequestProperty("Accept", "application/json")
                val bytes = body.toByteArray(Charsets.UTF_8)
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
                val code = connection.responseCode
                when (code) {
                    in 200..299 -> DevNotesSendOutcome.SENT
                    in 300..399 -> DevNotesSendOutcome.FAILED
                    in 400..499 -> DevNotesSendOutcome.FAILED
                    else -> DevNotesSendOutcome.RETRY_LATER
                }
            } catch (_: IOException) {
                DevNotesSendOutcome.RETRY_LATER
            } catch (_: Exception) {
                DevNotesSendOutcome.FAILED
            } finally {
                connection.disconnect()
            }
        }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 20_000
    }
}
