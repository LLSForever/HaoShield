package com.haoshield.data.gong

import com.haoshield.domain.gong.GongPresets
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.GongScheduleStore
import com.haoshield.domain.gong.GongTime
import com.haoshield.domain.gong.GongTimeBasis
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/** Schedules as the screens see them: every change is saved and the next alarm set again. */
@Singleton
class GongRepository @Inject constructor(
    private val store: GongScheduleStore,
    private val scheduler: GongAlarmScheduler,
) {
    fun observeSchedules(): Flow<List<GongSchedule>> = flow {
        seedPresets()
        emitAll(store.observeSchedules())
    }

    suspend fun seedPresets() {
        store.seedPresetsOnce {
            GongPresets.seededOnFirstRun.mapNotNull { GongPresets.byId(it)?.create(newId()) }
        }
    }

    suspend fun schedule(scheduleId: String): GongSchedule? =
        store.schedules().firstOrNull { it.id == scheduleId }

    suspend fun save(schedule: GongSchedule) {
        store.save(schedule.sanitised())
        scheduler.reschedule()
    }

    suspend fun delete(scheduleId: String) {
        store.delete(scheduleId)
        scheduler.reschedule()
    }

    /** Adds a copy of a preset and returns its id. */
    suspend fun addPreset(presetId: String): String? {
        val preset = GongPresets.byId(presetId) ?: return null
        val schedule = preset.create(newId())
        save(schedule)
        return schedule.id
    }

    /** A blank schedule of the person's own: one strike at seven on the phone's clock. */
    suspend fun addBlank(): String {
        val schedule = GongSchedule(
            id = newId(),
            name = "My gong",
            enabled = true,
            basis = GongTimeBasis.Local,
            times = listOf(GongTime(id = newId(), hour = 7, minute = 0)),
        )
        save(schedule)
        return schedule.id
    }

    fun newId(): String = UUID.randomUUID().toString()
}
