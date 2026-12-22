package com.haoshield.data.lock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class StayOnProtectionLocksTest {

    @Test
    fun `both locks default to off`() {
        val locks = StayOnProtectionLocks.DEFAULT
        assertFalse(locks.snapBackIfLeave)
        assertFalse(locks.pinScreen)
        assertEquals(StayOnProtectionLocks(), locks)
    }

    @Test
    fun `missing stored keys stay off`() {
        val locks = StayOnProtectionLocks.fromStored(snapBackIfLeave = null, pinScreen = null)
        assertFalse(locks.snapBackIfLeave)
        assertFalse(locks.pinScreen)
    }

    @Test
    fun `the two locks are independent`() {
        assertEquals(
            StayOnProtectionLocks(snapBackIfLeave = true, pinScreen = false),
            StayOnProtectionLocks.fromStored(snapBackIfLeave = true, pinScreen = false),
        )
        assertEquals(
            StayOnProtectionLocks(snapBackIfLeave = false, pinScreen = true),
            StayOnProtectionLocks.fromStored(snapBackIfLeave = false, pinScreen = true),
        )
        assertEquals(
            StayOnProtectionLocks(snapBackIfLeave = true, pinScreen = true),
            StayOnProtectionLocks.fromStored(snapBackIfLeave = true, pinScreen = true),
        )
    }
}
