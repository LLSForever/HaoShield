@file:OptIn(UnstableApi::class)

package com.haoshield.data.practice

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import com.haoshield.domain.practice.PracticeLinks
import java.io.IOException
import kotlin.math.min

/**
 * Where the practice player reads its sound from, chosen by the address of each step:
 *
 * - `https:` — a recording on the web, read through the phone's private copy ([Cache]) so a
 *   recording played or saved once plays again without the network. Every request is checked by
 *   [PracticeLinks] before it is made and again after redirects.
 * - `content:` and `file:` — a recording the person chose from their own phone.
 * - [SilenceSource.SCHEME] — a quiet stretch, made on the phone as it plays.
 *
 * Anything else, plain `http:` included, is refused.
 */
class PracticeDataSourceFactory(
    private val context: Context,
    private val cache: Cache,
) : DataSource.Factory {

    private val web = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(CheckedHttpDataSource.Factory())
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    override fun createDataSource(): DataSource = RoutingDataSource(
        web = web.createDataSource(),
        local = DefaultDataSource.Factory(context, RefusingDataSource.Factory).createDataSource(),
        silence = SilenceSource(),
    )

    /** The web reader alone, for saving a recording to the phone without playing it. */
    fun createWebDataSource(): CacheDataSource = web.createDataSource()
}

private class RoutingDataSource(
    private val web: DataSource,
    private val local: DataSource,
    private val silence: DataSource,
) : DataSource {

    private var current: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        web.addTransferListener(transferListener)
        local.addTransferListener(transferListener)
        silence.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val source = when (dataSpec.uri.scheme?.lowercase()) {
            "https" -> web
            "content", "file" -> local
            SilenceSource.SCHEME -> silence
            else -> throw IOException("Not a place a practice plays from")
        }
        current = source
        return source.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        current?.read(buffer, offset, length) ?: throw IOException("Not open")

    override fun getUri(): Uri? = current?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        current?.responseHeaders ?: emptyMap()

    override fun close() {
        try {
            current?.close()
        } finally {
            current = null
        }
    }
}

/** The web, held to [PracticeLinks]: https only, and a preset's recordings never leave their site. */
private class CheckedHttpDataSource(private val inner: HttpDataSource) : DataSource by inner {

    override fun open(dataSpec: DataSpec): Long {
        val requested = dataSpec.uri.toString()
        if (!PracticeLinks.isPlayable(requested)) throw IOException("Not an https recording")
        val length = inner.open(dataSpec)
        val landed = inner.uri?.toString() ?: requested
        if (!PracticeLinks.mayFollow(requested, landed)) {
            inner.close()
            throw IOException("The recording was redirected somewhere it may not go")
        }
        return length
    }

    class Factory : DataSource.Factory {
        private val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(false)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)

        override fun createDataSource(): DataSource = CheckedHttpDataSource(http.createDataSource())
    }
}

/** Given to the phone's own file reader in place of a web reader, so it can never reach the web. */
private class RefusingDataSource : BaseDataSource(true) {
    override fun open(dataSpec: DataSpec): Long = throw IOException("Not a file on this phone")
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = C.RESULT_END_OF_INPUT
    override fun getUri(): Uri? = null
    override fun close() = Unit

    object Factory : DataSource.Factory {
        override fun createDataSource(): DataSource = RefusingDataSource()
    }
}

/**
 * Silence as a plain WAV file, written as it is read: a header, then zeros. Addressed as
 * `haoshield-silence://quiet/<milliseconds>.wav`, so a quiet step sits in the playlist like any
 * other, shows its name on the lock screen, and can be paused and skipped like a recording.
 */
class SilenceSource : BaseDataSource(false) {

    private var uri: Uri? = null
    private var bytes: Long = 0
    private var position: Long = 0
    private var remaining: Long = 0
    private var header: ByteArray = ByteArray(0)

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        val millis = dataSpec.uri.lastPathSegment?.removeSuffix(".wav")?.toLongOrNull()
            ?.coerceIn(1_000L, MAX_MILLIS)
            ?: throw IOException("Not a length of silence")
        val dataBytes = millis * BYTES_PER_SECOND / 1000 / BLOCK_ALIGN * BLOCK_ALIGN
        header = wavHeader(dataBytes.toInt())
        bytes = header.size + dataBytes
        position = dataSpec.position
        if (position > bytes) throw IOException("Past the end of the silence")
        remaining = if (dataSpec.length == C.LENGTH_UNSET.toLong()) bytes - position else min(dataSpec.length, bytes - position)
        uri = dataSpec.uri
        transferStarted(dataSpec)
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining <= 0) return C.RESULT_END_OF_INPUT
        val count = min(length.toLong(), remaining).toInt()
        for (i in 0 until count) {
            val at = position + i
            buffer[offset + i] = if (at < header.size) header[at.toInt()] else 0
        }
        position += count
        remaining -= count
        bytesTransferred(count)
        return count
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        if (uri != null) {
            uri = null
            transferEnded()
        }
    }

    companion object {
        const val SCHEME = "haoshield-silence"

        // 8 kHz, 16-bit, mono: the smallest plain PCM every Android decoder plays.
        private const val SAMPLE_RATE = 8_000
        private const val BLOCK_ALIGN = 2
        private const val BYTES_PER_SECOND = SAMPLE_RATE * BLOCK_ALIGN
        private const val MAX_MILLIS = 4 * 60 * 60 * 1000L

        fun uriFor(millis: Long): Uri = Uri.parse("$SCHEME://quiet/$millis.wav")

        private fun wavHeader(dataBytes: Int): ByteArray {
            val out = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            out.put("RIFF".toByteArray(Charsets.US_ASCII))
            out.putInt(36 + dataBytes)
            out.put("WAVE".toByteArray(Charsets.US_ASCII))
            out.put("fmt ".toByteArray(Charsets.US_ASCII))
            out.putInt(16)                 // fmt chunk size
            out.putShort(1)                // PCM
            out.putShort(1)                // mono
            out.putInt(SAMPLE_RATE)
            out.putInt(BYTES_PER_SECOND)
            out.putShort(BLOCK_ALIGN.toShort())
            out.putShort(16)               // bits per sample
            out.put("data".toByteArray(Charsets.US_ASCII))
            out.putInt(dataBytes)
            return out.array()
        }
    }
}
