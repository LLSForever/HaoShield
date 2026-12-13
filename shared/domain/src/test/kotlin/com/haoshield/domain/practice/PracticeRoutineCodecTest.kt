package com.haoshield.domain.practice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeRoutineCodecTest {

    private val own = PracticeRoutine(
        id = "r1",
        name = "Morning",
        protectTime = false,
        quietPhone = true,
        steps = listOf(
            PracticeStep("a", "Opening bell", 2, PracticeAudio.Link("https://example.org/bell.mp3")),
            PracticeStep("b", "Body scan", 15, PracticeAudio.DeviceFile("content://media/42", "scan.m4a")),
            PracticeStep("c", "Sitting", 20, PracticeAudio.Silence),
        ),
    )

    @Test
    fun `routines survive a round trip`() {
        val preset = PracticePresets.byId(PracticePresets.FALUN_DAFA_EXERCISES)!!.create("r2")
        val decoded = PracticeRoutineCodec.decode(PracticeRoutineCodec.encode(listOf(own, preset)))
        assertEquals(listOf(own, preset), decoded)
    }

    @Test
    fun `control characters in names can't break the record`() {
        val messy = own.copy(name = "Eve\u001Fning\u001E", steps = own.steps.map { it.copy(label = "x\u001Cy") })
        val decoded = PracticeRoutineCodec.decode(PracticeRoutineCodec.encode(listOf(messy))).single()
        assertEquals("Evening", decoded.name)
        assertTrue(decoded.steps.all { it.label == "xy" })
        assertEquals(3, decoded.steps.size)
    }

    @Test
    fun `a damaged step is dropped and the rest survive`() {
        val encoded = PracticeRoutineCodec.encode(listOf(own)).replace("\u001C20\u001C", "\u001Cnot-a-number\u001C")
        val decoded = PracticeRoutineCodec.decode(encoded).single()
        assertEquals(listOf("a", "b"), decoded.steps.map { it.id })
    }

    @Test
    fun `a stored link that is not https is dropped on the way in`() {
        val encoded = PracticeRoutineCodec.encode(listOf(own)).replace("https://example.org", "http://example.org")
        val decoded = PracticeRoutineCodec.decode(encoded).single()
        assertEquals(listOf("b", "c"), decoded.steps.map { it.id })
    }

    @Test
    fun `unknown or empty input reads as no routines`() {
        assertEquals(emptyList<PracticeRoutine>(), PracticeRoutineCodec.decode(null))
        assertEquals(emptyList<PracticeRoutine>(), PracticeRoutineCodec.decode(""))
        assertEquals(emptyList<PracticeRoutine>(), PracticeRoutineCodec.decode("gong-v1\u001Esomething"))
    }

    @Test
    fun `sanitising holds lengths and counts in bounds`() {
        val long = own.copy(
            steps = (1..30).map { PracticeStep("s$it", "Step", if (it == 1) 0 else 999, PracticeAudio.Silence) },
        ).sanitised()
        assertEquals(PracticeRoutine.MAX_STEPS, long.steps.size)
        assertEquals(1, long.steps.first().minutes)
        assertEquals(PracticeRoutine.MAX_STEP_MINUTES, long.steps.last().minutes)
    }
}
