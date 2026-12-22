package com.haoshield.data.lock

/**
 * Whether a foreground change during protected time should pull Hǎo Shield back to the front.
 *
 * Pure on purpose: the accessibility service gathers the live window, and this decides. Own
 * windows, calls, the lock screen, and a handful of system dialogs stay reachable; everything
 * else is a leave.
 */
object SnapBackPolicy {

    const val DEBOUNCE_MILLIS = 500L

    fun shouldSnapBack(state: SnapBackState): Boolean {
        if (!state.sessionActive || !state.snapBackEnabled) return false
        if (!state.screenInteractive || state.keyguardLocked) return false
        if (state.nowMillis - state.lastSnapBackAtMillis < state.debounceMillis) return false

        val packageName = state.foregroundPackage?.takeIf { it.isNotBlank() } ?: return false
        if (packageName == state.ownPackage) return false
        if (packageName == state.inputMethodPackage) return false
        if (isCallPackage(packageName, state.defaultDialerPackage)) return false
        if (packageName in PERMISSION_AND_NFC_PACKAGES) return false

        // Recents lives in System UI on some phones and in the launcher on others. The pinning
        // confirmation is also System UI, and must be allowed to stand while it is asking.
        if (packageName in SYSTEM_UI_PACKAGES) {
            if (state.pinPromptOutstanding) return false
            return isRecentsClass(state.foregroundClassName)
        }

        return true
    }

    fun isCallPackage(packageName: String, defaultDialerPackage: String?): Boolean {
        if (!defaultDialerPackage.isNullOrBlank() && packageName == defaultDialerPackage) return true
        if (packageName in CALL_PACKAGES) return true
        val lower = packageName.lowercase()
        return CALL_PACKAGE_MARKERS.any { marker -> marker in lower }
    }

    fun isRecentsClass(className: String?): Boolean {
        val name = className?.lowercase() ?: return false
        return RECENTS_CLASS_MARKERS.any { marker -> marker in name }
    }

    private val SYSTEM_UI_PACKAGES = setOf(
        "com.android.systemui",
        "android",
    )

    private val PERMISSION_AND_NFC_PACKAGES = setOf(
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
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

    private val RECENTS_CLASS_MARKERS = listOf(
        "recents",
        "overview",
        "recenttasks",
    )
}

data class SnapBackState(
    val sessionActive: Boolean,
    val snapBackEnabled: Boolean,
    val foregroundPackage: String?,
    val foregroundClassName: String? = null,
    val ownPackage: String,
    val screenInteractive: Boolean = true,
    val keyguardLocked: Boolean = false,
    val pinPromptOutstanding: Boolean = false,
    val defaultDialerPackage: String? = null,
    val inputMethodPackage: String? = null,
    val nowMillis: Long = 0L,
    val lastSnapBackAtMillis: Long = Long.MIN_VALUE / 2,
    val debounceMillis: Long = SnapBackPolicy.DEBOUNCE_MILLIS,
)
