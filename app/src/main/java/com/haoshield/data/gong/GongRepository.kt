package com.haoshield.data.gong

import android.content.Context
import com.haoshield.domain.gong.GongExtraSitting
import com.haoshield.domain.gong.GongPlanner
import com.haoshield.domain.gong.GongPresets
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.GongScheduleStore
import com.haoshield.domain.gong.GongSchedules
import com.haoshield.domain.gong.GongSitting
import com.haoshield.domain.gong.GongSound
import com.haoshield.domain.gong.GongStrikeMode
import com.haoshield.domain.gong.GongStrikeModeStore
import com.haoshield.domain.gong.GongStrikePlan
import com.haoshield.domain.gong.GongVibrationStrength
import com.haoshield.domain.gong.GongVibrationStrengthStore
import com.haoshield.domain.gong.GongWatchAlertsStore
import com.haoshield.domain.gong.GongTime
import com.haoshield.domain.gong.GongTimeBasis
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/** Schedules as the screens see them: every change is saved and the next alarm set again. */
@Singleton
class GongRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: GongScheduleStore,
    private val strikeModes: GongStrikeModeStore,
    private val vibrationStrengths: GongVibrationStrengthStore,
    private val watchAlerts: GongWatchAlertsStore,
    private val scheduler: GongAlarmScheduler,
    private val player: GongSoundPlayer,
    private val vibrator: GongStrikeVibrator,
) {
    /**
     * Schedules already on the phone. Seeding is not done here: *Sending righteous thoughts* is
     * written when the practice path is chosen, and on a launch that is already on that path,
     * never merely because something is listening.
     */
    fun observeSchedules(): Flow<List<GongSchedule>> = store.observeSchedules()

    fun observeStrikeMode(): Flow<GongStrikeMode> = strikeModes.observeStrikeMode()

    suspend fun setStrikeMode(mode: GongStrikeMode) {
        strikeModes.setStrikeMode(mode)
    }

    fun observeVibrationStrength(): Flow<GongVibrationStrength> =
        vibrationStrengths.observeVibrationStrength()

    suspend fun setVibrationStrength(strength: GongVibrationStrength) {
        vibrationStrengths.setVibrationStrength(strength)
    }

    fun observeWatchAlerts(): Flow<Boolean> = watchAlerts.observeWatchAlerts()

    suspend fun setWatchAlerts(enabled: Boolean) {
        watchAlerts.setWatchAlerts(enabled)
    }

    /** A short pulse of the chosen strength, so the hand can tell Gentle from Strong. */
    suspend fun previewVibration(strength: GongVibrationStrength) {
        vibrator.cancel()
        vibrator.pulse(sound = GongSound.TEMPLE, strength = strength)
    }

    suspend fun seedPresets() {
        store.seedPresetsOnce { GongPresets.seededSchedules() }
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
        return saveNewOrExisting(preset.create(newId()))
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
        return saveNewOrExisting(schedule)
    }

    /**
     * Writes [schedule] unless the same timetable is already stored. Returning the existing id
     * keeps the editor on a row that load-time deduplication would otherwise collapse away.
     */
    private suspend fun saveNewOrExisting(schedule: GongSchedule): String {
        val existing = store.schedules().firstOrNull { GongSchedules.identicalTimetable(it, schedule) }
        if (existing != null) return existing.id
        save(schedule)
        return schedule.id
    }

    fun observeExtraSitting(): Flow<GongExtraSitting?> = store.observeExtraSitting()

    fun observeSilencedSittings(): Flow<Set<String>> = store.observeSilencedSittings()

    /**
     * Starts a sitting now in the shape of [scheduleId], beside the timetable: strikes the first
     * gong at once from here, and leaves the rest to the alarm like any scheduled sitting.
     */
    suspend fun startExtraSitting(scheduleId: String) {
        val schedule = schedule(scheduleId) ?: return
        val extra = GongExtraSitting(scheduleId, Instant.now())
        // A single strike is over as it sounds; only a sitting with parts needs keeping.
        if (schedule.segments.isNotEmpty()) {
            store.setExtraSitting(extra)
            scheduler.reschedule(after = extra.start)
        }

        val shape = extra.shapeOf(schedule)
        val ring = GongPlanner.ringsAfter(
            schedules = listOf(shape),
            after = extra.start.minusMillis(1),
            phoneZone = ZoneId.systemDefault(),
            horizon = Duration.ofMillis(1),
            extra = extra,
        ).firstOrNull { it.sitting.isExtra } ?: return
        val notice = GongNotice.of(context, ring, shape)
        // Pressed by hand, so sound is allowed whether or not the phone is on silent.
        val mode = strikeModes.strikeMode()
        val strength = vibrationStrengths.vibrationStrength()
        val watch = watchAlerts.watchAlerts()
        val plan = GongStrikePlan.of(mode, audible = true)
        val started = GongPlayerService.start(
            context,
            notice,
            schedule.sound,
            schedule.volume,
            audible = true,
            mode = mode,
            strength = strength,
            watchAlerts = watch,
        )
        if (!started) {
            GongNotifications.post(context, notice)
            GongNotifications.postStrike(context, notice, watch)
            if (plan.playSound) player.strike(schedule.sound, schedule.volume) {}
            if (plan.vibrate) vibrator.pulse(schedule.sound, strength)
        }
    }

    /** Ends the sitting started by hand, quietly; the timetable carries on. */
    suspend fun stopExtraSitting() {
        store.setExtraSitting(null)
        player.stopAll()
        vibrator.cancel()
        GongPlayerService.stop(context)
        scheduler.reschedule()
    }

    /**
     * Ends the sitting under way on the gong page. A sitting started by hand is cleared; a
     * scheduled one is silenced so the rest of this sitting keeps quiet and the next goes ahead.
     */
    suspend fun stopActiveSitting(sitting: GongSitting) {
        if (sitting.isExtra) {
            stopExtraSitting()
            return
        }
        player.stopAll()
        vibrator.cancel()
        GongPlayerService.stop(context)
        store.silence(
            sittingKey = sitting.key,
            pruneBeforeEpochMillis = System.currentTimeMillis() - Duration.ofDays(2).toMillis(),
        )
        scheduler.reschedule()
    }

    fun newId(): String = UUID.randomUUID().toString()
}
