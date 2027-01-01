package com.haoshield.ui.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.AlarmClock

/** Opens the phone's clock. Tries the alarm screen, then a clock app, and otherwise does nothing. */
fun openClockApp(context: Context) {
    val attempts = listOfNotNull(
        Intent(AlarmClock.ACTION_SHOW_ALARMS),
        clockLaunchIntent(context),
        Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.APP_CLOCK"),
        context.packageManager.getLaunchIntentForPackage("com.google.android.deskclock"),
        context.packageManager.getLaunchIntentForPackage("com.android.deskclock"),
    )
    for (intent in attempts) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return
            }
        } catch (_: ActivityNotFoundException) {
            // Try the next quiet way in.
        } catch (_: SecurityException) {
            // Try the next quiet way in.
        }
    }
}

private fun clockLaunchIntent(context: Context): Intent? {
    val probe = Intent(AlarmClock.ACTION_SHOW_ALARMS)
    val resolved = context.packageManager.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)
    val packageName = resolved?.activityInfo?.packageName ?: return null
    return context.packageManager.getLaunchIntentForPackage(packageName)
}
