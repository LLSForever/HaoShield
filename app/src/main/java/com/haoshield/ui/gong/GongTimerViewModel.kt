package com.haoshield.ui.gong

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.audio.AmbientMusicPlayer
import com.haoshield.data.gong.GongAlarmScheduler
import com.haoshield.data.gong.GongPresence
import com.haoshield.data.gong.GongRepository
import com.haoshield.data.gong.SrtParticipationRecorder
import com.haoshield.domain.gong.GongExtraSitting
import com.haoshield.domain.gong.GongPlanner
import com.haoshield.domain.gong.GongRing
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.GongSittingProgress
import com.haoshield.domain.gong.GongStrikeMode
import com.haoshield.domain.gong.GongVibrationStrength
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GongTimerUiState(
    val loaded: Boolean = false,
    val schedules: List<GongSchedule> = emptyList(),
    /** The schedule whose shape the play button plays. */
    val chosen: GongSchedule? = null,
    /** The sitting under way, whether started by hand or by the timetable. */
    val progress: GongSittingProgress? = null,
    val playing: GongSchedule? = null,
    val nextRing: GongRing? = null,
    val ringsOnTime: Boolean = true,
    val strikeMode: GongStrikeMode = GongStrikeMode.DEFAULT,
    val vibrationStrength: GongVibrationStrength = GongVibrationStrength.DEFAULT,
    val watchAlerts: Boolean = false,
) {
    val running: Boolean get() = progress != null
}

/**
 * The gong page: one play button for a sitting now, the timetable carrying on around it, and the
 * schedules behind a menu. Opening the page while a sitting is already under way shows that
 * sitting's live clock, the same as one begun here.
 */
@HiltViewModel
class GongTimerViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: GongRepository,
    private val scheduler: GongAlarmScheduler,
    private val presence: GongPresence,
    private val srtParticipation: SrtParticipationRecorder,
    ambientMusicPlayer: AmbientMusicPlayer,
) : ViewModel() {

    init {
        // Session music would sit under the gong. Leave it quietly as this page opens.
        ambientMusicPlayer.fadeOutAndPause()
    }

    private val ringsOnTime = MutableStateFlow(scheduler.canRingOnTime())
    private val chosenId = savedState.getStateFlow<String?>(KEY_CHOSEN, null)

    /** A heartbeat for the countdown; four a second keeps the seconds honest. */
    private val clock = flow {
        while (true) {
            emit(Instant.now())
            delay(TICK_MILLIS)
        }
    }

    val uiState: StateFlow<GongTimerUiState> = combine(
        repository.observeSchedules(),
        repository.observeExtraSitting(),
        repository.observeSilencedSittings(),
        chosenId,
        ringsOnTime,
    ) { schedules, extra, silenced, chosen, onTime ->
        GongTimerSnapshot(schedules, extra, silenced, chosen, onTime)
    }.combine(clock) { snapshot, now ->
        val phoneZone = ZoneId.systemDefault()
        val progress = GongPlanner.activeProgress(
            schedules = snapshot.schedules,
            now = now,
            phoneZone = phoneZone,
            silencedSittings = snapshot.silenced,
            extra = snapshot.extra,
        )
        val playing = progress?.let { p ->
            snapshot.schedules.firstOrNull { it.id == p.sitting.scheduleId }
        }
        GongTimerUiState(
            loaded = true,
            schedules = snapshot.schedules,
            chosen = snapshot.schedules.firstOrNull { it.id == snapshot.chosen }
                ?: playing.takeIf { progress != null }
                ?: defaultChoice(snapshot.schedules),
            progress = progress,
            playing = playing.takeIf { progress != null },
            nextRing = GongPlanner.nextRings(
                schedules = snapshot.schedules,
                after = now,
                phoneZone = phoneZone,
                silencedSittings = snapshot.silenced,
                extra = snapshot.extra,
            ).firstOrNull(),
            ringsOnTime = snapshot.ringsOnTime,
        )
    }.combine(repository.observeStrikeMode()) { state, mode ->
        state.copy(strikeMode = mode)
    }.combine(repository.observeVibrationStrength()) { state, strength ->
        state.copy(vibrationStrength = strength)
    }.combine(repository.observeWatchAlerts()) { state, watch ->
        state.copy(watchAlerts = watch)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GongTimerUiState())

    fun refreshPermission() {
        ringsOnTime.value = scheduler.canRingOnTime()
        viewModelScope.launch { scheduler.reschedule() }
    }

    /** Steps the play button on to the next (or, with -1, the previous) schedule. */
    fun onChooseNext(step: Int = 1) {
        val state = uiState.value
        val list = state.schedules
        if (list.size < 2) return
        val index = list.indexOfFirst { it.id == state.chosen?.id }.coerceAtLeast(0)
        savedState[KEY_CHOSEN] = list[(index + step).mod(list.size)].id
    }

    fun onPlay() {
        val chosen = uiState.value.chosen ?: return
        viewModelScope.launch {
            repository.startExtraSitting(chosen.id)
            srtParticipation.onManualPlay()
        }
    }

    fun onPageVisible() {
        presence.pageVisible = true
        viewModelScope.launch { srtParticipation.consider() }
    }

    fun onPageHidden() {
        presence.pageVisible = false
    }

    fun onStop() {
        val sitting = uiState.value.progress?.sitting ?: return
        viewModelScope.launch { repository.stopActiveSitting(sitting) }
    }

    fun onToggle(schedule: GongSchedule, enabled: Boolean) {
        viewModelScope.launch { repository.save(schedule.copy(enabled = enabled)) }
    }

    fun onStrikeMode(mode: GongStrikeMode) {
        viewModelScope.launch { repository.setStrikeMode(mode) }
    }

    fun onVibrationStrength(strength: GongVibrationStrength) {
        viewModelScope.launch {
            repository.setVibrationStrength(strength)
            repository.previewVibration(strength)
        }
    }

    fun onWatchAlerts(enabled: Boolean) {
        viewModelScope.launch { repository.setWatchAlerts(enabled) }
    }

    private data class GongTimerSnapshot(
        val schedules: List<GongSchedule>,
        val extra: GongExtraSitting?,
        val silenced: Set<String>,
        val chosen: String?,
        val ringsOnTime: Boolean,
    )

    private companion object {
        const val KEY_CHOSEN = "chosen"
        const val TICK_MILLIS = 250L

        /** The first schedule with parts to sit through, else the first of any kind. */
        fun defaultChoice(schedules: List<GongSchedule>): GongSchedule? =
            schedules.firstOrNull { it.segments.isNotEmpty() } ?: schedules.firstOrNull()
    }
}
