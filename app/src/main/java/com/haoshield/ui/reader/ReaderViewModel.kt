package com.haoshield.ui.reader

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haoshield.data.reader.ChapterLoad
import com.haoshield.data.reader.ReaderRepository
import com.haoshield.domain.di.ApplicationScope
import com.haoshield.domain.encouragement.EncouragementStore
import com.haoshield.domain.repository.DayActivityStore
import com.haoshield.domain.reader.PlaceFingerprint
import com.haoshield.domain.reader.PlaceResolver
import com.haoshield.domain.reader.ReaderBlock
import com.haoshield.domain.reader.ReaderChapter
import com.haoshield.domain.reader.ReaderEdition
import com.haoshield.domain.reader.ReaderLibrary
import com.haoshield.domain.reader.ReaderSettings
import com.haoshield.domain.reader.ReaderSettingsStore
import com.haoshield.domain.reader.ReadingPlace
import com.haoshield.domain.reader.ReadingPlaceStore
import com.haoshield.domain.reader.movedFrom
import com.haoshield.domain.service.Clock
import com.haoshield.ui.navigation.Route
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Where the list should move to, once. A new [token] means a new move. */
data class ScrollTarget(val blockIndex: Int, val offsetFraction: Float, val token: Long)

data class ReaderUiState(
    val edition: ReaderEdition,
    val settings: ReaderSettings,
    val chapter: ReaderChapter? = null,
    val blocks: List<ReaderBlock> = emptyList(),
    val loading: Boolean = true,
    val unavailable: Boolean = false,
    val scrollTarget: ScrollTarget? = null,
    /** The table of contents is showing over the page. */
    val contentsOpen: Boolean = false,
    /** While protected time runs, whether its sound is playing; null outside a session. */
    val soundPlaying: Boolean? = null,
    /** The paragraph you'd reached when you last left the book, marked on the page. */
    val markedBlockIndex: Int? = null,
    /** Scanned pages of a Hong Yin volume that the site publishes as pictures. */
    val pictures: List<ImageBitmap> = emptyList(),
)

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ReaderRepository,
    private val settingsStore: ReaderSettingsStore,
    private val placeStore: ReadingPlaceStore,
    private val clock: Clock,
    private val sessionSound: SessionSound,
    private val encouragement: EncouragementStore,
    private val dayActivity: DayActivityStore,
    @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    private val openAtContents: Boolean = savedStateHandle.get<Boolean>(Route.Reader.ARG_CONTENTS) == true

    private val edition: ReaderEdition =
        savedStateHandle.get<String>(Route.Reader.ARG_EDITION)?.let(ReaderLibrary::edition)
            ?: ReaderLibrary.default

    private val _state = MutableStateFlow(
        ReaderUiState(edition = edition, settings = ReaderSettings.defaultsFor(edition.language)),
    )
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    private var lastPlace: ReadingPlace? = null

    /** When this opening of the book began, so leaving it can be kept as reading time. */
    private var readingFrom: Long? = null

    /** Where you were when you last left the book; its paragraph keeps a small mark. */
    private var resumePlace: ReadingPlace? = null
    private var nextToken = 0L
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            sessionSound.sessionActive.collect { active ->
                _state.update { it.copy(soundPlaying = if (active) sessionSound.isPlaying() else null) }
            }
        }
        viewModelScope.launch {
            settingsStore.observeSettings(edition.language).collect { settings ->
                _state.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            val saved = placeStore.observePlace(edition.id).first()
            lastPlace = saved
            resumePlace = saved
            // A book opened for the first time starts at its contents, like turning the cover.
            if (openAtContents || saved == null) _state.update { it.copy(contentsOpen = true) }
            val chapter = saved?.let { edition.chapter(it.chapterId) } ?: edition.chapters.first()
            open(chapter, saved?.takeIf { it.chapterId == chapter.id })
        }
    }

    fun toggleSound() {
        if (_state.value.soundPlaying == null) return
        val playing = sessionSound.toggle()
        _state.update { it.copy(soundPlaying = playing) }
    }

    /** The book is on screen. A glance under a second is not written down. */
    fun onReadingResumed() {
        if (readingFrom == null) readingFrom = clock.nowMillis()
    }

    fun onReadingPaused() {
        val from = readingFrom ?: return
        readingFrom = null
        val elapsed = clock.nowMillis() - from
        if (elapsed < 1_000L) return
        val at = clock.nowMillis()
        appScope.launch {
            encouragement.addReading(elapsed, at)
            dayActivity.addReading(elapsed, at)
        }
    }

    fun syncSound() {
        if (_state.value.soundPlaying == null) return
        _state.update { it.copy(soundPlaying = sessionSound.isPlaying()) }
    }

    fun showContents() = _state.update { it.copy(contentsOpen = true) }

    fun hideContents() = _state.update { it.copy(contentsOpen = false) }

    fun openChapter(chapter: ReaderChapter, blockIndex: Int = 0) {
        hideContents()
        if (chapter.id == _state.value.chapter?.id && _state.value.blocks.isNotEmpty()) {
            moveTo(blockIndex, 0f)
            return
        }
        open(chapter, place = null, blockIndex = blockIndex)
    }

    fun openNextChapter() {
        val current = _state.value.chapter ?: return
        edition.next(current.id)?.let { openChapter(it) }
    }

    fun openPreviousChapter() {
        val current = _state.value.chapter ?: return
        edition.previous(current.id)?.let { openChapter(it) }
    }

    fun retry() {
        val chapter = _state.value.chapter ?: edition.chapters.first()
        open(chapter, lastPlace?.takeIf { it.chapterId == chapter.id })
    }

    fun updateSettings(transform: (ReaderSettings) -> ReaderSettings) {
        val updated = transform(_state.value.settings)
        _state.update { it.copy(settings = updated) }
        viewModelScope.launch { settingsStore.saveSettings(edition.language, updated) }
    }

    /** Called a second after scrolling stops, and when the app goes to the background. */
    fun onPositionSettled(blockIndex: Int, offsetFraction: Float) {
        val state = _state.value
        val chapter = state.chapter ?: return
        val block = state.blocks.getOrNull(blockIndex) ?: return
        val place = ReadingPlace(
            editionId = edition.id,
            chapterId = chapter.id,
            section = block.section,
            paragraphIndex = block.index,
            fingerprint = PlaceFingerprint.of(block.text),
            offsetFraction = offsetFraction.coerceIn(0f, 1f),
            savedAtMillis = clock.nowMillis(),
        )
        if (!place.movedFrom(lastPlace)) return
        lastPlace = place
        // The screen's own scope is cancelled as you leave. The write has to outlive that,
        // or the place you just turned to is lost when the app closes.
        appScope.launch { placeStore.savePlace(place) }
    }

    private fun open(chapter: ReaderChapter, place: ReadingPlace?, blockIndex: Int = 0) {
        loadJob?.cancel()
        _state.update {
            it.copy(
                chapter = chapter,
                blocks = emptyList(),
                pictures = emptyList(),
                loading = true,
                unavailable = false,
                scrollTarget = null,
            )
        }
        loadJob = viewModelScope.launch {
            when (val load = repository.loadChapter(edition, chapter)) {
                ChapterLoad.Unavailable -> _state.update { it.copy(loading = false, unavailable = true) }
                is ChapterLoad.Ready -> show(chapter, load, place, blockIndex)
            }
        }
    }

    /**
     * The site revises its texts now and then. When the copy on the phone is a day old, check it,
     * and if the words changed, swap them in and find your paragraph again in the new text.
     */
    private suspend fun refreshInBackground(chapter: ReaderChapter) {
        val fresh = repository.refreshIfStale(edition, chapter, clock.nowMillis()) ?: return
        if (_state.value.chapter?.id != chapter.id) return
        // The place just saved wins. A newer copy of the text is shown at that same spot,
        // never back at a page the site happened to cache.
        val place = lastPlace?.takeIf { it.chapterId == chapter.id }
        show(chapter, fresh, place, blockIndex = 0)
    }

    private fun show(chapter: ReaderChapter, load: ChapterLoad.Ready, place: ReadingPlace?, blockIndex: Int) {
        val blocks = load.blocks
        val index = place?.let { PlaceResolver.resolve(it, blocks) }
            ?: blockIndex.coerceIn(0, (blocks.size - 1).coerceAtLeast(0))
        _state.update {
            it.copy(
                blocks = blocks,
                pictures = decodePictures(load.pictures),
                loading = false,
                scrollTarget = ScrollTarget(index, place?.offsetFraction ?: 0f, nextToken++),
                markedBlockIndex = markFor(chapter, blocks),
            )
        }
        if (blocks.isNotEmpty()) onPositionSettled(index, place?.offsetFraction ?: 0f)
        if (load.fromOfflineCopy) {
            viewModelScope.launch { refreshInBackground(chapter) }
        }
    }

    private fun decodePictures(pictures: List<ByteArray>): List<ImageBitmap> =
        pictures.mapNotNull { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }

    /** The resume paragraph in this chapter, if it has one past the chapter's opening line. */
    private fun markFor(chapter: ReaderChapter, blocks: List<ReaderBlock>): Int? {
        val place = resumePlace?.takeIf { it.chapterId == chapter.id } ?: return null
        if (blocks.isEmpty()) return null
        return PlaceResolver.resolve(place, blocks).takeIf { it > 0 }
    }

    private fun moveTo(blockIndex: Int, offsetFraction: Float) {
        _state.update { it.copy(scrollTarget = ScrollTarget(blockIndex, offsetFraction, nextToken++)) }
    }
}
