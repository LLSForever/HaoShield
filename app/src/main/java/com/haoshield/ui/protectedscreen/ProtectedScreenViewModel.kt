package com.haoshield.ui.protectedscreen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.audio.AmbientMusicPlayer
import com.haoshield.domain.model.SessionEndMethod
import com.haoshield.domain.model.SessionEndResult
import com.haoshield.domain.model.ShieldTokenKind
import com.haoshield.domain.model.WayIn
import com.haoshield.domain.reader.ReadingIntention
import com.haoshield.domain.repository.SettingsRepository
import com.haoshield.domain.service.SessionManager
import com.haoshield.domain.service.ShieldTokenStore
import com.haoshield.domain.usecase.EndSessionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ProtectedScreenViewModel @Inject constructor(
    private val sessionManager: SessionManager,
    private val endSessionUseCase: EndSessionUseCase,
    private val ambientMusicPlayer: AmbientMusicPlayer,
    private val shieldTokenStore: ShieldTokenStore,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProtectedScreenUiState())
    val uiState: StateFlow<ProtectedScreenUiState> = _uiState.asStateFlow()

    private val _events = Channel<ProtectedScreenEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var countdownJob: Job? = null

    init {
        applySessionDefaults()
        observeSession()
        observeQrToken()
    }

    private fun applySessionDefaults() {
        viewModelScope.launch {
            // Start ambient sound automatically if the user has it on by default, but only once a
            // session: this screen is rebuilt when a blocked app sends you back, and a sound you
            // paused should stay paused.
            val session = sessionManager.getActiveSession()
            if (session != null && settingsRepository.observeAmbientSoundEnabled().first()) {
                ambientMusicPlayer.playAtSessionStart(session.id)
            }
            _uiState.update { it.copy(isAmbientMusicPlaying = ambientMusicPlayer.isPlaying()) }
        }
        viewModelScope.launch {
            ambientMusicPlayer.playing.collect { playing ->
                _uiState.update { it.copy(isAmbientMusicPlaying = playing) }
            }
        }
        viewModelScope.launch {
            combine(
                settingsRepository.observeWayIn(),
                settingsRepository.observeHasSeenIntro(),
            ) { stored, seen ->
                WayIn.resolve(stored, seen)?.opensPractice == true
            }.collect { shows ->
                _uiState.update { it.copy(showsPracticeTools = shows) }
            }
        }
    }

    fun onToggleAmbientMusic() {
        if (ambientMusicPlayer.isPlaying()) {
            ambientMusicPlayer.pause()
        } else {
            ambientMusicPlayer.play()
        }
    }

    fun onIntentionDraftChange(text: String) {
        if (text.length > INTENTION_MAX_LENGTH) return
        _uiState.update { it.copy(intentionDraft = text) }
    }

    /** Sets the intention. Blank words set nothing, and the swipe stays open for later. */
    fun onSubmitIntention() {
        val draft = _uiState.value.intentionDraft.trim()
        if (draft.isBlank()) return
        viewModelScope.launch {
            sessionManager.setSessionIntention(draft)
            _uiState.update { it.copy(canSetIntention = false) }
            // Time set aside for reading opens the books, and only on the practice path.
            // The quiet path and the learn-more path have no reader to open.
            val way = WayIn.resolve(
                settingsRepository.observeWayIn().first(),
                settingsRepository.observeHasSeenIntro().first(),
            )
            if (way?.opensPractice == true && ReadingIntention.matches(draft)) {
                _events.send(ProtectedScreenEvent.OpenReader)
            }
        }
    }

    /** The sound may have been paused or played from the reader; show it as it is. */
    fun onResume() {
        _uiState.update { it.copy(isAmbientMusicPlaying = ambientMusicPlayer.isPlaying()) }
    }

    fun onEndSessionClick() {
        if (_uiState.value.isEndingSession) return

        viewModelScope.launch {
            _uiState.update { it.copy(isEndingSession = true, endSessionHint = null) }

            when (val result = endSessionUseCase(SessionEndMethod.IN_APP)) {
                // Navigation is driven by observeSession() reacting to the session going null, so
                // both in-app and scan ends flow to the reflection screen through one path.
                is SessionEndResult.Ended -> Unit
                is SessionEndResult.RequiresShieldScan -> {
                    _uiState.update {
                        it.copy(
                            isEndingSession = false,
                            endSessionHint = result.message,
                        )
                    }
                }
                is SessionEndResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            isEndingSession = false,
                            endSessionHint = result.reason,
                        )
                    }
                }
            }
        }
    }

    fun onRequestEmergencyExit() {
        _uiState.update {
            it.copy(
                emergencyStep = EmergencyExitStep.WRITING_NOTE,
                emergencyNote = "",
                endSessionHint = null,
            )
        }
    }

    fun onEmergencyNoteChange(note: String) {
        if (note.length > EMERGENCY_NOTE_MAX_LENGTH) return
        _uiState.update { it.copy(emergencyNote = note) }
    }

    fun onCancelEmergencyExit() {
        countdownJob?.cancel()
        countdownJob = null
        _uiState.update {
            it.copy(
                emergencyStep = null,
                emergencyNote = "",
                emergencyCountdownSeconds = 0,
            )
        }
    }

    fun onStartEmergencyCountdown() {
        val note = _uiState.value.emergencyNote
        if (note.isBlank() || countdownJob?.isActive == true) return

        _uiState.update {
            it.copy(
                emergencyStep = EmergencyExitStep.COUNTDOWN,
                emergencyCountdownSeconds = EMERGENCY_COUNTDOWN_SECONDS,
            )
        }

        countdownJob = viewModelScope.launch {
            var remaining = EMERGENCY_COUNTDOWN_SECONDS
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                _uiState.update { it.copy(emergencyCountdownSeconds = remaining) }
            }

            when (val result = sessionManager.endShieldSessionByEmergency(note)) {
                // observeSession() navigates Home (no reflection — the note is the reflection).
                is SessionEndResult.Ended -> {
                    _uiState.update {
                        it.copy(emergencyStep = null, emergencyNote = "", emergencyCountdownSeconds = 0)
                    }
                }
                is SessionEndResult.RequiresShieldScan -> {
                    _uiState.update {
                        it.copy(
                            emergencyStep = null,
                            emergencyCountdownSeconds = 0,
                            endSessionHint = result.message,
                        )
                    }
                }
                is SessionEndResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            emergencyStep = null,
                            emergencyCountdownSeconds = 0,
                            endSessionHint = result.reason,
                        )
                    }
                }
            }
        }
    }

    // Deliberately no onCleared() pausing the ambient bed. The session owns the sound now, not
    // this screen: the foreground service lives exactly as long as the session and stops it at
    // the end. Pausing here meant that returning from the notification — which pops and rebuilds
    // back-stack entries — tore down a Protected entry and silenced the sound on the way in.

    /** Which Shields are registered decides how the session says it ends. */
    private fun observeQrToken() {
        viewModelScope.launch {
            shieldTokenStore.observeRegisteredTokens().collect { tokens ->
                _uiState.update {
                    it.copy(
                        hasQrToken = tokens.any { token -> token.kind == ShieldTokenKind.QR },
                        hasNfcToken = tokens.any { token -> token.kind == ShieldTokenKind.NFC },
                    )
                }
            }
        }
    }

    private fun observeSession() {
        viewModelScope.launch {
            sessionManager.observeSessionState().collect { sessionState ->
                if (sessionState == null) {
                    stopAmbientMusic()
                    // A normal end leaves a reflection summary; an emergency exit doesn't.
                    val event = if (sessionManager.getLastEndedSession() != null) {
                        ProtectedScreenEvent.NavigateToReflection
                    } else {
                        ProtectedScreenEvent.NavigateHome
                    }
                    _events.send(event)
                    return@collect
                }

                val intention = sessionState.session.intention
                _uiState.update {
                    it.copy(
                        formattedElapsedTime = ProtectedTimeFormatter.format(sessionState.elapsedMillis),
                        sessionMode = sessionState.session.mode,
                        isSessionActive = true,
                        isEndingSession = false,
                        intention = intention,
                        // Nothing asks: the field waits behind a swipe up for as long as no
                        // intention is set. The time is the person's own.
                        canSetIntention = intention == null,
                    )
                }
            }
        }
    }

    private fun stopAmbientMusic() {
        ambientMusicPlayer.pause()
        _uiState.update { it.copy(isAmbientMusicPlaying = false) }
    }

    private companion object {
        const val EMERGENCY_COUNTDOWN_SECONDS = 60
        const val EMERGENCY_NOTE_MAX_LENGTH = 240
        const val INTENTION_MAX_LENGTH = 120
    }
}

sealed interface ProtectedScreenEvent {
    data object NavigateHome : ProtectedScreenEvent
    data object NavigateToReflection : ProtectedScreenEvent
    data object OpenReader : ProtectedScreenEvent
}