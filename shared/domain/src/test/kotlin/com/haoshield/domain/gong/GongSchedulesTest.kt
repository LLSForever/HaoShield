package com.haoshield.domain.gong

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GongSchedulesTest {

    private val seeded = GongPresets.seededSchedules().single()

    @Test
    fun `the first-run schedule uses the preset id`() {
        assertEquals(GongPresets.SENDING_RIGHTEOUS_THOUGHTS, seeded.id)
        assertEquals(GongPresets.SENDING_RIGHTEOUS_THOUGHTS, seeded.presetId)
        assertFalse(seeded.enabled)
    }

    @Test
    fun `seeding twice writes the default once`() {
        val once = GongSchedules.applySeed(emptyList(), alreadySeeded = false, seed = listOf(seeded))
        val twice = GongSchedules.applySeed(once, alreadySeeded = true, seed = listOf(seeded))
        val againWithoutFlag = GongSchedules.applySeed(once, alreadySeeded = false, seed = listOf(seeded))

        assertEquals(listOf(seeded), once)
        assertEquals(listOf(seeded), twice)
        assertEquals(listOf(seeded), againWithoutFlag)
    }

    @Test
    fun `seeding does not restore a default the person deleted`() {
        val afterDelete = GongSchedules.applySeed(emptyList(), alreadySeeded = true, seed = listOf(seeded))
        assertTrue(afterDelete.isEmpty())
    }

    @Test
    fun `seeding keeps a custom schedule and still adds the default once`() {
        val custom = customMorning()
        val seededOnce = GongSchedules.applySeed(listOf(custom), alreadySeeded = false, seed = listOf(seeded))
        assertEquals(listOf(custom, seeded), seededOnce)
    }

    @Test
    fun `three saved copies of Sending righteous thoughts collapse and stay on if one was on`() {
        val first = seeded.copy(id = "copy-a", enabled = false)
        val second = seeded.copy(id = "copy-b", enabled = true)
        val third = seeded.copy(id = "copy-c", enabled = false)
        val custom = customEvening()

        val cleaned = GongSchedules.deduplicate(listOf(first, custom, second, third))

        assertEquals(2, cleaned.size)
        assertEquals("copy-b", cleaned[0].id)
        assertTrue(cleaned[0].enabled)
        assertEquals(custom, cleaned[1])
    }

    @Test
    fun `distinct custom schedules are never dropped`() {
        val morning = customMorning()
        val evening = customEvening()
        val renamed = morning.copy(id = "other-name", name = "Dawn gong")

        val cleaned = GongSchedules.deduplicate(listOf(morning, evening, renamed, seeded))

        assertEquals(listOf(morning, evening, renamed, seeded), cleaned)
    }

    @Test
    fun `saved duplicates decode to one enabled Sending righteous thoughts`() {
        val copies = listOf(
            seeded.copy(id = "copy-a", enabled = true),
            seeded.copy(id = "copy-b", enabled = false),
            seeded.copy(id = "copy-c", enabled = false),
        )
        val decoded = GongScheduleCodec.decode(GongScheduleCodec.encode(copies))
        assertEquals(1, decoded.size)
        assertEquals("copy-a", decoded.single().id)
        assertTrue(decoded.single().enabled)
        assertEquals("Sending righteous thoughts", decoded.single().name)
    }

    @Test
    fun `repeated and concurrent seeding never duplicates the default`() = runBlocking {
        val store = MemoryGongScheduleStore()
        store.seedPresetsOnce { GongPresets.seededSchedules() }
        store.seedPresetsOnce { GongPresets.seededSchedules() }

        coroutineScope {
            (1..24).map {
                async(Dispatchers.Default) {
                    store.seedPresetsOnce { GongPresets.seededSchedules() }
                }
            }.awaitAll()
        }

        val schedules = store.schedules()
        assertEquals(1, schedules.size)
        assertEquals(GongPresets.SENDING_RIGHTEOUS_THOUGHTS, schedules.single().id)
    }

    @Test
    fun `loading a store collapses saved copies and writes the cleaned list`() = runBlocking {
        val store = MemoryGongScheduleStore()
        store.replaceAll(
            listOf(
                seeded.copy(id = "copy-a", enabled = false),
                seeded.copy(id = "copy-b", enabled = true),
                seeded.copy(id = "copy-c", enabled = false),
                customMorning(),
            ),
        )

        val loaded = store.schedules()
        assertEquals(2, loaded.size)
        assertTrue(loaded[0].enabled)
        assertEquals("copy-b", loaded[0].id)
        assertEquals(customMorning(), loaded[1])
        assertEquals(loaded, store.raw())
    }

    private fun customMorning() = GongSchedule(
        id = "custom-morning",
        name = "My gong",
        enabled = true,
        basis = GongTimeBasis.Local,
        times = listOf(GongTime(id = "t0700", hour = 7, minute = 0)),
        sound = GongSound.BOWL,
        ringWhenSilent = false,
    )

    private fun customEvening() = GongSchedule(
        id = "custom-evening",
        name = "My gong",
        enabled = false,
        basis = GongTimeBasis.Local,
        times = listOf(GongTime(id = "t2100", hour = 21, minute = 0)),
        sound = GongSound.HAND,
        ringWhenSilent = false,
    )
}

/**
 * The same seed and load rules as the phone's store, without Android, so concurrent seeding can
 * be proved on the JVM.
 */
private class MemoryGongScheduleStore : GongScheduleStore {
    private val mutex = Mutex()
    private val schedules = MutableStateFlow<List<GongSchedule>>(emptyList())
    private var seeded = false

    fun replaceAll(next: List<GongSchedule>) {
        schedules.value = next
    }

    fun raw(): List<GongSchedule> = schedules.value

    override fun observeSchedules(): Flow<List<GongSchedule>> = schedules

    override suspend fun schedules(): List<GongSchedule> = mutex.withLock {
        val cleaned = GongSchedules.deduplicate(schedules.value)
        schedules.value = cleaned
        cleaned
    }

    override suspend fun save(schedule: GongSchedule) = mutex.withLock {
        val current = GongSchedules.deduplicate(schedules.value)
        val updated = if (current.any { it.id == schedule.id }) {
            current.map { if (it.id == schedule.id) schedule else it }
        } else {
            current + schedule
        }
        schedules.value = GongSchedules.deduplicate(updated)
    }

    override suspend fun delete(scheduleId: String) = mutex.withLock {
        schedules.value = schedules.value.filterNot { it.id == scheduleId }
    }

    override suspend fun seedPresetsOnce(seed: () -> List<GongSchedule>) = mutex.withLock {
        schedules.value = GongSchedules.applySeed(schedules.value, seeded, seed())
        seeded = true
    }

    override suspend fun silencedSittings(): Set<String> = emptySet()

    override fun observeSilencedSittings(): Flow<Set<String>> = MutableStateFlow(emptySet())

    override suspend fun silence(sittingKey: String, pruneBeforeEpochMillis: Long) = Unit

    override fun observeExtraSitting(): Flow<GongExtraSitting?> = MutableStateFlow(null)

    override suspend fun extraSitting(): GongExtraSitting? = null

    override suspend fun setExtraSitting(extra: GongExtraSitting?) = Unit
}
