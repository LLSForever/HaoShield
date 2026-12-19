package com.haoshield.domain.repository

import com.haoshield.domain.model.BlockingMode
import com.haoshield.domain.model.ThemePreference
import com.haoshield.domain.model.WayIn
import kotlinx.coroutines.flow.Flow

/**
 * User preferences: the active blocking mode and session defaults.
 */
interface SettingsRepository {
    fun observeBlockingMode(): Flow<BlockingMode>

    suspend fun setBlockingMode(mode: BlockingMode)

    fun observeAmbientSoundEnabled(): Flow<Boolean>

    suspend fun setAmbientSoundEnabled(enabled: Boolean)

    fun observeQuotesEnabled(): Flow<Boolean>

    suspend fun setQuotesEnabled(enabled: Boolean)

    fun observeStrictBlockingEnabled(): Flow<Boolean>

    suspend fun setStrictBlockingEnabled(enabled: Boolean)

    fun observeThemePreference(): Flow<ThemePreference>

    suspend fun setThemePreference(preference: ThemePreference)

    fun observeHasSeenIntro(): Flow<Boolean>

    suspend fun setHasSeenIntro(seen: Boolean)

    /**
     * The choice at the door. Null until it is made. An install that already saw the introduction
     * before this existed is treated as [WayIn.PRACTISE] by [WayIn.resolve], without writing a
     * value back, so upgrading does not invent a choice the person never confirmed.
     */
    fun observeWayIn(): Flow<WayIn?>

    suspend fun setWayIn(way: WayIn)
}
