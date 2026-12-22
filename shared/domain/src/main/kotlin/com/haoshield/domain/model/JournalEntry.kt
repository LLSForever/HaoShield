package com.haoshield.domain.model

enum class JournalEntryType {
    UNBLOCK,
    REFLECTION,
    EMERGENCY_EXIT,
    /** A kept library page: an intention that grew, a session note, or a page begun by hand. */
    JOURNAL,
}

data class JournalEntry(
    val id: Long = 0L,
    val content: String,
    val createdAtEpochMillis: Long,
    val sessionId: Long? = null,
    val type: JournalEntryType = JournalEntryType.REFLECTION,
    val unblockedPackageName: String? = null,
    val title: String? = null,
    val updatedAtEpochMillis: Long = createdAtEpochMillis,
)
