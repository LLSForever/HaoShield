package com.haoshield.data.lock

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Live pinning state the accessibility service can read without holding an Activity. The pinning
 * confirmation is System UI; while it is outstanding, snap-back must not fight it.
 */
@Singleton
class StayOnProtectionRuntime @Inject constructor() {
    @Volatile
    var pinPromptOutstanding: Boolean = false

    /** Shared across MainActivity and the home-screen activity, so pinning is asked once. */
    val pinAttemptTracker = PinAttemptTracker()
}
