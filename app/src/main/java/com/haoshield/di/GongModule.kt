package com.haoshield.di

import com.haoshield.data.gong.GongPreferencesDataStore
import com.haoshield.domain.gong.GongScheduleStore
import com.haoshield.domain.gong.GongStrikeModeStore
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
}
