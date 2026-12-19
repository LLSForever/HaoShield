package com.haoshield.domain.encouragement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EncouragementTest {

    private val hour = 60L * 60_000L

    @Test
    fun `an empty window says nothing`() {
        val header = Encouragement.header(EncouragementRecord(), today = 10)
        assertEquals(false, header.visible)
        assertNull(header.reading)
        assertNull(header.sitting)
        assertNull(header.direction)
    }

    @Test
    fun `a single day is one of the last four, not a run and not a nought`() {
        val record = Encouragement.addSitting(EncouragementRecord(), day = 10, today = 10)
        val header = Encouragement.header(record, today = 10)
        assertEquals("Practice. One of the last four days.", header.sitting)
        assertNull(header.reading)
        assertNull(header.direction)
    }

    @Test
    fun `a run that still reaches today is said as a run and nothing more`() {
        var record = EncouragementRecord()
        listOf(8L, 9L, 10L).forEach { record = Encouragement.addSitting(record, it, today = 10) }
        assertEquals(
            "Practice. Three days in a row.",
            Encouragement.header(record, today = 10).sitting,
        )
    }

    @Test
    fun `a missed day changes the sentence and does not announce a loss`() {
        var record = EncouragementRecord()
        listOf(7L, 8L, 10L).forEach { record = Encouragement.addSitting(record, it, today = 10) }
        assertEquals(
            "Practice. Three of the last four days.",
            Encouragement.header(record, today = 10).sitting,
        )
    }

    @Test
    fun `today still open does not break a run that ended yesterday`() {
        var record = EncouragementRecord()
        listOf(8L, 9L).forEach { record = Encouragement.addSitting(record, it, today = 10) }
        assertEquals(
            "Practice. Two days in a row.",
            Encouragement.header(record, today = 10).sitting,
        )
    }

    @Test
    fun `a run that no longer reaches yesterday is just a count`() {
        var record = EncouragementRecord()
        listOf(7L, 8L).forEach { record = Encouragement.addSitting(record, it, today = 10) }
        assertEquals(
            "Practice. Two of the last four days.",
            Encouragement.header(record, today = 10).sitting,
        )
    }

    @Test
    fun `reading days that share a shape are said in words, not as a row of amounts`() {
        var record = EncouragementRecord()
        listOf(8L, 9L, 10L).forEach {
            record = Encouragement.addReading(record, it, hour, today = 10)
        }
        val header = Encouragement.header(record, today = 10)
        assertEquals("Reading. One hour a day for three days.", header.reading)
        assertNull(header.direction)
    }

    @Test
    fun `uneven days stay with the days rather than a total`() {
        var record = EncouragementRecord()
        record = Encouragement.addReading(record, day = 8, millis = 20 * 60_000L, today = 10)
        record = Encouragement.addReading(record, day = 9, millis = 2 * hour, today = 10)
        record = Encouragement.addReading(record, day = 10, millis = 25 * 60_000L, today = 10)
        assertEquals(
            "Reading. Three days in a row.",
            Encouragement.header(record, today = 10).reading,
        )
    }

    @Test
    fun `a glance is not a day of reading`() {
        val record = Encouragement.addReading(
            EncouragementRecord(),
            day = 10,
            millis = 10_000L,
            today = 10,
        )
        assertNull(Encouragement.header(record, today = 10).reading)
    }

    @Test
    fun `reading and sitting are kept apart`() {
        var record = Encouragement.addSitting(EncouragementRecord(), day = 10, today = 10)
        record = Encouragement.addReading(record, day = 10, millis = hour, today = 10)
        val header = Encouragement.header(record, today = 10)
        assertEquals("Reading. One of the last four days.", header.reading)
        assertEquals("Practice. One of the last four days.", header.sitting)
    }

    @Test
    fun `the first days have the sentence only`() {
        var record = EncouragementRecord()
        listOf(7L, 8L, 9L, 10L).forEach {
            record = Encouragement.addReading(record, it, hour, today = 10)
        }
        assertNull(Encouragement.header(record, today = 10).direction)
        assertNull(record.direction)
    }

    @Test
    fun `a day fading off a steady habit leaves a level direction and drops the amount`() {
        var record = EncouragementRecord()
        listOf(6L, 7L, 8L, 9L).forEach {
            record = Encouragement.addReading(record, it, hour, today = 9)
        }
        record = Encouragement.fold(record, today = 10)
        assertEquals(ReadingDirection.STEADY, record.direction)
        assertEquals(listOf(7L, 8L, 9L), record.days.map { it.epochDay })
        assertEquals(null, record.days.find { it.epochDay == 6L })
    }

    @Test
    fun `more time and less time are told apart`() {
        val up = Encouragement.fold(
            EncouragementRecord(
                days = listOf(
                    PracticeDay(6, readingMillis = 20 * 60_000L),
                    PracticeDay(8, readingMillis = hour),
                    PracticeDay(9, readingMillis = hour),
                ),
            ),
            today = 10,
        )
        assertEquals(ReadingDirection.UP, up.direction)

        val down = Encouragement.fold(
            EncouragementRecord(
                days = listOf(
                    PracticeDay(6, readingMillis = 2 * hour),
                    PracticeDay(8, readingMillis = 30 * 60_000L),
                    PracticeDay(9, readingMillis = 30 * 60_000L),
                ),
            ),
            today = 10,
        )
        assertEquals(ReadingDirection.DOWN, down.direction)
    }

    @Test
    fun `a long absence drops every old amount and keeps a single direction`() {
        val record = Encouragement.fold(
            EncouragementRecord(
                days = listOf(
                    PracticeDay(1, readingMillis = hour),
                    PracticeDay(2, readingMillis = 2 * hour),
                    PracticeDay(3, readingMillis = 90 * 60_000L),
                ),
            ),
            today = 100,
        )
        assertEquals(emptyList<PracticeDay>(), record.days)
        assertEquals(ReadingDirection.DOWN, record.direction)
        assertEquals(false, Encouragement.header(record, today = 100).visible)

        val returned = Encouragement.addReading(record, day = 100, millis = hour, today = 100)
        val header = Encouragement.header(returned, today = 100)
        assertEquals("Reading. One of the last four days.", header.reading)
        assertEquals(ReadingDirection.DOWN, header.direction)
        assertEquals(listOf(100L), returned.days.map { it.epochDay })
        assertEquals(hour, returned.days.single().readingMillis)
    }

    @Test
    fun `the file round-trips, and a later fold cannot be asked for a dropped hour`() {
        val original = EncouragementRecord(
            days = listOf(PracticeDay(6, readingMillis = hour, sat = true), PracticeDay(9, sat = true)),
            direction = ReadingDirection.UP,
        )
        val restored = Encouragement.decode(Encouragement.encode(original))
        assertEquals(original, restored)

        val folded = Encouragement.fold(restored, today = 12)
        assertEquals(listOf(9L), folded.days.map { it.epochDay })
        assertEquals(0L, folded.days.single().readingMillis)
        val encoded = Encouragement.encode(folded)
        assertEquals(false, encoded.contains(hour.toString()))
    }

    @Test
    fun `garbage in the file is ignored rather than invented`() {
        assertEquals(EncouragementRecord(), Encouragement.decode(null))
        assertEquals(EncouragementRecord(), Encouragement.decode("nope"))
        val partial = Encouragement.decode("STEADY;not-a-day;4,1000,1")
        assertEquals(ReadingDirection.STEADY, partial.direction)
        assertEquals(listOf(PracticeDay(4, readingMillis = 1000, sat = true)), partial.days)
    }
}
