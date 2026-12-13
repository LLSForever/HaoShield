package com.haoshield.data.reader

import com.haoshield.domain.di.ApplicationScope
import com.haoshield.domain.reader.ReaderBlock
import com.haoshield.domain.reader.ReaderChapter
import com.haoshield.domain.reader.ReaderEdition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Where a chapter's words came from this time. */
sealed interface ChapterLoad {
    data class Ready(val blocks: List<ReaderBlock>, val fromOfflineCopy: Boolean) : ChapterLoad

    /** Not on the phone yet, and the site couldn't be reached. */
    data object Unavailable : ChapterLoad
}

/** How much of an edition is kept on the phone. */
data class OfflineState(
    val saved: Int,
    val total: Int,
    val saving: Boolean = false,
    val failed: Boolean = false,
) {
    val complete: Boolean get() = saved >= total
}

/**
 * Opens chapters: from the phone's copy when there is one, from the site otherwise, and keeps the
 * copy current with what the site serves.
 */
@Singleton
class ReaderRepository @Inject constructor(
    private val fetcher: BookPageFetcher,
    private val cache: BookPageCache,
    private val parser: BookPageParser,
    @ApplicationScope private val appScope: CoroutineScope,
) {
    private val offline = MutableStateFlow<Map<String, OfflineState>>(emptyMap())
    private val saveLock = Mutex()

    fun offlineStates(): StateFlow<Map<String, OfflineState>> = offline.asStateFlow()

    suspend fun refreshOfflineState(edition: ReaderEdition) {
        val saved = edition.chapters.count { cache.has(edition.id, it.id) }
        offline.update { states ->
            val previous = states[edition.id]
            states + (edition.id to OfflineState(saved, edition.chapters.size, saving = previous?.saving == true))
        }
    }

    suspend fun loadChapter(edition: ReaderEdition, chapter: ReaderChapter): ChapterLoad {
        cache.read(edition.id, chapter.id)?.let { page ->
            return ChapterLoad.Ready(parse(page.bytes, chapter), fromOfflineCopy = true)
        }
        return try {
            val bytes = fetcher.fetch(chapter.url)
            cache.write(edition.id, chapter.id, bytes)
            refreshOfflineState(edition)
            ChapterLoad.Ready(parse(bytes, chapter), fromOfflineCopy = false)
        } catch (e: IOException) {
            ChapterLoad.Unavailable
        }
    }

    /**
     * Checks the phone's copy against the site at most once a day. Returns the new blocks when
     * the site's text has changed, so you always read its current version; null otherwise.
     */
    suspend fun refreshIfStale(edition: ReaderEdition, chapter: ReaderChapter, nowMillis: Long): List<ReaderBlock>? {
        val page = cache.read(edition.id, chapter.id) ?: return null
        if (nowMillis - page.savedAtMillis < STALE_AFTER_MS) return null
        val fresh = try {
            fetcher.fetch(chapter.url)
        } catch (e: IOException) {
            return null
        }
        if (fresh.contentEquals(page.bytes)) {
            cache.touch(edition.id, chapter.id)
            return null
        }
        cache.write(edition.id, chapter.id, fresh)
        return parse(fresh, chapter)
    }

    /** Saves the whole edition in the background; leaving the screen doesn't stop it. */
    fun startKeepingOffline(edition: ReaderEdition) {
        appScope.launch { keepOffline(edition) }
    }

    /** Downloads every chapter not yet on the phone. Stops quietly at the first failure. */
    suspend fun keepOffline(edition: ReaderEdition) = saveLock.withLock {
        val total = edition.chapters.size
        var saved = edition.chapters.count { cache.has(edition.id, it.id) }
        fun publish(saving: Boolean, failed: Boolean = false) = offline.update {
            it + (edition.id to OfflineState(saved, total, saving, failed))
        }
        publish(saving = true)
        for (chapter in edition.chapters) {
            if (cache.has(edition.id, chapter.id)) continue
            try {
                cache.write(edition.id, chapter.id, fetcher.fetch(chapter.url))
                saved++
                publish(saving = true)
            } catch (e: IOException) {
                publish(saving = false, failed = true)
                return@withLock
            }
        }
        publish(saving = false)
    }

    private suspend fun parse(bytes: ByteArray, chapter: ReaderChapter): List<ReaderBlock> =
        withContext(Dispatchers.Default) { parser.parse(bytes, chapter.url, chapter.title) }

    private companion object {
        const val STALE_AFTER_MS = 24L * 60 * 60 * 1000
    }
}
