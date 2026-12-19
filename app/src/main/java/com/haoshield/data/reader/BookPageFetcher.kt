package com.haoshield.data.reader

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection

/**
 * Downloads one book page, and nothing else.
 *
 * This is the app's only use of the network. It asks the book sites for a page, exactly as a
 * browser would, sends nothing of yours with the request, and refuses any address that isn't one
 * of [ReaderHosts.ALLOWED] over HTTPS, checked before connecting and again after redirects.
 */
@Singleton
class BookPageFetcher @Inject constructor() {

    suspend fun fetch(url: String): ByteArray = withContext(Dispatchers.IO) {
        val target = url.substringBefore('#')
        if (!ReaderHosts.isAllowed(target)) throw IOException("Not a book page: $url")
        val connection = URL(target).openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.useCaches = false
            val code = connection.responseCode
            if (!ReaderHosts.isAllowed(connection.url.toString())) {
                throw IOException("Redirected away from the book site")
            }
            if (code !in 200..299) throw IOException("The site answered $code")
            connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(BUFFER)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_PAGE_BYTES) throw IOException("Page too large")
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val BUFFER = 16 * 1024
        // A whole lecture is a few hundred KB; anything far larger is not a book page.
        const val MAX_PAGE_BYTES = 8 * 1024 * 1024
    }
}
