package com.haoshield.domain.launcher

/**
 * Where the resting stone sits on the home screen.
 *
 * The stone is placed from the full screen size. A navigation-bar inset is used only when it
 * looks like a real bar; a missing or enormous first reading must not push the stone off the
 * screen or collapse the space it is drawn in.
 */
object PebblePlacement {
    /** A real navigation bar is never taller than this. */
    const val MAX_NAV_DP = 80f

    data class Place(
        val scale: Float,
        val pivotX: Float,
        val pivotY: Float,
        val stoneRadius: Float,
        val bottomInsetPx: Float,
    )

    fun place(
        widthPx: Float,
        heightPx: Float,
        density: Float,
        navigationBarBottomPx: Float,
    ): Place? {
        if (widthPx <= 1f || heightPx <= 1f || density <= 0f) return null
        val widthDp = widthPx / density
        val scale = (widthDp / 408f).coerceIn(0.82f, 1.15f)
        val maxNav = MAX_NAV_DP * density
        val inset = navigationBarBottomPx.takeIf { it in 0f..maxNav && it < heightPx * 0.25f } ?: 0f
        val bottomGap = 57.3f * scale * density
        val radius = 28f * scale * density
        val pivotY = (heightPx - inset - bottomGap).coerceIn(radius, heightPx - radius)
        return Place(
            scale = scale,
            pivotX = widthPx / 2f,
            pivotY = pivotY,
            stoneRadius = radius,
            bottomInsetPx = inset,
        )
    }
}
