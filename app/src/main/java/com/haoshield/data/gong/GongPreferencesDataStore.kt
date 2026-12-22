package com.haoshield.data.gong

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.haoshield.domain.gong.GongExtraSitting
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.GongScheduleCodec
import com.haoshield.domain.gong.GongScheduleStore
import com.haoshield.domain.gong.GongStrikeMode
import com.haoshield.domain.gong.GongStrikeModeStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import java.time.Instant
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.gongDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gong_preferences",
)

/**
 * The gong schedules, kept on the phone. They are settings like any other, so unlike the live
 * session they are allowed to travel in a backup to a new phone.
 */
@Singleton
class GongPreferencesDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : GongScheduleStore, GongStrikeModeStore {

    private val dataStore = context.gongDataStore

    override fun observeSchedules(): Flow<List<GongSchedule>> =
        dataStore.data.map { GongScheduleCodec.decode(it[SCHEDULES]) }.distinctUntilChanged()

    override suspend fun schedules(): List<GongSchedule> = observeSchedules().first()

    override suspend fun save(schedule: GongSchedule) {
        dataStore.edit { prefs ->
            val current = GongScheduleCodec.decode(prefs[SCHEDULES])
            val updated = if (current.any { it.id == schedule.id }) {
                current.map { if (it.id == schedule.id) schedule else it }
            } else {
                current + schedule
            }
            prefs[SCHEDULES] = GongScheduleCodec.encode(updated)
        }
    }

    override suspend fun delete(scheduleId: String) {
        dataStore.edit { prefs ->
            val current = GongScheduleCodec.decode(prefs[SCHEDULES])
            prefs[SCHEDULES] = GongScheduleCodec.encode(current.filterNot { it.id == scheduleId })
        }
    }

    override suspend fun seedPresetsOnce(seed: () -> List<GongSchedule>) {
        dataStore.edit { prefs ->
            if (prefs[SEEDED] == true) return@edit
            val current = GongScheduleCodec.decode(prefs[SCHEDULES])
            prefs[SCHEDULES] = GongScheduleCodec.encode(current + seed())
            prefs[SEEDED] = true
        }
    }

    override suspend fun silencedSittings(): Set<String> =
        observeSilencedSittings().first()

    override fun observeSilencedSittings(): Flow<Set<String>> =
        dataStore.data.map { it[SILENCED].orEmpty() }.distinctUntilChanged()

    override suspend fun silence(sittingKey: String, pruneBeforeEpochMillis: Long) {
        dataStore.edit { prefs ->
            // A key is "scheduleId@startMillis"; once its sitting is long over it can go.
            val kept = prefs[SILENCED].orEmpty().filter { key ->
                val start = key.substringAfterLast('@').toLongOrNull() ?: return@filter false
                start >= pruneBeforeEpochMillis
            }
            prefs[SILENCED] = (kept + sittingKey).toSet()
        }
    }

    override fun observeExtraSitting(): Flow<GongExtraSitting?> =
        dataStore.data.map { decodeExtra(it[EXTRA]) }.distinctUntilChanged()

    override suspend fun extraSitting(): GongExtraSitting? = observeExtraSitting().first()

    override suspend fun setExtraSitting(extra: GongExtraSitting?) {
        dataStore.edit { prefs ->
            if (extra == null) {
                prefs.remove(EXTRA)
            } else {
                prefs[EXTRA] = "${extra.start.toEpochMilli()}@${extra.scheduleId}"
            }
        }
    }

    override fun observeStrikeMode(): Flow<GongStrikeMode> =
        dataStore.data.map { GongStrikeMode.fromStored(it[STRIKE_MODE]) }.distinctUntilChanged()

    override suspend fun strikeMode(): GongStrikeMode = observeStrikeMode().first()

    override suspend fun setStrikeMode(mode: GongStrikeMode) {
        dataStore.edit { prefs -> prefs[STRIKE_MODE] = mode.name }
    }

    /** "startMillis@scheduleId"; anything unreadable reads as no sitting. */
    private fun decodeExtra(raw: String?): GongExtraSitting? {
        val millis = raw?.substringBefore('@', "")?.toLongOrNull() ?: return null
        val scheduleId = raw.substringAfter('@').takeIf { it.isNotEmpty() } ?: return null
        return GongExtraSitting(scheduleId, Instant.ofEpochMilli(millis))
    }

    private companion object {
        val EXTRA = stringPreferencesKey("extra_sitting")
        val SCHEDULES = stringPreferencesKey("schedules")
        val SEEDED = booleanPreferencesKey("presets_seeded")
        val SILENCED = stringSetPreferencesKey("silenced_sittings")
        val STRIKE_MODE = stringPreferencesKey("strike_mode")
    }
}
