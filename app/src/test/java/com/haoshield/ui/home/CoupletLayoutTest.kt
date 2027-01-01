package com.haoshield.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoupletLayoutTest {

    @Test
    fun `the reference screen keeps the measured step, gap and top`() {
        val metrics = CoupletLayout.metrics(408f, 883f, showsPractice = true)
        assertEquals(210f, metrics.top, 0.01f)
        assertEquals(15f, metrics.step, 0.01f)
        assertEquals(32f, metrics.gap, 0.01f)
        assertTrue(CoupletLayout.clearsSky(408f, 883f, showsPractice = true))
    }

    @Test
    fun `a short narrow screen tightens the letters before they meet the sun`() {
        val metrics = CoupletLayout.metrics(360f, 640f, showsPractice = true)
        assertTrue(metrics.step < CoupletLayout.STEP)
        assertTrue(CoupletLayout.clearsSky(360f, 640f, showsPractice = true))
        assertTrue(CoupletLayout.clearsSky(360f, 640f, showsPractice = false))
    }

    @Test
    fun `dawn dusk day and night stay clear on a tall phone`() {
        assertTrue(CoupletLayout.clearsSky(412f, 915f, showsPractice = true))
        assertTrue(CoupletLayout.clearsSky(393f, 851f, showsPractice = true))
        val tightened = CoupletLayout.metrics(393f, 851f, showsPractice = true)
        assertTrue(tightened.step <= CoupletLayout.STEP)
        val bottom = CoupletLayout.linkBottom(210f, 15f, 32f, showsPractice = true)
        // Settings is the longer left column: 16 letters and one gap.
        assertEquals(210f + 16f * 15f + 32f, bottom, 0.01f)
    }
}
