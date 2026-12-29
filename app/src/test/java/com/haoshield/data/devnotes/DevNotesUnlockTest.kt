package com.haoshield.data.devnotes

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevNotesUnlockTest {

    @Test
    fun `Dev notes stay hidden until the version is tapped seven times`() {
        val unlock = DevNotesUnlock()
        var now = 1_000L
        repeat(DevNotesUnlock.REQUIRED_TAPS - 1) {
            assertFalse(unlock.onVersionTap(now, alreadyEnabled = false))
            now += 200L
        }
        assertTrue(unlock.onVersionTap(now, alreadyEnabled = false))
    }

    @Test
    fun `a pause resets the count so an ordinary look at the version does nothing`() {
        val unlock = DevNotesUnlock()
        repeat(3) { unlock.onVersionTap(1_000L + it * 100L, alreadyEnabled = false) }
        val lastEarlyTap = 1_000L + 200L
        val later = lastEarlyTap + DevNotesUnlock.WINDOW_MS + 1
        repeat(DevNotesUnlock.REQUIRED_TAPS - 1) {
            assertFalse(unlock.onVersionTap(later + it * 100L, alreadyEnabled = false))
        }
        assertTrue(unlock.onVersionTap(later + 1_000L, alreadyEnabled = false))
    }

    @Test
    fun `the feature starts disabled and turning it off hides it again`() {
        var enabled = false
        val unlock = DevNotesUnlock()
        assertFalse(enabled)

        var now = 0L
        repeat(DevNotesUnlock.REQUIRED_TAPS) {
            if (unlock.onVersionTap(now, enabled)) enabled = true
            now += 100L
        }
        assertTrue(enabled)

        enabled = false
        unlock.reset()
        assertFalse(enabled)
        assertFalse(unlock.onVersionTap(now, alreadyEnabled = false))
    }

    @Test
    fun `screen names keep route arguments off the wire`() {
        assertTrue(DevNotesScreenNames.fromRoute("settings") == "Settings")
        assertTrue(DevNotesScreenNames.fromRoute("reader/zhuan_falun?contents=false") == "Reader")
        assertTrue(DevNotesScreenNames.fromRoute("unblock/com.example.app") == "Unblock")
        assertTrue(DevNotesScreenNames.fromRoute("dev_notes") == "Dev notes")
    }
}
