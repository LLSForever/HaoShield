package com.haoshield.data.practice

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.haoshield.data.audio.AmbientMusicPlayer
import com.haoshield.data.permission.ShieldPermissions
import com.haoshield.domain.di.ApplicationScope
import com.haoshield.domain.encouragement.EncouragementStore
import com.haoshield.domain.repository.DayActivityStore
import com.haoshield.domain.model.BlockingMode
import com.haoshield.domain.model.SessionMode
import com.haoshield.domain.practice.PracticeCompletion
import com.haoshield.domain.practice.PracticeRoutine
import com.haoshield.domain.practice.PracticeRunCounter
import com.haoshield.domain.repository.SettingsRepository
import com.haoshield.domain.service.Clock
import com.haoshield.domain.service.SessionManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Why protected time isn't running alongside a practice that asked for it. */
enum class ProtectedTimeNote {
    /** The blocking permissions aren't granted yet, so a session would block nothing. */
    NEEDS_PERMISSIONS,

    /** In Shield mode protected time begins with the Shield, never by itself. */
    NEEDS_SHIELD,
}

data class PracticeSessionState(
    val routine: PracticeRoutine,
    /** This practice began the protected time now running. */
    val beganProtectedTime: Boolean,
    val protectedTimeNote: ProtectedTimeNote? = null,
    /** This practice turned Do Not Disturb on. */
    val quietened: Boolean,
    val finished: Boolean = false,
    val error: String? = null,
)

/**
 * Begins and ends a practice, and keeps what goes with it in step: protected time, Do Not Disturb,
 * the ambient sound, and the player.
 *
 * Protected time a practice begins is left running when the practice ends: the room it makes is
 * the person's, and ending it is their gesture, made the usual way. Do Not Disturb, though, is put
 * back the moment the practice ends, however it ends.
 */
@Singleton
class PracticeSessionController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val practicePlayer: PracticePlayer,
    private val sessionManager: SessionManager,
    private val settingsRepository: SettingsRepository,
    private val shieldPermissions: ShieldPermissions,
    private val phoneQuiet: PhoneQuiet,
    private val ambientMusicPlayer: AmbientMusicPlayer,
    private val encouragement: EncouragementStore,
    private val dayActivity: DayActivityStore,
    private val clock: Clock,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<PracticeSessionState?>(null)
    val state: StateFlow<PracticeSessionState?> = _state.asStateFlow()

    private var listening = false
    private val runCounter = PracticeRunCounter()
    private var stepIndex = 0

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                countCompletedStep(practicePlayer.player.currentMediaItemIndex)
                finish()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (PracticeCompletion.countsNaturalEnd(reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)) {
                countCompletedStep(stepIndex)
            }
            stepIndex = practicePlayer.player.currentMediaItemIndex.coerceAtLeast(0)
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it?.copy(
                    error = "This step couldn't be played. Check the connection, or save the " +
                        "practice to this phone while you're online.",
                )
            }
        }
    }

    suspend fun begin(routine: PracticeRoutine) {
        if (routine.steps.isEmpty()) return
        // A practice already under way gives way to the new one, and puts the phone back first.
        if (_state.value != null) end()

        var began = false
        var note: ProtectedTimeNote? = null
        if (routine.protectTime && sessionManager.getActiveSession() == null) {
            when {
                settingsRepository.observeBlockingMode().first() == BlockingMode.SHIELD ->
                    note = ProtectedTimeNote.NEEDS_SHIELD
                !shieldPermissions.isReady() -> note = ProtectedTimeNote.NEEDS_PERMISSIONS
                else -> runCatching {
                    sessionManager.startSession(SessionMode.SOFTWARE)
                    sessionManager.setSessionIntention(routine.name)
                }.onSuccess { began = true }
            }
        }
        val quietened = routine.quietPhone && phoneQuiet.quieten()

        _state.value = PracticeSessionState(
            routine = routine,
            beganProtectedTime = began,
            protectedTimeNote = note,
            quietened = quietened,
        )

        withContext(Dispatchers.Main) {
            // The ambient bed and the practice's own sound shouldn't play over each other, nor
            // should the protected screen start the bed again when it opens.
            sessionManager.getActiveSession()?.let { ambientMusicPlayer.skipSessionStart(it.id) }
            ambientMusicPlayer.pause()
            val player = practicePlayer.player
            if (!listening) {
                player.addListener(listener)
                listening = true
            }
            runCounter.start()
            stepIndex = 0
            practicePlayer.load(routine)
            player.play()
        }
        PracticePlayerService.start(context)
        // Encouragement still notes that a sitting was begun. The day's Practice count waits
        // until a step reaches its natural end.
        encouragement.addSitting(clock.nowMillis())
    }

    /** Counts one finished step, once, at the moment it ends. */
    private fun countCompletedStep(index: Int) {
        if (_state.value == null || _state.value?.finished == true) return
        if (!runCounter.markCompleted(index)) return
        val at = clock.nowMillis()
        scope.launch { dayActivity.addPractice(at) }
    }

    /** Ends the practice now, from the screen or the lock screen. */
    suspend fun end() {
        withContext(Dispatchers.Main) {
            practicePlayer.player.stop()
            practicePlayer.player.clearMediaItems()
        }
        PracticePlayerService.stop(context)
        phoneQuiet.restore()
        runCounter.start()
        _state.value = null
    }

    /** Forgets a finished practice once its last screen has been left. */
    fun dismiss() {
        if (_state.value?.finished == true) _state.value = null
    }

    /**
     * After the app was stopped mid-practice, nothing is playing; if Do Not Disturb was left on
     * by that practice, put it back.
     */
    fun recoverAfterRestart() {
        scope.launch { if (_state.value == null) phoneQuiet.restore() }
    }

    private fun finish() {
        scope.launch {
            phoneQuiet.restore()
            PracticePlayerService.stop(context)
            _state.update { it?.copy(finished = true, quietened = false) }
        }
    }
}
