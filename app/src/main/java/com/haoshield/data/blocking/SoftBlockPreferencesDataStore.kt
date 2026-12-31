package com.haoshield.data.blocking

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

private val Context.softBlockDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "soft_block_preferences",
)

/**
 * Written passes that let a social app through after an intention, outside a session. Kept on
 * this phone only; a pass that has ended is dropped as it is read.
 */
@Singleton
class SoftBlockPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dataStore = context.softBlockDataStore

    suspend fun getPasses(nowMillis: Long): Map<String, Long> =
        decodePasses(dataStore.data.first()[Keys.PASSES]).filterValues { it > nowMillis }

    suspend fun addPass(packageName: String, untilMillis: Long, nowMillis: Long) {
        dataStore.edit { preferences ->
            val live = decodePasses(preferences[Keys.PASSES]).filterValues { it > nowMillis }
            preferences[Keys.PASSES] = (live + (packageName to untilMillis))
                .map { (key, until) -> "$key$PASS_SEPARATOR$until" }
                .toSet()
        }
    }

    private fun decodePasses(raw: Set<String>?): Map<String, Long> =
        raw.orEmpty().mapNotNull { entry ->
            val name = entry.substringBefore(PASS_SEPARATOR, missingDelimiterValue = "")
            val until = entry.substringAfter(PASS_SEPARATOR, missingDelimiterValue = "").toLongOrNull()
            if (name.isEmpty() || until == null) null else name to until
        }.toMap()

    private object Keys {
        val PASSES = stringSetPreferencesKey("passes")
    }

    private companion object {
        const val PASS_SEPARATOR = "|"
    }
}
