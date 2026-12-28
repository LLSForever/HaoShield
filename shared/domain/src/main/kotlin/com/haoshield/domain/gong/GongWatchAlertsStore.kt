package com.haoshield.domain.gong

import kotlinx.coroutines.flow.Flow

/**
 * Whether each gong strike also posts a brief notification so a paired watch can buzz.
 *
 * Off until chosen: a phone that has never asked keeps the sitting notice it already had.
 */
interface GongWatchAlertsStore {

    fun observeWatchAlerts(): Flow<Boolean>

    suspend fun watchAlerts(): Boolean

    suspend fun setWatchAlerts(enabled: Boolean)
}
