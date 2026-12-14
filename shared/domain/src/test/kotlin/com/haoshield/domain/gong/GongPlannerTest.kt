package com.haoshield.domain.gong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * The planner decides when a gong wakes a sleeping phone, so the arithmetic is proved here
 * against real places and real daylight-saving changes rather than trusted.
 */
class GongPlannerTest {

    private val brisbane = ZoneId.of("Australia/Brisbane")
    private val beijing = ZoneId.of("Asia/Shanghai")
    private val london = ZoneId.of("Europe/London")
    private val newYork = ZoneId.of("America/New_York")

    private val srt = GongPresets.byId(GongPresets.SENDING_RIGHTEOUS_THOUGHTS)!!
        .create("srt")
        // The preset now brings a reminder; these tests check the sitting's own rings.
        .copy(enabled = true, preAlertMinutes = 0)

    private fun at(zone: ZoneId, text: String) = LocalDateTime.parse(text).atZone(zone).toInstant()

    private fun localTimes(schedule: GongSchedule, zone: ZoneId, now: String) =
        schedule.times.map { GongPlanner.nextLocalTime(schedule, it, at(zone, now), zone) }.sorted()

    @Test
    fun `the global times fall at 1-55 7-55 1-55 and 7-55 in Brisbane`() {
        assertEquals(
            listOf("01:55", "07:55", "13:55", "19:55").map(LocalTime::parse),
            localTimes(srt, brisbane, "2026-12-13T12:00"),
        )
    }

    @Test
    fun `in Beijing they are the hour less five minutes`() {
        assertEquals(
            listOf("05:55", "11:55", "17:55", "23:55").map(LocalTime::parse),
            localTimes(srt, beijing, "2026-12-13T12:00"),
        )
    }

    @Test
    fun `in London they move with British summer time and stay on the global moment`() {
        // Winter: London is eight hours behind Beijing.
        assertEquals(
            listOf("03:55", "09:55", "15:55", "21:55").map(LocalTime::parse),
            localTimes(srt, london, "2026-12-13T12:00"),
        )
        // Summer: seven.
        assertEquals(
            listOf("04:55", "10:55", "16:55", "22:55").map(LocalTime::parse),
            localTimes(srt, london, "2026-07-01T12:00"),
        )
    }

    @Test
    fun `one sitting sounds at its start, at each change and at its end`() {
        val rings = GongPlanner.ringsAfter(
            schedules = listOf(srt),
            after = at(brisbane, "2026-12-13T13:00"),
            phoneZone = brisbane,
            horizon = Duration.ofHours(2),
        )
        assertEquals(
            listOf(
                at(brisbane, "2026-12-13T13:55") to GongRingKind.START,
                at(brisbane, "2026-12-13T14:00") to GongRingKind.SEGMENT,
                at(brisbane, "2026-12-13T14:05") to GongRingKind.SEGMENT,
                at(brisbane, "2026-12-13T14:10") to GongRingKind.END,
            ),
            rings.map { it.at to it.kind },
        )
        assertEquals(listOf(0, 1, 2, 3), rings.map { it.segmentIndex })
        assertTrue(rings.all { it.sitting == rings.first().sitting })
    }

    @Test
    fun `a sitting that crosses midnight keeps the rings it has left`() {
        // The 23:55 Beijing sitting, two minutes past midnight.
        val next = GongPlanner.nextRings(listOf(srt), at(beijing, "2026-12-14T00:02"), beijing)
        assertEquals(1, next.size)
        assertEquals(at(beijing, "2026-12-14T00:05"), next.single().at)
        assertEquals(GongRingKind.SEGMENT, next.single().kind)
        assertEquals(2, next.single().segmentIndex)
        assertEquals(at(beijing, "2026-12-13T23:55"), next.single().sitting.start)
    }

    @Test
    fun `a local schedule keeps its clock wherever the phone goes`() {
        val local = srt.copy(basis = GongTimeBasis.Local)
        assertEquals(
            listOf("05:55", "11:55", "17:55", "23:55").map(LocalTime::parse),
            localTimes(local, brisbane, "2026-12-13T12:00"),
        )
        assertEquals(
            listOf("05:55", "11:55", "17:55", "23:55").map(LocalTime::parse),
            localTimes(local, london, "2026-07-01T12:00"),
        )
        val next = GongPlanner.nextRings(listOf(local), at(london, "2026-07-01T12:30"), london)
        assertEquals(at(london, "2026-07-01T17:55"), next.single().at)
    }

    @Test
    fun `nothing sounds while a schedule or its times are switched off`() {
        val now = at(brisbane, "2026-12-13T12:00")
        assertTrue(GongPlanner.nextRings(listOf(srt.copy(enabled = false)), now, brisbane).isEmpty())
        val noTimes = srt.copy(times = srt.times.map { it.copy(enabled = false) })
        assertTrue(GongPlanner.nextRings(listOf(noTimes), now, brisbane).isEmpty())
        assertTrue(GongPlanner.nextRings(listOf(srt.copy(days = emptySet())), now, brisbane).isEmpty())
    }

    @Test
    fun `one switched-off time is passed over and the next one sounds`() {
        val withoutAfternoon = srt.copy(
            times = srt.times.map { if (it.hour == 11) it.copy(enabled = false) else it },
        )
        val next = GongPlanner.nextRings(
            listOf(withoutAfternoon),
            at(brisbane, "2026-12-13T13:00"),
            brisbane,
        )
        assertEquals(at(brisbane, "2026-12-13T19:55"), next.single().at)
    }

