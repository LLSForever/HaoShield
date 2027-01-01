package com.haoshield.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.gong.GongRepository
import com.haoshield.data.permission.ShieldPermissions
import com.haoshield.data.practice.PracticeSessionController
import com.haoshield.domain.gong.GongPlanner
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.haoshield.domain.model.BlockingMode
import com.haoshield.domain.model.ScanMode
import com.haoshield.domain.model.SessionMode
import com.haoshield.domain.model.ShieldTokenKind
import com.haoshield.domain.model.WayIn
import com.haoshield.domain.repository.SettingsRepository
import com.haoshield.domain.service.SessionManager
import com.haoshield.domain.service.ShieldTokenStore
import com.haoshield.domain.usecase.StartSessionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HomePhase { Idle, AwaitingShield, Active }

data class HomeUiState(
    val phase: HomePhase = HomePhase.Idle,
    val mode: BlockingMode = BlockingMode.SOFTWARE,
    val hasNfcToken: Boolean = false,
    val hasQrToken: Boolean = false,
    val elapsedMinutes: Long = 0,
    val isStarting: Boolean = false,
    val errorMessage: String? = null,
    val sessionIntention: String? = null,
) {
    val hasAnyToken: Boolean get() = hasNfcToken || hasQrToken
}

sealed interface HomeEvent {
    data object NavigateToProtected : HomeEvent
    data object NavigateToSetup : HomeEvent
    data object NavigateToGuide : HomeEvent
    data class NavigateToScanner(val mode: ScanMode) : HomeEvent
}

/**
 * Something the practice path started that the quiet path can no longer see, and so must still
 * be able to stop. One line, and a way to end it. Schedules that are off need no door.
 */
sealed interface StillGoing {
    val sentence: String
    val action: String

    data object Practice : StillGoing {
        override val sentence = "A practice is still going."
        override val action = "End"
    }

    data object Gong : StillGoing {
        override val sentence = "A gong is still going."
        override val action = "End"
    }
}

