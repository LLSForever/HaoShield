package com.haoshield.domain.model

/**
 * Scroll-aware opacity for the Reflections list.
 *
 * The season is still the whole thirty days, and every entry can be scrolled into the reading
 * slot. At a glance, though, only the words under the eye stay fully present: the next two step
 * down, and anything further recedes toward the mountains. The fade follows the current scroll
 * position, so whichever reflection rises into the top slot returns to full opacity.
 */
object JournalFocalFade {
    const val FOCAL_ALPHA: Float = 1.0f
    const val SECOND_ALPHA: Float = 0.70f
    const val THIRD_ALPHA: Float = 0.28f
    const val RECEDING_ALPHA: Float = 0.12f

    /**
     * How many item-slots [itemIndex] sits below the top reading position.
     *
     * A fractional value is the scroll in progress: as the first visible item leaves, the one
     * beneath it moves toward distance 0 and rises back to [FOCAL_ALPHA].
     */
    fun distance(
        itemIndex: Int,
        firstVisibleIndex: Int,
        firstVisibleOffset: Int,
        firstVisibleSize: Int,
    ): Float {
        val fraction = if (firstVisibleSize <= 0) {
            0f
        } else {
            (firstVisibleOffset.toFloat() / firstVisibleSize.toFloat()).coerceIn(0f, 1f)
        }
        return (itemIndex - firstVisibleIndex) - fraction
    }

    /** Opacity for an item at [distance] slots below the focal reading position. */
    fun opacityForDistance(distance: Float): Float {
        val d = distance.coerceAtLeast(0f)
        return when {
            d <= 0f -> FOCAL_ALPHA
            d < 1f -> lerp(FOCAL_ALPHA, SECOND_ALPHA, d)
            d < 2f -> lerp(SECOND_ALPHA, THIRD_ALPHA, d - 1f)
            d < 3f -> lerp(THIRD_ALPHA, RECEDING_ALPHA, d - 2f)
            else -> RECEDING_ALPHA
        }
    }

    fun opacityForItem(
        itemIndex: Int,
        firstVisibleIndex: Int,
        firstVisibleOffset: Int,
        firstVisibleSize: Int,
    ): Float = opacityForDistance(
        distance(
            itemIndex = itemIndex,
            firstVisibleIndex = firstVisibleIndex,
            firstVisibleOffset = firstVisibleOffset,
            firstVisibleSize = firstVisibleSize,
        ),
    )

    private fun lerp(start: Float, end: Float, fraction: Float): Float {
        val t = fraction.coerceIn(0f, 1f)
        return start + (end - start) * t
    }
}
