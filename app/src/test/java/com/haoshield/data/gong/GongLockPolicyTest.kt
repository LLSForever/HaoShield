package com.haoshield.data.gong

import com.haoshield.domain.gong.GongPresets
import com.haoshield.domain.gong.GongRingKind
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.GongTimeBasis
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GongLockPolicyTest {

    private val srt = GongSchedule(
        id = "srt",
        name = "Sending righteous thoughts",
        enabled = true,
        basis = GongTimeBasis.Local,
        times = emptyList(),
        presetId = GongPresets.SENDING_RIGHTEOUS_THOUGHTS,
    )
    private val other = GongSchedule(
        id = "other",
        name = "Evening",
        enabled = true,
        basis = GongTimeBasis.Local,
        times = emptyList(),
    )

    @Test
    fun `a scheduled sitting covers the lock only while the phone is locked`() {
        assertTrue(GongLockPolicy.shouldCoverLock(srt, GongRingKind.START, keyguardLocked = true))
        assertTrue(GongLockPolicy.shouldCoverLock(srt, GongRingKind.SEGMENT, keyguardLocked = true))
        assertFalse(GongLockPolicy.shouldCoverLock(srt, GongRingKind.START, keyguardLocked = false))
    }

    @Test
    fun `reminders, the close, and other gongs stay off the lock screen`() {
        assertFalse(GongLockPolicy.shouldCoverLock(srt, GongRingKind.PRE_ALERT, keyguardLocked = true))
        assertFalse(GongLockPolicy.shouldCoverLock(srt, GongRingKind.END, keyguardLocked = true))
        assertFalse(GongLockPolicy.shouldCoverLock(other, GongRingKind.START, keyguardLocked = true))
    }
}
