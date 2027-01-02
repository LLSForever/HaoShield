package com.haoshield.data.service.accessibility

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LakeOverlayTimingTest {

    @Test
    fun `the melt finishes in about a second`() {
        assertEquals(1000L, LakeSceneView.MELT_MS)
    }

    @Test
    fun `the design canvas keeps the question in the sky and the actions on the water`() {
        assertTrue(LakeOverlayLayout.HAO_Y < LakeOverlayLayout.SETTLED_Y)
        assertTrue(LakeOverlayLayout.SETTLED_Y < LakeOverlayLayout.BREATH_Y)
        assertTrue(LakeOverlayLayout.BREATH_Y < LakeOverlayLayout.STEP_Y)
        assertTrue(LakeOverlayLayout.STEP_Y < LakeOverlayLayout.UNBLOCK_Y)
        assertTrue(LakeOverlayLayout.UNBLOCK_Y < 1f)
    }
}
