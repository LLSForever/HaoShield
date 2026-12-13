package com.haoshield

import android.app.Application
import com.haoshield.data.focus.ProtectedTimeDoNotDisturb
import com.haoshield.data.gong.GongAlarmScheduler
import com.haoshield.data.gong.GongRepository
import com.haoshield.data.practice.PracticeSessionController
import com.haoshield.data.service.SessionNotificationService
import com.haoshield.domain.di.ApplicationScope
import com.haoshield.domain.service.SessionManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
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

    @Inject lateinit var practiceSessionController: PracticeSessionController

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

        // The gong's next alarm, set again on every launch: a force-stop or a restore clears
        // alarms without telling the app, and opening the app is the moment to put that right.
        applicationScope.launch {
            gongRepository.seedPresets()
            gongAlarmScheduler.reschedule()
        }

        // A practice cut short by the app being stopped mustn't leave Do Not Disturb on behind it.
        practiceSessionController.recoverAfterRestart()
    }
}
