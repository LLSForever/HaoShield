package com.haoshield.domain.gong

import java.time.DayOfWeek

/**
 * Keeps the stored timetable honest: first-run seeding can be asked more than once, and older
 * installs may already hold several copies of the same schedule.
 *
 * Two schedules are the same when their names, clocks, times, parts and sounds match. Their ids
 * and whether they are switched on can differ — copies written by repeated seeding each got a
 * fresh id, and a person may have turned only one of them on.
 */
object GongSchedules {

    /**
     * Collapses duplicate schedules into one row each, in the order they first appeared.
     *
     * The kept row stays switched on if any copy was on, and keeps that copy's id so a sitting
     * already under way still finds its schedule. Distinct timetables are left alone.
     */
    fun deduplicate(schedules: List<GongSchedule>): List<GongSchedule> {
        if (schedules.size <= 1) return schedules

        val byId = LinkedHashMap<String, GongSchedule>()
        for (schedule in schedules) {
            val existing = byId[schedule.id]
            byId[schedule.id] = if (existing == null) schedule else merge(existing, schedule)
        }

        val byContent = LinkedHashMap<ContentKey, GongSchedule>()
        for (schedule in byId.values) {
            val key = ContentKey.of(schedule)
            val existing = byContent[key]
            byContent[key] = if (existing == null) schedule else merge(existing, schedule)
        }
        return byContent.values.toList()
    }

    /**
     * The list after a seeding attempt.
     *
     * When [alreadySeeded] is true the first-run presets are not written again, even if the
     * person has deleted them. Either way the list is cleaned of duplicates first, and a preset
     * already present — by its stable id or by [GongSchedule.presetId] — is not added a second
     * time.
     */
    fun applySeed(
        current: List<GongSchedule>,
        alreadySeeded: Boolean,
        seed: List<GongSchedule>,
    ): List<GongSchedule> {
        val cleaned = deduplicate(current)
        if (alreadySeeded) return cleaned
        val missing = seed.filter { incoming ->
            cleaned.none { existing -> existing.holdsSeed(incoming) }
        }
        return deduplicate(cleaned + missing)
    }

    /** Whether two schedules are the same timetable, ignoring id and the on/off switch. */
    fun identicalTimetable(a: GongSchedule, b: GongSchedule): Boolean =
        ContentKey.of(a) == ContentKey.of(b)

    private fun GongSchedule.holdsSeed(seed: GongSchedule): Boolean {
        if (id == seed.id) return true
        val presetId = seed.presetId ?: return false
        return this.presetId == presetId
    }

    /**
     * Prefer the copy that is switched on, so its id stays the one the rest of the app already
     * holds. The merged row is on if any copy was on.
     */
    private fun merge(kept: GongSchedule, incoming: GongSchedule): GongSchedule {
        val preferred = when {
            kept.enabled -> kept
            incoming.enabled -> incoming
            else -> kept
        }
        return preferred.copy(enabled = kept.enabled || incoming.enabled)
    }

    /**
     * What makes two schedules the same timetable. Ids are left out: repeated seeding minted a
     * new one for each copy. The schedule's own switch is left out so an enabled copy and a
     * disabled copy still collapse together.
     */
    private data class ContentKey(
        val name: String,
        val basis: GongTimeBasis,
        val times: List<TimeKey>,
        val days: Set<DayOfWeek>,
        val segments: List<GongSegment>,
        val gongAtStart: Boolean,
        val gongBetweenSegments: Boolean,
        val gongAtEnd: Boolean,
        val preAlertMinutes: Int,
        val sound: GongSound,
        val preAlertSound: GongSound,
        val volume: Float,
        val ringWhenSilent: Boolean,
        val presetId: String?,
    ) {
        companion object {
            fun of(schedule: GongSchedule): ContentKey {
                val clean = schedule.sanitised()
                return ContentKey(
                    name = clean.name,
                    basis = clean.basis,
                    times = clean.times.map { TimeKey(it.hour, it.minute, it.enabled) },
                    days = clean.days,
                    segments = clean.segments,
                    gongAtStart = clean.gongAtStart,
                    gongBetweenSegments = clean.gongBetweenSegments,
                    gongAtEnd = clean.gongAtEnd,
                    preAlertMinutes = clean.preAlertMinutes,
                    sound = clean.sound,
                    preAlertSound = clean.preAlertSound,
                    volume = clean.volume,
                    ringWhenSilent = clean.ringWhenSilent,
                    presetId = clean.presetId,
                )
            }
        }
    }

    private data class TimeKey(
        val hour: Int,
        val minute: Int,
        val enabled: Boolean,
    )
}
