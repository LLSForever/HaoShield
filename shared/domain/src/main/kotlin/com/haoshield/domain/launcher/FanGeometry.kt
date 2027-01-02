package com.haoshield.domain.launcher

import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The favourites fan: a closed arc of panels above the control stone.
 * Angles are degrees, 0 to the right and 90 straight up.
 */
object FanGeometry {
    const val SPAN = 150f
    const val MAX_PANELS = 7
    const val RADIUS = 148f
    const val INNER = 16f
    const val SCALLOP = 3.2f
    const val RIB_EXTRA = 7f
    /**
     * A right-hand panel reads outward from the stone only once it lies far enough
     * toward the horizontal. Closer to upright, it keeps the same rim-to-hub order
     * as the panel beside it, so a short label is not turned against its neighbour.
     */
    const val OUTWARD_FROM = 55f

    fun panelCount(favouriteCount: Int): Int = favouriteCount.coerceIn(0, MAX_PANELS)

    /** Left edge of the open fan. */
    fun leftAngle(): Float = 90f + SPAN / 2f

    fun openAngle(rib: Int, panels: Int): Float {
        if (panels <= 0) return 90f
        return leftAngle() - SPAN * rib / panels
    }

    /**
     * Rib angles while the fan opens. [widths] are each panel's openness, 0 closed to 1 open.
     * Closed ribs sit straight up. Open ribs follow the cumulative panel widths, so panels
     * neither cross nor collapse.
     */
    fun ribAngles(widths: List<Float>): List<Float> {
        val panels = widths.size
        if (panels == 0) return listOf(90f)
        val open = widths.map { it.coerceIn(0f, 1.2f) }
        val total = open.sum().coerceAtLeast(0.0001f)
        val span = SPAN * (total / panels).coerceIn(0f, 1f)
        val left = 90f + span / 2f
        val angles = ArrayList<Float>(panels + 1)
        var walked = 0f
        angles += left
        for (width in open) {
            walked += width
            angles += left - span * (walked / total)
        }
        return angles
    }

    fun readsOutward(panel: Int, panels: Int): Boolean {
        val mid = (openAngle(panel, panels) + openAngle(panel + 1, panels)) / 2f
        return (90f - mid) >= OUTWARD_FROM
    }

    /**
     * The letters as they sit on the rib, from the outer rim toward the stone.
     * A panel that reads outward from the stone is reversed so the first letter
     * stays nearest the hub.
     */
    fun lettersRimToHub(label: String, panel: Int, panels: Int): String =
        if (readsOutward(panel, panels)) label.reversed() else label

    fun panelAt(
        x: Float,
        y: Float,
        pivotX: Float,
        pivotY: Float,
        panels: Int,
        stoneRadius: Float,
    ): Int? {
        if (panels <= 0) return null
        val dx = x - pivotX
        val dy = pivotY - y
        val radius = hypot(dx, dy)
        if (radius <= stoneRadius) return null
        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        if (angle < 0f) angle += 360f
        val left = leftAngle()
        val right = left - SPAN
        val clamped = angle.coerceIn(right, left)
        val t = ((left - clamped) / SPAN).coerceIn(0f, 0.999f)
        return (t * panels).toInt().coerceIn(0, panels - 1)
    }

    fun onStone(x: Float, y: Float, pivotX: Float, pivotY: Float, stoneRadius: Float): Boolean =
        hypot(x - pivotX, y - pivotY) <= stoneRadius
}
