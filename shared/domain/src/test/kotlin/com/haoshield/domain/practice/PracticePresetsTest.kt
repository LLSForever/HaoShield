package com.haoshield.domain.practice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticePresetsTest {

    @Test
    fun `the five exercises run in order with the site's lengths`() {
        val routine = PracticePresets.byId(PracticePresets.FALUN_DAFA_EXERCISES)!!.create("x")
        assertEquals(5, routine.steps.size)
        assertEquals(listOf(9, 30, 9, 12, 60), routine.steps.map { it.minutes })
        assertEquals(120, routine.totalMinutes)
        assertTrue(routine.protectTime)
        assertTrue(routine.quietPhone)
    }

    @Test
    fun `every preset recording is on the practice's own media server`() {
        PracticePresets.all.forEach { preset ->
            preset.create("x").links.forEach { url ->
                assertTrue(url, PracticeLinks.isPlayable(url))
                assertTrue(url, PracticeLinks.isPresetHost(url))
            }
        }
    }

    @Test
    fun `presets build with the id they are given and say where they came from`() {
        PracticePresets.all.forEach { preset ->
            val routine = preset.create("given")
            assertEquals("given", routine.id)
            assertEquals(preset.id, routine.presetId)
            assertEquals(routine, routine.sanitised())
        }
    }

    @Test
    fun `the seeded presets exist`() {
        PracticePresets.seededOnFirstRun.forEach { assertTrue(PracticePresets.byId(it) != null) }
        assertFalse(PracticePresets.byId("nope") != null)
    }
}
