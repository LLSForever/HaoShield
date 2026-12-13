package com.haoshield.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.reader.OfflineState
import com.haoshield.data.reader.ReaderRepository
import com.haoshield.domain.reader.ReaderEdition
import com.haoshield.domain.reader.ReadingPlace
import com.haoshield.domain.reader.ReadingPlaceStore
import com.haoshield.domain.reader.ZhuanFalun
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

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
) : ViewModel() {

    init {
        viewModelScope.launch { ZhuanFalun.editions.forEach { repository.refreshOfflineState(it) } }
    }

    val rows: StateFlow<List<EditionRow>> = combine(
        placeStore.observePlace(ZhuanFalun.English2018.id),
        placeStore.observePlace(ZhuanFalun.ChineseSimplified.id),
        repository.offlineStates(),
    ) { english, chinese, offline ->
        listOf(
            row(ZhuanFalun.English2018, english, offline),
            row(ZhuanFalun.ChineseSimplified, chinese, offline),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ZhuanFalun.editions.map { EditionRow(it, null, 0f, null) },
    )

    fun keepOffline(edition: ReaderEdition) = repository.startKeepingOffline(edition)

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
