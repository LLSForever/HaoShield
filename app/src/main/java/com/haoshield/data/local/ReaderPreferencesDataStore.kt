package com.haoshield.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.haoshield.domain.reader.ReaderLanguage
import com.haoshield.domain.reader.ReaderMargin
import com.haoshield.domain.reader.ReaderSettings
import com.haoshield.domain.reader.ReaderSettingsStore
import com.haoshield.domain.reader.ReaderTheme
import com.haoshield.domain.reader.ReadingPlace
import com.haoshield.domain.reader.ReadingLanguageGuess
import com.haoshield.domain.reader.ReadingLanguageStore
import com.haoshield.domain.reader.ReadingPlaceStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reader_preferences",
)

/**
 * Reading settings per language, the language you read in, and where you are in each edition. Its own store, kept out of
 * cloud backup (see backup_rules.xml) so the record of your reading stays on this phone.
 */
@Singleton
class ReaderPreferencesDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : ReaderSettingsStore, ReadingPlaceStore, ReadingLanguageStore {

    private val dataStore = context.readerDataStore

    override fun observeSettings(language: ReaderLanguage): Flow<ReaderSettings> {
        val keys = SettingsKeys(language)
        val defaults = ReaderSettings.defaultsFor(language)
        return dataStore.data.map { prefs ->
            ReaderSettings(
                textSizeSp = prefs[keys.size] ?: defaults.textSizeSp,
                lineSpacing = prefs[keys.lineSpacing] ?: defaults.lineSpacing,
                paragraphSpacing = prefs[keys.paragraphSpacing] ?: defaults.paragraphSpacing,
                margin = prefs[keys.margin]
                    ?.let { name -> ReaderMargin.entries.firstOrNull { it.name == name } }
                    ?: defaults.margin,
                theme = prefs[keys.theme]
                    ?.let { name -> ReaderTheme.entries.firstOrNull { it.name == name } }
                    ?: defaults.theme,
            )
        }.distinctUntilChanged()
    }

    override suspend fun saveSettings(language: ReaderLanguage, settings: ReaderSettings) {
        val keys = SettingsKeys(language)
        dataStore.edit { prefs ->
            prefs[keys.size] = settings.textSizeSp
            prefs[keys.lineSpacing] = settings.lineSpacing
            prefs[keys.paragraphSpacing] = settings.paragraphSpacing
            prefs[keys.margin] = settings.margin.name
            prefs[keys.theme] = settings.theme.name
        }
    }

    override fun observePlace(editionId: String): Flow<ReadingPlace?> =
        dataStore.data.map { prefs -> prefs[placeKey(editionId)]?.let { decode(editionId, it) } }
            .distinctUntilChanged()

    override suspend fun savePlace(place: ReadingPlace) {
        dataStore.edit { prefs -> prefs[placeKey(place.editionId)] = encode(place) }
    }

    override fun observeLanguage(): Flow<ReaderLanguage> =
        dataStore.data.map { prefs ->
            prefs[LANGUAGE_KEY]?.let { name -> ReaderLanguage.entries.firstOrNull { it.name == name } }
                ?: ReadingLanguageGuess.guess(
                    readEditionIds = prefs.asMap().keys
                        .map { it.name }
                        .filter { it.startsWith(PLACE_PREFIX) }
                        .map { it.removePrefix(PLACE_PREFIX) },
                    phoneLanguageTag = Locale.getDefault().toLanguageTag(),
                )
        }.distinctUntilChanged()

    override suspend fun saveLanguage(language: ReaderLanguage) {
        dataStore.edit { prefs -> prefs[LANGUAGE_KEY] = language.name }
    }

    private class SettingsKeys(language: ReaderLanguage) {
        private val p = language.name.lowercase()
        val size = intPreferencesKey("${p}_text_size")
        val lineSpacing = floatPreferencesKey("${p}_line_spacing")
        val paragraphSpacing = floatPreferencesKey("${p}_paragraph_spacing")
        val margin = stringPreferencesKey("${p}_margin")
        val theme = stringPreferencesKey("${p}_theme")
    }

    private fun placeKey(editionId: String) = stringPreferencesKey("$PLACE_PREFIX$editionId")

    // One small record per edition: chapter, section, paragraph, fingerprint, offset, time.
    private fun encode(place: ReadingPlace): String = listOf(
        place.chapterId,
        place.section.orEmpty(),
        place.paragraphIndex.toString(),
        place.fingerprint,
        place.offsetFraction.toString(),
        place.savedAtMillis.toString(),
    ).joinToString(FIELD_SEPARATOR)

    private fun decode(editionId: String, raw: String): ReadingPlace? {
        val f = raw.split(FIELD_SEPARATOR)
        if (f.size != 6) return null
        return ReadingPlace(
            editionId = editionId,
            chapterId = f[0],
            section = f[1].ifEmpty { null },
            paragraphIndex = f[2].toIntOrNull() ?: return null,
            fingerprint = f[3],
            offsetFraction = f[4].toFloatOrNull()?.coerceIn(0f, 1f) ?: 0f,
            savedAtMillis = f[5].toLongOrNull() ?: 0L,
        )
    }

    private companion object {
        const val FIELD_SEPARATOR = "\u001F"
        const val PLACE_PREFIX = "place_"
        val LANGUAGE_KEY = stringPreferencesKey("reading_language")
    }
}
