package com.haoshield.ui.launcher

import android.graphics.Bitmap

/** What the home sky shows while a fan panel is selected. */
data class FanSkyReadout(
    val fanOpen: Boolean = false,
    val label: String? = null,
    val icon: Bitmap? = null,
    val alpha: Float = 0f,
    val previousLabel: String? = null,
    val previousIcon: Bitmap? = null,
    val previousAlpha: Float = 0f,
)
