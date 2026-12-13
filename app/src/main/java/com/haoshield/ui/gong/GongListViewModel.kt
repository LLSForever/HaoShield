package com.haoshield.ui.gong

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.gong.GongAlarmScheduler
import com.haoshield.data.gong.GongRepository
import com.haoshield.domain.gong.GongPlanner
import com.haoshield.domain.gong.GongPreset
import com.haoshield.domain.gong.GongPresets
import com.haoshield.domain.gong.GongRing
import com.haoshield.domain.gong.GongSchedule
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GongListUiState(
    val loaded: Boolean = false,
    val schedules: List<GongSchedule> = emptyList(),
    val nextRing: GongRing? = null,
    /** False when Android may hold a gong back by minutes, until exact timing is allowed. */
    val ringsOnTime: Boolean = true,
    val presets: List<GongPreset> = GongPresets.all,
)

@HiltViewModel
class GongListViewModel @Inject constructor(
    private val repository: GongRepository,
    private val scheduler: GongAlarmScheduler,
) : ViewModel() {

    private val ringsOnTime = MutableStateFlow(scheduler.canRingOnTime())

    private val _openSchedule = MutableSharedFlow<String>(extraBufferCapacity = 1)
    /** A schedule just made, to open straight away in the editor. */
    val openSchedule: SharedFlow<String> = _openSchedule

    val uiState: StateFlow<GongListUiState> = combine(
        repository.observeSchedules(),
        ringsOnTime,
    ) { schedules, onTime ->
        GongListUiState(
            loaded = true,
            schedules = schedules,
            nextRing = GongPlanner.nextRings(schedules, Instant.now(), ZoneId.systemDefault())
                .firstOrNull(),
            ringsOnTime = onTime,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GongListUiState())

    /** Called on return to the screen, after a trip to Android's settings for the permission. */
    fun refreshPermission() {
        ringsOnTime.value = scheduler.canRingOnTime()
        viewModelScope.launch { scheduler.reschedule() }
    }

    fun onToggle(schedule: GongSchedule, enabled: Boolean) {
        viewModelScope.launch { repository.save(schedule.copy(enabled = enabled)) }
    }

    fun onAddPreset(presetId: String) {
        viewModelScope.launch { repository.addPreset(presetId)?.let { _openSchedule.tryEmit(it) } }
    }

    fun onAddBlank() {
        viewModelScope.launch { _openSchedule.tryEmit(repository.addBlank()) }
    }
}
