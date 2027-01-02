package com.haoshield.domain.gong

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * Whether a scheduled Sending Righteous Thoughts sitting belongs on the day's Gong count.
 *
 * Each occurrence counts once, on the local day it began, when the person is present for the
 * start: either the Gong page is in front of a resumed app, or protected time is already
 * running. Presence is read at the start strike and through a short grace after it. This is
 * not a score — it only feeds the existing Gong line on Reflections.
 */
object SrtParticipation {

    val GRACE: Duration = Duration.ofMinutes(5)

    fun isSrt(schedule: GongSchedule): Boolean =
        schedule.presetId == GongPresets.SENDING_RIGHTEOUS_THOUGHTS

    fun key(scheduleId: String, start: Instant): String =
        "$scheduleId@${start.toEpochMilli()}"

    fun key(sitting: GongSitting): String = sitting.key

    /** True from the start strike through the end of the grace window. */
    fun inWindow(start: Instant, now: Instant): Boolean {
        if (now.isBefore(start)) return false
        return !now.isAfter(start.plus(GRACE))
    }

    fun present(
        gongPageForeground: Boolean,
        appResumed: Boolean,
        protectedSessionActive: Boolean,
    ): Boolean = (gongPageForeground && appResumed) || protectedSessionActive

    /**
     * Enabled SRT sittings whose start-and-grace window contains [now]. User copies keep the
     * preset id, so they are included. Extra sittings started by hand are not.
     */
    fun openOccurrences(
        schedules: List<GongSchedule>,
        now: Instant,
        phoneZone: ZoneId,
    ): List<GongSitting> {
        val from = now.minus(GRACE)
        return schedules
            .filter { it.enabled && isSrt(it) }
            .flatMap { schedule ->
                GongPlanner.scheduledSittings(schedule, from, now, phoneZone)
            }
            .filter { inWindow(it.start, now) }
            .distinctBy { it.key }
    }

    /**
     * Occurrences that should be written now: in the window, presence met, and not already
     * counted. [counted] is left unchanged here; the caller persists the new keys.
     */
    fun newlyCounted(
        schedules: List<GongSchedule>,
        now: Instant,
        phoneZone: ZoneId,
        counted: Set<String>,
        gongPageForeground: Boolean,
        appResumed: Boolean,
        protectedSessionActive: Boolean,
    ): List<GongSitting> {
        if (!present(gongPageForeground, appResumed, protectedSessionActive)) return emptyList()
        return openOccurrences(schedules, now, phoneZone).filter { it.key !in counted }
    }

    /**
     * A sitting begun with the play button still counts on its own, unless it falls inside an
     * SRT occurrence window. Then the occurrence is the sitting, and play must not add a second.
     */
    fun playCountsSeparately(
        schedules: List<GongSchedule>,
        now: Instant,
        phoneZone: ZoneId,
    ): Boolean = openOccurrences(schedules, now, phoneZone).isEmpty()

    fun epochDay(start: Instant, phoneZone: ZoneId): Long =
        start.atZone(phoneZone).toLocalDate().toEpochDay()

    /** Drops keys whose occurrence day has left the Reflections season. Unreadable keys go too. */
    fun pruneKeys(keys: Set<String>, today: Long, phoneZone: ZoneId, keepDays: Int): Set<String> {
        val earliest = today - (keepDays - 1)
        return keys.filter { key ->
            val startMillis = key.substringAfterLast('@').toLongOrNull() ?: return@filter false
            val day = epochDay(Instant.ofEpochMilli(startMillis), phoneZone)
            day in earliest..today
        }.toSet()
    }

    fun encodeKeys(keys: Set<String>): String = keys.sorted().joinToString(";")

    fun decodeKeys(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(';').map { it.trim() }.filter { it.isNotEmpty() && '@' in it }.toSet()
    }
}
