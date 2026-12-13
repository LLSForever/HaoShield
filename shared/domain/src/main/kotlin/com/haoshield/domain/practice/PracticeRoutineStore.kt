package com.haoshield.domain.practice

import kotlinx.coroutines.flow.Flow

/** Where routines live. The Android app keeps them in a preferences file on the phone. */
interface PracticeRoutineStore {

    /** All routines, in the order they were added. */
    fun observeRoutines(): Flow<List<PracticeRoutine>>

    suspend fun routines(): List<PracticeRoutine>

    /** Adds the routine, or replaces the one with the same id. */
    suspend fun save(routine: PracticeRoutine)

    suspend fun delete(routineId: String)

    /**
     * Puts the first-run presets in place once, ever. Someone who deletes them is not given them
     * back on the next launch; they can add them again from the presets list.
     */
    suspend fun seedPresetsOnce(seed: () -> List<PracticeRoutine>)
}
