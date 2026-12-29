package com.haoshield.data.devnotes

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevNotesQueueTest {

    @Test
    fun `a written note stays queued until a send succeeds`() = runTest {
        val queue = DevNotesQueue()
        val transport = RecordingTransport(DevNotesSendOutcome.SENT)
        val flush = DevNotesFlush(queue, transport)
        queue.enqueue(note("a"))

        assertEquals(DevNoteStatus.QUEUED, queue.find("a")!!.status)

        flush.flush(enabled = true, url = URL, key = KEY, online = true)

        assertEquals(DevNoteStatus.SENT, queue.find("a")!!.status)
        assertEquals(1, transport.bodies.size)
        assertTrue(transport.bodies.single().contains("\"id\":\"a\""))
    }

    @Test
    fun `offline notes stay queued and send when the connection returns`() = runTest {
        val queue = DevNotesQueue()
        val transport = RecordingTransport(DevNotesSendOutcome.SENT)
        val flush = DevNotesFlush(queue, transport)
        queue.enqueue(note("a"))

        flush.flush(enabled = true, url = URL, key = KEY, online = false)
        assertEquals(DevNoteStatus.QUEUED, queue.find("a")!!.status)
        assertTrue(transport.bodies.isEmpty())

        flush.flush(enabled = true, url = URL, key = KEY, online = true)
        assertEquals(DevNoteStatus.SENT, queue.find("a")!!.status)
        assertEquals(1, transport.bodies.size)
    }

    @Test
    fun `a refused webhook marks the note failed and retry reuses the same id`() = runTest {
        val queue = DevNotesQueue()
        val transport = RecordingTransport(DevNotesSendOutcome.FAILED)
        val flush = DevNotesFlush(queue, transport)
        queue.enqueue(note("stable-id"))

        flush.flush(enabled = true, url = URL, key = KEY, online = true)
        assertEquals(DevNoteStatus.FAILED, queue.find("stable-id")!!.status)

        transport.outcome = DevNotesSendOutcome.SENT
        flush.retry("stable-id", enabled = true, url = URL, key = KEY, online = true)

        assertEquals(DevNoteStatus.SENT, queue.find("stable-id")!!.status)
        assertEquals(2, transport.bodies.size)
        assertTrue(transport.bodies.all { it.contains("\"id\":\"stable-id\"") })
    }

    @Test
    fun `a dropped connection leaves the note queued rather than failed`() = runTest {
        val queue = DevNotesQueue()
        val transport = RecordingTransport(DevNotesSendOutcome.RETRY_LATER)
        val flush = DevNotesFlush(queue, transport)
        queue.enqueue(note("a"))

        flush.flush(enabled = true, url = URL, key = KEY, online = true)

        assertEquals(DevNoteStatus.QUEUED, queue.find("a")!!.status)
    }

    @Test
    fun `the same id cannot be claimed twice while a send is in flight`() {
        val queue = DevNotesQueue()
        queue.enqueue(note("a"))
        val first = queue.claim("a")
        val second = queue.claim("a")
        assertEquals("a", first!!.id)
        assertEquals(null, second)
        assertTrue(queue.isInFlight("a"))
        queue.markSent("a")
        assertFalse(queue.isInFlight("a"))
        assertEquals(null, queue.claim("a"))
    }

    @Test
    fun `nothing is sent unless Dev notes is enabled and set up`() = runTest {
        val queue = DevNotesQueue()
        val transport = RecordingTransport(DevNotesSendOutcome.SENT)
        val flush = DevNotesFlush(queue, transport)
        queue.enqueue(note("a"))

        flush.flush(enabled = false, url = URL, key = KEY, online = true)
        flush.flush(enabled = true, url = null, key = KEY, online = true)
        flush.flush(enabled = true, url = URL, key = "", online = true)
        flush.flush(enabled = true, url = "http://example.test/hook", key = KEY, online = true)

        assertEquals(DevNoteStatus.QUEUED, queue.find("a")!!.status)
        assertTrue(transport.bodies.isEmpty())
    }

    @Test
    fun `notes are saved and restored with their status`() {
        val original = listOf(
            note("a").copy(status = DevNoteStatus.SENT, text = "Say \"hi\""),
            note("b").copy(status = DevNoteStatus.FAILED),
        )
        val restored = DevNotesCodec.decode(DevNotesCodec.encode(original))
        assertEquals(original, restored)
    }

    private fun note(id: String) = DevNote(
        id = id,
        text = "Change the spacing.",
        screen = "Home",
        appVersion = "1.0.0",
        createdAt = "2026-12-29T21:00:00Z",
        status = DevNoteStatus.QUEUED,
    )

    private class RecordingTransport(
        var outcome: DevNotesSendOutcome,
    ) : DevNotesTransport {
        val bodies = mutableListOf<String>()

        override suspend fun send(url: String, key: String, body: String): DevNotesSendOutcome {
            bodies += body
            return outcome
        }
    }

    private companion object {
        const val URL = "https://example.test/hook"
        const val KEY = "secret"
    }
}
