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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Where a chapter's words came from this time. */
sealed interface ChapterLoad {
    data class Ready(
        val blocks: List<ReaderBlock>,
        val fromOfflineCopy: Boolean,
        /** Scanned pages, in order, when this chapter is pictures rather than words. */
        val pictures: List<ByteArray> = emptyList(),
    ) : ChapterLoad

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
        var saved = 0
        for (chapter in edition.chapters) {
            if (cache.has(edition.id, ReaderDocuments.cacheId(edition, chapter))) saved++
        }
        offline.update { states ->
            val previous = states[edition.id]
            states + (edition.id to OfflineState(saved, edition.chapters.size, saving = previous?.saving == true))
        }
    }

    suspend fun loadChapter(edition: ReaderEdition, chapter: ReaderChapter): ChapterLoad {
        return try {
            val cached = cache.read(edition.id, ReaderDocuments.cacheId(edition, chapter))
            val bytes = cached?.bytes ?: fetchSource(edition, chapter)
            open(edition, chapter, bytes, fromOfflineCopy = cached != null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A page that cannot be read is offered again, rather than stopping the app.
            ChapterLoad.Unavailable
        } catch (e: LinkageError) {
            ChapterLoad.Unavailable
        }
    }

    /**
     * Checks the phone's copy against the site at most once a day. Returns the new blocks when
     * the site's text has changed, so you always read its current version; null otherwise.
     */
    suspend fun refreshIfStale(edition: ReaderEdition, chapter: ReaderChapter, nowMillis: Long): ChapterLoad.Ready? {
        val cacheId = ReaderDocuments.cacheId(edition, chapter)
        val page = cache.read(edition.id, cacheId) ?: return null
        if (nowMillis - page.savedAtMillis < STALE_AFTER_MS) return null
        val fresh = try {
            fetcher.fetch(ReaderDocuments.sourceUrl(chapter.url))
        } catch (e: IOException) {
            return null
        }
        if (fresh.contentEquals(page.bytes)) {
            cache.touch(edition.id, cacheId)
            return null
        }
        cache.write(edition.id, cacheId, fresh)
        return try {
            open(edition, chapter, fresh, fromOfflineCopy = false)
        } catch (e: IOException) {
            null
        }
    }

    /** Saves the whole edition in the background; leaving the screen doesn't stop it. */
    fun startKeepingOffline(edition: ReaderEdition) {
        appScope.launch { keepOffline(edition) }
    }

    /** Downloads every chapter not yet on the phone. Stops quietly at the first failure. */
    suspend fun keepOffline(edition: ReaderEdition) = saveLock.withLock {
        val total = edition.chapters.size
        suspend fun savedCount(): Int {
            var count = 0
            for (chapter in edition.chapters) {
                if (cache.has(edition.id, ReaderDocuments.cacheId(edition, chapter))) count++
            }
            return count
        }
        var saved = savedCount()
        fun publish(saving: Boolean, failed: Boolean = false) = offline.update {
            it + (edition.id to OfflineState(saved, total, saving, failed))
        }
        publish(saving = true)
        val sources = edition.chapters.distinctBy { ReaderDocuments.sourceUrl(it.url) }
        for (chapter in sources) {
            val cacheId = ReaderDocuments.cacheId(edition, chapter)
            if (cache.has(edition.id, cacheId)) continue
            try {
                fetchSource(edition, chapter)
                saved = savedCount()
                publish(saving = true)
            } catch (e: IOException) {
                publish(saving = false, failed = true)
                return@withLock
            }
        }
        // A scanned page's pictures sit beside the page. Bring those in too, once per file.
        val pictured = mutableSetOf<String>()
        for (chapter in edition.chapters) {
            val cacheId = ReaderDocuments.cacheId(edition, chapter)
            if (!pictured.add(cacheId)) continue
            val page = cache.read(edition.id, cacheId) ?: continue
            try {
                cachePictures(edition, chapter, page.bytes)
            } catch (e: IOException) {
                publish(saving = false, failed = true)
                return@withLock
            }
        }
        publish(saving = false)
    }

    private suspend fun fetchSource(edition: ReaderEdition, chapter: ReaderChapter): ByteArray {
        val bytes = fetcher.fetch(ReaderDocuments.sourceUrl(chapter.url))
        cache.write(edition.id, ReaderDocuments.cacheId(edition, chapter), bytes)
        refreshOfflineState(edition)
        return bytes
    }

    /**
     * Words, or the pictures of a scanned page. Picture addresses found in the page are fetched
     * once and kept with it.
     */
    private suspend fun open(
        edition: ReaderEdition,
        chapter: ReaderChapter,
        bytes: ByteArray,
        fromOfflineCopy: Boolean,
    ): ChapterLoad.Ready {
        if (ReaderDocuments.isImage(bytes)) {
            val block = ReaderBlock(index = 0, kind = ReaderBlock.Kind.PICTURE, text = "", section = null)
            return ChapterLoad.Ready(listOf(block), fromOfflineCopy, pictures = listOf(bytes))
        }
        val blocks = parse(bytes, chapter)
        val pictureBlocks = blocks.filter { it.kind == ReaderBlock.Kind.PICTURE }
        if (pictureBlocks.isEmpty()) return ChapterLoad.Ready(blocks, fromOfflineCopy)
        val pictures = mutableListOf<ByteArray>()
        for (block in pictureBlocks) pictures += cachedPicture(edition, block.text)
        val cleaned = blocks.map { block ->
            if (block.kind == ReaderBlock.Kind.PICTURE) block.copy(text = "") else block
        }
        return ChapterLoad.Ready(cleaned, fromOfflineCopy, pictures)
    }

    private suspend fun cachePictures(edition: ReaderEdition, chapter: ReaderChapter, bytes: ByteArray) {
        if (ReaderDocuments.isImage(bytes) || ReaderDocuments.isPdf(bytes)) return
        val blocks = parse(bytes, chapter)
        for (block in blocks) {
            if (block.kind != ReaderBlock.Kind.PICTURE) continue
            if (cache.has(edition.id, ReaderDocuments.imageCacheId(block.text))) continue
            cachedPicture(edition, block.text)
        }
    }

    private suspend fun cachedPicture(edition: ReaderEdition, url: String): ByteArray {
        val id = ReaderDocuments.imageCacheId(url)
        cache.read(edition.id, id)?.let { return it.bytes }
        val bytes = fetcher.fetch(ReaderDocuments.sourceUrl(url))
        cache.write(edition.id, id, bytes)
        return bytes
    }

    private suspend fun parse(bytes: ByteArray, chapter: ReaderChapter): List<ReaderBlock> =
        withContext(Dispatchers.Default) { parser.parse(bytes, chapter.url, chapter.title) }

    private companion object {
        const val STALE_AFTER_MS = 24L * 60 * 60 * 1000
    }
}
