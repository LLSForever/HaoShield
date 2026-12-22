package com.haoshield.domain.gong

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GongStrikeModeTest {

    @Test
    fun `the default strike mode is sound`() {
        assertEquals(GongStrikeMode.SOUND, GongStrikeMode.DEFAULT)
        assertEquals(GongStrikeMode.SOUND, GongStrikeMode.fromStored(null))
        assertEquals(GongStrikeMode.SOUND, GongStrikeMode.fromStored(""))
        assertEquals(GongStrikeMode.SOUND, GongStrikeMode.fromStored("not-a-mode"))
    }

    @Test
    fun `each stored mode comes back as itself`() {
        GongStrikeMode.entries.forEach { mode ->
            assertEquals(mode, GongStrikeMode.fromStored(mode.name))
        }
    }

    @Test
    fun `shouldPlaySound and shouldVibrate follow the three modes`() {
        assertTrue(GongStrikeMode.SOUND.shouldPlaySound)
        assertFalse(GongStrikeMode.SOUND.shouldVibrate)

        assertTrue(GongStrikeMode.SOUND_AND_VIBRATE.shouldPlaySound)
        assertTrue(GongStrikeMode.SOUND_AND_VIBRATE.shouldVibrate)

        assertFalse(GongStrikeMode.VIBRATE_ONLY.shouldPlaySound)
        assertTrue(GongStrikeMode.VIBRATE_ONLY.shouldVibrate)
    }

    @Test
    fun `sound still waits on audible, vibration does not`() {
        val silentSound = GongStrikePlan.of(GongStrikeMode.SOUND, audible = false)
        assertFalse(silentSound.playSound)
        assertFalse(silentSound.vibrate)
        assertTrue(silentSound.idle)

        val silentBoth = GongStrikePlan.of(GongStrikeMode.SOUND_AND_VIBRATE, audible = false)
        assertFalse(silentBoth.playSound)
        assertTrue(silentBoth.vibrate)

        val vibrateOnly = GongStrikePlan.of(GongStrikeMode.VIBRATE_ONLY, audible = false)
        assertFalse(vibrateOnly.playSound)
        assertTrue(vibrateOnly.vibrate)

        val heard = GongStrikePlan.of(GongStrikeMode.SOUND, audible = true)
        assertTrue(heard.playSound)
        assertFalse(heard.vibrate)
    }

    @Test
    fun `a new store starts on sound and keeps a later choice`() = runTest {
        val store = InMemoryGongStrikeModeStore()
        assertEquals(GongStrikeMode.SOUND, store.strikeMode())
        assertEquals(GongStrikeMode.SOUND, store.observeStrikeMode().first())

        store.setStrikeMode(GongStrikeMode.VIBRATE_ONLY)
        assertEquals(GongStrikeMode.VIBRATE_ONLY, store.strikeMode())
        assertEquals(GongStrikeMode.VIBRATE_ONLY, store.observeStrikeMode().first())

        store.setStrikeMode(GongStrikeMode.SOUND_AND_VIBRATE)
        assertEquals(GongStrikeMode.SOUND_AND_VIBRATE, store.strikeMode())
    }
}

/** Stands in for the phone's preferences file: default first, then whatever was last set. */
private class InMemoryGongStrikeModeStore : GongStrikeModeStore {
    private val mode = MutableStateFlow(GongStrikeMode.DEFAULT)

    override fun observeStrikeMode(): Flow<GongStrikeMode> = mode

    override suspend fun strikeMode(): GongStrikeMode = mode.value

    override suspend fun setStrikeMode(mode: GongStrikeMode) {
        this.mode.value = mode
    }
}
