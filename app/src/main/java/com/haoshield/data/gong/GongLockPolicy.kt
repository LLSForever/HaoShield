package com.haoshield.data.gong

import com.haoshield.domain.gong.GongRingKind
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.SrtParticipation

/** When a scheduled Sending Righteous Thoughts gong may cover the lock screen. */
object GongLockPolicy {

    fun shouldCoverLock(
        schedule: GongSchedule,
        kind: GongRingKind,
        keyguardLocked: Boolean,
    ): Boolean {
        if (!keyguardLocked) return false
        if (!SrtParticipation.isSrt(schedule)) return false
        return kind == GongRingKind.START || kind == GongRingKind.SEGMENT
    }
}
