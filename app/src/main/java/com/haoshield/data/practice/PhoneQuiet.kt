package com.haoshield.data.practice

import android.content.Intent
import com.haoshield.data.focus.ProtectedTimeDoNotDisturb
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Do Not Disturb for the length of a practice.
 *
 * Android lets an app change Do Not Disturb only once the person has allowed it, in the system's
 * own "Do Not Disturb access" page; the app can't grant that to itself. The switching itself is
 * shared with protected time in [ProtectedTimeDoNotDisturb], so the two never undo each other:
 * the phone stays quiet while either wants it, it keeps the people and alarms the person already
 * lets through, and a Do Not Disturb the person set themselves is never touched.
 */
@Singleton
class PhoneQuiet @Inject constructor(
    private val doNotDisturb: ProtectedTimeDoNotDisturb,
) {
    fun hasAccess(): Boolean = doNotDisturb.isAccessGranted()

    /** The system page where the person can allow Hǎo Shield to change Do Not Disturb. */
    fun accessSettingsIntent(): Intent = doNotDisturb.accessSettingsIntent()

    /** Asks for quiet while the practice runs. True if the phone can be quieted. */
    suspend fun quieten(): Boolean = doNotDisturb.holdForPractice(true)

    /** Lets the practice's quiet go. Protected time keeps its own, if it has one. */
    suspend fun restore() {
        doNotDisturb.holdForPractice(false)
    }
}
