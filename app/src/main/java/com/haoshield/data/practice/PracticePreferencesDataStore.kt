package com.haoshield.data.practice

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.haoshield.domain.practice.PracticeRoutine
import com.haoshield.domain.practice.PracticeRoutineCodec
import com.haoshield.domain.practice.PracticeRoutineStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.practiceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "practice_preferences",
)

/**
 * Practice routines, and the one thing a practice must remember across a crash: whether it turned
 * Do Not Disturb on, so it can be turned off again. Kept out of cloud backup (see backup_rules.xml),
 * because a routine can point at a recording on this phone that no other phone has.
 */
@Singleton
class PracticePreferencesDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : PracticeRoutineStore {

    private val dataStore = context.practiceDataStore

    override fun observeRoutines(): Flow<List<PracticeRoutine>> =
        dataStore.data.map { PracticeRoutineCodec.decode(it[ROUTINES]) }.distinctUntilChanged()

    override suspend fun routines(): List<PracticeRoutine> = observeRoutines().first()

    override suspend fun save(routine: PracticeRoutine) {
        dataStore.edit { prefs ->
            val current = PracticeRoutineCodec.decode(prefs[ROUTINES])
            val clean = routine.sanitised()
            val next = if (current.any { it.id == clean.id }) {
                current.map { if (it.id == clean.id) clean else it }
            } else {
                current + clean
            }
            prefs[ROUTINES] = PracticeRoutineCodec.encode(next)
        }
    }

    override suspend fun delete(routineId: String) {
        dataStore.edit { prefs ->
            val next = PracticeRoutineCodec.decode(prefs[ROUTINES]).filterNot { it.id == routineId }
            prefs[ROUTINES] = PracticeRoutineCodec.encode(next)
        }
    }

    override suspend fun seedPresetsOnce(seed: () -> List<PracticeRoutine>) {
        dataStore.edit { prefs ->
            if (prefs[SEEDED] == true) return@edit
            val current = PracticeRoutineCodec.decode(prefs[ROUTINES])
            prefs[ROUTINES] = PracticeRoutineCodec.encode(current + seed())
            prefs[SEEDED] = true
        }
    }

    /** The filter the phone was on before a practice quietened it, or null if it didn't. */
    suspend fun quietenedFrom(): Int? = dataStore.data.first()[QUIETENED_FROM]

    suspend fun rememberQuietened(previousFilter: Int) {
        dataStore.edit { it[QUIETENED_FROM] = previousFilter }
    }

    suspend fun forgetQuietened() {
        dataStore.edit { it.remove(QUIETENED_FROM) }
    }

    private companion object {
        val ROUTINES = stringPreferencesKey("routines")
        val SEEDED = booleanPreferencesKey("presets_seeded")
        val QUIETENED_FROM = intPreferencesKey("quietened_from_filter")
    }
}
