package com.haoshield.domain.model

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalByDayTest {

    private val zone = ZoneOffset.UTC

    @Test
    fun `pages stay with the day they were begun`() {
        val day = LocalDate.of(2026, 12, 27).toEpochDay()
        val evening = LocalDate.of(2026, 12, 27).atTime(19, 10).toInstant(ZoneOffset.UTC).toEpochMilli()
        val next = LocalDate.of(2026, 12, 28).atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val entries = listOf(
            JournalEntry(id = 1, content = "Noticed impatience.", createdAtEpochMillis = evening),
            JournalEntry(id = 2, content = "A later page.", createdAtEpochMillis = next),
            JournalEntry(id = 3, content = "   ", createdAtEpochMillis = evening),
        )
        val kept = JournalByDay.onDay(entries, day, zone)
        assertEquals(listOf(1L), kept.map { it.id })
        assertEquals("Evening", JournalByDay.timeOfDay(kept.single(), zone))
    }
}
