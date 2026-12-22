package com.haoshield.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenRestTest {

    @Test
    fun `rest is offered only on an awake, unblocked screen`() {
        assertTrue(ScreenRest.canEnter(resting = false, blocked = false))
        assertFalse(ScreenRest.canEnter(resting = true, blocked = false))
        assertFalse(ScreenRest.canEnter(resting = false, blocked = true))
        assertFalse(ScreenRest.canEnter(resting = true, blocked = true))
    }

    @Test
    fun `the shared rest values stay the ones the session screen already uses`() {
        assertEquals(0.01f, ScreenRest.BRIGHTNESS)
        assertEquals(20_000L, ScreenRest.HINT_MILLIS)
        assertEquals("Tap anywhere to rest the screen.", ScreenRest.HINT)
        assertEquals("Rest the screen", ScreenRest.REST_LABEL)
        assertEquals("Show the practice", ScreenRest.WAKE_PRACTICE)
    }
}
