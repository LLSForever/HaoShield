package com.haoshield.data.devnotes

enum class DevNotesSendOutcome {
    /** The webhook answered with a 2xx. */
    SENT,

    /** Offline, timed out, or the connection dropped. Leave the note queued. */
    RETRY_LATER,

    /** The webhook refused, redirected, or the address is unusable. */
    FAILED,
}

fun interface DevNotesTransport {
    suspend fun send(url: String, key: String, body: String): DevNotesSendOutcome
}
