package com.haoshield.ui.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.audio.AmbientMusicPlayer
import com.haoshield.data.practice.PracticeAudioCache
import com.haoshield.data.practice.PracticeSessionController
import com.haoshield.domain.practice.PracticePreset
import com.haoshield.domain.practice.PracticePresets
import com.haoshield.domain.practice.PracticeRoutine
import com.haoshield.domain.practice.PracticeRoutineStore
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Whether a routine's recordings are on this phone. Null for a routine with no recordings. */
data class OfflineUi(
    val kept: Int,
    val total: Int,
    val savingPercent: Int? = null,
    val failed: Boolean = false,
    val keptMegabytes: Long = 0,
) {
    val complete: Boolean get() = kept >= total
}

data class RoutineRow(
    val routine: PracticeRoutine,
    val offline: OfflineUi?,
)

sealed interface PracticeListEvent {
    data object OpenSession : PracticeListEvent
    data class OpenEditor(val routineId: String) : PracticeListEvent
}

@HiltViewModel
class PracticeListViewModel @Inject constructor(
    private val store: PracticeRoutineStore,
    private val audioCache: PracticeAudioCache,
    private val controller: PracticeSessionController,
    ambientMusicPlayer: AmbientMusicPlayer,
) : ViewModel() {

    private val offline = MutableStateFlow<Map<String, OfflineUi>>(emptyMap())
    private val saving = mutableMapOf<String, Job>()

    private val _events = Channel<PracticeListEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val presets: List<PracticePreset> = PracticePresets.all

    val rows: StateFlow<List<RoutineRow>> = combine(store.observeRoutines(), offline) { routines, off ->
        routines.map { RoutineRow(it, off[it.id]) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** A practice is under way, so the list can offer a way back to it. */
    val practising: StateFlow<Boolean> = controller.state
        .map { it != null && !it.finished }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        // Session music would sit under a practice. Leave it quietly as this page opens.
        ambientMusicPlayer.fadeOutAndPause()
        viewModelScope.launch {
            store.seedPresetsOnce {
                PracticePresets.seededOnFirstRun.mapNotNull { id -> PracticePresets.byId(id)?.create(newId()) }
            }
            store.observeRoutines().collect { routines -> refreshOffline(routines) }
        }
    }

    fun begin(routine: PracticeRoutine) {
        viewModelScope.launch {
            controller.begin(routine)
            _events.send(PracticeListEvent.OpenSession)
        }
    }

    fun returnToPractice() {
        viewModelScope.launch { _events.send(PracticeListEvent.OpenSession) }
    }

    fun addPreset(preset: PracticePreset) {
        viewModelScope.launch { store.save(preset.create(newId())) }
    }

    fun makeOwn() {
        viewModelScope.launch {
            val routine = PracticeRoutine(id = newId(), name = "My practice", steps = emptyList())
            store.save(routine)
            _events.send(PracticeListEvent.OpenEditor(routine.id))
        }
    }

    fun edit(routine: PracticeRoutine) {
        viewModelScope.launch { _events.send(PracticeListEvent.OpenEditor(routine.id)) }
    }

    fun keepOffline(routine: PracticeRoutine) {
        if (saving[routine.id]?.isActive == true) return
        val links = routine.links.distinct()
        if (links.isEmpty()) return
        saving[routine.id] = viewModelScope.launch {
            setOffline(routine.id) { it.copy(savingPercent = 0, failed = false) }
            val result = runCatching {
                audioCache.keep(links) { index, saved, total ->
                    val each = if (total > 0) saved.toFloat() / total else 0f
                    val percent = (((index + each) / links.size) * 100).toInt().coerceIn(0, 100)
                    setOffline(routine.id) { it.copy(savingPercent = percent) }
                }
            }
            refreshOffline(listOf(routine))
            if (result.isFailure) setOffline(routine.id) { it.copy(failed = true, savingPercent = null) }
        }
    }

    fun removeOffline(routine: PracticeRoutine) {
        saving.remove(routine.id)?.cancel()
        viewModelScope.launch {
            // Only recordings no other routine still uses are let go.
            val inUse = rows.value.filter { it.routine.id != routine.id }.flatMap { it.routine.links }.toSet()
            audioCache.remove(routine.links.filterNot { it in inUse })
            refreshOffline(listOf(routine))
        }
    }

    private suspend fun refreshOffline(routines: List<PracticeRoutine>) {
        val computed = withContext(Dispatchers.IO) {
            routines.associate { routine ->
                val links = routine.links.distinct()
                routine.id to links.takeIf { it.isNotEmpty() }?.let {
                    OfflineUi(
                        kept = it.count(audioCache::isKept),
                        total = it.size,
                        keptMegabytes = audioCache.keptBytes(it) / (1024 * 1024),
                    )
                }
            }
        }
        offline.update { current ->
            val next = current.toMutableMap()
            computed.forEach { (id, value) ->
                if (value == null) next.remove(id) else next[id] = value
            }
            next
        }
    }

    private fun setOffline(routineId: String, change: (OfflineUi) -> OfflineUi) {
        offline.update { current ->
            val base = current[routineId] ?: OfflineUi(kept = 0, total = 0)
            current + (routineId to change(base))
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()
}
