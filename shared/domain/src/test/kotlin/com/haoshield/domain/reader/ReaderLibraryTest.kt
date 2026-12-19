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
        assertEquals(
            listOf("zfl_en_2018", "zfl_gb", "jjyz_en", "jjyz_gb"),
            ReaderLibrary.editions.take(4).map { it.id },
        )
        assertEquals(FalunDafaBooks.editions + HongYinBooks.editions, ReaderLibrary.editions)
        assertEquals("zfl_2018_3", FalunDafaBooks.ZhuanFalunEnglish.chapters[3].id)
        assertEquals("zfl_01", FalunDafaBooks.ZhuanFalunChinese.chapters.first().id)
        assertEquals(ReaderLibrary.default, FalunDafaBooks.ZhuanFalunEnglish)
    }

    @Test
    fun `every edition can turn to the previous and next chapter, and stops at the ends`() {
        ReaderLibrary.editions.forEach { edition ->
            val first = edition.chapters.first()
            val last = edition.chapters.last()
            assertEquals(edition.id, null, edition.previous(first.id))
            assertEquals(edition.id, edition.chapters[1], edition.next(first.id))
            assertEquals(edition.id, edition.chapters[edition.chapters.lastIndex - 1], edition.previous(last.id))
            assertEquals(edition.id, null, edition.next(last.id))
        }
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

    @Test
    fun `Hong Yin is six volumes in each language, poems first and scans where the site has no text`() {
        assertEquals(
            listOf("Hong Yin", "Hong Yin II", "Hong Yin III", "Hong Yin IV", "Hong Yin V", "Hong Yin VI"),
            HongYinBooks.editions.filter { it.language == ReaderLanguage.ENGLISH }.map { it.bookTitle },
        )
        assertEquals(
            listOf("洪吟", "洪吟二", "洪吟三", "洪吟四", "洪吟五", "洪吟六"),
            HongYinBooks.editions.filter { it.language == ReaderLanguage.CHINESE_SIMPLIFIED }.map { it.bookTitle },
        )
        assertEquals(73, HongYinBooks.HongYin1English.chapters.size)
        assertEquals(85, HongYinBooks.HongYin2English.chapters.size)
        assertEquals(125, HongYinBooks.HongYin3English.chapters.size)
        assertEquals(141, HongYinBooks.HongYin4English.chapters.size)
        assertEquals(105, HongYinBooks.HongYin5English.chapters.size)
        assertEquals(61, HongYinBooks.HongYin6English.chapters.size)
        assertEquals(72, HongYinBooks.HongYin1Chinese.chapters.size)
        assertEquals(84, HongYinBooks.HongYin2Chinese.chapters.size)
        assertEquals(125, HongYinBooks.HongYin3Chinese.chapters.size)
        assertEquals(150, HongYinBooks.HongYin4Chinese.chapters.size)
        assertEquals(122, HongYinBooks.HongYin5Chinese.chapters.size)
        assertEquals(89, HongYinBooks.HongYin6Chinese.chapters.size)
        assertEquals("hy1_en_001", HongYinBooks.HongYin1English.chapters.first().id)
        assertTrue(HongYinBooks.HongYin1English.chapters.first().url.endsWith("#1"))
        assertEquals("Endnotes", HongYinBooks.HongYin1English.chapters.last().title)
        assertTrue(HongYinBooks.HongYin3Chinese.chapters.first().url.endsWith("/hy3_001.htm"))
        assertEquals("1", HongYinBooks.HongYin3Chinese.chapters.first().title)
        assertTrue(HongYinBooks.HongYin6Chinese.chapters[8].url.endsWith("/hy6-09.htm"))
    }
}
