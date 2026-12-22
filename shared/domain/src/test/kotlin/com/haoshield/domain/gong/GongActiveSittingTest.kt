package com.haoshield.domain.gong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Opening the gong page while a sitting is under way should show that sitting's live clock,
 * whether it was started by hand or by the timetable.
 */
class GongActiveSittingTest {

    private val brisbane = ZoneId.of("Australia/Brisbane")

    private val srt = GongPresets.byId(GongPresets.SENDING_RIGHTEOUS_THOUGHTS)!!
        .create("srt")
        .copy(enabled = true, preAlertMinutes = 0)

    private fun at(text: String) = LocalDateTime.parse(text).atZone(brisbane).toInstant()

    private fun active(
        now: String,
        silenced: Set<String> = emptySet(),
        extra: GongExtraSitting? = null,
        schedules: List<GongSchedule> = listOf(srt),
    ) = GongPlanner.activeProgress(
        schedules = schedules,
        now = at(now),
        phoneZone = brisbane,
        silencedSittings = silenced,
        extra = extra,
    )

    @Test
    fun `a scheduled sitting under way is found from its start`() {
        val sitting = GongPlanner.sittingInProgress(srt, at("2026-12-13T13:57"), brisbane)
        assertNotNull(sitting)
        assertEquals(at("2026-12-13T13:55"), sitting!!.start)
        assertEquals(at("2026-12-13T14:10"), sitting.end)

        val progress = active("2026-12-13T13:57")!!
        assertEquals(sitting, progress.sitting)
        assertEquals(0, progress.partIndex)
    }

    @Test
    fun `nothing is under way before the sitting or after it ends`() {
        assertNull(active("2026-12-13T13:54"))
        assertNull(active("2026-12-13T14:10"))
        assertNull(GongPlanner.sittingInProgress(srt, at("2026-12-13T13:54"), brisbane))
        assertNull(GongPlanner.sittingInProgress(srt, at("2026-12-13T14:10"), brisbane))
    }

    @Test
    fun `a switched-off schedule has no sitting under way`() {
        assertNull(active("2026-12-13T13:57", schedules = listOf(srt.copy(enabled = false))))
    }

    @Test
    fun `progress follows the scheduled sitting through each part`() {
        val start = active("2026-12-13T13:55")!!
        assertEquals(0, start.partIndex)
        assertEquals(3, start.partCount)
        assertEquals(Duration.ofMinutes(5), start.partRemaining)
        assertEquals(Duration.ofMinutes(15), start.totalRemaining)
        assertEquals(0f, start.fraction, 0.0001f)

        val first = active("2026-12-13T13:57")!!
        assertEquals(0, first.partIndex)
        assertEquals(Duration.ofMinutes(3), first.partRemaining)
        assertEquals(Duration.ofMinutes(13), first.totalRemaining)
        assertEquals(2f / 15f, first.fraction, 0.0001f)

        val second = active("2026-12-13T14:02")!!
        assertEquals(1, second.partIndex)
        assertEquals(Duration.ofMinutes(3), second.partRemaining)
        assertEquals(Duration.ofMinutes(8), second.totalRemaining)
        assertEquals(7f / 15f, second.fraction, 0.0001f)

        val third = active("2026-12-13T14:07")!!
        assertEquals(2, third.partIndex)
        assertEquals(Duration.ofMinutes(3), third.partRemaining)
        assertEquals(Duration.ofMinutes(3), third.totalRemaining)
        assertEquals(12f / 15f, third.fraction, 0.0001f)
    }

    @Test
    fun `progress at a part change names the part that has just begun`() {
        val change = active("2026-12-13T14:00")!!
        assertEquals(1, change.partIndex)
        assertEquals(Duration.ofMinutes(5), change.partRemaining)
        assertEquals(Duration.ofMinutes(10), change.totalRemaining)
        assertEquals(5f / 15f, change.fraction, 0.0001f)
    }

    @Test
    fun `a sitting started by hand still shows when the page is opened again`() {
        val extra = GongExtraSitting("srt", at("2026-12-13T10:00"))
        val progress = active("2026-12-13T10:07", extra = extra)!!
        assertTrue(progress.sitting.isExtra)
        assertEquals(1, progress.partIndex)
        assertEquals(Duration.ofMinutes(3), progress.partRemaining)
        assertEquals(7f / 15f, progress.fraction, 0.0001f)
    }

    @Test
    fun `a sitting started by hand is shown ahead of a scheduled one`() {
        val extra = GongExtraSitting("srt", at("2026-12-13T13:50"))
        val progress = active("2026-12-13T13:57", extra = extra)!!
        assertTrue(progress.sitting.isExtra)
        assertEquals(at("2026-12-13T13:50"), progress.sitting.start)
    }

    @Test
    fun `when a sitting started by hand is over the scheduled one shows`() {
        val extra = GongExtraSitting("srt", at("2026-12-13T13:40"))
        val progress = active("2026-12-13T13:57", extra = extra)!!
        assertTrue(!progress.sitting.isExtra)
        assertEquals(at("2026-12-13T13:55"), progress.sitting.start)
    }

    @Test
    fun `silencing a scheduled sitting takes it off the page and quiets the rest`() {
        val now = at("2026-12-13T13:57")
        val sitting = GongPlanner.sittingInProgress(srt, now, brisbane)!!
        val silenced = setOf(sitting.key)

        assertNull(active("2026-12-13T13:57", silenced = silenced))
        assertNull(active("2026-12-13T14:02", silenced = silenced))

        val next = GongPlanner.nextRings(listOf(srt), now, brisbane, silenced)
        assertEquals(at("2026-12-13T19:55"), next.single().at)
        assertEquals(GongRingKind.START, next.single().kind)
    }

    @Test
    fun `ending a sitting started by hand leaves a scheduled sitting that is still under way`() {
        val extra = GongExtraSitting("srt", at("2026-12-13T13:50"))
        val silenced = setOf(extra.sittingOf(srt).key)
        val progress = active("2026-12-13T13:57", silenced = silenced, extra = extra)!!
        assertTrue(!progress.sitting.isExtra)
        assertEquals(at("2026-12-13T13:55"), progress.sitting.start)
    }

    @Test
    fun `a lone strike is not a sitting to sit through`() {
        val lone = GongSchedule(
            id = "lone",
            name = "Lone",
            enabled = true,
            basis = GongTimeBasis.Local,
            times = listOf(GongTime("x", 13, 55)),
        )
        assertNull(active("2026-12-13T13:55", schedules = listOf(lone)))
    }
}
