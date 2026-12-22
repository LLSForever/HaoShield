package com.haoshield.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalLibraryTest {

    @Test
    fun `a written title is the name of the page`() {
        val entry = JournalEntry(
            content = "The body begins here.",
            createdAtEpochMillis = 1L,
            title = "Morning sitting",
        )
        assertEquals("Morning sitting", JournalLibrary.displayTitle(entry))
        assertEquals("The body begins here.", JournalLibrary.preview(entry))
    }

    @Test
    fun `an untitled page borrows its first line`() {
        val entry = JournalEntry(
            content = "Time with my daughter.\nWe read together.",
            createdAtEpochMillis = 1L,
        )
        assertEquals("Time with my daughter.", JournalLibrary.displayTitle(entry))
        assertEquals("We read together.", JournalLibrary.preview(entry))
    }

    @Test
    fun `an empty page is untitled`() {
        val entry = JournalEntry(content = "  \n", createdAtEpochMillis = 1L)
        assertEquals(JournalLibrary.UNTITLED, JournalLibrary.displayTitle(entry))
        assertEquals("", JournalLibrary.preview(entry))
    }

    @Test
    fun `the session page is the latest kept writing for that sitting`() {
        val older = JournalEntry(
            id = 1L,
            content = "intention",
            createdAtEpochMillis = 1L,
            sessionId = 9L,
            type = JournalEntryType.JOURNAL,
            updatedAtEpochMillis = 1L,
        )
        val newer = older.copy(id = 2L, content = "intention\n\nand then", updatedAtEpochMillis = 5L)
        val unblock = JournalEntry(
            id = 3L,
            content = "need maps",
            createdAtEpochMillis = 6L,
            sessionId = 9L,
            type = JournalEntryType.UNBLOCK,
            updatedAtEpochMillis = 6L,
        )
        assertEquals(newer, JournalLibrary.sessionPage(listOf(older, newer, unblock), 9L))
        assertNull(JournalLibrary.sessionPage(listOf(unblock), 9L))
    }
}
