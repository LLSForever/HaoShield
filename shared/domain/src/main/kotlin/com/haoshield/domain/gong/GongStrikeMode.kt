package com.haoshield.domain.gong

/**
 * How a gong strike is felt: the sound alone, the sound with a pulse, or the pulse alone.
 *
 * The default is [SOUND], so a phone that has never chosen keeps the gong it already had.
 * Unknown or missing stored values read as that same default.
 */
enum class GongStrikeMode(
    val displayName: String,
    val description: String,
) {
    SOUND("Sound", "The gong sounds"),
    SOUND_AND_VIBRATE("Sound & vibrate", "The gong sounds, and the phone pulses"),
    VIBRATE_ONLY("Vibrate only", "A quiet pulse, with no sound"),
    ;

    /** Whether this mode plays the gong audio. */
    val shouldPlaySound: Boolean get() = this != VIBRATE_ONLY

    /** Whether this mode triggers the tactile pulse. */
    val shouldVibrate: Boolean get() = this != SOUND

    companion object {
        val DEFAULT: GongStrikeMode = SOUND

        /** The value kept in preferences; anything unreadable is [DEFAULT]. */
        fun fromStored(raw: String?): GongStrikeMode =
            entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

/**
 * What one strike actually does, given the chosen mode and whether sound is allowed now.
 *
 * Vibration is independent of silent mode: a pulse marked as an alarm still reaches the hand
 * when the phone is quiet. Sound still follows [audible], the existing silent / Do Not Disturb rule.
 */
data class GongStrikePlan(
    val playSound: Boolean,
    val vibrate: Boolean,
) {
    val idle: Boolean get() = !playSound && !vibrate

    companion object {
        fun of(mode: GongStrikeMode, audible: Boolean): GongStrikePlan = GongStrikePlan(
            playSound = mode.shouldPlaySound && audible,
            vibrate = mode.shouldVibrate,
        )
    }
}
