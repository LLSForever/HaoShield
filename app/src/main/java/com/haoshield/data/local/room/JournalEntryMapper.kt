package com.haoshield.data.local.room

import com.haoshield.domain.model.JournalEntry
import com.haoshield.domain.model.JournalEntryType

fun JournalEntryEntity.toDomain(): JournalEntry =
    JournalEntry(
        id = id,
        content = content,
        createdAtEpochMillis = createdAtEpochMillis,
        sessionId = sessionId,
        type = runCatching { JournalEntryType.valueOf(type) }.getOrDefault(JournalEntryType.REFLECTION),
        unblockedPackageName = unblockedPackageName,
        title = title,
        updatedAtEpochMillis = if (updatedAtEpochMillis > 0L) updatedAtEpochMillis else createdAtEpochMillis,
    )

fun JournalEntry.toEntity(): JournalEntryEntity =
    JournalEntryEntity(
        id = id,
        content = content,
        createdAtEpochMillis = createdAtEpochMillis,
        sessionId = sessionId,
        type = type.name,
        unblockedPackageName = unblockedPackageName,
        title = title,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )
