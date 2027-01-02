package com.haoshield.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FanReadoutLayoutTest {

    @Test
    fun `the readout starts a clear gap under the measured glyph`() {
        val density = 3f
        val haoBottom = 1200f
        val place = FanReadoutLayout.place(
            haoBottomPx = haoBottom,
            ceilingPx = 1800f,
            density = density,
            nameHeightPx = 16f * density,
        )
        val gapDp = (place.topPx - haoBottom) / density
        assertTrue(gapDp in 10f..12f)
        assertEquals(FanReadoutLayout.ICON_DP * density, place.iconPx, 0.01f)
    }

    @Test
    fun `a taller glyph from font scale pushes the readout down with it`() {
        val density = 2.75f
        val ceiling = 1600f
        val name = 18f * density
        val normal = FanReadoutLayout.place(900f, ceiling, density, name)
        val scaled = FanReadoutLayout.place(980f, ceiling, density, name)
        assertEquals(80f, scaled.topPx - normal.topPx, 0.01f)
        assertTrue(scaled.topPx >= 980f + 10f * density)
    }

    @Test
    fun `a short gap shrinks the icon toward 32dp before the readout meets the ceiling`() {
        val density = 3f
        val haoBottom = 1400f
        val name = 16f * density
        val top = haoBottom + FanReadoutLayout.GAP_DP * density
        // Room for a 34dp icon, the name gap, and the name, but not the full 38dp icon.
        val ceiling = top + 34f * density + FanReadoutLayout.NAME_GAP_DP * density + name
        val place = FanReadoutLayout.place(haoBottom, ceiling, density, name)
        assertEquals(34f * density, place.iconPx, 0.01f)
        assertTrue(place.iconPx >= FanReadoutLayout.MIN_ICON_DP * density)
        val bottom = place.topPx + place.iconPx + FanReadoutLayout.NAME_GAP_DP * density + name
        assertTrue(bottom <= ceiling + 0.01f)
        assertTrue(place.topPx >= haoBottom + 10f * density)
    }

    @Test
    fun `a phone-sized screen keeps the readout under 好 and above the treeline`() {
        val density = 3f
        val width = 1080f
        val height = 2424f
        // Measured on Louis's phone screenshot: the laid-out 好 ends near y=1334.
        val haoBottom = 1334f
        val ceiling = FanReadoutLayout.ceiling(width, height, density, navigationBarBottomPx = 48f * density)
        val name = 16f * density
        val place = FanReadoutLayout.place(haoBottom, ceiling, density, name)
        val bottom = place.topPx + place.iconPx + FanReadoutLayout.NAME_GAP_DP * density + name
        assertTrue(place.topPx >= haoBottom + 10f * density)
        assertTrue(bottom <= ceiling + 0.01f)
        assertTrue(place.iconPx >= FanReadoutLayout.MIN_ICON_DP * density)
        assertTrue(ceiling < FanReadoutLayout.landscapeInkTop(width, height))
    }
}
