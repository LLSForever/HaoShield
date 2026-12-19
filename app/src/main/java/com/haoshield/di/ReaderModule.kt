package com.haoshield.di

import com.haoshield.data.local.ReaderPreferencesDataStore
import com.haoshield.data.reader.AndroidPdfLineSource
import com.haoshield.data.reader.PdfLineSource
import com.haoshield.domain.reader.ReaderSettingsStore
import com.haoshield.domain.reader.ReadingLanguageStore
import com.haoshield.domain.reader.ReadingPlaceStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ReaderModule {
    @Binds
    @Singleton
    abstract fun bindReaderSettingsStore(impl: ReaderPreferencesDataStore): ReaderSettingsStore

    @Binds
    @Singleton
    abstract fun bindReadingPlaceStore(impl: ReaderPreferencesDataStore): ReadingPlaceStore

    @Binds
    @Singleton
    abstract fun bindReadingLanguageStore(impl: ReaderPreferencesDataStore): ReadingLanguageStore

    @Binds
    @Singleton
    abstract fun bindPdfLineSource(impl: AndroidPdfLineSource): PdfLineSource
}
