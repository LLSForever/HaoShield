package com.haoshield.domain.launcher

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PebblePlacementTest {

    @Test
    fun `the stone stays on screen above a normal navigation bar`() {
        val place = PebblePlacement.place(
            widthPx = 1080f,
            heightPx = 2400f,
            density = 2.75f,
            navigationBarBottomPx = 48f,
        )
        assertNotNull(place)
        place!!
        assertTrue(place.pivotY + place.stoneRadius < 2400f)
        assertTrue(place.pivotY - place.stoneRadius > 0f)
        assertTrue(place.pivotX == 540f)
    }

    @Test
    fun `an enormous first inset does not push the stone off the screen`() {
        val place = PebblePlacement.place(
            widthPx = 1080f,
            heightPx = 2400f,
            density = 2.75f,
            navigationBarBottomPx = 2400f,
        )
        assertNotNull(place)
        place!!
        assertTrue(place.bottomInsetPx == 0f)
        assertTrue(place.pivotY + place.stoneRadius <= 2400f)
        assertTrue(place.pivotY > 2000f)
    }

    @Test
    fun `a screen with no size yet draws nothing`() {
        assertNull(PebblePlacement.place(0f, 0f, 2.75f, 0f))
    }
}
