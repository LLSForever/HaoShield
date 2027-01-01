package com.haoshield.ui.protectedscreen

import org.junit.Assert.assertEquals
import org.junit.Test

class LotusOpennessTest {

    @Test
    fun `each half minute moves to the next flower frame`() {
        assertEquals(0, lotusFrameIndex(0L))
        assertEquals(0, lotusFrameIndex(29_999L))
        assertEquals(1, lotusFrameIndex(30_000L))
        assertEquals(40, lotusFrameIndex(20 * 60_000L))
        assertEquals(80, lotusFrameIndex(40 * 60_000L))
        assertEquals(120, lotusFrameIndex(60 * 60_000L))
        assertEquals(120, lotusFrameIndex(90 * 60_000L))
    }
}
