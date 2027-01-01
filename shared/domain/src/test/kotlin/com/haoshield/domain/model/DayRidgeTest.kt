package com.haoshield.domain.model

import org.junit.Assert.assertTrue
import org.junit.Test

class DayRidgeTest {

    @Test
    fun `a missed day falls below the practised days on either side`() {
        val before = DayActivity(epochDay = 10, readingMillis = 20 * 60_000L)
        val missed = DayActivity(epochDay = 11)
        val after = DayActivity(epochDay = 12, gongCount = 1)
        val low = DayRidge.height(missed, practice = true)
        assertTrue(DayRidge.missed(missed, practice = true))
        assertTrue(low < DayRidge.height(before, practice = true))
        assertTrue(low < DayRidge.height(after, practice = true))
    }

    @Test
    fun `the ridge is not a running total`() {
        val quiet = DayActivity(epochDay = 2, readingMillis = 5 * 60_000L)
        val busy = DayActivity(epochDay = 1, readingMillis = 40 * 60_000L)
        assertTrue(DayRidge.height(quiet, practice = true) < DayRidge.height(busy, practice = true))
    }
}
