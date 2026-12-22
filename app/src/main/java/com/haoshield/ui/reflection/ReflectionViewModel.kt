package com.haoshield.ui.reflection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.domain.model.JournalEntry
import com.haoshield.domain.model.JournalEntryType
import com.haoshield.domain.model.JournalLibrary
import com.haoshield.domain.model.NoteWriting
import com.haoshield.domain.repository.JournalRepository
import com.haoshield.domain.service.SessionManager
import kotlinx.coroutines.flow.first
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReflectionUiState(
    val minutesProtected: Long = 0L,
    val intention: String? = null,
    val reflectionText: String = "",
)

@HiltViewModel
class ReflectionViewModel @Inject constructor(
    private val sessionManager: SessionManager,
    private val journalRepository: JournalRepository,
) : ViewModel() {

    private val summary = sessionManager.getLastEndedSession()
    private val sessionId: Long = summary?.sessionId ?: 0L

    private val _uiState = MutableStateFlow(
        ReflectionUiState(
            minutesProtected = (summary?.durationMillis ?: 0L) / 60_000L,
            intention = summary?.intention?.takeIf { it.isNotBlank() },
        ),
    )
    val uiState: StateFlow<ReflectionUiState> = _uiState.asStateFlow()

    private val _events = Channel<Unit>(Channel.BUFFERED)
    /** Emits when the screen should return to Home. */
    val doneEvents = _events.receiveAsFlow()

    init {
        // If there's no summary (emergency exit, process death, or a stray navigation), don't
        // present an empty reflection — go straight Home.
        if (summary == null) {
            viewModelScope.launch { _events.send(Unit) }
        }
    }

    fun onReflectionChange(text: String) {
        if (!NoteWriting.allows(text)) return
        _uiState.update { it.copy(reflectionText = text) }
    }

    fun onDone() {
        viewModelScope.launch {
            // Only the person's own words become a journal entry. A skipped reflection writes
            // nothing — the intention alone isn't a reflection, and auto-logging it every session
            // would just be noise.
            val reflection = NoteWriting.keep(_uiState.value.reflectionText.trim())
            if (reflection.isNotEmpty()) {
                val intention = _uiState.value.intention?.trim().orEmpty()
                val now = System.currentTimeMillis()
                val existing = JournalLibrary.sessionPage(
                    journalRepository.observeEntries().first(),
                    sessionId,
                )
                if (existing != null) {
                    val body = existing.content.trim()
                    val content = when {
                        body.isEmpty() -> reflection
                        body == intention || body.endsWith(reflection) -> {
                            if (body.endsWith(reflection)) body else "$body\n\n$reflection"
                        }
                        else -> "$body\n\n$reflection"
                    }
                    journalRepository.saveEntry(
                        existing.copy(
                            content = NoteWriting.keep(content),
                            title = existing.title
                                ?: JournalLibrary.titleFromIntention(intention).takeIf { it.isNotEmpty() },
                            type = JournalEntryType.JOURNAL,
                            updatedAtEpochMillis = now,
                        ),
                    )
                } else {
                    val content = if (intention.isNotEmpty()) {
                        "$intention\n\n$reflection"
                    } else {
                        reflection
                    }
                    journalRepository.saveEntry(
                        JournalEntry(
                            content = content,
                            createdAtEpochMillis = now,
                            sessionId = sessionId,
                            type = JournalEntryType.JOURNAL,
                            title = JournalLibrary.titleFromIntention(intention.ifEmpty { reflection })
                                .takeIf { it.isNotEmpty() },
                            updatedAtEpochMillis = now,
                        ),
                    )
                }
            }
            sessionManager.clearLastEndedSession()
            _events.send(Unit)
        }
    }
}
