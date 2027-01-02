package com.haoshield.ui.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class WritingTableTest {
    @Test
    fun `a successful intention rolls onto the lake in about a second`() {
        assertEquals(1000, WritingTable.CONFIRM_MS)
    }
}