    @Test
    fun `a silenced sitting keeps quiet and the next sitting goes ahead`() {
        val now = at(brisbane, "2026-12-13T13:56")
        val current = GongPlanner.sittingInProgress(srt, now, brisbane)!!
        val next = GongPlanner.nextRings(listOf(srt), now, brisbane, setOf(current.key))
        assertEquals(at(brisbane, "2026-12-13T19:55"), next.single().at)
        assertEquals(GongRingKind.START, next.single().kind)
    }

    @Test
    fun `two schedules that fall together come back as one moment`() {
        val other = GongSchedule(
            id = "other",
            name = "Other",
            enabled = true,
            basis = GongTimeBasis.Local,
            times = listOf(GongTime("x", 13, 55)),
        )
        val next = GongPlanner.nextRings(listOf(srt, other), at(brisbane, "2026-12-13T13:00"), brisbane)
        assertEquals(2, next.size)
        assertEquals(setOf("srt", "other"), next.map { it.scheduleId }.toSet())
        assertTrue(next.all { it.at == at(brisbane, "2026-12-13T13:55") })
    }

    @Test
    fun `the pre-alert comes the chosen minutes before`() {
        val warned = srt.copy(preAlertMinutes = 5)
        val next = GongPlanner.nextRings(listOf(warned), at(brisbane, "2026-12-13T13:00"), brisbane)
        assertEquals(at(brisbane, "2026-12-13T13:50"), next.single().at)
        assertEquals(GongRingKind.PRE_ALERT, next.single().kind)
    }

    @Test
    fun `the gongs between and at the end can each be left out`() {
        val quiet = srt.copy(gongBetweenSegments = false, gongAtEnd = false)
        val rings = GongPlanner.ringsAfter(
            listOf(quiet),
            at(brisbane, "2026-12-13T13:00"),
            brisbane,
            Duration.ofHours(2),
        )
        assertEquals(listOf(GongRingKind.START), rings.map { it.kind })
    }

    @Test
    fun `a lone strike sounds even if the start gong was switched off`() {
        val lone = GongSchedule(
            id = "lone",
            name = "Lone",
            enabled = true,
            basis = GongTimeBasis.Local,
            times = listOf(GongTime("x", 6, 0)),
            gongAtStart = false,
        )
        val rings = GongPlanner.ringsAfter(listOf(lone), at(brisbane, "2026-12-13T00:00"), brisbane, Duration.ofDays(1))
        assertEquals(listOf(at(brisbane, "2026-12-13T06:00")), rings.map { it.at })
        assertNull(GongPlanner.sittingInProgress(lone, at(brisbane, "2026-12-13T06:00"), brisbane))
    }

    @Test
    fun `chosen days are read on the schedule's own clock`() {
        // Monday 14 December 2026, just after midnight in Brisbane, is still Sunday evening in
        // Beijing. The 23:55 Beijing sitting (1:55 am Monday in Brisbane) is a Sunday sitting, so
        // a Mondays-only schedule waits for 5:55 Monday in Beijing: 7:55 am in Brisbane.
        val mondays = srt.copy(days = setOf(DayOfWeek.MONDAY))
        val next = GongPlanner.nextRings(listOf(mondays), at(brisbane, "2026-12-14T00:00"), brisbane)
        assertEquals(at(brisbane, "2026-12-14T07:55"), next.single().at)
    }

    @Test
    fun `a time that daylight saving skips sounds once, just after the gap`() {
        // 8 March 2026: New York clocks go from 2:00 straight to 3:00.
        val early = GongSchedule(
            id = "early",
            name = "Early",
            enabled = true,
            basis = GongTimeBasis.Local,
            times = listOf(GongTime("x", 2, 30)),
        )
        val rings = GongPlanner.ringsAfter(
            listOf(early),
            at(newYork, "2026-03-08T00:00"),
            newYork,
            Duration.ofHours(12),
        )
        assertEquals(listOf(at(newYork, "2026-03-08T03:30")), rings.map { it.at })
    }

    @Test
    fun `an alarm set for a moment finds exactly that moment's rings`() {
        val moment = at(brisbane, "2026-12-13T14:00")
        val rings = GongPlanner.ringsAt(listOf(srt), moment, brisbane)
        assertEquals(listOf(GongRingKind.SEGMENT), rings.map { it.kind })
        assertTrue(GongPlanner.ringsAt(listOf(srt), moment.plusSeconds(30), brisbane).isEmpty())
    }

    @Test
    fun `an unknown zone falls back to the phone's own`() {
        val broken = srt.copy(basis = GongTimeBasis.Zone("Nowhere/Atlantis"))
        assertEquals(
            listOf("05:55", "11:55", "17:55", "23:55").map(LocalTime::parse),
            localTimes(broken, brisbane, "2026-12-13T12:00"),
        )
    }

    @Test
    fun `a one-day-a-week schedule still has a next ring`() {
        val weekly = srt.copy(days = setOf(DayOfWeek.MONDAY))
        assertTrue(
            GongPlanner.nextRings(listOf(weekly), at(beijing, "2026-12-14T23:59"), beijing).isNotEmpty(),
        )
    }
}
