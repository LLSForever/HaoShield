package com.haoshield.di

import com.haoshield.data.practice.PracticePreferencesDataStore
import com.haoshield.domain.practice.PracticeRoutineStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PracticeModule {
    @Binds
    @Singleton
    abstract fun bindPracticeRoutineStore(impl: PracticePreferencesDataStore): PracticeRoutineStore
}
