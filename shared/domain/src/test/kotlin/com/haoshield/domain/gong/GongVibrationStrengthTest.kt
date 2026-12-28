package com.haoshield.domain.gong

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GongVibrationStrengthTest {

    @Test
    fun `the default strength is medium`() {
        assertEquals(GongVibrationStrength.MEDIUM, GongVibrationStrength.DEFAULT)
        assertEquals(GongVibrationStrength.MEDIUM, GongVibrationStrength.fromStored(null))
        assertEquals(GongVibrationStrength.MEDIUM, GongVibrationStrength.fromStored(""))
        assertEquals(GongVibrationStrength.MEDIUM, GongVibrationStrength.fromStored("not-a-strength"))
    }

    @Test
    fun `each stored strength comes back as itself`() {
        GongVibrationStrength.entries.forEach { strength ->
            assertEquals(strength, GongVibrationStrength.fromStored(strength.name))
        }
    }

    @Test
    fun `gentle is lighter than medium, and strong is full`() {
        assertEquals(0.38f, GongVibrationStrength.GENTLE.amplitudeScale)
        assertEquals(0.70f, GongVibrationStrength.MEDIUM.amplitudeScale)
        assertEquals(1.00f, GongVibrationStrength.STRONG.amplitudeScale)
        assertTrue(GongVibrationStrength.GENTLE.durationScale < GongVibrationStrength.MEDIUM.durationScale)
        assertTrue(GongVibrationStrength.MEDIUM.durationScale < GongVibrationStrength.STRONG.durationScale)
    }

    @Test
    fun `a new store starts on medium and keeps a later choice`() = runTest {
        val store = InMemoryGongVibrationStrengthStore()
        assertEquals(GongVibrationStrength.MEDIUM, store.vibrationStrength())
        assertEquals(GongVibrationStrength.MEDIUM, store.observeVibrationStrength().first())

        store.setVibrationStrength(GongVibrationStrength.GENTLE)
        assertEquals(GongVibrationStrength.GENTLE, store.vibrationStrength())
        assertEquals(GongVibrationStrength.GENTLE, store.observeVibrationStrength().first())

        store.setVibrationStrength(GongVibrationStrength.STRONG)
        assertEquals(GongVibrationStrength.STRONG, store.vibrationStrength())
    }
}

/** Stands in for the phone's preferences file: default first, then whatever was last set. */
private class InMemoryGongVibrationStrengthStore : GongVibrationStrengthStore {
    private val strength = MutableStateFlow(GongVibrationStrength.DEFAULT)

    override fun observeVibrationStrength(): Flow<GongVibrationStrength> = strength

    override suspend fun vibrationStrength(): GongVibrationStrength = strength.value

    override suspend fun setVibrationStrength(strength: GongVibrationStrength) {
        this.strength.value = strength
    }
}
