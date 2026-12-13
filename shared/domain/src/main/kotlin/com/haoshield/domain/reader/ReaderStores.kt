package com.haoshield.domain.reader

import kotlinx.coroutines.flow.Flow

/** Reading settings, one set per language. */
interface ReaderSettingsStore {
    fun observeSettings(language: ReaderLanguage): Flow<ReaderSettings>

    suspend fun saveSettings(language: ReaderLanguage, settings: ReaderSettings)
}

/** The resume place of each edition. Kept on the phone only. */
interface ReadingPlaceStore {
    fun observePlace(editionId: String): Flow<ReadingPlace?>

    suspend fun savePlace(place: ReadingPlace)
}
