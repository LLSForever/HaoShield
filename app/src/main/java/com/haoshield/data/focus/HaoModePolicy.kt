package com.haoshield.data.focus

/**
 * What Hao Mode lets through. Apps stay quiet. Alarms may still sound. Calls stay quiet
 * unless a setting later says otherwise; none does today.
 */
object HaoModePolicy {
    const val ALLOW_ALARMS = true
    const val ALLOW_MEDIA = true
    const val ALLOW_CALLS = false
    const val ALLOW_MESSAGES = false
    const val ALLOW_REPEAT_CALLERS = false
    const val ALLOW_EVENTS = false
    const val ALLOW_REMINDERS = false
    const val ALLOW_CONVERSATIONS = false
    const val ALLOW_SYSTEM = false

    const val SHOW_PEEK = false
    const val SHOW_STATUS_BAR = false
    const val SHOW_BADGES = false
    const val SHOW_LIGHTS = false
    const val SHOW_FULL_SCREEN = false
    const val SHOW_AMBIENT = false
    const val SHOW_NOTIFICATION_LIST = false
}
