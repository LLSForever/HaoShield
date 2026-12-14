package com.haoshield.ui.gong

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.gong.GongRepository
import com.haoshield.data.gong.GongSoundPlayer
import com.haoshield.domain.di.ApplicationScope
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.GongSegment
import com.haoshield.domain.gong.GongSound
import com.haoshield.domain.gong.GongTime
import com.haoshield.domain.gong.GongTimeBasis
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GongEditorUiState(
    val loaded: Boolean = false,
    /** Null once loaded means the schedule no longer exists. */
    val schedule: GongSchedule? = null,
)

/**
 * Edits one schedule. Changes are kept in a draft and saved a moment after the last one, so
 * typing a name doesn't set the alarm again on every letter; whatever is left is saved on leaving.
 */
@HiltViewModel
class GongEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: GongRepository,
    private val player: GongSoundPlayer,
    @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    private val scheduleId: String = checkNotNull(savedStateHandle[ARG_SCHEDULE_ID])

    private val _uiState = MutableStateFlow(GongEditorUiState())
    val uiState: StateFlow<GongEditorUiState> = _uiState.asStateFlow()

    private val _closed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Fires after a delete, so the screen can step back to the list. */
    val closed: SharedFlow<Unit> = _closed

    private var pendingSave: Job? = null
    private var dirty = false
    private var editVersion = 0
    private var deleted = false

    init {
        viewModelScope.launch {
            _uiState.value = GongEditorUiState(loaded = true, schedule = repository.schedule(scheduleId))
        }
    }

    private fun update(transform: (GongSchedule) -> GongSchedule) {
        val current = _uiState.value.schedule ?: return
        _uiState.value = _uiState.value.copy(schedule = transform(current))
        dirty = true
        editVersion++
        pendingSave?.cancel()
        pendingSave = viewModelScope.launch {
            delay(SAVE_DELAY_MILLIS)
            saveNow()
        }
    }

    private suspend fun saveNow() {
        val draft = _uiState.value.schedule ?: return
        if (!dirty || deleted) return
        val version = editVersion
        repository.save(draft)
        // Only clean if nothing changed while saving; a cancelled save leaves it dirty for onCleared.
        if (version == editVersion) dirty = false
    }

    fun onName(name: String) = update { it.copy(name = name.take(GongSchedule.MAX_NAME_LENGTH)) }

    fun onEnabled(enabled: Boolean) = update { it.copy(enabled = enabled) }

    // --- Times ---

    fun onAddTime(hour: Int, minute: Int) = update {
        if (it.times.size >= GongSchedule.MAX_TIMES) {
            it
        } else {
            it.copy(times = (it.times + GongTime(repository.newId(), hour, minute)).sortedBy(GongTime::minuteOfDay))
        }
    }

    fun onChangeTime(timeId: String, hour: Int, minute: Int) = update { schedule ->
        schedule.copy(
            times = schedule.times
                .map { if (it.id == timeId) it.copy(hour = hour, minute = minute) else it }
                .sortedBy(GongTime::minuteOfDay),
        )
    }

    fun onTimeEnabled(timeId: String, enabled: Boolean) = update { schedule ->
        schedule.copy(times = schedule.times.map { if (it.id == timeId) it.copy(enabled = enabled) else it })
    }

    fun onRemoveTime(timeId: String) = update { schedule ->
        schedule.copy(times = schedule.times.filterNot { it.id == timeId })
    }

    // --- Clock and days ---

    fun onBasis(basis: GongTimeBasis) = update { it.copy(basis = basis) }

    fun onToggleDay(day: DayOfWeek) = update {
        it.copy(days = if (day in it.days) it.days - day else it.days + day)
    }

    // --- Sitting ---

    /** Sets how many parts follow each time, keeping the lengths and names already given. */
    fun onSegmentCount(count: Int) = update { schedule ->
        val target = count.coerceIn(0, GongSchedule.MAX_SEGMENTS)
        val current = schedule.segments
        val segments = when {
            target <= current.size -> current.take(target)
            else -> current + List(target - current.size) {
                GongSegment(minutes = current.lastOrNull()?.minutes ?: DEFAULT_SEGMENT_MINUTES)
            }
        }
        schedule.copy(segments = segments)
    }

    fun onSegmentMinutes(index: Int, minutes: Int) = updateSegment(index) {
        it.copy(minutes = minutes.coerceIn(1, GongSchedule.MAX_SEGMENT_MINUTES))
    }

    fun onSegmentLabel(index: Int, label: String) = updateSegment(index) {
        it.copy(label = label.take(GongSchedule.MAX_LABEL_LENGTH))
    }

    private fun updateSegment(index: Int, transform: (GongSegment) -> GongSegment) = update { schedule ->
        schedule.copy(
            segments = schedule.segments.mapIndexed { i, segment -> if (i == index) transform(segment) else segment },
        )
    }

    fun onGongAtStart(on: Boolean) = update { it.copy(gongAtStart = on) }
    fun onGongBetween(on: Boolean) = update { it.copy(gongBetweenSegments = on) }
    fun onGongAtEnd(on: Boolean) = update { it.copy(gongAtEnd = on) }
    fun onPreAlert(minutes: Int) = update { it.copy(preAlertMinutes = minutes) }

    fun onPreAlertSound(sound: GongSound) = update { it.copy(preAlertSound = sound) }

    // --- Sound ---

    fun onSound(sound: GongSound) = update { it.copy(sound = sound) }
    fun onVolume(volume: Float) = update { it.copy(volume = volume.coerceIn(0f, 1f)) }
    fun onRingWhenSilent(on: Boolean) = update { it.copy(ringWhenSilent = on) }

    fun onListen(sound: GongSound) {
        val volume = _uiState.value.schedule?.volume ?: GongSchedule.DEFAULT_VOLUME
        player.preview(sound, volume)
    }

    fun onStopListening() = player.stopPreview()

    fun onDelete() {
        deleted = true
        pendingSave?.cancel()
        player.stopPreview()
        appScope.launch {
            repository.delete(scheduleId)
            _closed.tryEmit(Unit)
        }
    }

    /** Zones for the picker: the phone's own and the common ones first, then every other. */
    fun zoneChoices(): List<String> {
        val phone = ZoneId.systemDefault().id
        val first = listOf(phone, "Asia/Shanghai", "UTC").distinct()
        val rest = ZoneId.getAvailableZoneIds()
            .filter { it.contains('/') && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }
            .sorted()
        return first + (rest - first.toSet())
    }

    override fun onCleared() {
        player.stopPreview()
        if (dirty && !deleted) {
            // The screen is gone but the last change isn't saved yet: finish it outside this scope.
            val draft = _uiState.value.schedule
            if (draft != null) appScope.launch { repository.save(draft) }
        }
        super.onCleared()
    }

    companion object {
        const val ARG_SCHEDULE_ID = "scheduleId"
        private const val SAVE_DELAY_MILLIS = 600L
        private const val DEFAULT_SEGMENT_MINUTES = 5
    }
}
