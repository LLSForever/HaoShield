package com.haoshield.domain.websites

/**
 * Turning what a browser shows, or what a person types, into a site's host, and deciding whether a
 * host belongs to a listed site.
 *
 * A listed site covers itself and every subdomain: "facebook.com" covers "m.facebook.com" and
 * "www.facebook.com", but not "notfacebook.com".
 */
object WebsiteHosts {

    /**
     * The host in an address bar's text, or null when the text isn't a web address: a search the
     * person is typing, an empty bar, a page title. Browsers show the address in many forms
     * ("instagram.com", "https://www.instagram.com/p/x", "m.facebook.com/home.php"), and all of
     * them come down to the host here.
     */
    fun fromAddress(text: String?): String? {
        var rest = text?.trim()?.lowercase() ?: return null
        if (rest.isEmpty() || rest.any { it.isWhitespace() }) return null

        val scheme = rest.indexOf("://")
        if (scheme >= 0) {
            val name = rest.substring(0, scheme)
            if (name != "http" && name != "https") return null
            rest = rest.substring(scheme + 3)
        }
        rest = rest.substringBefore('/').substringBefore('?').substringBefore('#')
        rest = rest.substringAfterLast('@')
        rest = rest.substringBefore(':')
        rest = rest.trimEnd('.')

        return rest.takeIf(::isHost)
    }

    /**
     * A site as the person typed it, made into the form it is kept in: its bare host, without a
     * leading "www.". Null when it can't be a site.
     */
    fun normaliseEntry(text: String?): String? =
        fromAddress(text)?.removePrefix("www.")?.takeIf(::isHost)

    /** Whether [host] is [entry] or one of its subdomains. */
    fun matches(host: String, entry: String): Boolean =
        host == entry || host.endsWith(".$entry")

    /** The listed site that [host] belongs to, or null. */
    fun matchingEntry(host: String, entries: Collection<String>): String? =
        entries.filter { matches(host, it) }.maxByOrNull { it.length }

    /**
     * At least two dot-separated labels of letters, digits and hyphens, with a final label that
     * isn't all digits (so an IP address isn't mistaken for a name, and "3.5" typed as a search
     * isn't a site). International names arrive from browsers in their xn-- form, which passes.
     */
    private fun isHost(candidate: String): Boolean {
        if (candidate.length > 253) return false
        val labels = candidate.split('.')
        if (labels.size < 2) return false
        if (labels.any { label -> label.isEmpty() || label.length > 63 }) return false
        if (labels.any { label -> !label.all { it in 'a'..'z' || it in '0'..'9' || it == '-' } }) {
            return false
        }
        if (labels.any { it.startsWith('-') || it.endsWith('-') }) return false
        return !labels.last().all { it.isDigit() }
    }
}