private data class LocalHomeState(
    val awaiting: Boolean = false,
    val isStarting: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val startSessionUseCase: StartSessionUseCase,
    private val shieldPermissions: ShieldPermissions,
    private val settingsRepository: SettingsRepository,
    private val sessionManager: SessionManager,
    shieldTokenStore: ShieldTokenStore,
    private val startRequests: ProtectedTimeStartRequests,
    private val practiceSessionController: PracticeSessionController,
    private val gongRepository: GongRepository,
) : ViewModel() {

    private val local = MutableStateFlow(LocalHomeState())

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val stateSource = combine(
        settingsRepository.observeBlockingMode(),
        sessionManager.observeSessionState(),
        shieldTokenStore.observeRegisteredTokens(),
        local,
    ) { mode, session, tokens, localState ->
        // A live session wins over any awaiting-shield prompt.
        if (session != null && localState.awaiting) {
            local.update { it.copy(awaiting = false) }
        }
        HomeUiState(
            phase = when {
                session != null -> HomePhase.Active
                localState.awaiting -> HomePhase.AwaitingShield
                else -> HomePhase.Idle
            },
            mode = mode,
            hasNfcToken = tokens.any { it.kind == ShieldTokenKind.NFC },
            hasQrToken = tokens.any { it.kind == ShieldTokenKind.QR },
            elapsedMinutes = (session?.elapsedMillis ?: 0L) / 60_000L,
            isStarting = localState.isStarting,
            errorMessage = localState.errorMessage,
            sessionIntention = session?.session?.intention,
        )
    }

    /** Read and Practise. Existing installs resolve to the practice path until they choose otherwise. */
    val showsPractice: StateFlow<Boolean> = combine(
        settingsRepository.observeWayIn(),
        settingsRepository.observeHasSeenIntro(),
    ) { stored, seen ->
        WayIn.resolve(stored, seen)?.opensPractice == true
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** Next gong, only on the practice path and only when a schedule is actually on. */
    val nextGongLabel: StateFlow<String?> = combine(
        showsPractice,
        gongRepository.observeSchedules(),
        gongRepository.observeSilencedSittings(),
        gongRepository.observeExtraSitting(),
    ) { practice, schedules, silenced, extra ->
        if (!practice) return@combine null
        if (schedules.none { it.enabled } && extra == null) return@combine null
        val next = GongPlanner.nextRings(
            schedules = schedules,
            after = Instant.now(),
            phoneZone = ZoneId.systemDefault(),
            silencedSittings = silenced,
            extra = extra,
        ).firstOrNull() ?: return@combine null
        DateTimeFormatter.ofPattern("HH:mm").format(next.at.atZone(ZoneId.systemDefault()))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val stillGoing: StateFlow<List<StillGoing>> = combine(
        showsPractice,
        practiceSessionController.state,
        gongRepository.observeSchedules(),
        gongRepository.observeExtraSitting(),
    ) { practice, session, schedules, extra ->
        if (practice) {
            emptyList()
        } else {
            buildList {
                if (session != null && !session.finished) add(StillGoing.Practice)
                if (extra != null || schedules.any { it.enabled }) add(StillGoing.Gong)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val uiState: StateFlow<HomeUiState> = stateSource.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        // The accessibility button, set to begin protected time, asks for exactly what a tap on
        // the glyph does.
        viewModelScope.launch {
            startRequests.isPending.filter { it }.collect {
                if (startRequests.consume()) beginFromOutside()
            }
        }
    }

    /** Silences a practice or a gong that would otherwise keep going with no screen left to stop it. */
    fun endStillGoing(item: StillGoing) {
        viewModelScope.launch {
            when (item) {
                StillGoing.Practice -> practiceSessionController.end()
                StillGoing.Gong -> {
                    gongRepository.stopExtraSitting()
                    gongRepository.observeSchedules().first()
                        .filter { it.enabled }
                        .forEach { gongRepository.save(it.copy(enabled = false)) }
                }
            }
        }
    }

    fun onGlyphClick() {
        beginFrom(uiState.value)
    }

    /**
     * A start that didn't come from this screen. [uiState] may still hold its placeholder (Software
     * Mode, no session) when the app has only just opened, which would start the wrong kind of
     * session, so read the real state first — after any persisted session has been restored, so a
     * running one is returned to rather than started over.
     */
    private suspend fun beginFromOutside() {
        sessionManager.awaitRestored()
        beginFrom(stateSource.first())
    }

    private fun beginFrom(state: HomeUiState) {
        when {
            state.phase == HomePhase.Active -> emit(HomeEvent.NavigateToProtected)
            state.mode == BlockingMode.SOFTWARE -> startSoftwareSession()
            else -> beginShieldFlow(state)
        }
    }

    private fun beginShieldFlow(state: HomeUiState) {
        when {
            // No Shield registered yet — send the user to make and register one, never dead-end.
            !state.hasAnyToken -> emit(HomeEvent.NavigateToGuide)
            !shieldPermissions.isReady() -> emit(HomeEvent.NavigateToSetup)
            // A printed Shield has nothing to hold against the phone, so the tap opens the camera
            // directly rather than a waiting screen that has to offer a second way in.
            !state.hasNfcToken -> emit(HomeEvent.NavigateToScanner(ScanMode.SESSION))
            // NFC reader is already armed by MainActivity; just show the prompt and wait for a tap.
            else -> local.update { it.copy(awaiting = true, errorMessage = null) }
        }
    }

    private fun startSoftwareSession() {
        if (local.value.isStarting) return
        if (!shieldPermissions.isReady()) {
            emit(HomeEvent.NavigateToSetup)
            return
        }
        viewModelScope.launch {
            local.update { it.copy(isStarting = true, errorMessage = null) }
            runCatching { startSessionUseCase(SessionMode.SOFTWARE) }.fold(
                onSuccess = {
                    local.update { it.copy(isStarting = false) }
                    _events.send(HomeEvent.NavigateToProtected)
                },
                onFailure = { error ->
                    local.update {
                        it.copy(
                            isStarting = false,
                            errorMessage = error.message ?: "Unable to start session.",
                        )
                    }
                },
            )
        }
    }

    /** User wants to end the "hold your Shield" prompt without tapping. */
    fun onCancelAwaiting() {
        local.update { it.copy(awaiting = false) }
    }

    /** In AwaitingShield, the user chooses to scan a printed Shield instead of tapping an NFC tag. */
    fun onScanPrintedShield() {
        emit(HomeEvent.NavigateToScanner(ScanMode.SESSION))
    }

    private fun emit(event: HomeEvent) {
        viewModelScope.launch { _events.send(event) }
    }
}
