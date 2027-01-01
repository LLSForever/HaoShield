package com.haoshield.domain.launcher

import kotlin.math.abs

/** What a hold on the bubble is showing. */
enum class HoldBand {
    /** Chosen favourites, first one nearest the bubble. */
    FAVOURITES,

    /** No favourites yet: one quiet hint, and a slide up still reaches all apps. */
    EMPTY_HINT,

    /** Every other app, A to Z. */
    OTHERS,
}

/**
 * Finger-to-row mapping for the hold strip. Rows have a fixed height. The first row sits at the
 * bottom, nearest the bubble. Hysteresis keeps the highlight from flickering on a boundary.
 */
object LauncherScrub {

    fun startBand(favouriteCount: Int): HoldBand =
        if (favouriteCount > 0) HoldBand.FAVOURITES else HoldBand.EMPTY_HINT

    fun rowCount(band: HoldBand, favouriteCount: Int, otherCount: Int): Int = when (band) {
        HoldBand.FAVOURITES -> favouriteCount
        HoldBand.EMPTY_HINT -> 1
        HoldBand.OTHERS -> otherCount
    }

    /**
     * Row under [fingerY]. [stripBottom] is the bottom of the strip, [scroll] shifts the list,
     * and row 0 is the bottom row.
     */
    fun rowAt(
        fingerY: Float,
        stripBottom: Float,
        scroll: Float,
        rowHeight: Float,
        count: Int,
    ): Int {
        if (count <= 0 || rowHeight <= 0f) return 0
        val fromBottom = stripBottom - fingerY + scroll
        return (fromBottom / rowHeight).toInt().coerceIn(0, count - 1)
    }

    /**
     * Keep [current] until the finger has moved [hysteresis] past the boundary into [proposed].
     */
    fun settle(
        current: Int,
        proposed: Int,
        fingerY: Float,
        stripBottom: Float,
        scroll: Float,
        rowHeight: Float,
        hysteresis: Float,
    ): Int {
        if (proposed == current || rowHeight <= 0f) return current
        val boundary = if (proposed > current) {
            stripBottom - (current + 1) * rowHeight + scroll
        } else {
            stripBottom - current * rowHeight + scroll
        }
        val crossed = if (proposed > current) fingerY < boundary - hysteresis else fingerY > boundary + hysteresis
        return if (crossed) proposed else current
    }

    /**
     * Scroll speed in pixels per second. Positive scrolls toward later rows. Faster as the finger
     * nears the top or bottom edge of the strip. Zero in the middle.
     */
    fun edgeSpeed(
        fingerY: Float,
        stripTop: Float,
        stripBottom: Float,
        edgeZone: Float,
        maxSpeed: Float,
    ): Float {
        if (edgeZone <= 0f) return 0f
        val fromTop = fingerY - stripTop
        val fromBottom = stripBottom - fingerY
        return when {
            fromTop < edgeZone -> -maxSpeed * (1f - (fromTop / edgeZone).coerceIn(0f, 1f))
            fromBottom < edgeZone -> maxSpeed * (1f - (fromBottom / edgeZone).coerceIn(0f, 1f))
            else -> 0f
        }
    }

    /** Sliding up past the first band opens all apps. Sliding back down returns. */
    fun bandAfterSlide(
        band: HoldBand,
        fingerY: Float,
        stripTop: Float,
        favouriteCount: Int,
    ): HoldBand {
        val pastTop = fingerY < stripTop
        return when {
            pastTop && band != HoldBand.OTHERS -> HoldBand.OTHERS
            !pastTop && band == HoldBand.OTHERS && fingerY > stripTop && favouriteCount >= 0 -> band
            else -> band
        }
    }

    fun letterFor(label: String): String =
        label.firstOrNull { it.isLetter() }?.uppercaseChar()?.toString()
            ?: label.firstOrNull()?.uppercaseChar()?.toString()
            ?: ""

    fun sameRow(a: Int, b: Int): Boolean = a == b

    fun movedFar(from: Float, to: Float, slop: Float): Boolean = abs(to - from) > slop
}
