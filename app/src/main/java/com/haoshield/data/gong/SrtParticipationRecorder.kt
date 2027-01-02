package com.haoshield.data.gong

import com.haoshield.domain.gong.GongScheduleStore
import com.haoshield.domain.gong.SrtParticipation
import com.haoshield.domain.repository.DayActivityStore
import com.haoshield.domain.service.Clock
import com.haoshield.domain.service.SessionManager
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Writes an SRT occurrence onto the day's Gong count when the person is present for it.
 * Each occurrence is stored once, even if the strike, the Gong page and a session all notice it.
 */
@Singleton
class SrtParticipationRecorder @Inject constructor(
    private val schedules: GongScheduleStore,
    private val dayActivity: DayActivityStore,
    private val sessionManager: SessionManager,
    private val presence: GongPresence,
    private val clock: Clock,
) {
    private val mutex = Mutex()

    suspend fun consider(
        gongPageForeground: Boolean = presence.pageVisible,
        appResumed: Boolean = presence.appResumed,
    ) {
        mutex.withLock { considerLocked(gongPageForeground, appResumed) }
    }

    /**
     * The play button still starts a sitting by hand. If that press falls inside an SRT window,
     * the occurrence is the sitting and play does not add a second count.
     */
    suspend fun onManualPlay() {
        mutex.withLock {
            val now = Instant.ofEpochMilli(clock.nowMillis())
            val zone = ZoneId.systemDefault()
            val open = SrtParticipation.openOccurrences(schedules.schedules(), now, zone)
            if (open.isEmpty()) {
                dayActivity.addGong(clock.nowMillis())
            } else {
                considerLocked(gongPageForeground = true, appResumed = true)
            }
        }
    }

    private suspend fun considerLocked(gongPageForeground: Boolean, appResumed: Boolean) {
        sessionManager.awaitRestored()
        val nowMillis = clock.nowMillis()
        val now = Instant.ofEpochMilli(nowMillis)
        val zone = ZoneId.systemDefault()
        val sessionActive = sessionManager.getActiveSession() != null
        val counted = dayActivity.countedSrtKeys()
        val fresh = SrtParticipation.newlyCounted(
            schedules = schedules.schedules(),
            now = now,
            phoneZone = zone,
            counted = counted,
            gongPageForeground = gongPageForeground,
            appResumed = appResumed,
            protectedSessionActive = sessionActive,
        )
        fresh.forEach { sitting ->
            dayActivity.addSrtGong(sitting.start.toEpochMilli(), sitting.key)
        }
    }
}
