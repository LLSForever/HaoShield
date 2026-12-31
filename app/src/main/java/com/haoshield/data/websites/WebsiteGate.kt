package com.haoshield.data.websites

import com.haoshield.data.blocking.SoftBlockGate
import com.haoshield.domain.model.JournalEntry
import com.haoshield.domain.model.JournalEntryType
import com.haoshield.domain.model.JournalLibrary
import com.haoshield.domain.model.NoteWriting
import com.haoshield.domain.model.UnblockPolicy
import com.haoshield.domain.repository.JournalRepository
import com.haoshield.domain.service.Clock
import com.haoshield.domain.service.SessionManager
import com.haoshield.domain.websites.RestReason
import com.haoshield.domain.websites.WebsiteDecision
import com.haoshield.domain.websites.WebsiteHosts
import com.haoshield.domain.websites.WebsiteVerdict
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether a site may show in a browser right now, and the two things that change the answer: time
 * spent on it, for the allowance, and a written pass.
 *
 * A site travels through the rest of the app (the boundary, the unblock screen, the journal) as a
 * key in the same slot an app's package name uses, "site:instagram.com", so the journal reads it
 * like any other unblock and nothing else needed a second path.
 */
@Singleton
class WebsiteGate @Inject constructor(
    private val store: WebsitePreferencesDataStore,
    private val sessionManager: SessionManager,
    private val journalRepository: JournalRepository,
    private val clock: Clock,
    private val softBlockGate: SoftBlockGate,
) {

    /**
     * The browser a site boundary last covered, so that after a written pass the unblock screen
     * returns to that browser rather than opening the site anew, which could open the site's own
     * app instead. Held in memory only; if it is lost, the unblock screen simply closes.
     */
    @Volatile var lastBrowser: String? = null

    /** The verdict for [host], with the listed site it matched (the key a pass is written for). */
    suspend fun decide(host: String): Pair<String?, WebsiteVerdict> {
        val rules = store.getRules()
        sessionManager.awaitRestored()
        val now = clock.nowMillis()
        val sessionActive = sessionManager.getActiveSession() != null

        if (rules.enabled) {
            val site = WebsiteHosts.matchingEntry(host, rules.hosts)
            if (site != null) {
                val at = localDateTime(now)
                val passActive = site in store.getPasses(now)
                val verdict = WebsiteDecision.decide(
                    rules = rules,
                    host = host,
                    at = at,
                    sessionActive = sessionActive,
                    passActive = passActive,
                    usedTodayMillis = store.getUsage()?.usedOn(at.toLocalDate()) ?: 0L,
                )
                if (verdict is WebsiteVerdict.Rest) return site to verdict
                if (sessionActive) return site to verdict
                if (softBlockGate.shouldSoftBlockSite(host, passActive)) {
                    return site to WebsiteVerdict.Rest(RestReason.SOFT_BLOCK)
                }
                return site to verdict
            }
        }

        // Rest websites may be off, or this host may sit outside that list. Soft block still
        // covers a social site that remains on the website list, and never during a session.
        if (sessionActive) return null to WebsiteVerdict.Open
        val socialSite = WebsiteHosts.matchingEntry(host, softBlockGate.socialHosts())
            ?: return null to WebsiteVerdict.Open
        val passActive = socialSite in store.getPasses(now)
        return if (softBlockGate.shouldSoftBlockSite(host, passActive)) {
            socialSite to WebsiteVerdict.Rest(RestReason.SOFT_BLOCK)
        } else {
            socialSite to WebsiteVerdict.Open
        }
    }

    /** Millis until the pass for [site] ends, or null if none is running. */
    suspend fun passRemainingMillis(site: String): Long? {
        val now = clock.nowMillis()
        return store.getPasses(now)[site]?.let { it - now }?.takeIf { it > 0 }
    }

    /** Add time spent on a counted site, against today's allowance. */
    suspend fun recordUse(millis: Long) {
        store.addUsage(localDateTime(clock.nowMillis()).toLocalDate(), millis)
    }

    /**
     * Let [site] through for the unblock window, after a written sentence, with or without a session
     * running. The sentence goes in the journal beside the session if there is one.
     */
    suspend fun allow(site: String, note: String): Result<Unit> = runCatching {
        require(note.isNotBlank()) { "Please write a short intention note." }
        val now = clock.nowMillis()
        val kept = NoteWriting.keep(note.trim())
        journalRepository.saveEntry(
            JournalEntry(
                content = kept,
                createdAtEpochMillis = now,
                sessionId = sessionManager.getActiveSession()?.id,
                type = JournalEntryType.UNBLOCK,
                unblockedPackageName = keyFor(site),
                title = JournalLibrary.titleFromIntention(kept).takeIf { it.isNotEmpty() },
                updatedAtEpochMillis = now,
            ),
        )
        store.addPass(site, now + UnblockPolicy.UNBLOCK_WINDOW_MILLIS, now)
    }

    private fun localDateTime(millis: Long): LocalDateTime =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())

    companion object {
        private const val PREFIX = "site:"

        fun keyFor(site: String): String = PREFIX + site

        /** The site in a key made by [keyFor], or null for an app's package name. */
        fun siteIn(key: String): String? = key.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)
    }
}
