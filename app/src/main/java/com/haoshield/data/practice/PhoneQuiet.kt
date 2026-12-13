package com.haoshield.data.practice

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Do Not Disturb for the length of a practice.
 *
 * Android lets an app change Do Not Disturb only once the person has allowed it, in the system's
 * own "Do Not Disturb access" page; the app can't grant that to itself. With access, a practice
 * turns on Priority mode (so the people and alarms the person already lets through still reach
 * them) and turns it off again afterwards. It only ever undoes its own change: if the phone was
 * already quiet when the practice began, it is left as it was, and if the person changes Do Not
 * Disturb themselves during the practice, their choice stands.
 */
@Singleton
class PhoneQuiet @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: PracticePreferencesDataStore,
) {
    private val notifications: NotificationManager
        get() = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun hasAccess(): Boolean = notifications.isNotificationPolicyAccessGranted

    /** The system page where the person can allow Hǎo Shield to change Do Not Disturb. */
    fun accessSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Turns Do Not Disturb on if it is off and allowed. True if this call turned it on. */
    suspend fun quieten(): Boolean {
        if (!hasAccess()) return false
        val current = notifications.currentInterruptionFilter
        if (current != NotificationManager.INTERRUPTION_FILTER_ALL) return false
        store.rememberQuietened(current)
        return runCatching {
            notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        }.fold(
            onSuccess = { true },
            onFailure = {
                store.forgetQuietened()
                false
            },
        )
    }

    /** Puts Do Not Disturb back, if a practice turned it on and nobody has changed it since. */
    suspend fun restore() {
        val previous = store.quietenedFrom() ?: return
        store.forgetQuietened()
        if (!hasAccess()) return
        if (notifications.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
            runCatching { notifications.setInterruptionFilter(previous) }
        }
    }
}
