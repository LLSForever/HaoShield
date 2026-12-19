package com.haoshield.domain.reader

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The place of every book, including each Hong Yin volume, is one record. Writing one volume
 * never changes another, and reading the record back — as a restart does — returns the same poem.
 */
class ReadingPlacePersistenceTest {

    @Test
    fun `a place survives being written down and read back`() {
        val place = place(HongYinBooks.HongYin4English, chapterIndex = 12, paragraph = 4, offset = 0.4f)
        val raw = ReadingPlaceCodec.encode(place)
        val read = ReadingPlaceCodec.decode(place.editionId, raw)
        assertEquals(place, read)
    }

    @Test
    fun `a damaged record is ignored rather than opening the wrong page`() {
        assertNull(ReadingPlaceCodec.decode("hy1_en", "not-a-place"))
        assertNull(ReadingPlaceCodec.decode("hy1_en", "only\u001Ftwo"))
    }

    @Test
    fun `each Hong Yin volume keeps its own poem across a restart`() = runBlocking {
        val store = MemoryPlaceStore()
        HongYinBooks.editions.forEach { edition ->
            store.savePlace(place(edition, chapterIndex = edition.chapters.lastIndex / 2, paragraph = 2, offset = 0.2f))
        }
        // A restart reads the same lines back through the codec, the way the phone does.
        val restarted = MemoryPlaceStore()
        HongYinBooks.editions.forEach { edition ->
            restarted.restore(edition.id, store.encoded(edition.id))
        }

        HongYinBooks.editions.forEach { edition ->
            val saved = restarted.observePlace(edition.id).first()
            val chapter = edition.chapters[edition.chapters.lastIndex / 2]
            assertEquals(edition.id, saved?.editionId)
            assertEquals(chapter.id, saved?.chapterId)
            assertEquals(2, saved?.paragraphIndex)
            assertEquals(0.2f, saved?.offsetFraction)
        }
    }

    @Test
    fun `turning the page in one volume leaves the others where they were`() = runBlocking {
        val store = MemoryPlaceStore()
        val first = HongYinBooks.HongYin1English
        val second = HongYinBooks.HongYin2English
        val zhuan = FalunDafaBooks.ZhuanFalunEnglish
        store.savePlace(place(first, 0, 1, 0f))
        store.savePlace(place(second, 4, 0, 0f))
        store.savePlace(place(zhuan, 3, 8, 0.5f))

        val next = first.next(first.chapters.first().id)!!
        val turned = place(first, first.indexOf(next.id), paragraph = 0, offset = 0f)
        assertTrue(turned.movedFrom(store.observePlace(first.id).first()))
        store.savePlace(turned)

        assertEquals(next.id, store.observePlace(first.id).first()?.chapterId)
        assertEquals(second.chapters[4].id, store.observePlace(second.id).first()?.chapterId)
        assertEquals(zhuan.chapters[3].id, store.observePlace(zhuan.id).first()?.chapterId)
        // Settling again on the same line is not a new place.
        assertTrue(!turned.copy(savedAtMillis = 99L).movedFrom(store.observePlace(first.id).first()))
    }

    private fun place(edition: ReaderEdition, chapterIndex: Int, paragraph: Int, offset: Float): ReadingPlace {
        val chapter = edition.chapters[chapterIndex]
        return ReadingPlace(
            editionId = edition.id,
            chapterId = chapter.id,
            section = null,
            paragraphIndex = paragraph,
            fingerprint = PlaceFingerprint.of(chapter.title),
            offsetFraction = offset,
            savedAtMillis = 1_700_000_000_000L,
        )
    }

    /** The phone's store, reduced to the lines it writes. */
    private class MemoryPlaceStore : ReadingPlaceStore {
        private val lines = LinkedHashMap<String, String>()
        private val state = MutableStateFlow(0)

        override fun observePlace(editionId: String): Flow<ReadingPlace?> =
            state.map { lines[editionId]?.let { raw -> ReadingPlaceCodec.decode(editionId, raw) } }

        override suspend fun savePlace(place: ReadingPlace) {
            lines[place.editionId] = ReadingPlaceCodec.encode(place)
            state.value += 1
        }

        fun encoded(editionId: String): String = lines.getValue(editionId)

        fun restore(editionId: String, raw: String) {
            lines[editionId] = raw
            state.value += 1
        }
    }
}
