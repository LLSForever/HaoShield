package com.haoshield.data.gong

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.haoshield.MainActivity
import com.haoshield.R

/**
 * The gong's one notification: what part of a sitting is under way and a way to silence the rest.
 *
 * The channel itself is silent — the gong is the sound, played by [GongSoundPlayer] on the alarm
 * stream — so the notification never adds a ping of its own on top of a strike.
 */
object GongNotifications {

    const val NOTIFICATION_ID = 0x6060
    private const val CHANNEL_ID = "hao_gong"
    private const val REQUEST_OPEN = 0x6063
    private const val REQUEST_SILENCE = 0x6064

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.gong_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.gong_channel_description)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun build(context: Context, notice: GongNotice, now: Long = System.currentTimeMillis()): Notification {
        val open = PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_hao)
            .setContentTitle(notice.title)
            .setContentText(notice.line)
            .setContentIntent(open)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setOngoing(false)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setTimeoutAfter((notice.timeoutAtMillis - now).coerceAtLeast(MIN_TIMEOUT_MILLIS))
        notice.subText?.let(builder::setSubText)

        if (notice.countdownToMillis > now) {
            builder.setWhen(notice.countdownToMillis)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
        } else {
            builder.setShowWhen(false)
        }

        if (notice.silenceable) {
            val silence = PendingIntent.getBroadcast(
                context,
                REQUEST_SILENCE,
                Intent(context, GongAlarmReceiver::class.java)
                    .setAction(GongAlarmReceiver.ACTION_SILENCE)
                    .putExtra(GongAlarmReceiver.EXTRA_SITTING_KEY, notice.sittingKey),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                R.drawable.ic_notification_pause,
                context.getString(R.string.gong_notification_silence),
                silence,
            )
        }
        return builder.build()
    }

    /** Posts the notice without a service, when Android won't let one start. */
    fun post(context: Context, notice: GongNotice) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, build(context, notice))
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    private const val MIN_TIMEOUT_MILLIS = 5_000L
}
