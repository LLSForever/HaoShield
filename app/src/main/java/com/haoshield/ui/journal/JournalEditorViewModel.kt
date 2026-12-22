package com.haoshield.ui.journal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.domain.model.JournalEntry
import com.haoshield.domain.model.NoteWriting
import com.haoshield.domain.repository.JournalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class JournalEditorUiState(
    val loaded: Boolean = false,
    val title: String = "",
    val body: String = "",
    val dateLabel: String = "",
    val missing: Boolean = false,
)

@HiltViewModel
class JournalEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val journalRepository: JournalRepository,
) : ViewModel() {

    private val entryId: Long = savedStateHandle.get<Long>(ENTRY_ID_ARG)
        ?: savedStateHandle.get<String>(ENTRY_ID_ARG)?.toLongOrNull()
        ?: 0L

    private val _uiState = MutableStateFlow(JournalEditorUiState())
    val uiState: StateFlow<JournalEditorUiState> = _uiState.asStateFlow()

    private var stored: JournalEntry? = null
    private var saveJob: Job? = null

    init {
        viewModelScope.launch {
            val entry = journalRepository.getEntry(entryId)
            if (entry == null) {
                _uiState.update { it.copy(loaded = true, missing = true) }
                return@launch
            }
            stored = entry
            _uiState.update {
                it.copy(
                    loaded = true,
                    title = entry.title.orEmpty(),
                    body = entry.content,
                    dateLabel = JournalDateFormatter.formatDay(entry.createdAtEpochMillis),
                )
            }
        }
    }

    fun onTitleChange(title: String) {
        if (!NoteWriting.allows(title)) return
        _uiState.update { it.copy(title = title) }
        scheduleSave()
    }

    fun onBodyChange(body: String) {
        if (!NoteWriting.allows(body)) return
        _uiState.update { it.copy(body = body) }
        scheduleSave()
    }

    fun onLeave() {
        saveJob?.cancel()
        viewModelScope.launch { persist() }
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(SAVE_DELAY_MILLIS)
            persist()
        }
    }

    private suspend fun persist() {
        val current = stored ?: return
        val state = _uiState.value
        val now = System.currentTimeMillis()
        val saved = journalRepository.saveEntry(
            current.copy(
                title = state.title.trim().takeIf { it.isNotEmpty() },
                content = NoteWriting.keep(state.body),
                updatedAtEpochMillis = now,
            ),
        )
        stored = saved
    }

    companion object {
        const val ENTRY_ID_ARG = "entryId"
        private const val SAVE_DELAY_MILLIS = 400L
    }
}
