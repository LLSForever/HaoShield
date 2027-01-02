package com.haoshield.data.gong

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.haoshield.R
import com.haoshield.domain.gong.GongRingKind
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.ui.lock.GongLockActivity

/**
 * Shows the gong over the lock screen when a scheduled sitting rings and the phone is locked.
 *
 * Android 14 may withhold full-screen intents. In that case the existing gong notice is left
 * as it is, and Settings offers the system page that grants them.
 */
object GongLockPresenter {

    const val NOTIFICATION_ID = 0x6065
    private const val CHANNEL_ID = "hao_gong_lock"
    private const val REQUEST_FULL = 0x6066

    fun maybeShow(
        context: Context,
        schedule: GongSchedule,
        kind: GongRingKind,
        notice: GongNotice,
    ) {
        val locked = context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        if (!GongLockPolicy.shouldCoverLock(schedule, kind, locked)) return
        if (!canUseFullScreen(context)) return
        if (!GongNotifications.notificationsAllowed(context)) return
        ensureChannel(context)
        val fullScreen = PendingIntent.getActivity(
            context,
            REQUEST_FULL,
            GongLockActivity.intent(context, notice),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_hao)
            .setContentTitle(context.getString(R.string.gong_lock_title))
            .setContentText(context.getString(R.string.gong_lock_ringing))
            .setContentIntent(fullScreen)
            .setFullScreenIntent(fullScreen, true)
            .setSilent(true)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun canUseFullScreen(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.canUseFullScreenIntent()
    }

    fun settingsIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        return Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
            .setData(android.net.Uri.parse("package:${context.packageName}"))
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.gong_lock_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.gong_lock_channel_description)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }
}
