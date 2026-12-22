package com.haoshield.data.lock

import android.app.Activity
import android.app.ActivityManager
import android.content.Context

/** Safe wrappers around Android's screen pinning, which throws if the activity is not ready. */
object ScreenPinning {

    fun lockTaskModeState(context: Context): Int {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        return manager?.lockTaskModeState ?: ActivityManager.LOCK_TASK_MODE_NONE
    }

    fun isLockTaskNone(context: Context): Boolean =
        lockTaskModeState(context) == ActivityManager.LOCK_TASK_MODE_NONE

    fun start(activity: Activity): Boolean {
        if (!isLockTaskNone(activity)) return false
        return try {
            activity.startLockTask()
            true
        } catch (_: IllegalStateException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun stop(activity: Activity) {
        if (isLockTaskNone(activity)) return
        try {
            activity.stopLockTask()
        } catch (_: IllegalStateException) {
            // Already unpinned, or the activity is leaving the foreground.
        } catch (_: SecurityException) {
            // The system refused; the session still ends.
        }
    }
}
