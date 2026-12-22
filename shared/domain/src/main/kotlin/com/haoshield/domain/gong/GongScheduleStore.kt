package com.haoshield.domain.gong

import kotlinx.coroutines.flow.Flow

/** Where gong schedules live. The Android app keeps them in a preferences file on the phone. */
interface GongScheduleStore {

    /** All schedules, in the order they were added. */
    fun observeSchedules(): Flow<List<GongSchedule>>

    suspend fun schedules(): List<GongSchedule>

    /** Adds the schedule, or replaces the one with the same id. */
    suspend fun save(schedule: GongSchedule)

    suspend fun delete(scheduleId: String)

    /**
     * Puts the first-run presets in place once, ever. A person who deletes them is not given them
     * back on the next launch; they can add them again from the presets list.
     *
     * Asking again, or asking from two places at once, must not write a second copy. Duplicate
     * rows already saved are collapsed as part of the same write.
     */
    suspend fun seedPresetsOnce(seed: () -> List<GongSchedule>)

    /** Sittings someone has asked to keep quiet. Keys from [GongSitting.key]. */
    suspend fun silencedSittings(): Set<String>

    /** The same set, as it changes, so a page can leave a silenced sitting at once. */
    fun observeSilencedSittings(): Flow<Set<String>>

    /** Keeps the rest of one sitting quiet. Keys for sittings long past are let go. */
    suspend fun silence(sittingKey: String, pruneBeforeEpochMillis: Long)

    /** The sitting started with the play button, if one is under way or not yet cleared. */
    fun observeExtraSitting(): Flow<GongExtraSitting?>

    suspend fun extraSitting(): GongExtraSitting?

    /** Starts, replaces or (with null) clears the extra sitting. */
    suspend fun setExtraSitting(extra: GongExtraSitting?)
}
