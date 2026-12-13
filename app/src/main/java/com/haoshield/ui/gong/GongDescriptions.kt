package com.haoshield.ui.gong

import android.content.Context
import com.haoshield.data.gong.GongTimeFormat
import com.haoshield.domain.gong.GongPlanner
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.GongTimeBasis
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** Plain-words summaries of a schedule, for its row in the list and the editor's captions. */
object GongDescriptions {

    /** "1:55 am · 7:55 am · 1:55 pm · 7:55 pm", in the phone's own time, earliest first. */
    fun times(context: Context, schedule: GongSchedule, now: Instant = Instant.now()): String {
        val zone = ZoneId.systemDefault()
        val shown = schedule.times.filter { it.enabled }
            .map { GongPlanner.nextLocalTime(schedule, it, now, zone) }
            .sorted()
            .map { GongTimeFormat.format(context, it) }
        return if (shown.isEmpty()) "No times switched on" else shown.joinToString(" · ")
    }

    /** "15 minutes in 3 parts · Beijing time · Weekdays". */
    fun shape(schedule: GongSchedule): String = listOfNotNull(
        sitting(schedule),
        clock(schedule.basis),
        days(schedule.days),
    ).joinToString(" · ")

    fun sitting(schedule: GongSchedule): String {
        val segments = schedule.segments
        val total = schedule.totalMinutes
        return when {
            segments.isEmpty() -> "A single strike"
            segments.size == 1 -> minutes(total)
            segments.all { it.minutes == segments.first().minutes } ->
                "${minutes(total)} in ${segments.size} parts of ${segments.first().minutes}"
            else -> "${minutes(total)} in ${segments.size} parts"
        }
    }

    fun clock(basis: GongTimeBasis): String = when (basis) {
        GongTimeBasis.Local -> "Your phone's time"
        is GongTimeBasis.Zone -> "${zoneName(basis.zoneId)} time"
    }

    /** Null when every day is chosen, which is the ordinary case and needs no saying. */
    fun days(days: Set<DayOfWeek>): String? = when {
        days.size == 7 -> null
        days.isEmpty() -> "No days chosen"
        days == WEEKDAYS -> "Weekdays"
        days == WEEKEND -> "Weekends"
        else -> DayOfWeek.entries.filter { it in days }
            .joinToString(" ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
    }

    fun minutes(count: Int): String = if (count == 1) "1 minute" else "$count minutes"

    /** "Beijing" for Asia/Shanghai — the city people know the time by — otherwise the city. */
    fun zoneName(zoneId: String): String = when (zoneId) {
        "Asia/Shanghai" -> "Beijing"
        "UTC", "Etc/UTC" -> "UTC"
        else -> zoneId.substringAfterLast('/').replace('_', ' ')
    }

    private val WEEKDAYS = DayOfWeek.entries.take(5).toSet()
    private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
}
