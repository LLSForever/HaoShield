package com.haoshield.domain.practice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeProgressTest {

    private val routine = PracticeRoutine(
        id = "r",
        name = "r",
        steps = listOf(
            PracticeStep("a", "a", 10, PracticeAudio.Silence),
            PracticeStep("b", "b", 20, PracticeAudio.Silence),
            PracticeStep("c", "c", 30, PracticeAudio.Silence),
        ),
    )

    @Test
    fun `stated minutes count until the recording's real length is known`() {
        val p = PracticeProgress.of(routine, stepIndex = 1, positionMillis = 5 * 60_000L, knownLengths = emptyList())
        assertEquals(20 * 60_000L, p.stepLengthMillis)
        assertEquals((15 + 30) * 60_000L, p.remainingMillis)
        assertEquals(0.25f, p.stepFraction)
    }

    @Test
    fun `a known length replaces the stated one`() {
        val p = PracticeProgress.of(routine, 0, 0, knownLengths = listOf(9 * 60_000L + 15_000L, null, null))
        assertEquals(9 * 60_000L + 15_000L, p.stepLengthMillis)
        assertEquals((9 * 60_000L + 15_000L) + 50 * 60_000L, p.remainingMillis)
    }

    @Test
    fun `out of range positions are held in bounds`() {
        val p = PracticeProgress.of(routine, stepIndex = 9, positionMillis = Long.MAX_VALUE, knownLengths = emptyList())
        assertEquals(2, p.stepIndex)
        assertTrue(p.isLastStep)
        assertEquals(0L, p.remainingMillis)
    }

    @Test
    fun `lengths read the way a person says them`() {
        assertEquals("Under a minute", describeLength(20_000))
        assertEquals("1 minute", describeLength(60_000))
        assertEquals("45 minutes", describeLength(45 * 60_000L))
        assertEquals("2 hours", describeLength(120 * 60_000L))
        assertEquals("1 hour 9 min", describeLength(69 * 60_000L))
    }
}
