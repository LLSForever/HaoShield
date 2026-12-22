package com.haoshield.domain

/**
 * Resting the screen: a tap darkens it, another tap wakes it. The time underneath keeps running.
 *
 * Used on protected time, the gong page, and the practice pages. Nothing outside those screens
 * needs to know; the rest is view state. The values here are the ones those pages share so the
 * gesture stays one gesture.
 */
object ScreenRest {

    /**
     * Near-black backlight. Darkness rather than black pixels, so an OLED can actually go quiet.
     * Android window brightness; other platforms leave the display as it is and paint black.
     */
    const val BRIGHTNESS: Float = 0.01f

    /** How long the rest gesture is explained before the screen falls quiet. */
    const val HINT_MILLIS: Long = 20_000L

    const val HINT: String = "Tap anywhere to rest the screen."

    const val REST_LABEL: String = "Rest the screen"

    const val WAKE_SESSION: String = "Show the session"

    const val WAKE_GONG: String = "Show the gong"

    const val WAKE_PRACTICE: String = "Show the practice"

    /** Rest is offered only while the screen is awake and nothing else needs the tap. */
    fun canEnter(resting: Boolean, blocked: Boolean): Boolean = !resting && !blocked
}
