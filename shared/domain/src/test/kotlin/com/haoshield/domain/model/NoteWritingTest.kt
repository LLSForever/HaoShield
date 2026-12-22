package com.haoshield.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteWritingTest {

    @Test
    fun `a journal page can hold several paragraphs`() {
        val page = "A paragraph.\n\n".repeat(40)
        assertTrue(NoteWriting.allows(page))
        assertEquals(page, NoteWriting.keep(page))
    }

    @Test
    fun `the old sentence-length intention cap is gone`() {
        val intention = "x".repeat(500)
        assertTrue(intention.length > 120)
        assertTrue(NoteWriting.allows(intention))
        assertEquals(intention, NoteWriting.keep(intention))
    }

    @Test
    fun `writing past the lifted ceiling is kept up to the ceiling`() {
        val overflow = "y".repeat(NoteWriting.MAX_CHARS + 25)
        assertFalse(NoteWriting.allows(overflow))
        assertEquals(NoteWriting.MAX_CHARS, NoteWriting.keep(overflow).length)
    }
}
