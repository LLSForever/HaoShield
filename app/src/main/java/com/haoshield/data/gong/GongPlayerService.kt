package com.haoshield.data.gong

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.haoshield.domain.gong.GongSound
import com.haoshield.domain.gong.GongStrikeMode
import com.haoshield.domain.gong.GongStrikePlan
import com.haoshield.domain.gong.GongVibrationStrength
import dagger.hilt.android.EntryPointAccessors

/**
 * Lives only while a gong is striking.
 *
 * Woken by the alarm, it shows the sitting's notice, strikes the gong — sound, pulse, or both —
 * and goes away again once that has finished. A sounding gong takes a dozen seconds to fade; a
 * pulse alone follows that same envelope for a couple of seconds. Being a foreground service for
 * that time is what keeps Android from cutting the strike off when the phone is asleep. The notice
 * stays behind after it goes, until the sitting is over.
 */
class GongPlayerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var strikesInProgress = 0
    private var lastNotice: GongNotice? = null

    private val deps: GongEntryPoint by lazy {
        EntryPointAccessors.fromApplication(applicationContext, GongEntryPoint::class.java)
    }

    private val player: GongSoundPlayer get() = deps.player()
    private val vibrator: GongStrikeVibrator get() = deps.vibrator()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        GongNotifications.ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notice = intent?.let(GongNotice::readFrom)
        if (intent?.action == ACTION_STOP || notice == null) {
            player.stopAll()
            vibrator.cancel()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        lastNotice = notice
        ServiceCompat.startForeground(
            this,
            GongNotifications.NOTIFICATION_ID,
            GongNotifications.build(this, notice),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            },
        )

        val audible = intent.getBooleanExtra(EXTRA_AUDIBLE, true)
        val mode = GongStrikeMode.fromStored(intent.getStringExtra(EXTRA_MODE))
        val strength = GongVibrationStrength.fromStored(intent.getStringExtra(EXTRA_STRENGTH))
        val watchAlerts = intent.getBooleanExtra(EXTRA_WATCH_ALERTS, false)
        val plan = GongStrikePlan.of(mode, audible)
        val sound = GongSound.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_SOUND) }
        val playSound = plan.playSound && sound != null
        GongNotifications.postStrike(this, notice, watchAlerts)
        if (!playSound && !plan.vibrate) {
            finishIfQuiet()
            return START_NOT_STICKY
        }

        if (sound != null && playSound) {
            strikesInProgress++
            player.strike(sound, intent.getFloatExtra(EXTRA_VOLUME, 1f)) {
                handler.post { strikeFinished() }
            }
        }
        if (plan.vibrate) {
            strikesInProgress++
            vibrator.pulse(sound ?: GongSound.TEMPLE, strength) {
                handler.post { strikeFinished() }
            }
        }
        // However the strike ends, the service does not outlive it by much. A pulse alone now
        // follows the gong's own fade, so it is given time to finish rather than cut short.
        val lifetime = if (playSound) MAX_LIFETIME_MILLIS else VIBRATE_LIFETIME_MILLIS
        handler.postDelayed(::forceFinish, lifetime)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun strikeFinished() {
        strikesInProgress = (strikesInProgress - 1).coerceAtLeast(0)
        finishIfQuiet()
    }

    private fun finishIfQuiet() {
        if (strikesInProgress > 0) return
        val notice = lastNotice
        ServiceCompat.stopForeground(
            this,
            if (notice == null || notice.dismissAfterSound) {
                ServiceCompat.STOP_FOREGROUND_REMOVE
            } else {
                // Leave the notice up for the rest of the sitting; it times itself out.
                ServiceCompat.STOP_FOREGROUND_DETACH
            },
        )
        stopSelf()
    }

    private fun forceFinish() {
        player.stopAll()
        vibrator.cancel()
        strikesInProgress = 0
        finishIfQuiet()
    }

    companion object {
        private const val ACTION_STOP = "com.haoshield.action.GONG_STOP"
        private const val EXTRA_SOUND = "gong.sound"
        private const val EXTRA_VOLUME = "gong.volume"
        private const val EXTRA_AUDIBLE = "gong.audible"
        private const val EXTRA_MODE = "gong.mode"
        private const val EXTRA_STRENGTH = "gong.strength"
        private const val EXTRA_WATCH_ALERTS = "gong.watch_alerts"
        private const val MAX_LIFETIME_MILLIS = 45_000L
        private val VIBRATE_LIFETIME_MILLIS = GongStrikeVibrator.MAX_DURATION_MILLIS + 500L

        /**
         * Starts a strike. False when Android refuses to start the service from the background —
         * which happens when the alarm was an inexact one — so the caller can play it itself.
         */
        fun start(
            context: Context,
            notice: GongNotice,
            sound: GongSound,
            volume: Float,
            audible: Boolean,
            mode: GongStrikeMode = GongStrikeMode.DEFAULT,
            strength: GongVibrationStrength = GongVibrationStrength.DEFAULT,
            watchAlerts: Boolean = false,
        ): Boolean {
            val intent = notice.writeTo(Intent(context, GongPlayerService::class.java))
                .putExtra(EXTRA_SOUND, sound.name)
                .putExtra(EXTRA_VOLUME, volume)
                .putExtra(EXTRA_AUDIBLE, audible)
                .putExtra(EXTRA_MODE, mode.name)
                .putExtra(EXTRA_STRENGTH, strength.name)
                .putExtra(EXTRA_WATCH_ALERTS, watchAlerts)
            return runCatching { ContextCompat.startForegroundService(context, intent) }.isSuccess
        }

        /** Ends any strike in progress and takes its notice away. */
        fun stop(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, GongPlayerService::class.java).setAction(ACTION_STOP),
                )
            }
            GongNotifications.cancel(context)
        }
    }
}
