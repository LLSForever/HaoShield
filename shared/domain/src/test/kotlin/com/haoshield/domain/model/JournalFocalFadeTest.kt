package com.haoshield.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalFocalFadeTest {

    @Test
    fun `the top reading slot is at full opacity`() {
        assertEquals(JournalFocalFade.FOCAL_ALPHA, JournalFocalFade.opacityForDistance(0f), 0.0001f)
        assertEquals(
            JournalFocalFade.FOCAL_ALPHA,
            JournalFocalFade.opacityForItem(
                itemIndex = 0,
                firstVisibleIndex = 0,
                firstVisibleOffset = 0,
                firstVisibleSize = 100,
            ),
            0.0001f,
        )
    }

    @Test
    fun `the next two entries step down, and further ones recede`() {
        assertEquals(JournalFocalFade.SECOND_ALPHA, JournalFocalFade.opacityForDistance(1f), 0.0001f)
        assertEquals(JournalFocalFade.THIRD_ALPHA, JournalFocalFade.opacityForDistance(2f), 0.0001f)
        assertEquals(JournalFocalFade.RECEDING_ALPHA, JournalFocalFade.opacityForDistance(3f), 0.0001f)
        assertEquals(JournalFocalFade.RECEDING_ALPHA, JournalFocalFade.opacityForDistance(8f), 0.0001f)
    }

    @Test
    fun `the named steps sit in the ranges the page asked for`() {
        assertTrue(JournalFocalFade.SECOND_ALPHA in 0.68f..0.72f)
        assertTrue(JournalFocalFade.THIRD_ALPHA in 0.25f..0.30f)
        assertTrue(JournalFocalFade.RECEDING_ALPHA in 0.10f..0.15f)
    }

    @Test
    fun `as the first item scrolls away, the next one rises toward full opacity`() {
        val halfway = JournalFocalFade.opacityForItem(
            itemIndex = 1,
            firstVisibleIndex = 0,
            firstVisibleOffset = 50,
            firstVisibleSize = 100,
        )
        assertTrue(halfway > JournalFocalFade.SECOND_ALPHA)
        assertTrue(halfway < JournalFocalFade.FOCAL_ALPHA)

        val arrived = JournalFocalFade.opacityForItem(
            itemIndex = 1,
            firstVisibleIndex = 1,
            firstVisibleOffset = 0,
            firstVisibleSize = 100,
        )
        assertEquals(JournalFocalFade.FOCAL_ALPHA, arrived, 0.0001f)
    }

    @Test
    fun `an item leaving the top slot stays fully present until it is gone`() {
        assertEquals(
            JournalFocalFade.FOCAL_ALPHA,
            JournalFocalFade.opacityForItem(
                itemIndex = 0,
                firstVisibleIndex = 0,
                firstVisibleOffset = 40,
                firstVisibleSize = 100,
            ),
            0.0001f,
        )
    }

    @Test
    fun `a missing first-item size does not invent a scroll fraction`() {
        assertEquals(
            0f,
            JournalFocalFade.distance(
                itemIndex = 0,
                firstVisibleIndex = 0,
                firstVisibleOffset = 40,
                firstVisibleSize = 0,
            ),
            0.0001f,
        )
    }
}
