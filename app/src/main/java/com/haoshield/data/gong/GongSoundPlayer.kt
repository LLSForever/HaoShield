package com.haoshield.data.gong

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.PowerManager
import androidx.annotation.RawRes
import com.haoshield.R
import com.haoshield.domain.gong.GongSound
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Strikes the gong.
 *
 * Everything plays on the alarm stream, so the phone's alarm volume is the gong's volume and the
 * schedule's own volume sits within it. That is also what lets a gong sound through silent mode
 * when its schedule asks to; when it doesn't, [shouldSound] keeps it quiet whenever the phone has
 * been silenced or put in Do Not Disturb. Other sound playing at the time is lowered for the strike
 * rather than stopped.
 */
@Singleton
class GongSoundPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    private val playing = mutableSetOf<MediaPlayer>()
    private var preview: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null

    /**
     * Whether a gong may sound now. A schedule that rings through silence always may; otherwise
     * silent or vibrate mode, or any Do Not Disturb setting, keeps it quiet. (In Do Not Disturb's
     * "total silence" Android mutes alarms too, and no app can sound through that.)
     */
    fun shouldSound(ringWhenSilent: Boolean): Boolean {
        if (ringWhenSilent) return true
        if (audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
        return notificationManager.currentInterruptionFilter <=
            NotificationManager.INTERRUPTION_FILTER_ALL
    }

    /** Plays [sound] once. [onDone] runs when it has finished or could not play. */
    fun strike(sound: GongSound, volume: Float, onDone: () -> Unit) {
        val player = create(sound, volume) { done ->
            synchronized(playing) { playing.remove(done) }
            releaseFocusIfIdle()
            onDone()
        }
        if (player == null) {
            onDone()
            return
        }
        synchronized(playing) { playing.add(player) }
        requestFocus()
        player.start()
    }

    /** For the editor: hear a sound at a volume. A second preview replaces the first. */
    fun preview(sound: GongSound, volume: Float) {
        stopPreview()
        preview = create(sound, volume) { done ->
            if (preview === done) preview = null
        }?.also { it.start() }
    }

    fun stopPreview() {
        preview?.let { runCatching { it.stop() }; it.release() }
        preview = null
    }

    /** Stops every strike in progress, for "silence this sitting". */
    fun stopAll() {
        val current = synchronized(playing) { playing.toList().also { playing.clear() } }
        current.forEach { runCatching { it.stop() }; it.release() }
        releaseFocusIfIdle()
    }

    private fun create(sound: GongSound, volume: Float, onFinished: (MediaPlayer) -> Unit): MediaPlayer? =
        runCatching {
            val afd = context.resources.openRawResourceFd(rawFor(sound))
            MediaPlayer().apply {
                setAudioAttributes(ALARM_ATTRIBUTES)
                afd.use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                val v = volume.coerceIn(0f, 1f)
                setVolume(v, v)
                // Holds the CPU awake for exactly as long as the sound lasts, so the tail of a
                // long gong isn't cut off when the screen is dark.
                setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
                setOnCompletionListener {
                    it.release()
                    onFinished(it)
                }
                setOnErrorListener { mp, _, _ ->
                    mp.release()
                    onFinished(mp)
                    true
                }
                prepare()
            }
        }.getOrNull()

    private fun requestFocus() {
        if (focusRequest != null) return
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(ALARM_ATTRIBUTES)
            .build()
        audioManager.requestAudioFocus(request)
        focusRequest = request
    }

    private fun releaseFocusIfIdle() {
        val idle = synchronized(playing) { playing.isEmpty() }
        if (!idle) return
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    companion object {
        private val ALARM_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        @RawRes
        fun rawFor(sound: GongSound): Int = when (sound) {
            GongSound.TEMPLE -> R.raw.gong_temple
            GongSound.HAND -> R.raw.gong_hand
            GongSound.BOWL -> R.raw.gong_bowl
        }
    }
}
