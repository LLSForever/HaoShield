package com.haoshield.domain.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderLibraryTest {

    @Test
    fun `edition ids are unique, and chapter ids unique within each edition`() {
        val ids = ReaderLibrary.editions.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        ReaderLibrary.editions.forEach { edition ->
            val chapterIds = edition.chapters.map { it.id }
            assertEquals(edition.id, chapterIds.size, chapterIds.toSet().size)
        }
    }

    @Test
    fun `existing editions keep their ids, so saved places still open`() {
        assertEquals(listOf("zfl_en_2018", "zfl_gb", "jjyz_en", "jjyz_gb"), ReaderLibrary.editions.map { it.id })
        assertEquals("zfl_2018_3", FalunDafaBooks.ZhuanFalunEnglish.chapters[3].id)
        assertEquals("zfl_01", FalunDafaBooks.ZhuanFalunChinese.chapters.first().id)
        assertEquals(ReaderLibrary.default, FalunDafaBooks.ZhuanFalunEnglish)
    }

    @Test
    fun `Essentials has all eighty articles in both editions, in the site's order`() {
        listOf(FalunDafaBooks.EssentialsEnglish, FalunDafaBooks.EssentialsChinese).forEach { edition ->
            assertEquals(80, edition.chapters.size)
            assertTrue(edition.chapters.all { it.url.startsWith("https://") && it.title.isNotBlank() })
        }
        assertEquals("https://en.falundafa.org/eng/jjyz80.htm", FalunDafaBooks.EssentialsEnglish.chapters.last().url)
        assertEquals("https://gb.falundafa.org/chigb/jjyz_01.htm", FalunDafaBooks.EssentialsChinese.chapters.first().url)
        assertEquals("jjyz_01", FalunDafaBooks.EssentialsChinese.chapters.first().id)
    }
}
