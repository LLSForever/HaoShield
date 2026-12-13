package com.haoshield.domain.practice

import java.net.URI

/**
 * Which addresses a practice may play from, checked before connecting and again after redirects.
 *
 * Two kinds of link. A preset's recordings live on the practice's own media server
 * ([PRESET_HOSTS]); a request for one must start there and end there, so a redirect can't carry
 * the app anywhere else. A link a person adds to their own routine can be any https address they
 * chose; it only has to stay on https. Either way the app asks for the file the way a browser would
 * and sends nothing about you.
 */
object PracticeLinks {

    /** Where the preset recordings are served from: Falun Dafa's media server. */
    val PRESET_HOSTS = setOf("media.falundafa.org")

    /** Whether [url] is an address a step may hold: https, no user name, the usual port. */
    fun isPlayable(url: String): Boolean = parse(url) != null

    /** Whether [url] points at one of the preset hosts. */
    fun isPresetHost(url: String): Boolean = parse(url)?.host?.lowercase() in PRESET_HOSTS

    /**
     * Whether a request that began at [requested] may be answered from [landed]. A preset link
     * must land on a preset host; a person's own link may land on any https address.
     */
    fun mayFollow(requested: String, landed: String): Boolean {
        if (parse(requested) == null || parse(landed) == null) return false
        return !isPresetHost(requested) || isPresetHost(landed)
    }

    /** The host to show beside a link, so a person can see where a recording comes from. */
    fun hostOf(url: String): String? = parse(url)?.host?.lowercase()

    private fun parse(url: String): URI? = runCatching {
        val uri = URI(url.trim())
        uri.takeIf {
            it.scheme.equals("https", ignoreCase = true) &&
                !it.host.isNullOrBlank() &&
                it.userInfo == null &&
                (it.port == -1 || it.port == 443)
        }
    }.getOrNull()
}
