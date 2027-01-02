package com.haoshield.ui.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class DaySwipeTest {

    @Test
    fun `swipe left moves later and swipe right moves earlier`() {
        assertEquals(1, daySwipeDelta(-80f, 56f))
        assertEquals(-1, daySwipeDelta(80f, 56f))
        assertEquals(0, daySwipeDelta(20f, 56f))
    }
}
