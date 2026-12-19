package com.haoshield.domain.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingLanguageGuessTest {

    @Test
    fun `with no reading yet, the phone's language decides`() {
        assertEquals(ReaderLanguage.ENGLISH, ReadingLanguageGuess.guess(emptyList(), "en-AU"))
        assertEquals(ReaderLanguage.CHINESE_SIMPLIFIED, ReadingLanguageGuess.guess(emptyList(), "zh-Hans-CN"))
        assertEquals(ReaderLanguage.CHINESE_SIMPLIFIED, ReadingLanguageGuess.guess(emptyList(), "zh_TW"))
    }

    @Test
    fun `a phone in a language the shelf doesn't carry gets the shelf's first language`() {
        assertEquals(ReaderLanguage.ENGLISH, ReadingLanguageGuess.guess(emptyList(), "fil-PH"))
        assertEquals(ReaderLanguage.ENGLISH, ReadingLanguageGuess.guess(emptyList(), ""))
    }

    @Test
    fun `books already read in one language outweigh the phone's language`() {
        assertEquals(
            ReaderLanguage.CHINESE_SIMPLIFIED,
            ReadingLanguageGuess.guess(listOf("zfl_gb", "jjyz_gb"), "en-US"),
        )
        assertEquals(ReaderLanguage.ENGLISH, ReadingLanguageGuess.guess(listOf("zfl_en_2018"), "zh-CN"))
    }

    @Test
    fun `reading in both languages falls back to the phone's language`() {
        assertEquals(ReaderLanguage.ENGLISH, ReadingLanguageGuess.guess(listOf("zfl_gb", "jjyz_en"), "en-GB"))
        assertEquals(
            ReaderLanguage.CHINESE_SIMPLIFIED,
            ReadingLanguageGuess.guess(listOf("zfl_gb", "jjyz_en"), "zh-CN"),
        )
    }

    @Test
    fun `places in editions no longer on the shelf are ignored`() {
        assertEquals(ReaderLanguage.ENGLISH, ReadingLanguageGuess.guess(listOf("gone_book"), "en-US"))
    }

    @Test
    fun `the shelf lists each language once and finds the first book in each`() {
        assertEquals(listOf(ReaderLanguage.ENGLISH, ReaderLanguage.CHINESE_SIMPLIFIED), ReaderLibrary.languages)
        assertEquals(FalunDafaBooks.ZhuanFalunChinese, ReaderLibrary.defaultFor(ReaderLanguage.CHINESE_SIMPLIFIED))
        val english = ReaderLibrary.editionsIn(ReaderLanguage.ENGLISH)
        assertEquals(FalunDafaBooks.ZhuanFalunEnglish, english[0])
        assertEquals(FalunDafaBooks.EssentialsEnglish, english[1])
        assertEquals(HongYinBooks.HongYin1English, english[2])
        assertEquals(HongYinBooks.HongYin6English, english.last())
    }

    @Test
    fun `phone language codes match on the language, not the region`() {
        assertTrue(ReaderLanguage.ENGLISH.isSpokenBy("EN"))
        assertFalse(ReaderLanguage.ENGLISH.isSpokenBy("eng"))
        assertFalse(ReaderLanguage.CHINESE_SIMPLIFIED.isSpokenBy("en-CN"))
    }
}
