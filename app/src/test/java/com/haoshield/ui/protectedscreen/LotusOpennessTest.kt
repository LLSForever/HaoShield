package com.haoshield.ui.protectedscreen

import org.junit.Assert.assertEquals
import org.junit.Test

class LotusOpennessTest {

    @Test
    fun `the lotus opens fully at one hour and stays open`() {
        assertEquals(0f, lotusOpenness(0L), 0.001f)
        assertEquals(0.5f, lotusOpenness(30 * 60 * 1000L), 0.001f)
        assertEquals(1f, lotusOpenness(60 * 60 * 1000L), 0.001f)
        assertEquals(1f, lotusOpenness(90 * 60 * 1000L), 0.001f)
    }

    @Test
    fun `a planned length opens the lotus at that time`() {
        assertEquals(1f, lotusOpenness(20 * 60 * 1000L, plannedMillis = 20 * 60 * 1000L), 0.001f)
    }
}
