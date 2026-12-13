package com.haoshield.data.websites

import android.view.accessibility.AccessibilityNodeInfo
import com.haoshield.domain.websites.WebsiteHosts

/**
 * Reads the site a browser is showing from its address bar, through the blocking service's view
 * of the screen. Nothing is read from the page itself, and nothing is kept: only the host is passed
 * on, to be checked against the list.
 *
 * Each browser names its address bar differently; the known ones are listed here, and only these
 * browsers are read. When a listed browser's bar isn't found by name (an update renamed it), [read]
 * looks for it by shape instead: an unfocused text field, outside the page, holding a web address.
 */
object BrowserAddressReader {

    private val ADDRESS_BAR_IDS: Map<String, List<String>> = mapOf(
        "com.android.chrome" to listOf("url_bar"),
        "com.chrome.beta" to listOf("url_bar"),
        "com.chrome.dev" to listOf("url_bar"),
        "com.chrome.canary" to listOf("url_bar"),
        "com.google.android.apps.chrome" to listOf("url_bar"),
        "com.brave.browser" to listOf("url_bar"),
        "com.microsoft.emmx" to listOf("url_bar"),
        "com.kiwibrowser.browser" to listOf("url_bar"),
        "com.vivaldi.browser" to listOf("url_bar"),
        "org.chromium.chrome" to listOf("url_bar"),
        "com.sec.android.app.sbrowser" to listOf("location_bar_edit_text", "custom_tab_toolbar_url_bar_text"),
        "com.sec.android.app.sbrowser.beta" to listOf("location_bar_edit_text", "custom_tab_toolbar_url_bar_text"),
        "org.mozilla.firefox" to listOf("mozac_browser_toolbar_url_view", "url_bar_title"),
        "org.mozilla.firefox_beta" to listOf("mozac_browser_toolbar_url_view", "url_bar_title"),
        "org.mozilla.fenix" to listOf("mozac_browser_toolbar_url_view", "url_bar_title"),
        "org.mozilla.focus" to listOf("mozac_browser_toolbar_url_view", "display_url"),
        "com.opera.browser" to listOf("url_field"),
        "com.opera.mini.native" to listOf("url_field"),
        "com.opera.gx" to listOf("url_field"),
        "com.duckduckgo.mobile.android" to listOf("omnibarTextInput"),
        "com.mi.globalbrowser" to listOf("url"),
        "com.yandex.browser" to listOf("bro_omnibar_address_title_text"),
    )

    /** Whether [packageName] is a browser this reader knows, so other apps cost nothing. */
    fun isBrowser(packageName: String): Boolean = packageName in ADDRESS_BAR_IDS

    /**
     * The host the browser in [root] is showing, or null when it can't tell (the bar is hidden
     * while scrolling, the person is typing in it, the browser shows its own page). Null never
     * changes what is on screen; only a host does.
     */
    fun read(root: AccessibilityNodeInfo?, packageName: String): String? {
        if (root == null) return null
        val ids = ADDRESS_BAR_IDS[packageName].orEmpty()
        for (id in ids) {
            val nodes = runCatching { root.findAccessibilityNodeInfosByViewId("$packageName:id/$id") }
                .getOrNull()
                .orEmpty()
            for (node in nodes) {
                hostOf(node)?.let { return it }
            }
        }
        return findByShape(root, depth = 0, budget = intArrayOf(MAX_NODES_VISITED))
    }

    private fun hostOf(node: AccessibilityNodeInfo): String? {
        // While the person types, the bar holds their words, not the page: ignore it until they go.
        if (node.isFocused) return null
        return WebsiteHosts.fromAddress(node.text?.toString())
    }

    private fun findByShape(node: AccessibilityNodeInfo, depth: Int, budget: IntArray): String? {
        if (depth > MAX_DEPTH || budget[0]-- <= 0) return null
        // The page's own content lives inside a WebView: links and headings there are not the
        // address, so the search never goes in.
        val className = node.className?.toString().orEmpty()
        if (className.contains("WebView")) return null
        if (className.endsWith("EditText") || node.isEditable) {
            hostOf(node)?.let { return it }
        }
        for (i in 0 until node.childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            findByShape(child, depth + 1, budget)?.let { return it }
        }
        return null
    }

    private const val MAX_DEPTH = 12
    private const val MAX_NODES_VISITED = 250
}
