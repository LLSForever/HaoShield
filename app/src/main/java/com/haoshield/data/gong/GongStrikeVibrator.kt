package com.haoshield.data.gong

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A calm pulse for a gong strike: two soft beats, the second a little fuller, like a bowl touched
 * twice. Marked as an alarm so it still reaches the hand when the phone is silent or in Do Not
 * Disturb.
 */
@Singleton
class GongStrikeVibrator @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val vibrator: Vibrator? = vibratorOf(context)
    private val pending = mutableListOf<Runnable>()

    /** Plays the pulse once. [onDone] runs when it has finished, or at once if nothing can vibrate. */
    fun pulse(onDone: () -> Unit = {}) {
        val device = vibrator
        if (device == null) {
            onDone()
            return
        }
        val effect = effectFor(device)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            device.vibrate(
                effect,
                VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM),
            )
        } else {
            @Suppress("DEPRECATION")
            device.vibrate(effect, ALARM_ATTRIBUTES)
        }
        lateinit var done: Runnable
        done = Runnable {
            pending.remove(done)
            onDone()
        }
        pending.add(done)
        handler.postDelayed(done, DURATION_MILLIS)
    }

    /** Stops a pulse in progress, for "silence this sitting" or ending a sitting by hand. */
    fun cancel() {
        pending.forEach(handler::removeCallbacks)
        pending.clear()
        vibrator?.cancel()
    }

    private fun effectFor(device: Vibrator): VibrationEffect =
        if (device.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(TIMINGS, AMPLITUDES, -1)
        } else {
            VibrationEffect.createWaveform(TIMINGS, -1)
        }

    companion object {
        /**
         * Rest, first beat, rest, second beat. Short enough to feel like a strike rather than a
         * notification buzz.
         */
        internal val TIMINGS = longArrayOf(0, 70, 110, 120)
        internal val AMPLITUDES = intArrayOf(0, 72, 0, 118)
        const val DURATION_MILLIS = 350L

        private val ALARM_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        private fun vibratorOf(context: Context): Vibrator? {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            }
            return vibrator?.takeIf { it.hasVibrator() }
        }
    }
}
