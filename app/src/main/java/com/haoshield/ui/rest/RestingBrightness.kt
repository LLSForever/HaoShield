package com.haoshield.ui.rest

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import com.haoshield.domain.ScreenRest

/**
 * Dim the backlight while resting, so the rest is darkness rather than just black pixels.
 * Leaving the screen while resting must never strand a dark display.
 */
@Composable
fun RestingBrightness(resting: Boolean) {
    val context = LocalContext.current
    DisposableEffect(resting) {
        if (resting) context.setScreenBrightness(ScreenRest.BRIGHTNESS)
        onDispose {
            context.setScreenBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        }
    }
}

internal fun Context.setScreenBrightness(brightness: Float) {
    val activity = generateSequence(this) { (it as? ContextWrapper)?.baseContext }
        .filterIsInstance<Activity>()
        .firstOrNull()
        ?: return
    activity.window?.let { window ->
        window.attributes = window.attributes.apply { screenBrightness = brightness }
    }
}
