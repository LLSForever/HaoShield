package com.haoshield.domain.repository

import com.haoshield.domain.model.DayActivity
import kotlinx.coroutines.flow.Flow

/** Daily activity for the Reflections stream. Older than a season, a day is let go. */
interface DayActivityStore {
    fun observeDays(): Flow<List<DayActivity>>

    suspend fun addReading(millis: Long, atMillis: Long)

    suspend fun addGong(atMillis: Long)

    /** Occurrence keys already written to the Gong count, pruned with the kept days. */
    suspend fun countedSrtKeys(): Set<String>

    /** Remembers [key] so the same SRT occurrence is not counted twice. */
    suspend fun rememberSrtKey(key: String)

    /**
     * Counts one SRT occurrence on the local day it began, unless [key] is already stored.
     * The count and the key are written together so a kill between them cannot double it.
     */
    suspend fun addSrtGong(atMillis: Long, key: String): Boolean

    suspend fun addPractice(atMillis: Long)

    suspend fun addProtected(millis: Long, atMillis: Long)
}
