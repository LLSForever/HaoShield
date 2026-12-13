package com.haoshield.data.gong

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.haoshield.MainActivity
import com.haoshield.domain.gong.GongPlanner
import com.haoshield.domain.gong.GongRing
import com.haoshield.domain.gong.GongScheduleStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps exactly one alarm set: for the next moment any gong should sound.
 *
 * Asked again after every ring, every edit, a reboot, a clock or time-zone change and an update,
 * so it never has to track what it set before. The alarm is an alarm clock alarm where Android
 * allows it — the one kind Doze and battery savers deliver on the minute, and the kind a gong that
 * marks five-minute segments needs. It does put a small alarm mark in the status bar while a gong
 * is coming; that is Android saying an alarm is set, which it is.
 *
 * Without the exact-alarm permission it falls back to an inexact alarm, which Android may deliver
 * minutes late; the gong screen asks for the permission and says so.
 */
@Singleton
class GongAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: GongScheduleStore,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    /** Whether Android will deliver the gong on the minute. */
    fun canRingOnTime(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    /** Sets the alarm for the first ring after [after], or clears it when nothing is coming. */
    suspend fun reschedule(after: Instant = Instant.now()): GongRing? = mutex.withLock {
        val next = GongPlanner.nextRings(
            schedules = store.schedules(),
            after = after,
            phoneZone = ZoneId.systemDefault(),
            silencedSittings = store.silencedSittings(),
            extra = store.extraSitting(),
        ).firstOrNull()

        val operation = ringIntent(next?.at?.toEpochMilli() ?: 0L)
        if (next == null) {
            alarmManager.cancel(operation)
            return@withLock null
        }

        val at = next.at.toEpochMilli()
        val setExactly = canRingOnTime() && runCatching {
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(at, showIntent()), operation)
        }.isSuccess
        if (!setExactly) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
        }
        next
    }

    private fun ringIntent(atMillis: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_RING,
        Intent(context, GongAlarmReceiver::class.java)
            .setAction(GongAlarmReceiver.ACTION_RING)
            .putExtra(GongAlarmReceiver.EXTRA_AT, atMillis),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** What tapping the alarm mark in the shade opens: the app. */
    private fun showIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_SHOW,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val REQUEST_RING = 0x6061
        const val REQUEST_SHOW = 0x6062
    }
}
