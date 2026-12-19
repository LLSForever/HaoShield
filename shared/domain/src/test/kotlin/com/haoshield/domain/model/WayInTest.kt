package com.haoshield.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WayInTest {

    @Test
    fun `an existing install with no stored choice is the practice path`() {
        assertEquals(WayIn.PRACTISE, WayIn.resolve(stored = null, hasSeenIntro = true))
    }

    @Test
    fun `a new install is not given a path before the choice`() {
        assertNull(WayIn.resolve(stored = null, hasSeenIntro = false))
    }

    @Test
    fun `a stored choice wins, including before the introduction is finished`() {
        assertEquals(WayIn.QUIET, WayIn.resolve(WayIn.QUIET, hasSeenIntro = false))
        assertEquals(WayIn.LEARN, WayIn.resolve(WayIn.LEARN, hasSeenIntro = true))
    }

    @Test
    fun `only the practice path opens the books and the exercises`() {
        assertEquals(true, WayIn.PRACTISE.opensPractice)
        assertEquals(false, WayIn.QUIET.opensPractice)
        assertEquals(false, WayIn.LEARN.opensPractice)
    }

    @Test
    fun `an unknown stored name is not a choice`() {
        assertNull(WayIn.fromStored(null))
        assertNull(WayIn.fromStored("branch"))
        assertEquals(WayIn.PRACTISE, WayIn.fromStored("PRACTISE"))
    }
}
