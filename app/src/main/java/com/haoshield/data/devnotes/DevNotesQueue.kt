package com.haoshield.data.devnotes

/**
 * The in-memory queue of notes. A note is claimed before it is sent, so two flushes cannot
 * POST the same id at once. After a process restart, anything that was in flight is queued
 * again; the stable id is what keeps a retry from looking like a new note.
 */
class DevNotesQueue {
    private val notes = mutableListOf<DevNote>()
    private val inFlight = mutableSetOf<String>()

    fun snapshot(): List<DevNote> = notes.toList()

    fun replaceAll(loaded: List<DevNote>) {
        notes.clear()
        notes.addAll(loaded.map { it.copy() })
        inFlight.clear()
    }

    fun enqueue(note: DevNote) {
        require(notes.none { it.id == note.id }) { "Note id already queued" }
        notes.add(0, note.copy(status = DevNoteStatus.QUEUED))
    }

    fun find(id: String): DevNote? = notes.firstOrNull { it.id == id }

    fun isInFlight(id: String): Boolean = id in inFlight

    /** The oldest queued note that is not already being sent, claimed for this flush. */
    fun claimNext(): DevNote? {
        val note = notes.lastOrNull { it.status == DevNoteStatus.QUEUED && it.id !in inFlight }
            ?: return null
        inFlight.add(note.id)
        return note
    }

    fun claim(id: String): DevNote? {
        val note = notes.firstOrNull { it.id == id } ?: return null
        if (note.status == DevNoteStatus.SENT) return null
        if (id in inFlight) return null
        inFlight.add(id)
        return note
    }

    fun markSent(id: String) {
        update(id, DevNoteStatus.SENT)
        inFlight.remove(id)
    }

    fun markFailed(id: String) {
        update(id, DevNoteStatus.FAILED)
        inFlight.remove(id)
    }

    /** A send that never reached the webhook, or lost the network: wait and try again. */
    fun releaseToQueue(id: String) {
        update(id, DevNoteStatus.QUEUED)
        inFlight.remove(id)
    }

    fun retry(id: String): Boolean {
        val note = notes.firstOrNull { it.id == id } ?: return false
        if (note.status != DevNoteStatus.FAILED) return false
        if (id in inFlight) return false
        update(id, DevNoteStatus.QUEUED)
        return true
    }

    fun recoverInFlight() {
        inFlight.toList().forEach { releaseToQueue(it) }
    }

    private fun update(id: String, status: DevNoteStatus) {
        val index = notes.indexOfFirst { it.id == id }
        if (index >= 0) notes[index] = notes[index].copy(status = status)
    }
}
