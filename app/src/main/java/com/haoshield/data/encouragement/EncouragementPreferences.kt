package com.haoshield.data.encouragement

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.haoshield.domain.di.ApplicationScope
import com.haoshield.domain.encouragement.Encouragement
import com.haoshield.domain.encouragement.EncouragementHeader
import com.haoshield.domain.encouragement.EncouragementRecord
import com.haoshield.domain.encouragement.EncouragementStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.encouragementDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "encouragement",
)

/**
 * Reading and sitting, kept on the phone. Days older than the open window are folded away on
 * launch and on every write, so the file cannot later be asked for the hours.
 */
@Singleton
class EncouragementPreferences @Inject constructor(
    @ApplicationContext context: Context,
    @ApplicationScope scope: CoroutineScope,
) : EncouragementStore {

    private val dataStore = context.encouragementDataStore
    private val zone: ZoneId = ZoneId.systemDefault()

    init {
        scope.launch { rewriteFolded() }
    }

    override fun observeHeader(): Flow<EncouragementHeader> =
        dataStore.data.map { preferences ->
            val today = today()
            Encouragement.header(decode(preferences), today)
        }

    override suspend fun addReading(millis: Long, atMillis: Long) {
        if (millis <= 0L) return
        dataStore.edit { preferences ->
            val today = today()
            val next = Encouragement.addReading(decode(preferences), epochDay(atMillis), millis, today)
            preferences[KEY] = Encouragement.encode(next)
        }
    }

    override suspend fun addSitting(atMillis: Long) {
        dataStore.edit { preferences ->
            val today = today()
            val next = Encouragement.addSitting(decode(preferences), epochDay(atMillis), today)
            preferences[KEY] = Encouragement.encode(next)
        }
    }

    private suspend fun rewriteFolded() {
        dataStore.edit { preferences ->
            val today = today()
            val current = decode(preferences)
            val folded = Encouragement.fold(current, today)
            if (folded != current) preferences[KEY] = Encouragement.encode(folded)
        }
    }

    private fun decode(preferences: Preferences): EncouragementRecord =
        Encouragement.decode(preferences[KEY])

    private fun today(): Long = epochDay(System.currentTimeMillis())

    private fun epochDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

    private companion object {
        val KEY = stringPreferencesKey("record")
    }
}
