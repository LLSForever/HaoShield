package com.haoshield.domain.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FanGeometryTest {

    @Test
    fun `six panels divide the open fan evenly from left to right`() {
        assertEquals(165f, FanGeometry.openAngle(0, 6), 0.01f)
        assertEquals(15f, FanGeometry.openAngle(6, 6), 0.01f)
        assertEquals(25f, FanGeometry.openAngle(0, 6) - FanGeometry.openAngle(1, 6), 0.01f)
    }

    @Test
    fun `five and seven panels still share the same span`() {
        assertEquals(165f, FanGeometry.openAngle(0, 5), 0.01f)
        assertEquals(15f, FanGeometry.openAngle(5, 5), 0.01f)
        assertEquals(165f, FanGeometry.openAngle(0, 7), 0.01f)
        assertEquals(15f, FanGeometry.openAngle(7, 7), 0.01f)
    }

    @Test
    fun `only the far right panel reads outward, the panels left of it read inward`() {
        assertFalse(FanGeometry.readsOutward(0, 6))
        assertFalse(FanGeometry.readsOutward(3, 6))
        assertFalse(FanGeometry.readsOutward(4, 6))
        assertTrue(FanGeometry.readsOutward(5, 6))
    }

    @Test
    fun `a short right-hand label keeps the same rim-to-hub order as its neighbour`() {
        assertEquals("GROK", FanGeometry.lettersRimToHub("GROK", panel = 4, panels = 7))
        assertEquals("GJB", FanGeometry.lettersRimToHub("GJB", panel = 5, panels = 7))
        assertEquals("EZAW", FanGeometry.lettersRimToHub("WAZE", panel = 6, panels = 7))
        assertEquals("GMAIL", FanGeometry.lettersRimToHub("GMAIL", panel = 3, panels = 7))
    }

    @Test
    fun `a thumb past the last panel stays on that panel`() {
        val left = FanGeometry.panelAt(40f, 700f, 204f, 826f, 6, 30f)
        val right = FanGeometry.panelAt(380f, 700f, 204f, 826f, 6, 30f)
        assertEquals(0, left)
        assertEquals(5, right)
        assertNull(FanGeometry.panelAt(204f, 826f, 204f, 826f, 6, 30f))
    }

    @Test
    fun `opening widths keep the ribs in order`() {
        val angles = FanGeometry.ribAngles(listOf(1f, 0.5f, 0f))
        assertTrue(angles[0] > angles[1])
        assertTrue(angles[1] > angles[2])
        assertTrue(angles[2] >= angles[3])
    }
}
