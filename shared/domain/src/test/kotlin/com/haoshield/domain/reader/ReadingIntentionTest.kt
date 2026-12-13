package com.haoshield.domain.reader

import org.junit.Test
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class ReadingIntentionTest {
    @Test
    fun readingWordsMatch() {
        listOf(
            "Reading",
            "read for an hour",
            "Fa study",
            "fa-study with Lelit",
            "studying the Fa",
            "Study Fa",
            "Zhuan Falun",
            "学法",
            "晚上读书",
        ).forEach { assertTrue(it, ReadingIntention.matches(it)) }
    }

    @Test
    fun otherIntentionsDoNot() {
        listOf(
            "Get ready for work",
            "bake bread",
            "family dinner",
            "fast",
            "garden",
            "",
        ).forEach { assertFalse(it, ReadingIntention.matches(it)) }
    }
}
