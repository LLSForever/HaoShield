package com.haoshield.domain.launcher

/**
 * Opening an app from the home screen never skips blocking. The launcher still starts the app;
 * the existing boundary then covers it. This only says whether that cover is expected, so the
 * list can fade the name and the open path stays the same one the phone already uses.
 */
object LauncherOpen {

    fun boundaryExpected(
        packageName: String,
        sessionActive: Boolean,
        blocked: Set<String>,
        temporarilyAllowed: Set<String>,
        softBlockEnabled: Boolean,
        softSocialPackages: Set<String>,
        softAllowed: Set<String>,
    ): Boolean {
        if (packageName.isBlank()) return false
        if (sessionActive) {
            if (packageName in temporarilyAllowed) return false
            return packageName in blocked
        }
        if (!softBlockEnabled) return false
        if (packageName in softAllowed) return false
        return packageName in softSocialPackages
    }
}
