package com.haoshield.domain.gong

import java.time.Duration

/**
 * How a sitting's remaining time is said on the gong page.
 *
 * The countdown is rounded up, so it reads 0:01 until the gong rather than sitting on 0:00.
 * Resting the screen does not change this: the remaining time is still the sitting's own clock.
 */
object GongCountdown {

    /** "4:59", or "1:04:59" past the hour. */
    fun format(remaining: Duration): String {
        val total = (remaining.toMillis() + 999) / 1000
        val hours = total / 3600
        val minutes = (total % 3600) / 60
        val seconds = total % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%d:%02d".format(minutes, seconds)
        }
    }

    /** Whole minutes left, rounded up, for a spoken description of the part under way. */
    fun spokenMinutes(remaining: Duration): String {
        val minutes = (remaining.toSeconds() + 59) / 60
        return if (minutes == 1L) "1 minute" else "$minutes minutes"
    }
}
