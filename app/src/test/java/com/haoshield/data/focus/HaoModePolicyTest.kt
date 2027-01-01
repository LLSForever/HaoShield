package com.haoshield.data.focus

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HaoModePolicyTest {

    @Test
    fun `hao mode quiets apps and still lets alarms through`() {
        assertTrue(HaoModePolicy.ALLOW_ALARMS)
        assertFalse(HaoModePolicy.ALLOW_CALLS)
        assertFalse(HaoModePolicy.ALLOW_MESSAGES)
        assertFalse(HaoModePolicy.ALLOW_REPEAT_CALLERS)
        assertFalse(HaoModePolicy.ALLOW_CONVERSATIONS)
        assertFalse(HaoModePolicy.ALLOW_EVENTS)
        assertFalse(HaoModePolicy.ALLOW_REMINDERS)
    }

    @Test
    fun `hao mode hides the interruptions a quiet phone should not show`() {
        assertFalse(HaoModePolicy.SHOW_PEEK)
        assertFalse(HaoModePolicy.SHOW_STATUS_BAR)
        assertFalse(HaoModePolicy.SHOW_BADGES)
        assertFalse(HaoModePolicy.SHOW_LIGHTS)
        assertFalse(HaoModePolicy.SHOW_FULL_SCREEN)
        assertFalse(HaoModePolicy.SHOW_AMBIENT)
        assertFalse(HaoModePolicy.SHOW_NOTIFICATION_LIST)
    }
}
