package com.haoshield.domain.model

/**
 * Reflections once kept written notes for a season. The Journal library now keeps pages until
 * the person deletes them. The fade curve remains for any surface that still wants older words
 * to recede rather than vanish overnight; library pages themselves stay at full strength.
 */
object JournalRetention {
    const val RETAIN_MILLIS: Long = 30L * 24 * 60 * 60 * 1_000

    /** Entries are full-strength until this age, then dim towards the end of their season. */
    const val FADE_BEGINS_MILLIS: Long = 14L * 24 * 60 * 60 * 1_000

    /** How faint an entry gets just before it goes. Never invisible — it is still readable. */
    const val FADED_ALPHA: Float = 0.4f

    /** 1.0 when fresh, easing to [FADED_ALPHA] as the entry approaches its last days. */
    fun alphaForAge(ageMillis: Long): Float = when {
        ageMillis <= FADE_BEGINS_MILLIS -> 1f
        ageMillis >= RETAIN_MILLIS -> FADED_ALPHA
        else -> {
            val progress = (ageMillis - FADE_BEGINS_MILLIS).toFloat() /
                (RETAIN_MILLIS - FADE_BEGINS_MILLIS).toFloat()
            1f - progress * (1f - FADED_ALPHA)
        }
    }
}
