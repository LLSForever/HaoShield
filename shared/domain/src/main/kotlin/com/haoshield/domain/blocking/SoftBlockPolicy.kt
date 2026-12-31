package com.haoshield.domain.blocking

import com.haoshield.domain.model.UnblockPolicy
import com.haoshield.domain.websites.WebsiteHosts
import com.haoshield.domain.websites.WebsitePresets

/**
 * Soft blocking of social media outside protected time.
 *
 * Off until chosen. When it is on and no session is running, a chosen social app or site rests
 * behind the same quiet boundary a session uses. A written intention opens it for
 * [UnblockPolicy.UNBLOCK_WINDOW_MILLIS] — fifteen minutes, the same window as every other pass —
 * and then the boundary returns. A live session always decides first: this policy never weakens
 * or replaces protected-time blocking.
 */
object SoftBlockPolicy {

    val windowMillis: Long get() = UnblockPolicy.UNBLOCK_WINDOW_MILLIS

    val windowMinutes: Long get() = UnblockPolicy.windowMinutes

    /** Social hosts still on the website list. A host the person removed is not covered. */
    fun socialHosts(listedHosts: Set<String>): Set<String> {
        val social = WebsitePresets.byId(WebsitePresets.SOCIAL)?.hosts.orEmpty()
        return listedHosts.filter { listed ->
            WebsiteHosts.matchingEntry(listed, social) != null
        }.toSet()
    }

    /** Social apps still on the blocked-apps list. Video and custom apps stay session-only. */
    fun socialPackages(
        blockedPackages: Set<String>,
        socialPresetPackages: Set<String>,
    ): Set<String> = blockedPackages.intersect(socialPresetPackages)

    fun isGuardrailApp(
        packageName: String,
        ownPackage: String,
        defaultDialerPackage: String? = null,
        inputMethodPackage: String? = null,
    ): Boolean {
        if (packageName.isBlank()) return true
        if (packageName == ownPackage) return true
        if (!inputMethodPackage.isNullOrBlank() && packageName == inputMethodPackage) return true
        if (packageName in SYSTEM_PACKAGES) return true
        if (packageName in PERMISSION_AND_NFC_PACKAGES) return true
        if (isCallPackage(packageName, defaultDialerPackage)) return true
        return false
    }

    fun isCallPackage(packageName: String, defaultDialerPackage: String?): Boolean {
        if (!defaultDialerPackage.isNullOrBlank() && packageName == defaultDialerPackage) return true
        if (packageName in CALL_PACKAGES) return true
        val lower = packageName.lowercase()
        return CALL_PACKAGE_MARKERS.any { marker -> marker in lower }
    }

    /**
     * Whether [state] should show the quiet boundary for a social app. Session blocking is a
     * separate decision and always wins: if a session is active this returns false so the
     * existing stricter path can run unchanged.
     */
    fun shouldSoftBlockApp(state: SoftBlockAppState): Boolean {
        if (!state.enabled) return false
        if (state.sessionActive) return false
        if (!state.screenInteractive || state.keyguardLocked) return false
        if (isGuardrailApp(
                packageName = state.packageName,
                ownPackage = state.ownPackage,
                defaultDialerPackage = state.defaultDialerPackage,
                inputMethodPackage = state.inputMethodPackage,
            )
        ) {
            return false
        }
        if (state.packageName !in state.socialPackages) return false
        val expiry = state.allowanceExpiresAtMillis
        if (expiry != null && state.nowMillis < expiry) return false
        return true
    }

    /**
     * Whether a browser host should rest under the soft block. Session website rules, set hours,
     * and a spent allowance are decided first by [com.haoshield.domain.websites.WebsiteDecision];
     * this only covers a social site that would otherwise be open, and never during a session.
     */
    fun shouldSoftBlockSite(
        enabled: Boolean,
        sessionActive: Boolean,
        host: String,
        socialHosts: Set<String>,
        passActive: Boolean,
    ): Boolean {
        if (!enabled || sessionActive || passActive) return false
        if (host.isBlank()) return false
        return WebsiteHosts.matchingEntry(host, socialHosts) != null
    }

    private val SYSTEM_PACKAGES = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.android.keyguard",
        "com.android.intentresolver",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
    )

    private val PERMISSION_AND_NFC_PACKAGES = setOf(
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.nfc",
        "com.android.vpndialogs",
    )

    private val CALL_PACKAGES = setOf(
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.samsung.android.incallui",
        "com.android.emergency",
        "com.android.phone.emergency",
        "com.google.android.apps.safetyhub",
        "com.android.stk",
    )

    private val CALL_PACKAGE_MARKERS = listOf(
        "dialer",
        "incallui",
        "telecom",
        "emergency",
    )
}

data class SoftBlockAppState(
    val enabled: Boolean,
    val sessionActive: Boolean,
    val packageName: String,
    val ownPackage: String,
    val socialPackages: Set<String>,
    val allowanceExpiresAtMillis: Long? = null,
    val nowMillis: Long,
    val defaultDialerPackage: String? = null,
    val inputMethodPackage: String? = null,
    val keyguardLocked: Boolean = false,
    val screenInteractive: Boolean = true,
)
