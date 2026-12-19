package com.haoshield.data.reader

import com.haoshield.domain.reader.ReaderChapter
import com.haoshield.domain.reader.ReaderEdition

/**
 * How a chapter's address becomes the one file kept on the device.
 *
 * Poems of one volume share a single file on the site, so they share a single copy here.
 * A lecture that has a page of its own keeps the name it always had, so a copy saved before
 * Hong Yin still opens.
 */
object ReaderDocuments {

    fun sourceUrl(url: String): String = url.substringBefore('#')

    fun cacheId(edition: ReaderEdition, chapter: ReaderChapter): String {
        val source = sourceUrl(chapter.url)
        val shared = edition.chapters.count { sourceUrl(it.url) == source } > 1
        if (!shared) return chapter.id
        val file = source.substringAfterLast('/').substringBefore('?').substringBeforeLast('.')
        val safe = file.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        return "doc_$safe"
    }

    fun imageCacheId(url: String): String {
        val file = sourceUrl(url).substringAfterLast('/').substringBefore('?')
        val safe = file.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        return "img_$safe"
    }

    fun isPdf(bytes: ByteArray): Boolean =
        bytes.size >= 5 && bytes.copyOfRange(0, 5).toString(Charsets.ISO_8859_1) == "%PDF-"

    fun isImage(bytes: ByteArray): Boolean {
        if (bytes.size < 3) return false
        val png = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte()
        val jpeg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
        return png || jpeg
    }
}
