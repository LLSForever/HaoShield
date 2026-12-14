package com.haoshield.data.update

import java.net.URI

/**
 * Where test builds are published, and the only hosts the updater may talk to.
 *
 * CI replaces the "Latest debug build" release on every build of main, with the APK and a small
 * `build-info.txt` beside it. A release asset's address on github.com redirects to GitHub's own
 * download host, so that host is allowed too; nothing else is.
 */
object TestBuildRelease {
    private const val REPO = "LLSForever/HaoShield"
    private const val TAG = "debug-latest"

    const val BUILD_INFO_URL = "https://github.com/$REPO/releases/download/$TAG/build-info.txt"
    const val APK_URL = "https://github.com/$REPO/releases/download/$TAG/haoshield-debug.apk"

    /** The release page, for installing by hand when an update can't go over the phone's copy. */
    const val PAGE_URL = "https://github.com/$REPO/releases/tag/$TAG"

    private val ALLOWED_HOSTS = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )

    fun isAllowed(url: String): Boolean = try {
        val uri = URI(url)
        val host = uri.host?.lowercase()
        uri.scheme.equals("https", ignoreCase = true) && host != null && host in ALLOWED_HOSTS
    } catch (_: Exception) {
        false
    }
}
