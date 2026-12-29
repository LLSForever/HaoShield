package com.haoshield.data.devnotes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DevNotePayloadTest {

    @Test
    fun `a note body carries only the six contract fields`() {
        val json = DevNotePayload.json(
            kind = DevNoteKind.NOTE,
            id = "11111111-1111-1111-1111-111111111111",
            text = "Move the door.",
            screen = "Settings",
            appVersion = "1.0.0",
            createdAt = "2026-12-29T21:00:00Z",
        )
        assertEquals(
            """{"kind":"note","id":"11111111-1111-1111-1111-111111111111","text":"Move the door.","screen":"Settings","appVersion":"1.0.0","createdAt":"2026-12-29T21:00:00Z"}""",
            json,
        )
        assertFalse(json.contains("journal"))
        assertFalse(json.contains("device"))
        assertFalse(json.contains("androidId"))
    }

    @Test
    fun `a test connection uses kind test`() {
        val json = DevNotePayload.json(
            kind = DevNoteKind.TEST,
            id = "22222222-2222-2222-2222-222222222222",
            text = "",
            screen = "Dev notes",
            appVersion = "1.0.0-build.9",
            createdAt = "2026-12-29T21:00:00Z",
        )
        assertEquals(
            """{"kind":"test","id":"22222222-2222-2222-2222-222222222222","text":"","screen":"Dev notes","appVersion":"1.0.0-build.9","createdAt":"2026-12-29T21:00:00Z"}""",
            json,
        )
    }

    @Test
    fun `quotes and newlines in the note are escaped`() {
        val json = DevNotePayload.json(
            kind = DevNoteKind.NOTE,
            id = "id",
            text = "Say \"hello\"\nand go",
            screen = "Home",
            appVersion = "1.0.0",
            createdAt = "2026-12-29T21:00:00Z",
        )
        assertEquals(
            """{"kind":"note","id":"id","text":"Say \"hello\"\nand go","screen":"Home","appVersion":"1.0.0","createdAt":"2026-12-29T21:00:00Z"}""",
            json,
        )
    }

    @Test
    fun `https addresses are accepted and http is refused`() {
        assertEquals("https://example.test/hook", DevNotesUrl.normalize("  https://example.test/hook  "))
        assertEquals(null, DevNotesUrl.normalize("http://example.test/hook"))
        assertEquals(null, DevNotesUrl.normalize("https://"))
        assertEquals(null, DevNotesUrl.normalize("not a url"))
    }
}
