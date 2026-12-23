package com.haoshield.ui.gong

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haoshield.R
import kotlin.math.roundToInt

/**
 * The hanging temple gong that stands in for the old ensō. The drawing is tinted ink, so it
 * follows Paper and Dusk. At rest the gong is shown cleanly, with no ring around it. While a
 * sitting runs, a thin progress ring hugs the disc rim and the part countdown sits in the empty
 * face, both aligned to the disc rather than the image centre.
 *
 * Disc geometry in [R.drawable.ill_gong_temple_gong_ink] (759×700): centre at (354.5, 347),
 * radius 214.5px.
 */
@Composable
fun GongTemple(
    width: Dp,
    tint: Color,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    trackColor: Color = Color.Unspecified,
    progressColor: Color = Color.Unspecified,
    countdown: (@Composable () -> Unit)? = null,
) {
    val height = width * IMAGE_HEIGHT / IMAGE_WIDTH
    Box(
        modifier = modifier
            .width(width)
            .height(height),
    ) {
        Image(
            painter = painterResource(R.drawable.ill_gong_temple_gong_ink),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(tint),
        )
        if (progress != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * DISC_CX
                val cy = size.height * DISC_CY
                val radius = size.width * DISC_RADIUS_OF_WIDTH * RING_OUTSET
                val stroke = RING_STROKE.toPx()
                val topLeft = Offset(cx - radius, cy - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                val sweep = 360f * progress.coerceIn(0f, 1f)
                if (sweep > 0f) {
                    drawArc(
                        color = progressColor,
                        startAngle = START_AT_TWELVE,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
            countdown?.let { content ->
                Box(
                    modifier = Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            constraints.copy(minWidth = 0, minHeight = 0),
                        )
                        val cx = (constraints.maxWidth * DISC_CX).roundToInt()
                        val cy = (constraints.maxHeight * DISC_CY).roundToInt()
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place(
                                cx - placeable.width / 2,
                                cy - placeable.height / 2,
                            )
                        }
                    },
                ) {
                    content()
                }
            }
        }
    }
}

private const val IMAGE_WIDTH = 759f
private const val IMAGE_HEIGHT = 700f
private const val DISC_CX = 354.5f / IMAGE_WIDTH
private const val DISC_CY = 347f / IMAGE_HEIGHT
private const val DISC_RADIUS_OF_WIDTH = 214.5f / IMAGE_WIDTH
/** Sit just outside the inked rim so the ring reads as a clock, not a second outline. */
private const val RING_OUTSET = 1.045f
private val RING_STROKE = 2.dp
/** Compose arcs start at 3 o'clock; −90° puts the origin at 12. */
private const val START_AT_TWELVE = -90f
