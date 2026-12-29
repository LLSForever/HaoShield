package com.haoshield.data.devnotes

enum class DevNoteStatus {
    QUEUED,
    SENT,
    FAILED,
}

enum class DevNoteKind(val wire: String) {
    NOTE("note"),
    TEST("test"),
}

/**
 * One note the owner wrote. [id] is a UUID created once and reused on every retry, so the
 * webhook can treat a second POST of the same id as the same note.
 */
data class DevNote(
    val id: String,
    val text: String,
    val screen: String,
    val appVersion: String,
    val createdAt: String,
    val status: DevNoteStatus,
)
