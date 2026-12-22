package com.haoshield.domain.gong

import kotlinx.coroutines.flow.Flow

/** Where the gong's strike mode lives. Missing values read as [GongStrikeMode.DEFAULT]. */
interface GongStrikeModeStore {

    fun observeStrikeMode(): Flow<GongStrikeMode>

    suspend fun strikeMode(): GongStrikeMode

    suspend fun setStrikeMode(mode: GongStrikeMode)
}
