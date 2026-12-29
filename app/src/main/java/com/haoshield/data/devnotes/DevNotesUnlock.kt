package com.haoshield.data.devnotes

/**
 * Dev notes stay hidden until the owner taps the Settings version line [REQUIRED_TAPS] times,
 * each tap within [WINDOW_MS] of the last. A pause resets the count, so an ordinary glance at
 * the version never opens it.
 */
class DevNotesUnlock(
    private val requiredTaps: Int = REQUIRED_TAPS,
    private val windowMs: Long = WINDOW_MS,
) {
    private var taps: Int = 0
    private var lastTapAt: Long = 0L

    fun onVersionTap(nowMillis: Long, alreadyEnabled: Boolean): Boolean {
        if (alreadyEnabled) return true
        if (taps > 0 && nowMillis - lastTapAt > windowMs) {
            taps = 0
        }
        lastTapAt = nowMillis
        taps += 1
        if (taps >= requiredTaps) {
            taps = 0
            return true
        }
        return false
    }

    fun reset() {
        taps = 0
        lastTapAt = 0L
    }

    companion object {
        const val REQUIRED_TAPS = 7
        const val WINDOW_MS = 2_500L
    }
}
