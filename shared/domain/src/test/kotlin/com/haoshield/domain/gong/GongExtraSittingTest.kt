package com.haoshield.domain.gong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId

/** A sitting started with the play button, beside the timetable. */
class GongExtraSittingTest {

    private val brisbane = ZoneId.of("Australia/Brisbane")

    private val srt = GongPresets.byId(GongPresets.SENDING_RIGHTEOUS_THOUGHTS)!!
        .create("srt")
        // The preset now brings a reminder; these tests check the sitting's own rings.
        .copy(enabled = true, preAlertMinutes = 0)

    private fun at(text: String) = LocalDateTime.parse(text).atZone(brisbane).toInstant()

    @Test
    fun `an extra sitting sounds at each change and the end, its first strike already played`() {
        val start = at("2026-12-14T10:00")
        val extra = GongExtraSitting("srt", start)
        val rings = GongPlanner.ringsAfter(listOf(srt), start, brisbane, extra = extra)
            .filter { it.sitting.isExtra }
        assertEquals(
            listOf(at("2026-12-14T10:05"), at("2026-12-14T10:10"), at("2026-12-14T10:15")),
            rings.map { it.at },
        )
        assertEquals(
            listOf(GongRingKind.SEGMENT, GongRingKind.SEGMENT, GongRingKind.END),
            rings.map { it.kind },
        )
    }

    @Test
    fun `the timetable goes ahead around an extra sitting`() {
        // Started at 7:50 am, the extra sitting runs into the 7:55 global time; both keep going.
        val start = at("2026-12-14T07:50")
        val rings = GongPlanner.ringsAfter(
            listOf(srt),
            start,
            brisbane,
            horizon = Duration.ofMinutes(30),
            extra = GongExtraSitting("srt", start),
        )
        assertTrue(rings.any { !it.sitting.isExtra && it.at == at("2026-12-14T07:55") })
        assertTrue(rings.any { it.sitting.isExtra && it.at == at("2026-12-14T08:05") })
    }

    @Test
    fun `a switched-off schedule can still be played by hand`() {
        val off = srt.copy(enabled = false)
        val start = at("2026-12-14T10:00")
        val rings = GongPlanner.ringsAfter(listOf(off), start, brisbane, extra = GongExtraSitting("srt", start))
        assertEquals(3, rings.size)
        assertTrue(rings.all { it.sitting.isExtra })
    }

    @Test
    fun `a gong beforehand is never played for a sitting started now`() {
        val warned = srt.copy(preAlertMinutes = 5, enabled = false)
        val start = at("2026-12-14T10:00")
        val rings = GongPlanner.ringsAfter(listOf(warned), start.minusSeconds(600), brisbane, extra = GongExtraSitting("srt", start))
        assertTrue(rings.none { it.kind == GongRingKind.PRE_ALERT })
        assertEquals(GongRingKind.START, rings.first().kind)
    }

    @Test
    fun `silencing an extra sitting quiets the rest of it`() {
        val start = at("2026-12-14T10:00")
        val extra = GongExtraSitting("srt", start)
        val silenced = setOf(extra.sittingOf(srt).key)
        val rings = GongPlanner.ringsAfter(
            listOf(srt.copy(enabled = false)),
            start,
            brisbane,
            silencedSittings = silenced,
            extra = extra,
        )
        assertTrue(rings.isEmpty())
    }

    @Test
    fun `progress names the part under way and the time left`() {
        val start = at("2026-12-14T10:00")
        val extra = GongExtraSitting("srt", start)
        val progress = GongPlanner.extraProgress(extra, srt, at("2026-12-14T10:07"))!!
        assertEquals(1, progress.partIndex)
        assertEquals(3, progress.partCount)
        assertEquals(Duration.ofMinutes(3), progress.partRemaining)
        assertEquals(Duration.ofMinutes(8), progress.totalRemaining)
        assertEquals(7f / 15f, progress.fraction, 0.0001f)
    }

    @Test
    fun `progress ends with the sitting`() {
        val extra = GongExtraSitting("srt", at("2026-12-14T10:00"))
        assertNull(GongPlanner.extraProgress(extra, srt, at("2026-12-14T10:15")))
    }

    @Test
    fun `an extra sitting of a schedule that has gone plays nothing`() {
        val start = at("2026-12-14T10:00")
        val rings = GongPlanner.ringsAfter(emptyList(), start, brisbane, extra = GongExtraSitting("gone", start))
        assertTrue(rings.isEmpty())
    }
}
