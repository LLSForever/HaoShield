package com.haoshield.domain.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherScrubTest {

    @Test
    fun `a hold starts on favourites, or on the empty hint when there are none`() {
        assertEquals(HoldBand.FAVOURITES, LauncherScrub.startBand(3))
        assertEquals(HoldBand.EMPTY_HINT, LauncherScrub.startBand(0))
        assertEquals(1, LauncherScrub.rowCount(HoldBand.EMPTY_HINT, 0, 40))
        assertEquals(3, LauncherScrub.rowCount(HoldBand.FAVOURITES, 3, 40))
    }

    @Test
    fun `the finger maps to the row under it, first row at the bottom`() {
        // Strip from y=100 to y=400, rows of 50. Bottom row is index 0.
        assertEquals(0, LauncherScrub.rowAt(390f, 400f, 0f, 50f, 6))
        assertEquals(1, LauncherScrub.rowAt(340f, 400f, 0f, 50f, 6))
        assertEquals(5, LauncherScrub.rowAt(110f, 400f, 0f, 50f, 6))
    }

    @Test
    fun `hysteresis keeps the highlight until the finger clears the boundary`() {
        val held = LauncherScrub.settle(
            current = 1,
            proposed = 2,
            fingerY = 298f,
            stripBottom = 400f,
            scroll = 0f,
            rowHeight = 50f,
            hysteresis = 8f,
        )
        assertEquals(1, held)

        val moved = LauncherScrub.settle(
            current = 1,
            proposed = 2,
            fingerY = 280f,
            stripBottom = 400f,
            scroll = 0f,
            rowHeight = 50f,
            hysteresis = 8f,
        )
        assertEquals(2, moved)
    }

    @Test
    fun `edge speed is zero in the middle and grows toward the edges`() {
        assertEquals(0f, LauncherScrub.edgeSpeed(250f, 100f, 400f, 40f, 800f))
        assertTrue(LauncherScrub.edgeSpeed(110f, 100f, 400f, 40f, 800f) < 0f)
        assertTrue(LauncherScrub.edgeSpeed(390f, 100f, 400f, 40f, 800f) > 0f)
    }

    @Test
    fun `sliding past the top of favourites opens all apps`() {
        assertEquals(
            HoldBand.OTHERS,
            LauncherScrub.bandAfterSlide(HoldBand.FAVOURITES, fingerY = 80f, stripTop = 100f, favouriteCount = 2),
        )
        assertEquals(
            HoldBand.OTHERS,
            LauncherScrub.bandAfterSlide(HoldBand.EMPTY_HINT, fingerY = 80f, stripTop = 100f, favouriteCount = 0),
        )
        assertEquals(
            HoldBand.FAVOURITES,
            LauncherScrub.bandAfterSlide(HoldBand.FAVOURITES, fingerY = 200f, stripTop = 100f, favouriteCount = 2),
        )
    }
}
