package com.haoshield.domain.model

import java.time.Instant
import java.time.ZoneId

/** Journal pages kept with the day they were begun, so Reflections can show one day at a time. */
object JournalByDay {
    fun epochDay(entry: JournalEntry, zone: ZoneId): Long =
        Instant.ofEpochMilli(entry.createdAtEpochMillis).atZone(zone).toLocalDate().toEpochDay()

    fun onDay(entries: List<JournalEntry>, epochDay: Long, zone: ZoneId): List<JournalEntry> =
        entries
            .filter { epochDay(it, zone) == epochDay && it.content.isNotBlank() }
            .sortedBy { it.createdAtEpochMillis }

    fun timeOfDay(entry: JournalEntry, zone: ZoneId): String {
        val hour = Instant.ofEpochMilli(entry.createdAtEpochMillis).atZone(zone).hour
        return when (hour) {
            in 5..11 -> "Morning"
            in 12..16 -> "Afternoon"
            in 17..21 -> "Evening"
            else -> "Night"
        }
    }
}
