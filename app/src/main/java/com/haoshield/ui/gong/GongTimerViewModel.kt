package com.haoshield.ui.gong

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.audio.AmbientMusicPlayer
import com.haoshield.data.gong.GongAlarmScheduler
import com.haoshield.data.gong.GongRepository
import com.haoshield.domain.repository.DayActivityStore
import com.haoshield.domain.service.Clock
import com.haoshield.domain.gong.GongPlanner
import com.haoshield.domain.gong.GongRing
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.GongSittingProgress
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
    /** The sitting started by hand, while it runs. */
    val progress: GongSittingProgress? = null,
    val playing: GongSchedule? = null,
    val nextRing: GongRing? = null,
    val ringsOnTime: Boolean = true,
) {
    val running: Boolean get() = progress != null
}

/**
 * The gong page: one play button for a sitting now, the timetable carrying on around it, and the
 * schedules behind a menu.
 */
@HiltViewModel
class GongTimerViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: GongRepository,
    private val scheduler: GongAlarmScheduler,
    private val dayActivity: DayActivityStore,
    private val sessionClock: Clock,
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
        chosenId,
        ringsOnTime,
        clock,
    ) { schedules, extra, chosen, onTime, now ->
        val playing = extra?.let { e -> schedules.firstOrNull { it.id == e.scheduleId } }
        val progress = if (extra != null && playing != null) {
            GongPlanner.extraProgress(extra, playing, now)
        } else {
            null
        }
        GongTimerUiState(
            loaded = true,
            schedules = schedules,
            chosen = schedules.firstOrNull { it.id == chosen }
                ?: playing.takeIf { progress != null }
                ?: defaultChoice(schedules),
            progress = progress,
            playing = playing.takeIf { progress != null },
            nextRing = GongPlanner.nextRings(
                schedules = schedules,
                after = now,
                phoneZone = ZoneId.systemDefault(),
            ).firstOrNull(),
            ringsOnTime = onTime,
        )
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
            dayActivity.addGong(sessionClock.nowMillis())
        }
    }

    fun onStop() {
        viewModelScope.launch { repository.stopExtraSitting() }
    }

    fun onToggle(schedule: GongSchedule, enabled: Boolean) {
        viewModelScope.launch { repository.save(schedule.copy(enabled = enabled)) }
    }

    private companion object {
        const val KEY_CHOSEN = "chosen"
        const val TICK_MILLIS = 250L

        /** The first schedule with parts to sit through, else the first of any kind. */
        fun defaultChoice(schedules: List<GongSchedule>): GongSchedule? =
            schedules.firstOrNull { it.segments.isNotEmpty() } ?: schedules.firstOrNull()
    }
}

