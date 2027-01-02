package com.haoshield.data.service.accessibility

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import com.haoshield.R
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Places the lake overlay copy. The scene is full bleed. Text stays inside the
 * status and gesture bars, following the design canvas fractions.
 */
class LakeOverlayLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val width = right - left
        val height = bottom - top
        val density = resources.displayMetrics.density
        val status = systemDimen("status_bar_height")
        val nav = systemDimen("navigation_bar_height").coerceAtLeast((24 * density).roundToInt())

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.id == R.id.overlay_lake) {
                child.layout(0, 0, width, height)
            }
        }

        placeCentered(R.id.overlay_hao, width, (height * HAO_Y).roundToInt(), status + (8 * density).roundToInt())
        placeCentered(R.id.overlay_settled, width, (height * SETTLED_Y).roundToInt(), status + (72 * density).roundToInt())
        placeCentered(R.id.overlay_breath_label, width, (height * BREATH_Y).roundToInt(), status)

        val session = findViewById<View>(R.id.overlay_open_session_action)
        val sessionVisible = session?.visibility == View.VISIBLE
        val floor = height - nav - (8 * density).roundToInt()
        var cursor = floor
        if (sessionVisible) {
            cursor = placeAbove(session, width, cursor)
        }
        val unblock = findViewById<View>(R.id.overlay_unblock_action)
        val unblockCenter = (height * UNBLOCK_Y).roundToInt()
        val unblockBottom = if (sessionVisible) cursor else max(unblockCenter + unblock.measuredHeight / 2, 0)
        val unblockTop = if (sessionVisible) {
            cursor - unblock.measuredHeight
        } else {
            (unblockCenter - unblock.measuredHeight / 2).coerceAtMost(floor - unblock.measuredHeight)
        }
        placeCenteredAtTop(unblock, width, unblockTop)

        val step = findViewById<View>(R.id.overlay_step_away_action)
        val stepCenter = (height * STEP_Y).roundToInt()
        val stepTop = if (sessionVisible) {
            unblockTop - (6 * density).roundToInt() - step.measuredHeight
        } else {
            (stepCenter - step.measuredHeight / 2).coerceAtMost(unblockTop - (4 * density).roundToInt() - step.measuredHeight)
        }
        placeCenteredAtTop(step, width, stepTop)
        // unblockBottom kept so the settled stack stays above the gesture bar.
        if (unblockBottom > floor && !sessionVisible) {
            placeCenteredAtTop(unblock, width, floor - unblock.measuredHeight)
        }
    }

    private fun placeCentered(id: Int, width: Int, centerY: Int, minTop: Int) {
        val child = findViewById<View>(id) ?: return
        if (child.visibility == View.GONE) {
            child.layout(0, 0, 0, 0)
            return
        }
        val top = (centerY - child.measuredHeight / 2).coerceAtLeast(minTop)
        placeCenteredAtTop(child, width, top)
    }

    private fun placeAbove(child: View, width: Int, bottom: Int): Int {
        val top = bottom - child.measuredHeight
        placeCenteredAtTop(child, width, top)
        return top - (2 * resources.displayMetrics.density).roundToInt()
    }

    private fun placeCenteredAtTop(child: View, width: Int, top: Int) {
        val left = (width - child.measuredWidth) / 2
        child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
    }

    private fun systemDimen(name: String): Int {
        val id = resources.getIdentifier(name, "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else 0
    }

    companion object {
        const val HAO_Y = 188f / 906.7f
        const val SETTLED_Y = 324f / 906.7f
        const val BREATH_Y = 704f / 906.7f
        const val STEP_Y = 786f / 906.7f
        const val UNBLOCK_Y = 838f / 906.7f
    }
}
