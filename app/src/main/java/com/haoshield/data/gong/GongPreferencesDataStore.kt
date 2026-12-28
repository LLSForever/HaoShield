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
import com.haoshield.domain.gong.GongSchedules
import com.haoshield.domain.gong.GongStrikeMode
import com.haoshield.domain.gong.GongStrikeModeStore
import com.haoshield.domain.gong.GongVibrationStrength
import com.haoshield.domain.gong.GongVibrationStrengthStore
import com.haoshield.domain.gong.GongWatchAlertsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import java.time.Instant
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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
) : GongScheduleStore, GongStrikeModeStore, GongVibrationStrengthStore, GongWatchAlertsStore {

    private val dataStore = context.gongDataStore

    override fun observeSchedules(): Flow<List<GongSchedule>> = flow {
        persistDeduped()
        emitAll(dataStore.data.map { GongScheduleCodec.decode(it[SCHEDULES]) }.distinctUntilChanged())
    }

    override suspend fun schedules(): List<GongSchedule> {
        persistDeduped()
        return GongScheduleCodec.decode(dataStore.data.first()[SCHEDULES])
    }

    override suspend fun save(schedule: GongSchedule) {
        dataStore.edit { prefs ->
            val current = GongScheduleCodec.decode(prefs[SCHEDULES])
            val updated = if (current.any { it.id == schedule.id }) {
                current.map { if (it.id == schedule.id) schedule else it }
            } else {
                current + schedule
            }
            prefs[SCHEDULES] = GongScheduleCodec.encode(GongSchedules.deduplicate(updated))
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
            val current = GongScheduleCodec.decodeKeepingDuplicates(prefs[SCHEDULES])
            val alreadySeeded = prefs[SEEDED] == true
            val next = GongSchedules.applySeed(current, alreadySeeded, seed())
            prefs[SCHEDULES] = GongScheduleCodec.encode(next)
            prefs[SEEDED] = true
        }
    }

    /**
     * Writes away duplicate rows left by earlier seedings, so the timetable on disk matches what
     * the screens already show after [GongScheduleCodec.decode].
     */
    private suspend fun persistDeduped() {
        dataStore.edit { prefs ->
            val current = GongScheduleCodec.decodeKeepingDuplicates(prefs[SCHEDULES])
            val cleaned = GongSchedules.deduplicate(current)
            if (cleaned != current) {
                prefs[SCHEDULES] = GongScheduleCodec.encode(cleaned)
            }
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

    override fun observeVibrationStrength(): Flow<GongVibrationStrength> =
        dataStore.data.map { GongVibrationStrength.fromStored(it[VIBRATION_STRENGTH]) }.distinctUntilChanged()

    override suspend fun vibrationStrength(): GongVibrationStrength = observeVibrationStrength().first()

    override suspend fun setVibrationStrength(strength: GongVibrationStrength) {
        dataStore.edit { prefs -> prefs[VIBRATION_STRENGTH] = strength.name }
    }

    override fun observeWatchAlerts(): Flow<Boolean> =
        dataStore.data.map { it[WATCH_ALERTS] == true }.distinctUntilChanged()

    override suspend fun watchAlerts(): Boolean = observeWatchAlerts().first()

    override suspend fun setWatchAlerts(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[WATCH_ALERTS] = enabled }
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
        val VIBRATION_STRENGTH = stringPreferencesKey("vibration_strength")
        val WATCH_ALERTS = booleanPreferencesKey("watch_alerts")
    }
}
