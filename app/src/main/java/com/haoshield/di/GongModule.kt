package com.haoshield.di

import com.haoshield.data.gong.GongPreferencesDataStore
import com.haoshield.domain.gong.GongScheduleStore
import com.haoshield.domain.gong.GongStrikeModeStore
import com.haoshield.domain.gong.GongVibrationStrengthStore
import com.haoshield.domain.gong.GongWatchAlertsStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class GongModule {
    @Binds
    @Singleton
    abstract fun bindGongScheduleStore(impl: GongPreferencesDataStore): GongScheduleStore

    @Binds
    @Singleton
    abstract fun bindGongStrikeModeStore(impl: GongPreferencesDataStore): GongStrikeModeStore

    @Binds
    @Singleton
    abstract fun bindGongVibrationStrengthStore(impl: GongPreferencesDataStore): GongVibrationStrengthStore

    @Binds
    @Singleton
    abstract fun bindGongWatchAlertsStore(impl: GongPreferencesDataStore): GongWatchAlertsStore
}
