package com.haoshield.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.reader.OfflineState
import com.haoshield.data.reader.ReaderRepository
import com.haoshield.domain.reader.ReaderEdition
import com.haoshield.domain.reader.ReaderLibrary
import com.haoshield.domain.reader.ReadingPlace
import com.haoshield.domain.reader.ReadingPlaceStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EditionRow(
    val edition: ReaderEdition,
    /** The chapter you were last in, if you've opened this edition. */
    val resumeChapterTitle: String?,
    /** Roughly how far through the book, 0 to 1, by chapter. */
    val progress: Float,
    val offline: OfflineState?,
)

@HiltViewModel
class ReaderLibraryViewModel @Inject constructor(
    private val repository: ReaderRepository,
    placeStore: ReadingPlaceStore,
    private val sessionSound: SessionSound,
) : ViewModel() {

    /** Shown while protected time runs: whether its sound is playing, or null outside a session. */
    private val _soundPlaying = MutableStateFlow<Boolean?>(null)
    val soundPlaying: StateFlow<Boolean?> = _soundPlaying.asStateFlow()

    init {
        viewModelScope.launch { ReaderLibrary.editions.forEach { repository.refreshOfflineState(it) } }
        viewModelScope.launch {
            sessionSound.sessionActive.collect { active ->
                _soundPlaying.value = if (active) sessionSound.isPlaying() else null
            }
        }
    }

    /** One row per edition on the shelf, each with your place in it. */
    val rows: StateFlow<List<EditionRow>> = combine(
        combine(ReaderLibrary.editions.map { placeStore.observePlace(it.id) }) { it.toList() },
        repository.offlineStates(),
    ) { places, offline ->
        ReaderLibrary.editions.mapIndexed { i, edition -> row(edition, places[i], offline) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReaderLibrary.editions.map { EditionRow(it, null, 0f, null) },
    )

    fun keepOffline(edition: ReaderEdition) = repository.startKeepingOffline(edition)

    fun toggleSound() {
        if (_soundPlaying.value != null) _soundPlaying.value = sessionSound.toggle()
    }

    /** The sound may have changed on another screen; read it again on return. */
    fun syncSound() {
        if (_soundPlaying.value != null) _soundPlaying.value = sessionSound.isPlaying()
    }

    private fun row(edition: ReaderEdition, place: ReadingPlace?, offline: Map<String, OfflineState>): EditionRow {
        val index = place?.let { edition.indexOf(it.chapterId) } ?: -1
        return EditionRow(
            edition = edition,
            resumeChapterTitle = edition.chapters.getOrNull(index)?.title,
            progress = if (index < 0) 0f else (index + 0.5f) / edition.chapters.size,
            offline = offline[edition.id],
        )
    }
}
