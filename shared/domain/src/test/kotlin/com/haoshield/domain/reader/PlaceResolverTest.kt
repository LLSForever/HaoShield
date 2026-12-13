package com.haoshield.domain.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

// Made-up text only: the real book is never part of the repository.
class PlaceResolverTest {

    private fun chapter(vararg texts: Pair<String?, String>) = texts.mapIndexed { i, (section, text) ->
        ReaderBlock(index = i, kind = ReaderBlock.Kind.PARAGRAPH, text = text, section = section)
    }

    private fun placeAt(blocks: List<ReaderBlock>, index: Int) = ReadingPlace(
        editionId = "e",
        chapterId = "c",
        section = blocks[index].section,
        paragraphIndex = index,
        fingerprint = PlaceFingerprint.of(blocks[index].text),
        offsetFraction = 0.3f,
        savedAtMillis = 0,
    )

    private val original = chapter(
        null to "A river runs past the old mill.",
        "1" to "The miller wakes before the sun and sweeps the floor of the mill.",
        "1" to "Grain arrives on carts from the hills to the north.",
        "2" to "In winter the wheel freezes and the village waits.",
        "2" to "The children skate on the pond behind the church.",
    )

    @Test
    fun `an unchanged chapter resolves to the same paragraph`() {
        assertEquals(3, PlaceResolver.resolve(placeAt(original, 3), original))
    }

    @Test
    fun `a paragraph inserted above moves the place with its text`() {
        val revised = chapter(
            null to "A river runs past the old mill.",
            null to "A new opening paragraph was added here by the editors.",
            "1" to "The miller wakes before the sun and sweeps the floor of the mill.",
            "1" to "Grain arrives on carts from the hills to the north.",
            "2" to "In winter the wheel freezes and the village waits.",
            "2" to "The children skate on the pond behind the church.",
        )
        assertEquals(4, PlaceResolver.resolve(placeAt(original, 3), revised))
    }

    @Test
    fun `a punctuation fix leaves the fingerprint unchanged`() {
        assertEquals(
            PlaceFingerprint.of("In winter the wheel freezes and the village waits."),
            PlaceFingerprint.of("In winter, the wheel freezes — and the village waits"),
        )
    }

    @Test
    fun `an edit late in the paragraph still finds it by its opening`() {
        val place = placeAt(original, 1)
        val revised = chapter(
            null to "A river runs past the old mill.",
            null to "Another paragraph pushes everything down by one.",
            "1" to "The miller wakes before the sun and sweeps the floor of the mill every day.",
            "1" to "Grain arrives on carts from the hills to the north.",
        )
        assertNotEquals(place.fingerprint, PlaceFingerprint.of(revised[2].text))
        assertEquals(2, PlaceResolver.resolve(place, revised))
    }

    @Test
    fun `a paragraph that is gone falls back to the old position within the chapter`() {
        val shorter = chapter(null to "Only one paragraph is left now.")
        assertEquals(0, PlaceResolver.resolve(placeAt(original, 4), shorter))
    }

    @Test
    fun `Chinese text keeps its characters in the fingerprint`() {
        val fp = PlaceFingerprint.of("　　山中有一座小庙，庙里住着一位老人。")
        assertEquals("山中有一座小庙庙里住着一位老人", fp.substringBefore('#'))
    }

    @Test
    fun `settings stay inside their ranges`() {
        val s = ReaderSettings.defaultsFor(ReaderLanguage.ENGLISH)
        assertEquals(ReaderSettings.MAX_TEXT_SP, s.withTextSize(99).textSizeSp)
        assertEquals(ReaderSettings.MIN_LINE_SPACING, s.withLineSpacing(0.5f).lineSpacing)
        assertEquals(1.7f, s.withLineSpacing(1.6f + 0.1f).lineSpacing)
    }
}
