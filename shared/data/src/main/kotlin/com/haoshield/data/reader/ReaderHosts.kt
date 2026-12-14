package com.haoshield.data.reader

import com.haoshield.domain.reader.ReaderLibrary
import java.net.URI

/**
 * The only places the reader ever connects to: the hosts of the books on its shelf (today the
 * English and Simplified Chinese Falun Dafa sites), over HTTPS. Every request is checked against
 * this before it is made, and again after any redirect. The app sends nothing about you; it only
 * asks for a page, the way a browser would.
 */
object ReaderHosts {
    val ALLOWED: Set<String> = ReaderLibrary.editions
        .flatMap { it.chapters }
        .mapNotNull { runCatching { URI(it.url).host?.lowercase() }.getOrNull() }
        .toSet()

    fun isAllowed(url: String): Boolean = runCatching {
        val uri = URI(url)
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.host?.lowercase() in ALLOWED &&
            uri.userInfo == null &&
            (uri.port == -1 || uri.port == 443)
    }.getOrDefault(false)
}
