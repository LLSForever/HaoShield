package com.haoshield.domain.gong

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Why a gong sounds at a given moment. */
enum class GongRingKind {
    /** The softer strike a few minutes before a sitting. */
    PRE_ALERT,

    /** The first strike of a sitting, or a schedule's lone strike. */
    START,

    /** The change from one segment to the next. */
    SEGMENT,

    /** The close of the last segment. */
    END,
}

/**
 * One sitting: a schedule's time on one particular day. Its key is what "silence this sitting"
 * remembers, so the rest of that one sitting keeps quiet while the next goes ahead.
 */
data class GongSitting(
    val scheduleId: String,
    val timeId: String,
    val start: Instant,
    val end: Instant,
) {
    val key: String get() = "$scheduleId@${start.toEpochMilli()}"
}

/** A moment the gong sounds, and what it marks. */
data class GongRing(
    val at: Instant,
    val kind: GongRingKind,
    val sitting: GongSitting,
    /**
     * For [GongRingKind.START] and [GongRingKind.SEGMENT], the segment that begins now (0-based).
     * For [GongRingKind.END] the count of segments; for [GongRingKind.PRE_ALERT], -1.
     */
    val segmentIndex: Int,
) {
    val scheduleId: String get() = sitting.scheduleId
}

/**
 * When the gong next sounds.
 *
 * Pure arithmetic over java.time: given the schedules, where the phone is and the moment now, it
 * names the next rings. The phone sets one alarm for them and asks again after they sound, so
 * nothing here has to remember anything — a changed schedule, a new time zone or a clock change
 * is simply a different question asked the next time.
 */
object GongPlanner {

    /**
     * Every ring of [schedules] strictly after [after], up to [horizon] later, earliest first.
     * Rings of sittings named in [silencedSittings] are left out.
     */
    fun ringsAfter(
        schedules: List<GongSchedule>,
        after: Instant,
        phoneZone: ZoneId,
        horizon: Duration = DEFAULT_HORIZON,
        silencedSittings: Set<String> = emptySet(),
    ): List<GongRing> {
        val until = after.plus(horizon)
        return schedules
            .asSequence()
            .filter { it.enabled }
            .flatMap { sittingsAround(it, after, until, phoneZone) }
            .filterNot { (_, sitting) -> sitting.key in silencedSittings }
            .flatMap { (schedule, sitting) -> ringsOf(schedule, sitting) }
            .filter { it.at.isAfter(after) && !it.at.isAfter(until) }
            .sortedWith(compareBy<GongRing> { it.at }.thenBy { it.kind.ordinal })
            .toList()
    }

    /**
     * The rings that share the earliest moment after [after] — usually one, more when two
     * schedules fall together. Empty when nothing is set to sound in the coming week.
     */
    fun nextRings(
        schedules: List<GongSchedule>,
        after: Instant,
        phoneZone: ZoneId,
        silencedSittings: Set<String> = emptySet(),
    ): List<GongRing> {
        val rings = ringsAfter(schedules, after, phoneZone, silencedSittings = silencedSittings)
        val first = rings.firstOrNull() ?: return emptyList()
        return rings.takeWhile { it.at == first.at }
    }

    /** The rings that fall exactly at [at]: what an alarm set for that moment should sound. */
    fun ringsAt(
        schedules: List<GongSchedule>,
        at: Instant,
        phoneZone: ZoneId,
        silencedSittings: Set<String> = emptySet(),
    ): List<GongRing> = ringsAfter(
        schedules = schedules,
        after = at.minusMillis(1),
        phoneZone = phoneZone,
        horizon = Duration.ofMillis(1),
        silencedSittings = silencedSittings,
    ).filter { it.at == at }

    /**
     * The sitting that has begun but not ended at [now], if any — for showing what is under way.
     */
    fun sittingInProgress(
        schedule: GongSchedule,
        now: Instant,
        phoneZone: ZoneId,
    ): GongSitting? {
        if (!schedule.enabled || schedule.totalMinutes == 0) return null
        return sittingsAround(schedule, now, now, phoneZone)
            .map { it.second }
            .firstOrNull { !it.start.isAfter(now) && it.end.isAfter(now) }
    }

