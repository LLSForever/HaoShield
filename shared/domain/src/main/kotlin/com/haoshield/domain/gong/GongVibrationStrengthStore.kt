package com.haoshield.domain.gong

import kotlinx.coroutines.flow.Flow

/** Where the gong's vibration strength lives. Missing values read as [GongVibrationStrength.DEFAULT]. */
interface GongVibrationStrengthStore {

    fun observeVibrationStrength(): Flow<GongVibrationStrength>

    suspend fun vibrationStrength(): GongVibrationStrength

    suspend fun setVibrationStrength(strength: GongVibrationStrength)
}
