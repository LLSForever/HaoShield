@file:OptIn(UnstableApi::class)

package com.haoshield.data.practice

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * The phone's private copy of practice recordings, so a practice can be done without the network.
 *
 * Like the reader's copy of the books, it lives in the app's no-backup folder: it is never sent to
 * a cloud backup or shared, and it is gone when the app is uninstalled. Nothing is let go on its
 * own; a recording stays until the person removes it, because the exercises are done every day.
 */
@Singleton
class PracticeAudioCache @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val cache: SimpleCache by lazy {
        SimpleCache(
            File(context.noBackupFilesDir, "practice-audio"),
            NoOpCacheEvictor(),
            StandaloneDatabaseProvider(context),
        )
    }

    val dataSources: PracticeDataSourceFactory by lazy { PracticeDataSourceFactory(context, cache) }

    /** Whether the whole of [url] is on the phone. */
    fun isKept(url: String): Boolean {
        val length = ContentMetadata.getContentLength(cache.getContentMetadata(url))
        return length > 0 && cache.isCached(url, 0, length)
    }

    /** Bytes of these recordings already on the phone, whole or in part. */
    fun keptBytes(urls: Collection<String>): Long =
        urls.distinct().sumOf { url -> cache.getCachedBytes(url, 0, Long.MAX_VALUE).coerceAtLeast(0) }

    /**
     * Saves each recording not already on the phone, reporting bytes saved of the current one.
     * Stops cleanly if the caller is cancelled; what was saved so far is kept and resumed next time.
     */
    suspend fun keep(urls: List<String>, onProgress: (index: Int, saved: Long, total: Long) -> Unit) =
        withContext(Dispatchers.IO) {
            urls.distinct().forEachIndexed { index, url ->
                currentCoroutineContext().ensureActive()
                if (isKept(url)) return@forEachIndexed
                val writer = CacheWriter(
                    dataSources.createWebDataSource(),
                    DataSpec(Uri.parse(url)),
                    null,
                ) { requestLength, bytesCached, _ -> onProgress(index, bytesCached, requestLength) }
                val job = currentCoroutineContext()[Job]
                val stop = job?.invokeOnCompletion { writer.cancel() }
                try {
                    writer.cache()
                } finally {
                    stop?.dispose()
                }
            }
        }

    /** Lets these recordings go from the phone. They will be fetched again when next played. */
    suspend fun remove(urls: Collection<String>) = withContext(Dispatchers.IO) {
        urls.distinct().forEach { url -> runCatching { cache.removeResource(url) } }
    }
}