    /**
     * The wall-clock time in [phoneZone] at which [time] next falls, for "1:55 am your time".
     * For a local schedule it is the time itself; for a zoned one it moves with offsets.
     */
    fun nextLocalTime(
        schedule: GongSchedule,
        time: GongTime,
        now: Instant,
        phoneZone: ZoneId,
    ): LocalTime {
        val zone = schedule.basis.resolve(phoneZone)
        val clock = LocalTime.of(time.hour, time.minute)
        if (zone == phoneZone) return clock
        var date = now.atZone(zone).toLocalDate()
        repeat(2) {
            val candidate = ZonedDateTime.of(date, clock, zone)
            if (candidate.toInstant().isAfter(now)) {
                return candidate.withZoneSameInstant(phoneZone).toLocalTime()
            }
            date = date.plusDays(1)
        }
        return ZonedDateTime.of(date, clock, zone).withZoneSameInstant(phoneZone).toLocalTime()
    }

    /**
     * The sittings whose rings could fall between [from] and [until]. Starts a day early and
     * reaches back over the longest sitting and pre-alert, so a sitting that began before
     * midnight still yields the rings it has left.
     */
    private fun sittingsAround(
        schedule: GongSchedule,
        from: Instant,
        until: Instant,
        phoneZone: ZoneId,
    ): Sequence<Pair<GongSchedule, GongSitting>> {
        val zone = schedule.basis.resolve(phoneZone)
        val reach = Duration.ofMinutes((schedule.totalMinutes + schedule.preAlertMinutes).toLong())
        val firstDate = from.minus(reach).atZone(zone).toLocalDate().minusDays(1)
        val lastDate = until.plus(Duration.ofMinutes(schedule.preAlertMinutes.toLong()))
            .atZone(zone).toLocalDate().plusDays(1)
        val times = schedule.times.filter { it.enabled }.sortedBy { it.minuteOfDay }
        if (times.isEmpty() || schedule.days.isEmpty()) return emptySequence()

        return generateSequence(firstDate) { it.plusDays(1) }
            .takeWhile { !it.isAfter(lastDate) }
            .filter { it.dayOfWeek in schedule.days }
            .flatMap { date ->
                times.asSequence().map { time ->
                    // A time that daylight saving skips falls just after the gap, as alarms do.
                    val start = ZonedDateTime.of(date, LocalTime.of(time.hour, time.minute), zone)
                        .toInstant()
                    schedule to GongSitting(
                        scheduleId = schedule.id,
                        timeId = time.id,
                        start = start,
                        end = start.plus(Duration.ofMinutes(schedule.totalMinutes.toLong())),
                    )
                }
            }
    }

    private fun ringsOf(schedule: GongSchedule, sitting: GongSitting): Sequence<GongRing> =
        sequence {
            if (schedule.preAlertMinutes > 0) {
                yield(
                    GongRing(
                        at = sitting.start.minus(Duration.ofMinutes(schedule.preAlertMinutes.toLong())),
                        kind = GongRingKind.PRE_ALERT,
                        sitting = sitting,
                        segmentIndex = -1,
                    ),
                )
            }
            if (schedule.soundsAtStart) {
                yield(GongRing(sitting.start, GongRingKind.START, sitting, segmentIndex = 0))
            }
            val segments = schedule.segments
            if (segments.isEmpty()) return@sequence
            var elapsed = 0L
            segments.forEachIndexed { index, segment ->
                if (index > 0 && schedule.gongBetweenSegments) {
                    yield(
                        GongRing(
                            at = sitting.start.plus(Duration.ofMinutes(elapsed)),
                            kind = GongRingKind.SEGMENT,
                            sitting = sitting,
                            segmentIndex = index,
                        ),
                    )
                }
                elapsed += segment.minutes
            }
            if (schedule.gongAtEnd) {
                yield(GongRing(sitting.end, GongRingKind.END, sitting, segmentIndex = segments.size))
            }
        }

    /** Far enough that a schedule kept one day a week still has a next ring. */
    val DEFAULT_HORIZON: Duration = Duration.ofDays(8)
}
