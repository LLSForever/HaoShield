package com.haoshield.domain.gong

import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * One gong strike as the phone's motor can play it: a crisp impact, then a decaying tail
 * sampled from that sound's own envelope.
 *
 * [timings] and [amplitudes] are matching pairs: each timing is how long that amplitude is
 * held, for motors that can vary strength. [fallbackPattern] is the on/off cadence for motors
 * that cannot: even indices wait, odd indices buzz, and later buzzes grow shorter as the
 * gong fades.
 */
data class GongStrikeWaveform(
    val timings: LongArray,
    val amplitudes: IntArray,
    val fallbackPattern: LongArray,
) {
    val durationMillis: Long
        get() = timings.sum()

    val fallbackDurationMillis: Long
        get() = fallbackPattern.sum()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GongStrikeWaveform) return false
        return timings.contentEquals(other.timings) &&
            amplitudes.contentEquals(other.amplitudes) &&
            fallbackPattern.contentEquals(other.fallbackPattern)
    }

    override fun hashCode(): Int {
        var result = timings.contentHashCode()
        result = 31 * result + amplitudes.contentHashCode()
        result = 31 * result + fallbackPattern.contentHashCode()
        return result
    }
}

/**
 * Waveforms drawn from the shipped gong files.
 *
 * Each envelope is the RMS of `gong_temple.ogg`, `gong_hand.ogg` or `gong_bowl.ogg` over the
 * first couple of seconds: long enough for the hand to feel the strike and the fade, short
 * enough that a sitting is not a continuous buzz. The temple gong holds its body; the hand
 * gong drops quickly; the bowl dips, swells with its beat, then fades.
 */
object GongStrikeWaveforms {

    const val STRIKE_MILLIS = 48L
    const val STEP_MILLIS = 80L

    fun of(
        sound: GongSound,
        strength: GongVibrationStrength = GongVibrationStrength.DEFAULT,
    ): GongStrikeWaveform {
        val envelope = envelopeOf(sound)
        val timings = LongArray(envelope.size + 1)
        val amplitudes = IntArray(envelope.size + 1)
        timings[0] = STRIKE_MILLIS
        amplitudes[0] = scaleAmplitude(MAX_AMPLITUDE, strength)
        envelope.forEachIndexed { index, sample ->
            timings[index + 1] = STEP_MILLIS
            amplitudes[index + 1] = scaleAmplitude(sample, strength)
        }
        return GongStrikeWaveform(
            timings = timings,
            amplitudes = amplitudes,
            fallbackPattern = fallbackOf(sound, strength),
        )
    }

    /** Longest any strike waveform lasts, so a caller can wait it out. */
    fun longestDurationMillis(): Long =
        GongSound.entries.maxOf { sound ->
            val wave = of(sound, GongVibrationStrength.STRONG)
            maxOf(wave.durationMillis, wave.fallbackDurationMillis)
        }

    internal fun envelopeOf(sound: GongSound): IntArray = when (sound) {
        GongSound.TEMPLE -> TEMPLE_ENVELOPE
        GongSound.HAND -> HAND_ENVELOPE
        GongSound.BOWL -> BOWL_ENVELOPE
    }

    internal fun scaleAmplitude(amplitude: Int, strength: GongVibrationStrength): Int {
        if (amplitude <= 0) return 0
        return (amplitude * strength.amplitudeScale).roundToInt().coerceIn(1, MAX_AMPLITUDE)
    }

    /**
     * On/off cadence whose buzzes shrink with the envelope. Starts with a zero wait so the
     * first value is the leading rest the no-amplitude waveform API expects. Each envelope
     * step becomes one pulse, so the cadence lasts about as long as the amplitude waveform.
     */
    internal fun fallbackOf(sound: GongSound, strength: GongVibrationStrength): LongArray {
        val envelope = envelopeOf(sound)
        val pulses = mutableListOf<Long>()
        pulses += 0L
        envelope.forEachIndexed { index, sample ->
            val level = sample / MAX_AMPLITUDE.toDouble()
            val on = scaleDuration(
                (FALLBACK_ON_MIN + (FALLBACK_ON_SPAN * level)).roundToLong(),
                strength,
            ).coerceAtMost(STEP_MILLIS - MIN_GAP_MILLIS)
            pulses += on
            if (index < envelope.lastIndex) {
                pulses += (STEP_MILLIS - on).coerceAtLeast(MIN_GAP_MILLIS)
            }
        }
        return pulses.toLongArray()
    }

    internal fun scaleDuration(millis: Long, strength: GongVibrationStrength): Long =
        (millis * strength.durationScale).roundToLong().coerceAtLeast(MIN_PULSE_MILLIS)

    private const val MAX_AMPLITUDE = 255
    private const val MIN_PULSE_MILLIS = 12L
    private const val MIN_GAP_MILLIS = 10L
    private const val FALLBACK_ON_MIN = 16.0
    private const val FALLBACK_ON_SPAN = 48.0

    /**
     * Temple gong, 80 ms RMS windows, peak-normalised to 1–255. Slow bloom, then a long hold.
     * Sampled from `app/src/main/res/raw/gong_temple.ogg`.
     */
    private val TEMPLE_ENVELOPE = intArrayOf(
        231, 255, 232, 229, 210, 184, 173, 154,
        136, 127, 112, 102, 93, 86, 82, 77,
        72, 69, 64, 63, 60, 59, 58, 57,
        54, 54, 52, 53, 52, 50, 48, 46,
    )

    /**
     * Hand gong: brighter attack, quicker fade.
     * Sampled from `app/src/main/res/raw/gong_hand.ogg`.
     */
    private val HAND_ENVELOPE = intArrayOf(
        255, 236, 205, 171, 142, 118, 95, 78,
        64, 52, 43, 37, 35, 32, 33, 33,
        34, 35, 35, 36, 35, 35, 34, 33,
        32, 31, 29, 28, 26, 24, 22, 20,
    )

    /**
     * Singing bowl: strike, dip, then the slow beat of its paired modes.
     * Sampled from `app/src/main/res/raw/gong_bowl.ogg`.
     */
    private val BOWL_ENVELOPE = intArrayOf(
        255, 208, 153, 108, 79, 77, 94, 114,
        133, 149, 162, 167, 168, 157, 139, 113,
        83, 53, 29, 28, 44, 62, 74, 84,
        90, 91, 90, 83, 74, 60, 48, 38,
    )
}
