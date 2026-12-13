package com.haoshield.ui.art

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A drawing laid edge to edge, the way the temple stands along the foot of Home: as wide as the
 * screen, cropped rather than shrunk, so the ink runs out past the edges instead of sitting in a
 * frame of empty paper.
 *
 * Most pages pad their content in from the sides. Pass that padding as [bleed] and the drawing
 * reaches back out through it to the screen's edges while the words around it stay where they
 * are. Its height follows the drawing's own shape at that width, unless [maxHeight] holds it
 * shorter, in which case the drawing is cropped to fit, kept to [alignment].
 *
 * Tinted, never baked, so the same ink follows Paper and Dusk. Pass `tint = null` for the one
 * piece that keeps its own colour (the cranes).
 */
@Composable
fun FullBleedArt(
    @DrawableRes drawable: Int,
    tint: Color?,
    modifier: Modifier = Modifier,
    bleed: Dp = 0.dp,
    maxHeight: Dp = Dp.Unspecified,
    alignment: Alignment = Alignment.Center,
    contentDescription: String? = null,
) {
    val painter = painterResource(drawable)
    val size = painter.intrinsicSize
    val ratio = if (size.height > 0f) size.width / size.height else 1f
    Image(
        painter = painter,
        contentDescription = contentDescription,
        modifier = modifier.layout { measurable, constraints ->
            val bleedPx = bleed.roundToPx()
            val inner = if (constraints.hasBoundedWidth) constraints.maxWidth else size.width.roundToInt()
            val width = inner + bleedPx * 2
            var height = (width / ratio).roundToInt()
            if (maxHeight.isSpecified) height = min(height, maxHeight.roundToPx())
            height = height.coerceIn(constraints.minHeight, constraints.maxHeight)
            val placeable = measurable.measure(Constraints.fixed(width, height))
            // Report only the padded width to the parent, so the column lays out as before, and
            // place the drawing back out over the padding on both sides.
            layout(inner, height) { placeable.place(-bleedPx, 0) }
        },
        alignment = alignment,
        contentScale = ContentScale.Crop,
        colorFilter = tint?.let { ColorFilter.tint(it) },
    )
}
