package com.haoshield.ui.practice

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.Player
import com.haoshield.data.audio.AmbientMusicPlayer
import com.haoshield.data.practice.PhoneQuiet
import com.haoshield.data.practice.PracticePlayer
import com.haoshield.data.practice.PracticeSessionController
import com.haoshield.data.practice.PracticeSessionState
import com.haoshield.domain.practice.PracticeProgress
import com.haoshield.domain.service.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PracticePlayback(
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val progress: PracticeProgress? = null,
)

/** The practice under way: what is playing, how far along, and the controls. */
@HiltViewModel
class PracticeSessionViewModel @Inject constructor(
    private val controller: PracticeSessionController,
    private val practicePlayer: PracticePlayer,
    private val phoneQuiet: PhoneQuiet,
    sessionManager: SessionManager,
    ambientMusicPlayer: AmbientMusicPlayer,
) : ViewModel() {

    val state: StateFlow<PracticeSessionState?> = controller.state

    val protectedTimeRunning: StateFlow<Boolean> = sessionManager.observeSessionState()
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _playback = MutableStateFlow(PracticePlayback())
    val playback: StateFlow<PracticePlayback> = _playback.asStateFlow()

    private val _hasQuietAccess = MutableStateFlow(phoneQuiet.hasAccess())
    val hasQuietAccess: StateFlow<Boolean> = _hasQuietAccess.asStateFlow()

    init {
        // Opening the sitting itself should hush session music even if the list was skipped.
        ambientMusicPlayer.fadeOutAndPause()
        // The player lives on the main thread; reading it twice a second is enough for a clock
        // that shows minutes, and stops with the screen.
        viewModelScope.launch {
            while (isActive) {
                read()
                delay(500)
            }
        }
    }

    fun refreshQuietAccess() {
        _hasQuietAccess.value = phoneQuiet.hasAccess()
    }

    fun quietAccessIntent(): Intent = phoneQuiet.accessSettingsIntent()

    fun playOrPause() {
        val player = practicePlayer.player
        if (player.isPlaying) player.pause() else player.play()
        read()
    }

    fun previous() {
        val player = practicePlayer.player
        // Early in a step, go back a step; later, back to its start, as music players do.
        if (player.currentPosition > 5_000 || !player.hasPreviousMediaItem()) {
            player.seekTo(0)
        } else {
            player.seekToPreviousMediaItem()
        }
        read()
    }

    fun next() {
        val player = practicePlayer.player
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
        read()
    }

    fun end() {
        viewModelScope.launch { controller.end() }
    }

    override fun onCleared() {
        // Leaving the finished screen forgets the practice; leaving mid-practice changes nothing.
        controller.dismiss()
    }

    private fun read() {
        val routine = controller.state.value?.routine ?: return
        val player = practicePlayer.player
        val lengths = routine.steps.indices.map { index ->
            if (index == player.currentMediaItemIndex) {
                player.duration.takeIf { it != C.TIME_UNSET && it > 0 }
            } else {
                null
            }
        }
        _playback.value = PracticePlayback(
            isPlaying = player.isPlaying,
            isLoading = player.playbackState == Player.STATE_BUFFERING,
            progress = PracticeProgress.of(
                routine = routine,
                stepIndex = player.currentMediaItemIndex,
                positionMillis = player.currentPosition,
                knownLengths = lengths,
            ),
        )
    }
}
