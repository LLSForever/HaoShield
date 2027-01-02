package com.haoshield.domain.gong

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Why a gong sounds at a given moment. */
enum class GongRingKind {
    /** The reminder a few minutes before a sitting, in its own softer sound. */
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

    /** Whether this is a sitting someone started by hand rather than one from the timetable. */
    val isExtra: Boolean get() = timeId == GongExtraSitting.TIME_ID
}

/**
 * A sitting started by hand with the play button, in the shape of one schedule, beside the
 * timetable. Only one runs at a time; the scheduled gongs carry on around it as usual.
 */
data class GongExtraSitting(
    val scheduleId: String,
    val start: Instant,
) {
    /** The sitting this makes of [schedule]: its parts from [start], whatever its times say. */
    fun sittingOf(schedule: GongSchedule): GongSitting = GongSitting(
        scheduleId = scheduleId,
        timeId = TIME_ID,
        start = start,
        end = start.plus(Duration.ofMinutes(schedule.totalMinutes.toLong())),
    )

    /** The schedule's shape as an extra sitting plays it: struck at the start, no warning first. */
    fun shapeOf(schedule: GongSchedule): GongSchedule =
        schedule.copy(gongAtStart = true, preAlertMinutes = 0)

    companion object {
        const val TIME_ID = "extra"
    }
}

/** How far through a sitting it is. [fraction] runs from 0 at the first gong to 1 at the last. */
data class GongSittingProgress(
    val sitting: GongSitting,
    val partIndex: Int,
    val partCount: Int,
    val partRemaining: Duration,
    val totalRemaining: Duration,
    val fraction: Float,
)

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
     * Rings of sittings named in [silencedSittings] are left out. An [extra] sitting adds its
     * rings, whether or not its schedule is switched on.
     */
    fun ringsAfter(
        schedules: List<GongSchedule>,
        after: Instant,
        phoneZone: ZoneId,
        horizon: Duration = DEFAULT_HORIZON,
        silencedSittings: Set<String> = emptySet(),
        extra: GongExtraSitting? = null,
    ): List<GongRing> {
        val until = after.plus(horizon)
        val extraSitting = extra?.let { e ->
            schedules.firstOrNull { it.id == e.scheduleId }?.let { e.shapeOf(it) to e.sittingOf(it) }
        }
        return schedules
            .asSequence()
            .filter { it.enabled }
            .flatMap { sittingsAround(it, after, until, phoneZone) }
            .plus(listOfNotNull(extraSitting))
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
        extra: GongExtraSitting? = null,
    ): List<GongRing> {
        val rings = ringsAfter(
            schedules,
            after,
            phoneZone,
            silencedSittings = silencedSittings,
            extra = extra,
        )
        val first = rings.firstOrNull() ?: return emptyList()
        return rings.takeWhile { it.at == first.at }
    }

    /** The rings that fall exactly at [at]: what an alarm set for that moment should sound. */
    fun ringsAt(
        schedules: List<GongSchedule>,
        at: Instant,
        phoneZone: ZoneId,
        silencedSittings: Set<String> = emptySet(),
        extra: GongExtraSitting? = null,
    ): List<GongRing> = ringsAfter(
        schedules = schedules,
        after = at.minusMillis(1),
        phoneZone = phoneZone,
        horizon = Duration.ofMillis(1),
        silencedSittings = silencedSittings,
        extra = extra,
    ).filter { it.at == at }

    /**
     * Where an extra sitting stands at [now]: which part is under way and how long is left of
     * it and of the whole. Null once the sitting is over, or if its schedule has gone.
     */
    fun extraProgress(
        extra: GongExtraSitting,
        schedule: GongSchedule,
        now: Instant,
    ): GongSittingProgress? = progress(extra.sittingOf(schedule), schedule, now)

    /**
     * Where [sitting] stands at [now] in the shape of [schedule]: which part is under way and
     * how long is left of it and of the whole. Null before it starts, once it is over, or when
     * the schedule has no parts to sit through.
     */
    fun progress(
        sitting: GongSitting,
        schedule: GongSchedule,
        now: Instant,
    ): GongSittingProgress? {
        if (schedule.segments.isEmpty()) return null
        val total = Duration.between(sitting.start, sitting.end)
        if (total.isZero || total.isNegative) return null
        if (!now.isBefore(sitting.end) || now.isBefore(sitting.start)) return null
        val elapsed = Duration.between(sitting.start, now)
        var partStart = Duration.ZERO
        schedule.segments.forEachIndexed { index, segment ->
            val partEnd = partStart.plusMinutes(segment.minutes.toLong())
            if (elapsed < partEnd) {
                return GongSittingProgress(
                    sitting = sitting,
                    partIndex = index,
                    partCount = schedule.segments.size,
                    partRemaining = partEnd.minus(elapsed),
                    totalRemaining = Duration.between(now, sitting.end),
                    fraction = elapsed.toMillis().toFloat() / total.toMillis(),
                )
            }
            partStart = partEnd
        }
        return null
    }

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
     * The sitting the gong page should show at [now]: a sitting started by hand if one is still
     * running, otherwise the first scheduled sitting that has begun and not been silenced.
     * Progress is read from that sitting's own start, so opening the page mid-way shows the
     * same live clock as a sitting begun on the page.
     */
    fun activeProgress(
        schedules: List<GongSchedule>,
        now: Instant,
        phoneZone: ZoneId,
        silencedSittings: Set<String> = emptySet(),
        extra: GongExtraSitting? = null,
    ): GongSittingProgress? {
        extra?.let { started ->
            val schedule = schedules.firstOrNull { it.id == started.scheduleId } ?: return@let
            val sitting = started.sittingOf(schedule)
            if (sitting.key !in silencedSittings) {
                progress(sitting, schedule, now)?.let { return it }
            }
        }
        schedules.forEach { schedule ->
            val sitting = sittingInProgress(schedule, now, phoneZone) ?: return@forEach
            if (sitting.key in silencedSittings) return@forEach
            progress(sitting, schedule, now)?.let { return it }
        }
        return null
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
     * The scheduled sittings of [schedule] whose starts could fall around [from] and [until].
     * Extra sittings begun by hand are not included.
     */
    fun scheduledSittings(
        schedule: GongSchedule,
        from: Instant,
        until: Instant,
        phoneZone: ZoneId,
    ): List<GongSitting> = sittingsAround(schedule, from, until, phoneZone).map { it.second }.toList()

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
