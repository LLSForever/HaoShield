package com.haoshield.domain.audio

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay

/**
 * How session music leaves when another sound is about to take the room: a gong sitting, or a
 * practice. The fade is long enough to leave quietly and short enough not to clash.
 */
object SessionMusicFade {

    /** Quiet enough to sit under a room, not fill it. Shared with the players that use it. */
    const val VOLUME: Float = 0.22f

    /** About a second: inside the 800–1200 ms the pages ask for. */
    const val DURATION_MILLIS: Long = 1_000L

    const val STEP_MILLIS: Long = 50L

    /**
     * Linear fade from [startVolume] to silence. Elapsed time outside the fade is clamped so a
     * late or early tick never overshoots.
     */
    fun volumeAfter(
        startVolume: Float,
        elapsedMillis: Long,
        durationMillis: Long = DURATION_MILLIS,
    ): Float {
        if (startVolume <= 0f) return 0f
        if (durationMillis <= 0L || elapsedMillis >= durationMillis) return 0f
        if (elapsedMillis <= 0L) return startVolume
        return startVolume * (1f - elapsedMillis.toFloat() / durationMillis.toFloat())
    }
}

/**
 * Steps a playing track down to silence. The caller pauses afterwards and always puts the
 * player's own volume back, so a later play is never stuck at zero.
 */
class SessionMusicFader(
    private val durationMillis: Long = SessionMusicFade.DURATION_MILLIS,
    private val stepMillis: Long = SessionMusicFade.STEP_MILLIS,
    private val wait: suspend (Long) -> Unit = { delay(it) },
) {

    /**
     * Returns true when the fade finished while the track was still playing, so the caller
     * should pause. Returns false when playback had already stopped. Cancellation is left to
     * the caller: this method does not restore volume.
     */
    suspend fun fadeOut(
        startVolume: Float,
        setVolume: (Float) -> Unit,
        isPlaying: () -> Boolean,
    ): Boolean {
        if (!isPlaying()) return false
        var elapsed = 0L
        try {
            while (elapsed < durationMillis) {
                if (!isPlaying()) return false
                setVolume(SessionMusicFade.volumeAfter(startVolume, elapsed, durationMillis))
                val step = minOf(stepMillis, durationMillis - elapsed)
                wait(step)
                elapsed += step
            }
            if (!isPlaying()) return false
            setVolume(0f)
            return true
        } catch (cancelled: CancellationException) {
            throw cancelled
        }
    }
}
