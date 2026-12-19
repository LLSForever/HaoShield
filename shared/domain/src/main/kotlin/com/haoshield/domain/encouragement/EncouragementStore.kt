package com.haoshield.domain.encouragement

import kotlinx.coroutines.flow.Flow

/**
 * The small record behind the encouragement line. It lives on the phone with the other stores:
 * no account, and nothing sent. Daily amounts older than the open window are not kept here.
 */
interface EncouragementStore {
    fun observeHeader(): Flow<EncouragementHeader>

    suspend fun addReading(millis: Long, atMillis: Long)

    suspend fun addSitting(atMillis: Long)
}
