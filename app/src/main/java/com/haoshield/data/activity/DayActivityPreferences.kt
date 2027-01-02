package com.haoshield.data.activity

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.haoshield.domain.gong.SrtParticipation
import com.haoshield.domain.model.DayActivities
import com.haoshield.domain.model.DayActivity
import com.haoshield.domain.repository.DayActivityStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dayActivityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "day_activity",
)

/** Daily reading, gong, practice, and protected time, kept for the Reflections stream. */
@Singleton
class DayActivityPreferences @Inject constructor(
    @ApplicationContext context: Context,
) : DayActivityStore {

    private val dataStore = context.dayActivityDataStore
    private val zone: ZoneId = ZoneId.systemDefault()

    override fun observeDays(): Flow<List<DayActivity>> =
        dataStore.data.map { preferences ->
            DayActivities.fold(decode(preferences), today())
        }

    override suspend fun addReading(millis: Long, atMillis: Long) {
        if (millis <= 0L) return
        dataStore.edit { preferences ->
            val today = today()
            val next = DayActivities.addReading(decode(preferences), epochDay(atMillis), millis, today)
            preferences[KEY] = DayActivities.encode(next)
        }
    }

    override suspend fun addGong(atMillis: Long) {
        dataStore.edit { preferences ->
            val today = today()
            val next = DayActivities.addGong(decode(preferences), epochDay(atMillis), today)
            preferences[KEY] = DayActivities.encode(next)
            preferences[SRT_KEY] = SrtParticipation.encodeKeys(prunedSrtKeys(preferences, today))
        }
    }

    override suspend fun countedSrtKeys(): Set<String> {
        var keys = emptySet<String>()
        dataStore.edit { preferences ->
            val today = today()
            keys = prunedSrtKeys(preferences, today)
            preferences[SRT_KEY] = SrtParticipation.encodeKeys(keys)
        }
        return keys
    }

    override suspend fun rememberSrtKey(key: String) {
        dataStore.edit { preferences ->
            val today = today()
            val next = prunedSrtKeys(preferences, today) + key
            preferences[SRT_KEY] = SrtParticipation.encodeKeys(next)
        }
    }

    override suspend fun addSrtGong(atMillis: Long, key: String): Boolean {
        var added = false
        dataStore.edit { preferences ->
            val today = today()
            val keys = prunedSrtKeys(preferences, today)
            if (key in keys) {
                preferences[SRT_KEY] = SrtParticipation.encodeKeys(keys)
                return@edit
            }
            val next = DayActivities.addGong(decode(preferences), epochDay(atMillis), today)
            preferences[KEY] = DayActivities.encode(next)
            preferences[SRT_KEY] = SrtParticipation.encodeKeys(keys + key)
            added = true
        }
        return added
    }

    private fun prunedSrtKeys(preferences: Preferences, today: Long): Set<String> =
        SrtParticipation.pruneKeys(
            SrtParticipation.decodeKeys(preferences[SRT_KEY]),
            today,
            zone,
            DayActivities.KEEP_DAYS,
        )

    override suspend fun addPractice(atMillis: Long) {
        dataStore.edit { preferences ->
            val today = today()
            val next = DayActivities.addPractice(decode(preferences), epochDay(atMillis), today)
            preferences[KEY] = DayActivities.encode(next)
        }
    }

    override suspend fun addProtected(millis: Long, atMillis: Long) {
        dataStore.edit { preferences ->
            val today = today()
            val next = DayActivities.addProtected(
                decode(preferences),
                epochDay(atMillis),
                millis,
                today,
            )
            preferences[KEY] = DayActivities.encode(next)
        }
    }

    private fun decode(preferences: Preferences): List<DayActivity> =
        DayActivities.decode(preferences[KEY])

    private fun today(): Long = epochDay(System.currentTimeMillis())

    private fun epochDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

    private companion object {
        val KEY = stringPreferencesKey("days")
        val SRT_KEY = stringPreferencesKey("srt_counted")
    }
}
