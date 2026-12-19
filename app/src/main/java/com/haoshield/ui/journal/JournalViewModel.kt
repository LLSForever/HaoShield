package com.haoshield.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.util.AppLabelProvider
import com.haoshield.domain.encouragement.EncouragementHeader
import com.haoshield.domain.encouragement.EncouragementStore
import com.haoshield.domain.model.JournalEntry
import com.haoshield.domain.model.JournalEntryType
import com.haoshield.domain.model.JournalRetention
import com.haoshield.domain.model.NoteWriting
import com.haoshield.domain.model.WayIn
import com.haoshield.domain.repository.JournalRepository
import com.haoshield.domain.repository.SettingsRepository
import com.haoshield.domain.usecase.SaveJournalEntryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class JournalViewModel @Inject constructor(
    private val journalRepository: JournalRepository,
    private val appLabelProvider: AppLabelProvider,
    private val saveJournalEntry: SaveJournalEntryUseCase,
    encouragement: EncouragementStore,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft.asStateFlow()

    /** The encouragement line belongs to the practice path. The others have the writing alone. */
    val showsEncouragement: StateFlow<Boolean> = combine(
        settingsRepository.observeWayIn(),
        settingsRepository.observeHasSeenIntro(),
    ) { stored, seen ->
        WayIn.resolve(stored, seen)?.opensPractice == true
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val header: StateFlow<EncouragementHeader> = encouragement.observeHeader()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EncouragementHeader())

    init {
        // Let go of anything past its season whenever the journal is opened — the only time it
        // would be seen anyway, so there's no need to sweep on every launch.
        viewModelScope.launch {
            journalRepository.pruneEntriesBefore(
                System.currentTimeMillis() - JournalRetention.RETAIN_MILLIS,
            )
        }
    }

    val sessions: StateFlow<List<JournalSessionGroup>> =
        journalRepository.observeEntries()
            .map { entries ->
                entries
                    // Group a sitting together by its session; entries with no session id (should
                    // not happen in practice) each stand alone via a unique fallback key.
                    .groupBy { it.sessionId?.let { id -> "s$id" } ?: "e${it.id}" }
                    .map { (key, groupEntries) ->
                        val sorted = groupEntries.sortedBy { it.createdAtEpochMillis }
                        JournalSessionGroup(
                            key = key,
                            dateLabel = JournalDateFormatter.formatDay(
                                sorted.first().createdAtEpochMillis,
                            ),
                            latestMillis = sorted.last().createdAtEpochMillis,
                            entries = sorted.map { entry ->
                                val label = entry.unblockedPackageName?.let(appLabelProvider::getLabel)
                                entry.toUiModel(appLabel = label)
                            },
                        )
                    }
                    .sortedByDescending { it.latestMillis }
            }
            // Label lookups hit PackageManager; keep them off the main thread.
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    fun onDraftChange(text: String) {
        if (text.length <= NoteWriting.MAX_CHARS) _draft.value = text
    }

    /**
     * Keeps a non-empty note with the season and clears the box, so leaving a long note brings
     * the page back rather than carrying the words onto another screen.
     */
    fun keepDraft() {
        val text = _draft.value.trim()
        _draft.value = ""
        if (text.isEmpty()) return
        viewModelScope.launch {
            saveJournalEntry(
                JournalEntry(
                    content = text,
                    createdAtEpochMillis = System.currentTimeMillis(),
                    type = JournalEntryType.REFLECTION,
                ),
            )
        }
    }
}
