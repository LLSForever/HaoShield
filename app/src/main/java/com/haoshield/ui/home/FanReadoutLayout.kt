package com.haoshield.ui.home

import com.haoshield.domain.launcher.FanGeometry
import com.haoshield.domain.launcher.PebblePlacement

/**
 * Places the fan sky readout under the measured 好, and above the treeline, temple, and open fan.
 * If the gap is tight, the icon shrinks toward [MIN_ICON_DP] before the readout crosses anything.
 */
object FanReadoutLayout {
    const val GAP_DP = 11f
    const val ICON_DP = 38f
    const val MIN_ICON_DP = 32f
    const val NAME_GAP_DP = 4f
    const val CEILING_GAP_DP = 8f

    const val LANDSCAPE_WIDTH = 1440f
    const val LANDSCAPE_HEIGHT = 2560f
    /** First ink row of the home landscape: treeline and temple roof. */
    const val LANDSCAPE_INK_TOP = 1646f

    data class Place(
        val topPx: Float,
        val iconPx: Float,
    )

    fun landscapeInkTop(widthPx: Float, heightPx: Float): Float {
        val imageHeight = widthPx * (LANDSCAPE_HEIGHT / LANDSCAPE_WIDTH)
        val imageTop = heightPx - imageHeight
        return imageTop + imageHeight * (LANDSCAPE_INK_TOP / LANDSCAPE_HEIGHT)
    }

    fun fanTop(
        widthPx: Float,
        heightPx: Float,
        density: Float,
        navigationBarBottomPx: Float,
    ): Float {
        val place = PebblePlacement.place(widthPx, heightPx, density, navigationBarBottomPx)
            ?: return heightPx
        val reach = (FanGeometry.RADIUS + FanGeometry.RIB_EXTRA) * place.scale * density
        return place.pivotY - reach
    }

    fun ceiling(
        widthPx: Float,
        heightPx: Float,
        density: Float,
        navigationBarBottomPx: Float,
    ): Float {
        val landscape = landscapeInkTop(widthPx, heightPx)
        val fan = fanTop(widthPx, heightPx, density, navigationBarBottomPx)
        return minOf(landscape, fan) - CEILING_GAP_DP * density
    }

    fun place(
        haoBottomPx: Float,
        ceilingPx: Float,
        density: Float,
        nameHeightPx: Float,
    ): Place {
        val gap = GAP_DP * density
        val top = haoBottomPx + gap
        val nameGap = NAME_GAP_DP * density
        val room = ceilingPx - top - nameGap - nameHeightPx
        val preferred = ICON_DP * density
        val minimum = MIN_ICON_DP * density
        val icon = when {
            room >= preferred -> preferred
            room >= minimum -> room
            else -> minimum
        }
        return Place(topPx = top, iconPx = icon)
    }
}
