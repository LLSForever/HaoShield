package com.haoshield.data.lock

/**
 * Screen pinning is asked for once per protected session. If the person dismisses Android's
 * confirmation, or unpins early, Hǎo Shield does not put the dialog up again until the next
 * session — or until they turn Pin screen off and on, which is a fresh choice.
 */
class PinAttemptTracker {
    private var attemptedSessionKey: Long? = null

    fun shouldStart(
        sessionKey: Long?,
        pinEnabled: Boolean,
        lockTaskNone: Boolean,
        activityResumed: Boolean,
    ): Boolean {
        if (sessionKey == null || !pinEnabled || !lockTaskNone || !activityResumed) return false
        return attemptedSessionKey != sessionKey
    }

    fun markAttempted(sessionKey: Long) {
        attemptedSessionKey = sessionKey
    }

    fun hasAttempted(sessionKey: Long?): Boolean =
        sessionKey != null && attemptedSessionKey == sessionKey

    fun shouldStop(sessionActive: Boolean, pinEnabled: Boolean, lockTaskNone: Boolean): Boolean =
        (!sessionActive || !pinEnabled) && !lockTaskNone

    fun onSessionEnded() {
        attemptedSessionKey = null
    }

    fun onPinDisabled() {
        attemptedSessionKey = null
    }
}
