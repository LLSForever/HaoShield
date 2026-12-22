package com.haoshield.domain.repository

import com.haoshield.domain.model.DayActivity
import kotlinx.coroutines.flow.Flow

/** Daily activity for the Reflections stream. Older than a season, a day is let go. */
interface DayActivityStore {
    fun observeDays(): Flow<List<DayActivity>>

    suspend fun addReading(millis: Long, atMillis: Long)

    suspend fun addGong(atMillis: Long)

    suspend fun addPractice(atMillis: Long)

    suspend fun addProtected(millis: Long, atMillis: Long)
}
