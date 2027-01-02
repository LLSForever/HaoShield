package com.haoshield.domain.practice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeCompletionTest {

    @Test
    fun `only an automatic end counts, not a skip or a seek`() {
        assertTrue(PracticeCompletion.countsNaturalEnd(automaticTransition = true))
        assertFalse(PracticeCompletion.countsNaturalEnd(automaticTransition = false))
    }

    @Test
    fun `starting and stopping early leave the run uncounted`() {
        val run = PracticeRunCounter()
        run.start()
        assertFalse(run.markCompleted(-1))
    }

    @Test
    fun `each exercise completed in one run counts once, so five count five`() {
        val run = PracticeRunCounter()
        run.start()
        val counted = (0..4).count { run.markCompleted(it) }
        assertEquals(5, counted)
        assertFalse(run.markCompleted(0))
        assertFalse(run.markCompleted(4))
    }

    @Test
    fun `a new run can count the same exercise again`() {
        val run = PracticeRunCounter()
        run.start()
        assertTrue(run.markCompleted(0))
        run.start()
        assertTrue(run.markCompleted(0))
    }

    @Test
    fun `Falun Dafa wording says exercises, and the other path keeps sittings`() {
        assertEquals("none yet", PracticeCompletion.practiceValue(0, falunDafa = true))
        assertEquals("1 exercise", PracticeCompletion.practiceValue(1, falunDafa = true))
        assertEquals("3 exercises", PracticeCompletion.practiceValue(3, falunDafa = true))
        assertEquals("Practice · 1 exercise", PracticeCompletion.practiceLine(1, falunDafa = true))
        assertEquals("Practice · 3 exercises", PracticeCompletion.practiceLine(3, falunDafa = true))
        assertEquals("1 sitting", PracticeCompletion.practiceValue(1, falunDafa = false))
        assertEquals("3 sittings", PracticeCompletion.practiceValue(3, falunDafa = false))
        assertEquals("Practice · 3 sittings", PracticeCompletion.practiceLine(3, falunDafa = false))
    }
}
