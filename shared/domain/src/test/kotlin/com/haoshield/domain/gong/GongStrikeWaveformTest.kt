package com.haoshield.domain.gong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GongStrikeWaveformTest {

    @Test
    fun `each sound starts with a crisp strike then a decaying tail`() {
        GongSound.entries.forEach { sound ->
            val wave = GongStrikeWaveforms.of(sound, GongVibrationStrength.STRONG)
            assertEquals(wave.timings.size, wave.amplitudes.size)
            assertEquals(GongStrikeWaveforms.STRIKE_MILLIS, wave.timings.first())
            assertEquals(255, wave.amplitudes.first())
            assertTrue("${sound.name} should last long enough to feel the fade", wave.durationMillis >= 2_000L)
            assertTrue("${sound.name} should not buzz through the whole recording", wave.durationMillis <= 3_200L)

            val tail = wave.amplitudes.drop(1)
            val early = tail.take(4).average()
            val late = tail.takeLast(4).average()
            assertTrue("${sound.name} tail should fade: early $early late $late", late < early)
        }
    }

    @Test
    fun `the temple gong holds its body longer than the hand gong`() {
        val temple = GongStrikeWaveforms.of(GongSound.TEMPLE, GongVibrationStrength.STRONG)
        val hand = GongStrikeWaveforms.of(GongSound.HAND, GongVibrationStrength.STRONG)
        val templeMid = temple.amplitudes[12]
        val handMid = hand.amplitudes[12]
        assertTrue("temple $templeMid should still be fuller than hand $handMid", templeMid > handMid)
    }

    @Test
    fun `the bowl dips after the strike then swells with its beat`() {
        val bowl = GongStrikeWaveforms.envelopeOf(GongSound.BOWL)
        val afterStrike = bowl[4]
        val swell = bowl[12]
        assertTrue("bowl should dip after the strike", afterStrike < bowl[0])
        assertTrue("bowl should swell again with its beat", swell > afterStrike)
    }

    @Test
    fun `strength scales every amplitude of the waveform`() {
        val strong = GongStrikeWaveforms.of(GongSound.TEMPLE, GongVibrationStrength.STRONG)
        val medium = GongStrikeWaveforms.of(GongSound.TEMPLE, GongVibrationStrength.MEDIUM)
        val gentle = GongStrikeWaveforms.of(GongSound.TEMPLE, GongVibrationStrength.GENTLE)

        strong.amplitudes.indices.forEach { i ->
            assertTrue(gentle.amplitudes[i] < medium.amplitudes[i])
            assertTrue(medium.amplitudes[i] < strong.amplitudes[i] || strong.amplitudes[i] == 255)
            assertEquals(
                GongStrikeWaveforms.scaleAmplitude(strong.amplitudes[i], GongVibrationStrength.MEDIUM),
                medium.amplitudes[i],
            )
            assertEquals(
                GongStrikeWaveforms.scaleAmplitude(strong.amplitudes[i], GongVibrationStrength.GENTLE),
                gentle.amplitudes[i],
            )
        }
        assertEquals(255, strong.amplitudes.first())
        assertEquals(179, medium.amplitudes.first()) // 255 * 0.70
        assertEquals(97, gentle.amplitudes.first()) // 255 * 0.38
    }

    @Test
    fun `devices without amplitude control get a decaying pulse cadence`() {
        GongSound.entries.forEach { sound ->
            val wave = GongStrikeWaveforms.of(sound, GongVibrationStrength.MEDIUM)
            val pattern = wave.fallbackPattern
            assertEquals(0L, pattern.first())
            assertTrue(pattern.size >= 5)
            val ons = pattern.filterIndexed { index, _ -> index % 2 == 1 }
            assertTrue(ons.size >= 8)
            assertTrue(
                "${sound.name} later pulses should shorten as the gong fades",
                ons.last() < ons.first(),
            )
            assertTrue(wave.fallbackDurationMillis >= 1_500L)
        }
    }

    @Test
    fun `without amplitude control, strength still changes how long each pulse lasts`() {
        val gentle = GongStrikeWaveforms.of(GongSound.HAND, GongVibrationStrength.GENTLE)
        val medium = GongStrikeWaveforms.of(GongSound.HAND, GongVibrationStrength.MEDIUM)
        val strong = GongStrikeWaveforms.of(GongSound.HAND, GongVibrationStrength.STRONG)
        val gentleOn = gentle.fallbackPattern[1]
        val mediumOn = medium.fallbackPattern[1]
        val strongOn = strong.fallbackPattern[1]
        assertTrue(gentleOn < mediumOn)
        assertTrue(mediumOn < strongOn)
    }

    @Test
    fun `the longest waveform is long enough for vibrate-only to wait out`() {
        val longest = GongStrikeWaveforms.longestDurationMillis()
        assertTrue(longest >= 2_000L)
        GongSound.entries.forEach { sound ->
            GongVibrationStrength.entries.forEach { strength ->
                val wave = GongStrikeWaveforms.of(sound, strength)
                assertTrue(wave.durationMillis <= longest)
                assertTrue(wave.fallbackDurationMillis <= longest)
            }
        }
    }
}
