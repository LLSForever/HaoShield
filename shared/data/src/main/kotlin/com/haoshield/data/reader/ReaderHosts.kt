package com.haoshield.data.reader

import java.net.URI

/**
 * The only places the app ever connects to: the English and Simplified Chinese book sites, over
 * HTTPS. Every request is checked against this before it is made, and again after any redirect.
 * The app sends nothing about you; it only asks for a page, the way a browser would.
 */
object ReaderHosts {
    val ALLOWED = setOf("en.falundafa.org", "gb.falundafa.org")

    fun isAllowed(url: String): Boolean = runCatching {
        val uri = URI(url)
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.host?.lowercase() in ALLOWED &&
            uri.userInfo == null &&
            (uri.port == -1 || uri.port == 443)
    }.getOrDefault(false)
}
