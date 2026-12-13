package com.haoshield.ui.practice

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.domain.practice.PracticeAudio
import com.haoshield.domain.practice.PracticeLinks
import com.haoshield.domain.practice.PracticeRoutine
import com.haoshield.domain.practice.PracticeRoutineStore
import com.haoshield.domain.practice.PracticeStep
import com.haoshield.ui.navigation.Route
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PracticeEditorUiState(
    val routine: PracticeRoutine? = null,
    val linkError: String? = null,
    val missing: Boolean = false,
)

sealed interface PracticeEditorEvent {
    data object Close : PracticeEditorEvent
}

/**
 * Changes one routine. Edits are kept in a draft and written when the person leaves with Save,
 * so a half-made change never reaches the practice list.
 */
@HiltViewModel
class PracticeEditorViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: PracticeRoutineStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val routineId: String = checkNotNull(savedStateHandle[Route.PracticeEditor.ARG_ROUTINE_ID])

    private val _state = MutableStateFlow(PracticeEditorUiState())
    val state: StateFlow<PracticeEditorUiState> = _state.asStateFlow()

    private val _events = Channel<PracticeEditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val found = store.routines().firstOrNull { it.id == routineId }
            _state.value = PracticeEditorUiState(routine = found, missing = found == null)
        }
    }

    fun rename(name: String) = change { it.copy(name = name.take(PracticeRoutine.MAX_NAME_LENGTH)) }

    fun setProtectTime(on: Boolean) = change { it.copy(protectTime = on) }

    fun setQuietPhone(on: Boolean) = change { it.copy(quietPhone = on) }

    fun relabel(stepId: String, label: String) =
        changeStep(stepId) { it.copy(label = label.take(PracticeRoutine.MAX_LABEL_LENGTH)) }

    fun setMinutes(stepId: String, minutes: Int) =
        changeStep(stepId) { it.copy(minutes = minutes.coerceIn(1, PracticeRoutine.MAX_STEP_MINUTES)) }

    fun move(stepId: String, by: Int) = change { routine ->
        val steps = routine.steps.toMutableList()
        val from = steps.indexOfFirst { it.id == stepId }
        val to = from + by
        if (from < 0 || to !in steps.indices) return@change routine
        steps.add(to, steps.removeAt(from))
        routine.copy(steps = steps)
    }

    fun remove(stepId: String) = change { it.copy(steps = it.steps.filterNot { s -> s.id == stepId }) }

    /** A recording at a link the person typed or pasted. It is checked, never opened, here. */
    fun addLink(url: String, label: String, minutes: Int): Boolean {
        val clean = url.trim()
        if (!PracticeLinks.isPlayable(clean)) {
            _state.update { it.copy(linkError = "That needs to be a full https:// link to an audio file.") }
            return false
        }
        _state.update { it.copy(linkError = null) }
        addStep(label.ifBlank { "Recording" }, minutes, PracticeAudio.Link(clean))
        return true
    }

    /**
     * A recording chosen from the phone. The app asks to keep its permission to that one file, so
     * the practice can still play it next week; it can't see anything else on the phone.
     */
    fun addFile(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull() ?: "Recording"
        addStep(name.substringBeforeLast('.'), 10, PracticeAudio.DeviceFile(uri.toString(), name))
    }

    fun addSilence(minutes: Int) = addStep("Quiet", minutes, PracticeAudio.Silence)

    fun clearLinkError() = _state.update { it.copy(linkError = null) }

    fun save() {
        val routine = _state.value.routine ?: return
        viewModelScope.launch {
            store.save(routine.copy(name = routine.name.ifBlank { "My practice" }))
            _events.send(PracticeEditorEvent.Close)
        }
    }

    fun delete() {
        viewModelScope.launch {
            store.delete(routineId)
            _events.send(PracticeEditorEvent.Close)
        }
    }

    private fun addStep(label: String, minutes: Int, audio: PracticeAudio) = change { routine ->
        if (routine.steps.size >= PracticeRoutine.MAX_STEPS) return@change routine
        routine.copy(
            steps = routine.steps + PracticeStep(
                id = UUID.randomUUID().toString(),
                label = label,
                minutes = minutes.coerceIn(1, PracticeRoutine.MAX_STEP_MINUTES),
                audio = audio,
            ),
        )
    }

    private fun changeStep(stepId: String, edit: (PracticeStep) -> PracticeStep) = change { routine ->
        routine.copy(steps = routine.steps.map { if (it.id == stepId) edit(it) else it })
    }

    private fun change(edit: (PracticeRoutine) -> PracticeRoutine) {
        _state.update { s -> s.copy(routine = s.routine?.let(edit)) }
    }
}
