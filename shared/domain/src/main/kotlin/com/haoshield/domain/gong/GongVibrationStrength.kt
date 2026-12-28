package com.haoshield.domain.gong

/**
 * How firmly a gong strike is felt in the hand.
 *
 * The default is [MEDIUM], so a phone that has never chosen keeps a clear pulse without
 * jumping to the strongest setting. Unknown or missing stored values read as that same default.
 */
enum class GongVibrationStrength(
    val displayName: String,
    val description: String,
    /** Share of the waveform's full amplitude, used when the phone can vary strength. */
    val amplitudeScale: Float,
    /** Share of each fallback pulse's length, used when the phone can only turn the motor on or off. */
    val durationScale: Float,
) {
    GENTLE("Gentle", "A light touch of the gong", 0.38f, 0.72f),
    MEDIUM("Medium", "The usual pulse", 0.70f, 1.00f),
    STRONG("Strong", "The fullest pulse the phone can give", 1.00f, 1.22f),
    ;

    companion object {
        val DEFAULT: GongVibrationStrength = MEDIUM

        /** The value kept in preferences; anything unreadable is [DEFAULT]. */
        fun fromStored(raw: String?): GongVibrationStrength =
            entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}
