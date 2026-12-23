package com.haoshield.ui.reader

/**
 * Whether a tap may bring the reader's menu up, and whether the page is locked against that.
 *
 * A tap still turns the menu on and off while unlocked. A completed press-and-hold flips the
 * lock: locking puts the menu away, and unlocking leaves it away so the next tap is a fresh
 * choice. Scrolling and the chapter turns at the foot of the page are none of this state's
 * business — they stay live either way.
 */
data class ReaderMenuChrome(
    val menuVisible: Boolean = false,
    val locked: Boolean = false,
) {
    fun tap(): ReaderMenuChrome =
        if (locked) this else copy(menuVisible = !menuVisible)

    fun hold(): ReaderMenuChrome {
        val nowLocked = !locked
        return copy(
            locked = nowLocked,
            menuVisible = if (nowLocked) false else menuVisible,
        )
    }

    fun hideMenu(): ReaderMenuChrome = copy(menuVisible = false)

    companion object {
        /** Long enough to be deliberate, short enough that a still finger is not a wait. */
        const val HOLD_MS = 700L

        /** The ring stays off for a tap, and appears once a press is clearly a hold. */
        const val HOLD_REVEAL = 0.12f
    }
}

/** What a finger on the page turned out to be. */
enum class ReaderPointerOutcome {
    /** Lifted before the hold, without wandering: toggle the menu, if it is unlocked. */
    TAP,

    /** Stayed still for [ReaderMenuChrome.HOLD_MS]: lock or unlock. */
    HOLD,

    /** Moved, scrolled, or was taken by a child such as Previous or Next. */
    CANCEL,
}

/**
 * Classifies a finished pointer on the reading page. Movement past the touch slop, or a
 * child taking the gesture, always cancels — that is a scroll or a chapter turn, not a lock.
 */
fun classifyReaderPointer(
    durationMs: Long,
    movedBeyondSlop: Boolean,
    consumedByChild: Boolean,
    released: Boolean,
    holdMs: Long = ReaderMenuChrome.HOLD_MS,
): ReaderPointerOutcome = when {
    movedBeyondSlop || consumedByChild -> ReaderPointerOutcome.CANCEL
    durationMs >= holdMs -> ReaderPointerOutcome.HOLD
    released -> ReaderPointerOutcome.TAP
    else -> ReaderPointerOutcome.CANCEL
}

/** How far a still press has gone toward locking, from 0 to 1. */
fun readerHoldProgress(elapsedMs: Long, holdMs: Long = ReaderMenuChrome.HOLD_MS): Float {
    if (holdMs <= 0L) return 1f
    return (elapsedMs.toFloat() / holdMs.toFloat()).coerceIn(0f, 1f)
}
