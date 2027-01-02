package com.haoshield.ui.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WritingTableTest {
    @Test
    fun `a successful intention rolls onto the lake in about a second`() {
        assertEquals(1000, WritingTable.CONFIRM_MS)
    }

    @Test
    fun `the lifted brush still clears the question`() {
        // Lift plus the rotated tip's rise stays inside the reserved clearance.
        assertTrue(WritingTable.BRUSH_CLEARANCE_DP >= WritingTable.BRUSH_LIFT_DP + 12)
    }

    @Test
    fun `the paper stays tall enough for several lines while the keyboard is up`() {
        // Four lines of the 30sp writing hand, plus the sheet's own padding.
        assertTrue(WritingTable.SHEET_MIN_KEYBOARD_DP >= 120)
        assertTrue(WritingTable.SHEET_MIN_KEYBOARD_DP <= 160)
    }
}
