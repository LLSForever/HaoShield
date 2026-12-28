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
import com.haoshield.domain.gong.GongSound
import com.haoshield.domain.gong.GongStrikeWaveform
import com.haoshield.domain.gong.GongStrikeWaveforms
import com.haoshield.domain.gong.GongVibrationStrength
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A gong strike felt in the hand: a crisp impact, then a decaying tail that follows that
 * sound's own envelope. Marked as an alarm so it still reaches the hand when the phone is
 * silent or in Do Not Disturb.
 */
@Singleton
class GongStrikeVibrator @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val vibrator: Vibrator? = vibratorOf(context)
    private val pending = mutableListOf<Runnable>()

    /**
     * Plays the strike once. [onDone] runs when it has finished, or at once if nothing can vibrate.
     */
    fun pulse(
        sound: GongSound = GongSound.TEMPLE,
        strength: GongVibrationStrength = GongVibrationStrength.DEFAULT,
        onDone: () -> Unit = {},
    ) {
        val device = vibrator
        if (device == null) {
            onDone()
            return
        }
        val waveform = GongStrikeWaveforms.of(sound, strength)
        val effect = effectFor(device, waveform)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            device.vibrate(
                effect,
                VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM),
            )
        } else {
            @Suppress("DEPRECATION")
            device.vibrate(effect, ALARM_ATTRIBUTES)
        }
        val duration = durationOf(device, waveform)
        lateinit var done: Runnable
        done = Runnable {
            pending.remove(done)
            onDone()
        }
        pending.add(done)
        handler.postDelayed(done, duration)
    }

    /** Stops a pulse in progress, for "silence this sitting" or ending a sitting by hand. */
    fun cancel() {
        pending.forEach(handler::removeCallbacks)
        pending.clear()
        vibrator?.cancel()
    }

    private fun effectFor(device: Vibrator, waveform: GongStrikeWaveform): VibrationEffect =
        if (device.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(waveform.timings, waveform.amplitudes, -1)
        } else {
            VibrationEffect.createWaveform(waveform.fallbackPattern, -1)
        }

    private fun durationOf(device: Vibrator, waveform: GongStrikeWaveform): Long =
        if (device.hasAmplitudeControl()) waveform.durationMillis else waveform.fallbackDurationMillis

    companion object {
        /** Long enough for the strongest strike of any shipped sound, plus a short grace. */
        val MAX_DURATION_MILLIS: Long = GongStrikeWaveforms.longestDurationMillis() + 250L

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
