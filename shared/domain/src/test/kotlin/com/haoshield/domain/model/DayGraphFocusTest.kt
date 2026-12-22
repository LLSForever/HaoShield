package com.haoshield.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DayGraphFocusTest {

    @Test
    fun `a single day rests in the middle of the stroke`() {
        assertEquals(0.5f, DayGraphFocus.markerFraction(focusedIndex = 0, dayCount = 1), 0.0001f)
        assertEquals(0.5f, DayGraphFocus.markerFraction(focusedIndex = 0, dayCount = 0), 0.0001f)
    }

    @Test
    fun `the first day sits at the start and the last at the end`() {
        assertEquals(0f, DayGraphFocus.markerFraction(0, 5), 0.0001f)
        assertEquals(1f, DayGraphFocus.markerFraction(4, 5), 0.0001f)
        assertEquals(0.5f, DayGraphFocus.markerFraction(2, 5), 0.0001f)
    }

    @Test
    fun `focus past either end is clamped onto the stroke`() {
        assertEquals(0f, DayGraphFocus.markerFraction(-3, 4), 0.0001f)
        assertEquals(1f, DayGraphFocus.markerFraction(99, 4), 0.0001f)
    }

    @Test
    fun `the marker fraction maps back to the focused day`() {
        assertEquals(0, DayGraphFocus.focusedIndex(0f, 5))
        assertEquals(4, DayGraphFocus.focusedIndex(1f, 5))
        assertEquals(2, DayGraphFocus.focusedIndex(0.5f, 5))
        assertEquals(0, DayGraphFocus.focusedIndex(0.4f, 1))
    }
}

class DayActivitiesTest {

    @Test
    fun `an empty history still yields today so the graph has a day to mark`() {
        val today = 20_000L
        val timeline = DayActivities.timeline(emptyList(), today)
        assertEquals(1, timeline.size)
        assertEquals(today, timeline.single().epochDay)
        assertTrue(!timeline.single().hasAnything())
    }

    @Test
    fun `quiet days between sittings stay on the timeline`() {
        val today = 100L
        var days = emptyList<DayActivity>()
        days = DayActivities.addReading(days, day = 98L, millis = 60_000L, today = today)
        days = DayActivities.addPractice(days, day = 100L, today = today)

        val timeline = DayActivities.timeline(days, today)
        assertEquals(listOf(98L, 99L, 100L), timeline.map { it.epochDay })
        assertEquals(60_000L, timeline[0].readingMillis)
        assertEquals(0, timeline[1].practiceCount)
        assertEquals(1, timeline[2].practiceCount)
    }

    @Test
    fun `days older than a season are let go`() {
        val today = 1_000L
        var days = emptyList<DayActivity>()
        days = DayActivities.addGong(days, day = today - DayActivities.KEEP_DAYS, today = today)
        days = DayActivities.addGong(days, day = today, today = today)
        assertEquals(listOf(today), days.map { it.epochDay })
    }

    @Test
    fun `encoded days round-trip`() {
        val days = listOf(
            DayActivity(epochDay = 3L, readingMillis = 90_000L, gongCount = 1, sessionCount = 2),
        )
        assertEquals(days, DayActivities.decode(DayActivities.encode(days)))
    }
}
