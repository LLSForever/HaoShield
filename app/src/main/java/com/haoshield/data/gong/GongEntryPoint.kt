package com.haoshield.data.gong

import com.haoshield.domain.di.ApplicationScope
import com.haoshield.domain.gong.GongScheduleStore
import com.haoshield.domain.service.SessionManager
import com.haoshield.domain.gong.GongStrikeModeStore
import com.haoshield.domain.gong.GongVibrationStrengthStore
import com.haoshield.domain.gong.GongWatchAlertsStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope

/**
 * How the alarm receiver and the player service reach the app's singletons. Both are woken by the
 * system, often with no screen open, so they ask the application component directly rather than
 * being injected.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface GongEntryPoint {
    fun store(): GongScheduleStore

    fun scheduler(): GongAlarmScheduler

    fun player(): GongSoundPlayer

    fun strikeModeStore(): GongStrikeModeStore

    fun vibrationStrengthStore(): GongVibrationStrengthStore

    fun watchAlertsStore(): GongWatchAlertsStore

    fun vibrator(): GongStrikeVibrator

    fun sessionManager(): SessionManager

    fun srtParticipation(): SrtParticipationRecorder

    @ApplicationScope
    fun scope(): CoroutineScope
}
