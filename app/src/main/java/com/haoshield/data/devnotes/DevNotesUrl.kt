package com.haoshield.data.devnotes

import java.net.URI

/**
 * A webhook address the owner typed. Only HTTPS with a host is accepted, so a note cannot
 * leave over plain HTTP and a half-pasted string is refused before anything is stored.
 */
object DevNotesUrl {
    fun normalize(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return null
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (uri.host.isNullOrBlank()) return null
        if (uri.userInfo != null) return null
        return trimmed
    }

    fun isHttps(raw: String): Boolean = normalize(raw) != null
}
