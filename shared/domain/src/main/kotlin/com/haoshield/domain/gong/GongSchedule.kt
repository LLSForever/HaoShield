package com.haoshield.domain.gong

import java.time.DayOfWeek
import java.time.ZoneId

/**
 * A gong that sounds at chosen times of day — a practice's timetable, kept like an alarm.
 *
 * Nothing in here belongs to one tradition. A schedule is some daily times, an optional run of
 * timed segments that follow each time, and a sound. The sending-righteous-thoughts preset in
 * [GongPresets] is one schedule built from these parts; anyone can build another for their own
 * practice, or change that one.
 */
data class GongSchedule(
    val id: String,
    val name: String,
    /** The schedule as a whole. Each time also has its own switch, like the rows of an alarm. */
    val enabled: Boolean,
    /** Which clock the [times] are read on. */
    val basis: GongTimeBasis,
    val times: List<GongTime>,
    /** Days the schedule sounds, read on the [basis] clock's calendar. */
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    /**
     * What follows each time. Empty means a single strike and nothing more; otherwise the gong
     * opens the first segment, can mark each change, and can close the last.
     */
    val segments: List<GongSegment> = emptyList(),
    val gongAtStart: Boolean = true,
    val gongBetweenSegments: Boolean = true,
    val gongAtEnd: Boolean = true,
    /** A reminder this many minutes before each time: a notice and a softer strike. Zero for none. */
    val preAlertMinutes: Int = 0,
    val sound: GongSound = GongSound.TEMPLE,
    /** The reminder's own sound, so it can't be mistaken for the sitting's first gong. */
    val preAlertSound: GongSound = GongSound.BOWL,
    /** 0..1, relative to the phone's alarm volume. */
    val volume: Float = DEFAULT_VOLUME,
    /**
     * Sound even when the phone is set to silent or Do Not Disturb, the way an alarm does.
     * Off, the gong keeps quiet whenever the phone is silenced and only its notice appears.
     */
    val ringWhenSilent: Boolean = true,
    /** The preset this schedule was made from, if any, so the list can say so. */
    val presetId: String? = null,
) {
    /** The length of one sitting, from the first strike to the last. */
    val totalMinutes: Int get() = segments.sumOf { it.minutes }

    /** Whether a strike at the start is actually going to sound. A lone strike always does. */
    val soundsAtStart: Boolean get() = gongAtStart || segments.isEmpty()

    /** The same schedule with every field held inside the bounds the editor and planner assume. */
    fun sanitised(): GongSchedule = copy(
        name = cleanText(name).take(MAX_NAME_LENGTH),
        times = times.map { it.sanitised() }
            .distinctBy { it.id }
            .take(MAX_TIMES),
        segments = segments.take(MAX_SEGMENTS).map { it.sanitised() },
        preAlertMinutes = preAlertMinutes.coerceIn(0, MAX_PRE_ALERT_MINUTES),
        volume = volume.takeUnless { it.isNaN() }?.coerceIn(0f, 1f) ?: DEFAULT_VOLUME,
    )

    companion object {
        const val DEFAULT_VOLUME = 0.8f
        const val MAX_NAME_LENGTH = 60
        const val MAX_TIMES = 24
        const val MAX_SEGMENTS = 12
        const val MAX_SEGMENT_MINUTES = 120
        const val MAX_LABEL_LENGTH = 60
        const val MAX_PRE_ALERT_MINUTES = 30

        /** The pre-alert lengths the editor offers. */
        val PRE_ALERT_CHOICES = listOf(0, 1, 2, 5, 10)
    }
}

/** One daily time, read on its schedule's clock. */
data class GongTime(
    val id: String,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
) {
    val minuteOfDay: Int get() = hour * 60 + minute

    fun sanitised(): GongTime = copy(
        hour = hour.coerceIn(0, 23),
        minute = minute.coerceIn(0, 59),
    )
}

/** One stretch of a sitting: how long it lasts, and a name the person can give it. */
data class GongSegment(
    val minutes: Int,
    val label: String = "",
) {
    fun sanitised(): GongSegment = copy(
        minutes = minutes.coerceIn(1, GongSchedule.MAX_SEGMENT_MINUTES),
        label = cleanText(label).take(GongSchedule.MAX_LABEL_LENGTH),
    )
}

/**
 * Which clock a schedule keeps.
 *
 * [Local] follows the phone: 7:55 stays 7:55 wherever you travel. [Zone] holds to a named place:
 * a practice kept at the same moment around the world reads its times on one clock, and the phone
 * works out what that moment is where you are, changing as you travel and as daylight saving moves.
 */
sealed interface GongTimeBasis {
    data object Local : GongTimeBasis

    data class Zone(val zoneId: String) : GongTimeBasis

    /** The zone the times are read in, given where the phone is. An unknown zone reads as local. */
    fun resolve(phoneZone: ZoneId): ZoneId = when (this) {
        Local -> phoneZone
        is Zone -> runCatching { ZoneId.of(zoneId) }.getOrDefault(phoneZone)
    }
}

/**
 * The sounds that ship with the app. Each is synthesised by scripts/gong/make_gongs.py and is
 * free to use; see docs/gong-sounds.md.
 */
enum class GongSound(val displayName: String, val description: String) {
    TEMPLE("Temple gong", "Deep and long, a large hanging gong"),
    HAND("Hand gong", "Brighter and shorter, a small gong held in the hand"),
    BOWL("Singing bowl", "A clear standing bowl that hums as it fades"),
}

/** Names and labels are shown on one line and stored between separators, so keep them plain. */
private fun cleanText(text: String): String =
    text.filterNot { it.isISOControl() }.trim()
