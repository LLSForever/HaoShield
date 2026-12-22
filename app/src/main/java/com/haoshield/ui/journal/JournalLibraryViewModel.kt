package com.haoshield.ui.journal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.domain.model.JournalEntry
import com.haoshield.domain.model.JournalEntryType
import com.haoshield.domain.model.JournalLibrary
import com.haoshield.domain.repository.JournalRepository
import com.haoshield.domain.service.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class JournalLibraryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val journalRepository: JournalRepository,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val fromSession: Boolean =
        savedStateHandle.get<Boolean>(FROM_SESSION_ARG) == true

    val entries: StateFlow<List<JournalEntryUiModel>> =
        journalRepository.observeEntries()
            .map { list ->
                list.sortedByDescending { it.updatedAtEpochMillis }
                    .map { it.toUiModel() }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _openEditor = Channel<Long>(Channel.BUFFERED)
    val openEditor = _openEditor.receiveAsFlow()

    init {
        if (fromSession) {
            viewModelScope.launch { openOrContinueSessionPage() }
        }
    }

    fun onNewPage() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val saved = journalRepository.saveEntry(
                JournalEntry(
                    content = "",
                    createdAtEpochMillis = now,
                    type = JournalEntryType.JOURNAL,
                    updatedAtEpochMillis = now,
                ),
            )
            _openEditor.send(saved.id)
        }
    }

    fun onDelete(id: Long) {
        viewModelScope.launch { journalRepository.deleteEntry(id) }
    }

    private suspend fun openOrContinueSessionPage() {
        val session = sessionManager.getActiveSession() ?: return
        val existing = JournalLibrary.sessionPage(
            journalRepository.observeEntries().first(),
            session.id,
        )
        if (existing != null) {
            _openEditor.send(existing.id)
            return
        }
        val now = System.currentTimeMillis()
        val intention = session.intention?.trim().orEmpty()
        val saved = journalRepository.saveEntry(
            JournalEntry(
                content = intention,
                createdAtEpochMillis = now,
                sessionId = session.id,
                type = JournalEntryType.JOURNAL,
                title = JournalLibrary.titleFromIntention(intention).takeIf { it.isNotEmpty() },
                updatedAtEpochMillis = now,
            ),
        )
        _openEditor.send(saved.id)
    }

    companion object {
        const val FROM_SESSION_ARG = "fromSession"
    }
}
