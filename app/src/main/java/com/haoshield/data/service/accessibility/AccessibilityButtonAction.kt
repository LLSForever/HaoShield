package com.haoshield.data.service.accessibility

/**
 * What a tap on Android's floating accessibility button does, when the person has given that
 * button to Hǎo Shield. Whichever is chosen, a tap during a running session only ever returns to
 * that session: the button can begin protected time, never end it.
 */
enum class AccessibilityButtonAction {
    /** Bring Hǎo Shield forward, as its launcher icon would. */
    OPEN_APP,

    /**
     * Begin protected time exactly as tapping the glyph on Home does: straight away in Software
     * Mode, or by asking for the Shield in Shield Mode.
     */
    START_PROTECTED_TIME,
}
