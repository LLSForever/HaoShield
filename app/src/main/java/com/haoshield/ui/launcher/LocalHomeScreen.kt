package com.haoshield.ui.launcher

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * True when the screens are showing as the phone's home screen rather than as the app. Home then
 * offers the app list, and Back on Home stays put instead of closing the window.
 */
val LocalHomeScreen = staticCompositionLocalOf { false }
