package com.haoshield.ui.home

import com.haoshield.domain.sky.SkyClock
import com.haoshield.domain.sky.SkyPhase
import kotlin.math.max

/**
 * Places the home couplet: one stacked column near each screen edge.
 *
 * Centres stay 28 dp from the edges. On a short or narrow screen the letter step
 * tightens first, then the gap, then the top, so the words stay clear of the
 * dawn and dusk sun.
 */
object CoupletLayout {
    const val CENTRE_FROM_EDGE = 28f
    const val TOP = 210f
    const val STEP = 15f
    const val GAP = 32f
    const val TOUCH_WIDTH = 56f
    const val TOUCH_INSET = 6f
    const val MIN_TOUCH = 48f
    const val LETTER_HALF = 7f
    const val SUN_GAP = 6f

    fun skyBodyDp(phase: SkyPhase): Float =
        if (phase == SkyPhase.DAY || phase == SkyPhase.NIGHT) 132f else 150f

    fun metrics(widthDp: Float, heightDp: Float, showsPractice: Boolean): CoupletMetrics {
        var top = TOP
        var step = STEP
        var gap = GAP
        fun fits() = clears(widthDp, heightDp, showsPractice, top, step, gap)
        while (!fits() && step > 10f) step -= 0.5f
        while (!fits() && gap > 16f) gap -= 1f
        while (!fits() && top > 88f) top -= 2f
        while (!fits() && step > 8f) step -= 0.5f
        return CoupletMetrics(top = top, step = step, gap = gap)
    }

    fun linkBottom(top: Float, step: Float, gap: Float, showsPractice: Boolean): Float {
        val leftLetters = if (showsPractice) 16 else 8
        val rightLetters = if (showsPractice) 15 else 11
        val words = if (showsPractice) 2 else 1
        val left = columnHeight(leftLetters, words, step, gap)
        val right = columnHeight(rightLetters, words, step, gap)
        return top + max(left, right)
    }

    fun clearsSky(widthDp: Float, heightDp: Float, showsPractice: Boolean): Boolean {
        val metrics = metrics(widthDp, heightDp, showsPractice)
        return clears(widthDp, heightDp, showsPractice, metrics.top, metrics.step, metrics.gap)
    }

    private fun clears(
        widthDp: Float,
        heightDp: Float,
        showsPractice: Boolean,
        top: Float,
        step: Float,
        gap: Float,
    ): Boolean {
        val left = top + columnHeight(if (showsPractice) 16 else 8, if (showsPractice) 2 else 1, step, gap)
        val right = top + columnHeight(if (showsPractice) 15 else 11, if (showsPractice) 2 else 1, step, gap)
        return left <= safeBottom(widthDp, heightDp, leftSide = true) + 0.01f &&
            right <= safeBottom(widthDp, heightDp, leftSide = false) + 0.01f
    }

    private fun columnHeight(letters: Int, words: Int, step: Float, gap: Float): Float {
        val ink = letters * step
        val spaced = ink + if (words == 2) gap else 0f
        val shortestWord = if (words == 2) 4 else letters
        val touchPad = (MIN_TOUCH - shortestWord * step).coerceAtLeast(0f)
        return spaced + touchPad
    }

    private fun safeBottom(widthDp: Float, heightDp: Float, leftSide: Boolean): Float {
        var sunTop = heightDp
        val centre = if (leftSide) CENTRE_FROM_EDGE else widthDp - CENTRE_FROM_EDGE
        val letters = (centre - LETTER_HALF)..(centre + LETTER_HALF)
        val phases = if (leftSide) {
            listOf(SkyPhase.DAWN, SkyPhase.DAY, SkyPhase.NIGHT)
        } else {
            listOf(SkyPhase.DUSK, SkyPhase.DAY, SkyPhase.NIGHT)
        }
        for (phase in phases) {
            val size = skyBodyDp(phase)
            var progress = 0f
            while (progress <= 1f) {
                val arc = SkyClock.arc(phase, progress)
                val cx = arc.x * widthDp
                val cy = arc.y * heightDp
                val left = cx - size / 2f
                val right = cx + size / 2f
                if (overlaps(left, right, letters)) sunTop = minOf(sunTop, cy - size / 2f)
                progress += 0.02f
            }
        }
        return sunTop - SUN_GAP
    }

    private fun overlaps(left: Float, right: Float, span: ClosedFloatingPointRange<Float>): Boolean =
        right >= span.start && left <= span.endInclusive
}

data class CoupletMetrics(
    val top: Float,
    val step: Float,
    val gap: Float,
)
