package com.haoshield.data.blocking

import com.haoshield.data.local.SettingsPreferencesDataStore
import com.haoshield.data.websites.WebsitePreferencesDataStore
import com.haoshield.domain.blocking.SoftBlockAppState
import com.haoshield.domain.blocking.SoftBlockPolicy
import com.haoshield.domain.model.JournalEntry
import com.haoshield.domain.model.JournalEntryType
import com.haoshield.domain.model.JournalLibrary
import com.haoshield.domain.model.NoteWriting
import com.haoshield.domain.repository.BlockingRepository
import com.haoshield.domain.repository.JournalRepository
import com.haoshield.domain.service.Clock
import com.haoshield.domain.service.SessionManager
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Soft blocking of social apps and sites outside a session. The lists are the same ones blocking
 * already uses: social apps still on the blocked-apps list, and social sites still on the website
 * list. A live session is left entirely to the existing stricter path.
 */
@Singleton
class SoftBlockGate @Inject constructor(
    private val settings: SettingsPreferencesDataStore,
    private val passes: SoftBlockPreferencesDataStore,
    private val blockingRepository: BlockingRepository,
    private val websiteStore: WebsitePreferencesDataStore,
    private val sessionManager: SessionManager,
    private val journalRepository: JournalRepository,
    private val clock: Clock,
) {
    fun observeEnabled(): Flow<Boolean> = settings.observeSoftBlockSocialEnabled()

    suspend fun isEnabled(): Boolean = settings.isSoftBlockSocialEnabled()

    suspend fun setEnabled(enabled: Boolean) = settings.setSoftBlockSocialEnabled(enabled)

    suspend fun socialPackages(): Set<String> {
        val socialPreset = blockingRepository.getPresetGroups()
            .firstOrNull { it.id == SOCIAL_GROUP_ID }
            ?.packageNames
            .orEmpty()
            .toSet()
        return SoftBlockPolicy.socialPackages(
            blockedPackages = blockingRepository.getBlockedPackageNames(),
            socialPresetPackages = socialPreset,
        )
    }

    suspend fun socialHosts(): Set<String> =
        SoftBlockPolicy.socialHosts(websiteStore.getRules().hosts)

    suspend fun coversApp(packageName: String): Boolean =
        isEnabled() && packageName in socialPackages()

    suspend fun shouldSoftBlockApp(
        packageName: String,
        ownPackage: String,
        defaultDialerPackage: String?,
        inputMethodPackage: String?,
        keyguardLocked: Boolean,
        screenInteractive: Boolean,
    ): Boolean {
        sessionManager.awaitRestored()
        val now = clock.nowMillis()
        return SoftBlockPolicy.shouldSoftBlockApp(
            SoftBlockAppState(
                enabled = isEnabled(),
                sessionActive = sessionManager.getActiveSession() != null,
                packageName = packageName,
                ownPackage = ownPackage,
                socialPackages = socialPackages(),
                allowanceExpiresAtMillis = passes.getPasses(now)[packageName],
                nowMillis = now,
                defaultDialerPackage = defaultDialerPackage,
                inputMethodPackage = inputMethodPackage,
                keyguardLocked = keyguardLocked,
                screenInteractive = screenInteractive,
            ),
        )
    }

    suspend fun shouldSoftBlockSite(host: String, passActive: Boolean): Boolean {
        sessionManager.awaitRestored()
        return SoftBlockPolicy.shouldSoftBlockSite(
            enabled = isEnabled(),
            sessionActive = sessionManager.getActiveSession() != null,
            host = host,
            socialHosts = socialHosts(),
            passActive = passActive,
        )
    }

    suspend fun appAllowanceRemainingMillis(packageName: String): Long? {
        if (packageName !in socialPackages()) return null
        val now = clock.nowMillis()
        return passes.getPasses(now)[packageName]?.let { it - now }?.takeIf { it > 0 }
    }

    /**
     * Let [packageName] through for fifteen minutes after a written sentence, with no session
     * running. The sentence goes in the journal, as a session unblock does.
     */
    suspend fun allowApp(packageName: String, note: String): Result<Unit> = runCatching {
        require(note.isNotBlank()) { "Please write a short intention note." }
        check(coversApp(packageName)) { "This app is not resting under the soft block." }
        check(sessionManager.getActiveSession() == null) {
            "A session is running. Unblock from the session instead."
        }
        val now = clock.nowMillis()
        val kept = NoteWriting.keep(note.trim())
        journalRepository.saveEntry(
            JournalEntry(
                content = kept,
                createdAtEpochMillis = now,
                sessionId = null,
                type = JournalEntryType.UNBLOCK,
                unblockedPackageName = packageName,
                title = JournalLibrary.titleFromIntention(kept).takeIf { it.isNotEmpty() },
                updatedAtEpochMillis = now,
            ),
        )
        passes.addPass(packageName, now + SoftBlockPolicy.windowMillis, now)
    }

    private companion object {
        const val SOCIAL_GROUP_ID = "social"
    }
}
