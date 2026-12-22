package com.haoshield.domain.repository

import com.haoshield.domain.model.JournalEntry
import kotlinx.coroutines.flow.Flow

interface JournalRepository {
    fun observeEntries(): Flow<List<JournalEntry>>

    suspend fun getEntry(id: Long): JournalEntry?

    suspend fun saveEntry(entry: JournalEntry): JournalEntry

    suspend fun deleteEntry(id: Long)

    /**
     * Kept for older callers. Journal pages are permanent until the person deletes them, so this
     * no longer removes anything.
     */
    suspend fun pruneEntriesBefore(cutoffEpochMillis: Long)
}
