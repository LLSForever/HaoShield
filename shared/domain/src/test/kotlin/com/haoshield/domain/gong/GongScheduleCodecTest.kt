package com.haoshield.domain.gong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class GongScheduleCodecTest {

    private val srt = GongPresets.byId(GongPresets.SENDING_RIGHTEOUS_THOUGHTS)!!.create("srt")
    private val daily = GongPresets.byId(GongPresets.SINGLE_DAILY)!!.create("daily").copy(
        days = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
        preAlertMinutes = 2,
        volume = 0.35f,
    )

    @Test
    fun `schedules come back exactly as they went in`() {
        val decoded = GongScheduleCodec.decode(GongScheduleCodec.encode(listOf(srt, daily)))
        assertEquals(listOf(srt, daily), decoded)
    }

    @Test
    fun `nothing stored reads as no schedules`() {
        assertTrue(GongScheduleCodec.decode(null).isEmpty())
        assertTrue(GongScheduleCodec.decode("").isEmpty())
        assertTrue(GongScheduleCodec.decode("something else entirely").isEmpty())
    }

    @Test
    fun `a damaged record is dropped and the others survive`() {
        val encoded = GongScheduleCodec.encode(listOf(srt, daily))
        val damaged = encoded.replaceFirst("srt", "") // the first record loses its id
        assertEquals(listOf(daily), GongScheduleCodec.decode(damaged))
    }

    @Test
    fun `separator characters typed into a name cannot break the record`() {
        val odd = daily.copy(name = "Morning\u001F\u001Esit\n", segments = listOf(GongSegment(3, "a\u001Cb")))
        val decoded = GongScheduleCodec.decode(GongScheduleCodec.encode(listOf(odd))).single()
        assertEquals("Morningsit", decoded.name)
        assertEquals("ab", decoded.segments.single().label)
    }

    @Test
    fun `values outside their bounds are brought back inside`() {
        val wild = daily.copy(
            volume = 4f,
            preAlertMinutes = 999,
            times = listOf(GongTime("t", 30, 99)),
            segments = listOf(GongSegment(0), GongSegment(10_000)),
        )
        val decoded = GongScheduleCodec.decode(GongScheduleCodec.encode(listOf(wild))).single()
        assertEquals(1f, decoded.volume)
        assertEquals(GongSchedule.MAX_PRE_ALERT_MINUTES, decoded.preAlertMinutes)
        assertEquals(GongTime("t", 23, 59), decoded.times.single())
        assertEquals(listOf(1, GongSchedule.MAX_SEGMENT_MINUTES), decoded.segments.map { it.minutes })
    }

    @Test
    fun `the reminder keeps its own sound`() {
        val bell = daily.copy(preAlertSound = GongSound.HAND)
        val decoded = GongScheduleCodec.decode(GongScheduleCodec.encode(listOf(bell))).single()
        assertEquals(GongSound.HAND, decoded.preAlertSound)
    }

    @Test
    fun `the righteous thoughts preset brings a five minute reminder in the bowl`() {
        assertEquals(5, srt.preAlertMinutes)
        assertEquals(GongSound.BOWL, srt.preAlertSound)
    }

    @Test
    fun `a righteous thoughts record saved before the reminder gains it once`() {
        val old = srt.copy(preAlertMinutes = 0)
        val oldRecord = GongScheduleCodec.encode(listOf(old)).substringBeforeLast('\u001F')
        val decoded = GongScheduleCodec.decode(oldRecord).single()
        assertEquals(5, decoded.preAlertMinutes)
        assertEquals(GongSound.BOWL, decoded.preAlertSound)

        // Once saved in the new shape, turning the reminder off stays off.
        val off = GongScheduleCodec.decode(GongScheduleCodec.encode(listOf(decoded.copy(preAlertMinutes = 0)))).single()
        assertEquals(0, off.preAlertMinutes)
    }
}
