package com.haoshield.data.lock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinAttemptTrackerTest {

    @Test
    fun `pinning is asked once per session`() {
        val tracker = PinAttemptTracker()
        assertTrue(tracker.shouldStart(SESSION, pinEnabled = true, lockTaskNone = true, activityResumed = true))
        tracker.markAttempted(SESSION)
        assertTrue(tracker.hasAttempted(SESSION))
        assertFalse(tracker.shouldStart(SESSION, pinEnabled = true, lockTaskNone = true, activityResumed = true))
    }

    @Test
    fun `a later session may ask again`() {
        val tracker = PinAttemptTracker()
        tracker.markAttempted(SESSION)
        tracker.onSessionEnded()
        assertTrue(tracker.shouldStart(SESSION + 1, pinEnabled = true, lockTaskNone = true, activityResumed = true))
    }

    @Test
    fun `pinning is not asked when the session is idle, the setting is off, or the task is already pinned`() {
        val tracker = PinAttemptTracker()
        assertFalse(tracker.shouldStart(null, pinEnabled = true, lockTaskNone = true, activityResumed = true))
        assertFalse(tracker.shouldStart(SESSION, pinEnabled = false, lockTaskNone = true, activityResumed = true))
        assertFalse(tracker.shouldStart(SESSION, pinEnabled = true, lockTaskNone = false, activityResumed = true))
        assertFalse(tracker.shouldStart(SESSION, pinEnabled = true, lockTaskNone = true, activityResumed = false))
    }

    @Test
    fun `unpinning is due when the session ends or pin screen is turned off`() {
        val tracker = PinAttemptTracker()
        assertTrue(tracker.shouldStop(sessionActive = false, pinEnabled = true, lockTaskNone = false))
        assertTrue(tracker.shouldStop(sessionActive = true, pinEnabled = false, lockTaskNone = false))
        assertFalse(tracker.shouldStop(sessionActive = true, pinEnabled = true, lockTaskNone = false))
        assertFalse(tracker.shouldStop(sessionActive = false, pinEnabled = true, lockTaskNone = true))
    }

    private companion object {
        const val SESSION = 1_700_000_000_000L
    }
}
