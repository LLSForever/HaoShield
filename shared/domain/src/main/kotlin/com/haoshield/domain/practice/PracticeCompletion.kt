package com.haoshield.domain.practice

/**
 * When a practice step belongs on the day's Practice count.
 *
 * A step counts only when it reaches its natural end: the quiet stretch runs out, or the
 * recording finishes. Starting, stopping early, cancelling, skipping ahead and restarting do
 * not count. Each step in a run counts once, so the five exercises done through count five.
 */
object PracticeCompletion {

    /** The player moved on because the step itself ended, not because someone skipped. */
    fun countsNaturalEnd(automaticTransition: Boolean): Boolean = automaticTransition

    fun exerciseValue(count: Int): String = when (count) {
        0 -> "none yet"
        1 -> "1 exercise"
        else -> "$count exercises"
    }

    fun sittingValue(count: Int): String = when (count) {
        0 -> "none yet"
        1 -> "1 sitting"
        else -> "$count sittings"
    }

    fun practiceValue(count: Int, falunDafa: Boolean): String =
        if (falunDafa) exerciseValue(count) else sittingValue(count)

    fun practiceLine(count: Int, falunDafa: Boolean): String =
        "Practice · ${practiceValue(count, falunDafa)}"
}

/**
 * One run of a practice. A step already counted in this run is not counted again if the player
 * reports the same end twice, or if the screen comes back and hears it again.
 */
class PracticeRunCounter {
    private val counted = mutableSetOf<Int>()

    fun start() {
        counted.clear()
    }

    /** True the first time this step ends naturally in the current run. */
    fun markCompleted(stepIndex: Int): Boolean {
        if (stepIndex < 0) return false
        return counted.add(stepIndex)
    }
}
