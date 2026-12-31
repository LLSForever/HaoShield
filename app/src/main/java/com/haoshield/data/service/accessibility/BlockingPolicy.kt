package com.haoshield.data.service.accessibility

import android.content.Context
import com.haoshield.data.blocking.SoftBlockGate
import com.haoshield.domain.blocking.SoftBlockPolicy
import com.haoshield.domain.repository.BlockingRepository
import com.haoshield.domain.service.SessionManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlockingPolicy @Inject constructor(
    private val blockingRepository: BlockingRepository,
    private val sessionManager: SessionManager,
    private val softBlockGate: SoftBlockGate,
    @ApplicationContext private val context: Context,
) {
    suspend fun shouldBlock(
        packageName: String,
        defaultDialerPackage: String? = null,
        inputMethodPackage: String? = null,
        keyguardLocked: Boolean = false,
        screenInteractive: Boolean = true,
    ): Boolean {
        if (packageName.isBlank()) return false
        if (SoftBlockPolicy.isGuardrailApp(
                packageName = packageName,
                ownPackage = context.packageName,
                defaultDialerPackage = defaultDialerPackage,
                inputMethodPackage = inputMethodPackage,
            )
        ) {
            return false
        }
        if (packageName in IGNORED_PACKAGES) return false
        if (!screenInteractive || keyguardLocked) return false

        // Ensure a session persisted across a process restart has been restored before we decide;
        // otherwise a blocked app opened moments after restart would read null and slip through.
        sessionManager.awaitRestored()
        if (sessionManager.getActiveSession() != null) {
            if (sessionManager.isAppTemporarilyAllowed(packageName)) return false
            return packageName in blockingRepository.getBlockedPackageNames()
        }

        return softBlockGate.shouldSoftBlockApp(
            packageName = packageName,
            ownPackage = context.packageName,
            defaultDialerPackage = defaultDialerPackage,
            inputMethodPackage = inputMethodPackage,
            keyguardLocked = keyguardLocked,
            screenInteractive = screenInteractive,
        )
    }

    /**
     * Millis until [packageName]'s temporary allowance expires and it becomes blockable again, or
     * null if it isn't a blocked app on a live allowance. The service uses this to schedule the
     * boundary's return even while the user is still sitting inside the unblocked app.
     */
    suspend fun temporaryAllowanceRemainingMillis(packageName: String): Long? {
        sessionManager.awaitRestored()
        if (sessionManager.getActiveSession() != null) {
            if (packageName !in blockingRepository.getBlockedPackageNames()) return null
            val expiry = sessionManager.getTemporaryAllowanceExpiry(packageName) ?: return null
            return (expiry - System.currentTimeMillis()).takeIf { it > 0 }
        }
        return softBlockGate.appAllowanceRemainingMillis(packageName)
    }

    suspend fun isSoftBlockCovering(packageName: String): Boolean {
        sessionManager.awaitRestored()
        if (sessionManager.getActiveSession() != null) return false
        return softBlockGate.coversApp(packageName)
    }

    private companion object {
        val IGNORED_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.google.android.apps.nexuslauncher",
            "com.android.launcher3",
        )
    }
}
