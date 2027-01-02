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
import com.haoshield.domain.gong.GongWatchStrikeNotice
import com.haoshield.domain.gong.GongWatchStrikes

/**
 * The gong's sitting notice, and a separate brief alert for each strike so a paired watch can buzz.
 *
 * Both channels are silent — the gong is the sound, played by [GongSoundPlayer] on the alarm
 * stream — so a notification never adds a ping of its own on top of a strike. The sitting notice
 * stays low and quiet; the strike channel is high enough that watches treat each post as a new
 * event, and uses a fresh id so companions do not ignore a later part as an update.
 */
object GongNotifications {

    const val NOTIFICATION_ID = 0x6060
    private const val CHANNEL_ID = "hao_gong"
    private const val STRIKE_CHANNEL_ID = "hao_gong_strikes"
    private const val REQUEST_OPEN = 0x6063
    private const val REQUEST_SILENCE = 0x6064
    private const val STRIKE_TIMEOUT_MILLIS = 25_000L

    @Volatile
    private var lastStrikeId: Int = GongWatchStrikes.NO_ID

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val sitting = NotificationChannel(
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
        val strikes = NotificationChannel(
            STRIKE_CHANNEL_ID,
            context.getString(R.string.gong_strike_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.gong_strike_channel_description)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(sitting)
        manager.createNotificationChannel(strikes)
    }

    fun build(context: Context, notice: GongNotice, now: Long = System.currentTimeMillis()): Notification {
        val open = PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            gongOpenIntent(context),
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
        if (!notificationsAllowed(context)) {
            return
        }
        ensureChannel(context)
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, build(context, notice))
    }

    /**
     * Posts a fresh strike alert so a watch mirrors this gong. Does nothing when notices are
     * not allowed, matching [post]. The sitting notice is left as it is.
     */
    fun postStrike(context: Context, notice: GongNotice, enabled: Boolean) {
        val allowed = notificationsAllowed(context)
        val planned = GongWatchStrikes.plan(
            enabled = enabled,
            notificationsAllowed = allowed,
            lastId = lastStrikeId,
            notice = GongWatchStrikeNotice(title = notice.title, line = notice.watchLine),
        ) ?: return
        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        planned.cancelId?.let(manager::cancel)
        manager.notify(planned.notificationId, buildStrike(context, planned.title, planned.line))
        lastStrikeId = planned.notificationId
    }

    fun cancel(context: Context, strike: Boolean = true) {
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(NOTIFICATION_ID)
        if (strike) cancelStrike(manager)
    }

    private fun cancelStrike(manager: NotificationManagerCompat) {
        val id = lastStrikeId
        if (id != GongWatchStrikes.NO_ID) {
            manager.cancel(id)
            lastStrikeId = GongWatchStrikes.NO_ID
        }
    }

    private fun buildStrike(context: Context, title: String, line: String): Notification {
        val open = PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            gongOpenIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, STRIKE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_hao)
            .setContentTitle(title)
            .setContentText(line)
            .setContentIntent(open)
            .setSilent(true)
            .setOnlyAlertOnce(false)
            .setOngoing(false)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setTimeoutAfter(STRIKE_TIMEOUT_MILLIS)
            .setShowWhen(true)
            .setLocalOnly(false)
            .build()
    }

    fun gongOpenIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP,
            )
            .putExtra(MainActivity.EXTRA_OPEN_GONG, true)

    private fun notificationsAllowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private const val MIN_TIMEOUT_MILLIS = 5_000L
}
