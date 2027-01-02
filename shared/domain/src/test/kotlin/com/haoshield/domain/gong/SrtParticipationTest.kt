package com.haoshield.domain.gong

import com.haoshield.domain.model.DayActivities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class SrtParticipationTest {

    private val brisbane = ZoneId.of("Australia/Brisbane")

    private val srt = GongPresets.byId(GongPresets.SENDING_RIGHTEOUS_THOUGHTS)!!
        .create("srt")
        .copy(enabled = true)

    private val copy = srt.copy(id = "srt-copy")

    private val other = GongPresets.byId(GongPresets.SINGLE_DAILY)!!
        .create("daily")
        .copy(enabled = true)

    private fun at(text: String): Instant =
        LocalDateTime.parse(text).atZone(brisbane).toInstant()

    @Test
    fun `the window runs from the start strike through five minutes after it`() {
        val start = at("2026-12-13T07:55:00")
        assertFalse(SrtParticipation.inWindow(start, start.minusSeconds(1)))
        assertTrue(SrtParticipation.inWindow(start, start))
        assertTrue(SrtParticipation.inWindow(start, start.plus(Duration.ofMinutes(5))))
        assertFalse(SrtParticipation.inWindow(start, start.plus(Duration.ofMinutes(5)).plusMillis(1)))
    }

    @Test
    fun `presence is the Gong page in a resumed app, or a protected session`() {
        assertTrue(SrtParticipation.present(true, true, false))
        assertTrue(SrtParticipation.present(false, false, true))
        assertTrue(SrtParticipation.present(true, true, true))
        assertFalse(SrtParticipation.present(true, false, false))
        assertFalse(SrtParticipation.present(false, true, false))
        assertFalse(SrtParticipation.present(false, false, false))
    }

    @Test
    fun `an enabled SRT occurrence is open during its grace, including a user copy`() {
        val now = at("2026-12-13T07:57:00")
        val open = SrtParticipation.openOccurrences(listOf(srt, copy, other), now, brisbane)
        assertEquals(setOf("srt", "srt-copy"), open.map { it.scheduleId }.toSet())
        assertTrue(open.all { SrtParticipation.inWindow(it.start, now) })
    }

    @Test
    fun `a switched-off schedule, another preset, and a time outside the window stay closed`() {
        val off = srt.copy(enabled = false)
        assertTrue(SrtParticipation.openOccurrences(listOf(off, other), at("2026-12-13T07:55:00"), brisbane).isEmpty())
        assertTrue(SrtParticipation.openOccurrences(listOf(srt), at("2026-12-13T07:54:00"), brisbane).isEmpty())
        assertTrue(SrtParticipation.openOccurrences(listOf(srt), at("2026-12-13T08:00:01"), brisbane).isEmpty())
    }

    @Test
    fun `already being present at the strike counts the occurrence once`() {
        val now = at("2026-12-13T07:55:00")
        val first = SrtParticipation.newlyCounted(
            schedules = listOf(srt),
            now = now,
            phoneZone = brisbane,
            counted = emptySet(),
            gongPageForeground = true,
            appResumed = true,
            protectedSessionActive = false,
        )
        assertEquals(1, first.size)
        val again = SrtParticipation.newlyCounted(
            schedules = listOf(srt),
            now = now.plusSeconds(30),
            phoneZone = brisbane,
            counted = setOf(first.single().key),
            gongPageForeground = true,
            appResumed = true,
            protectedSessionActive = true,
        )
        assertTrue(again.isEmpty())
    }

    @Test
    fun `arriving inside the grace, or starting protected time then, still counts`() {
        val arrived = SrtParticipation.newlyCounted(
            schedules = listOf(srt),
            now = at("2026-12-13T07:59:00"),
            phoneZone = brisbane,
            counted = emptySet(),
            gongPageForeground = true,
            appResumed = true,
            protectedSessionActive = false,
        )
        assertEquals(1, arrived.size)

        val session = SrtParticipation.newlyCounted(
            schedules = listOf(srt),
            now = at("2026-12-13T07:58:00"),
            phoneZone = brisbane,
            counted = emptySet(),
            gongPageForeground = false,
            appResumed = false,
            protectedSessionActive = true,
        )
        assertEquals(1, session.size)
    }

    @Test
    fun `no presence means the occurrence is left uncounted`() {
        val missed = SrtParticipation.newlyCounted(
            schedules = listOf(srt),
            now = at("2026-12-13T07:56:00"),
            phoneZone = brisbane,
            counted = emptySet(),
            gongPageForeground = false,
            appResumed = true,
            protectedSessionActive = false,
        )
        assertTrue(missed.isEmpty())
    }

    @Test
    fun `play inside the window does not add a second sitting`() {
        assertFalse(SrtParticipation.playCountsSeparately(listOf(srt), at("2026-12-13T07:56:00"), brisbane))
        assertTrue(SrtParticipation.playCountsSeparately(listOf(srt), at("2026-12-13T08:10:00"), brisbane))
        assertTrue(SrtParticipation.playCountsSeparately(listOf(other), at("2026-12-13T07:00:00"), brisbane))
    }

    @Test
    fun `the occurrence is kept on the local day it began, even if counted after midnight`() {
        val start = at("2026-12-13T23:55:00")
        val localSrt = srt.copy(
            basis = GongTimeBasis.Local,
            times = listOf(GongTime(id = "t2355", hour = 23, minute = 55)),
        )
        val counted = SrtParticipation.newlyCounted(
            schedules = listOf(localSrt),
            now = start.plus(Duration.ofMinutes(5)),
            phoneZone = brisbane,
            counted = emptySet(),
            gongPageForeground = false,
            appResumed = false,
            protectedSessionActive = true,
        )
        assertEquals(1, counted.size)
        assertEquals(
            start.atZone(brisbane).toLocalDate().toEpochDay(),
            SrtParticipation.epochDay(counted.single().start, brisbane),
        )
    }

    @Test
    fun `counted keys older than a season are pruned, and round-trip`() {
        val today = at("2026-12-13T12:00:00").atZone(brisbane).toLocalDate().toEpochDay()
        val keptStart = at("2026-12-13T07:55:00")
        val oldStart = keptStart.minus(Duration.ofDays(DayActivities.KEEP_DAYS.toLong()))
        val keys = setOf(
            SrtParticipation.key("srt", keptStart),
            SrtParticipation.key("srt", oldStart),
            "not-a-key",
        )
        val pruned = SrtParticipation.pruneKeys(keys, today, brisbane, DayActivities.KEEP_DAYS)
        assertEquals(setOf(SrtParticipation.key("srt", keptStart)), pruned)
        assertEquals(pruned, SrtParticipation.decodeKeys(SrtParticipation.encodeKeys(pruned)))
    }
}
