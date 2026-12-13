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
import dagger.hilt.android.EntryPointAccessors

/**
 * Lives only while a gong is sounding.
 *
 * Woken by the alarm, it shows the sitting's notice, strikes the gong and goes away again once the
 * sound has faded — a dozen seconds or so. Being a foreground service for that time is what keeps
 * Android from cutting the tail of the gong off when the phone is asleep. The notice stays behind
 * after it goes, until the sitting is over.
 */
class GongPlayerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var strikesInProgress = 0
    private var lastNotice: GongNotice? = null

    private val player: GongSoundPlayer by lazy {
        EntryPointAccessors.fromApplication(applicationContext, GongEntryPoint::class.java).player()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        GongNotifications.ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notice = intent?.let(GongNotice::readFrom)
        if (intent?.action == ACTION_STOP || notice == null) {
            player.stopAll()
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
        val sound = GongSound.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_SOUND) }
        if (!audible || sound == null) {
            finishIfQuiet()
            return START_NOT_STICKY
        }

        strikesInProgress++
        player.strike(sound, intent.getFloatExtra(EXTRA_VOLUME, 1f)) {
            handler.post {
                strikesInProgress = (strikesInProgress - 1).coerceAtLeast(0)
                finishIfQuiet()
            }
        }
        // However the sound ends, the service does not outlive it by much.
        handler.postDelayed(::forceFinish, MAX_LIFETIME_MILLIS)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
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
        strikesInProgress = 0
        finishIfQuiet()
    }

    companion object {
        private const val ACTION_STOP = "com.haoshield.action.GONG_STOP"
        private const val EXTRA_SOUND = "gong.sound"
        private const val EXTRA_VOLUME = "gong.volume"
        private const val EXTRA_AUDIBLE = "gong.audible"
        private const val MAX_LIFETIME_MILLIS = 45_000L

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
        ): Boolean {
            val intent = notice.writeTo(Intent(context, GongPlayerService::class.java))
                .putExtra(EXTRA_SOUND, sound.name)
                .putExtra(EXTRA_VOLUME, volume)
                .putExtra(EXTRA_AUDIBLE, audible)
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
