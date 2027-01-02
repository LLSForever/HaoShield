package com.haoshield

import android.app.Application
import com.haoshield.data.devnotes.DevNotesRepository
import com.haoshield.data.focus.ProtectedTimeDoNotDisturb
import com.haoshield.data.gong.GongAlarmScheduler
import com.haoshield.data.gong.GongPresence
import com.haoshield.data.gong.GongRepository
import com.haoshield.data.gong.SrtParticipationRecorder
import com.haoshield.data.practice.PracticeSessionController
import com.haoshield.data.service.SessionNotificationService
import com.haoshield.domain.di.ApplicationScope
import com.haoshield.domain.model.WayIn
import com.haoshield.domain.repository.DayActivityStore
import com.haoshield.domain.repository.SettingsRepository
import com.haoshield.domain.service.Clock
import com.haoshield.domain.service.SessionManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@HiltAndroidApp
class HaoShieldApplication : Application() {

    @Inject lateinit var sessionManager: SessionManager

    @Inject @ApplicationScope lateinit var applicationScope: CoroutineScope

    @Inject lateinit var doNotDisturb: ProtectedTimeDoNotDisturb

    @Inject lateinit var gongRepository: GongRepository

    @Inject lateinit var gongAlarmScheduler: GongAlarmScheduler

    @Inject lateinit var srtParticipation: SrtParticipationRecorder

    @Inject lateinit var gongPresence: GongPresence

    @Inject lateinit var settingsRepository: SettingsRepository

    @Inject lateinit var practiceSessionController: PracticeSessionController

    @Inject lateinit var dayActivityStore: DayActivityStore

    @Inject lateinit var clock: Clock

    @Inject lateinit var devNotesRepository: DevNotesRepository

    override fun onCreate() {
        super.onCreate()

        // The session notification's lifetime is the session's. Owned here rather than by any one
        // screen, because a session can start or end from a shield tap on any screen at all.
        sessionManager.observeSessionState()
            .map { it != null }
            .distinctUntilChanged()
            .onEach { active ->
                if (active) {
                    SessionNotificationService.start(this)
                } else {
                    SessionNotificationService.stop(this)
                }
            }
            .launchIn(applicationScope)

        // Do Not Disturb, when chosen in Settings, follows the session the same way.
        doNotDisturb.start(applicationScope)

        // Protected time belongs on the day's card once the sitting ends.
        applicationScope.launch {
            var startedAt: Long? = null
            sessionManager.observeSessionState().collect { state ->
                if (state != null) {
                    startedAt = state.session.startedAtEpochMillis
                    // Protected time that begins inside an SRT grace window counts that sitting.
                    srtParticipation.consider(
                        gongPageForeground = gongPresence.pageVisible,
                        appResumed = gongPresence.appResumed,
                    )
                } else {
                    val began = startedAt
                    startedAt = null
                    if (began != null) {
                        val ended = clock.nowMillis()
                        dayActivityStore.addProtected((ended - began).coerceAtLeast(0L), ended)
                    }
                }
            }
        }

        // The gong's next alarm, set again on every launch: a force-stop or a restore clears
        // alarms without telling the app, and opening the app is the moment to put that right.
        // The first-run preset waits until the practice path is actually chosen.
        applicationScope.launch {
            val seen = settingsRepository.observeHasSeenIntro().first()
            val way = WayIn.resolve(settingsRepository.observeWayIn().first(), seen)
            if (way?.opensPractice == true) gongRepository.seedPresets()
            gongAlarmScheduler.reschedule()
        }

        // A practice cut short by the app being stopped mustn't leave Do Not Disturb on behind it.
        practiceSessionController.recoverAfterRestart()

        // Dev notes stay idle unless this phone has unlocked them. Queued notes wait for a
        // connection and go out when it returns; nothing is posted for an ordinary install.
        applicationScope.launch { devNotesRepository.start() }
        devNotesRepository.observeOnline()
            .onEach { online -> if (online) devNotesRepository.flushQueued() }
            .launchIn(applicationScope)
    }
}
