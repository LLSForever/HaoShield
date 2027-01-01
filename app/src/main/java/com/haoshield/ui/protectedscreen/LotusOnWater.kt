package com.haoshield.ui.protectedscreen

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.haoshield.ui.theme.HaoTheme
import kotlinx.coroutines.delay

/** A session with no planned length opens the lotus fully at one hour. */
const val LOTUS_OPEN_MILLIS = 60 * 60 * 1000L

fun lotusOpenness(elapsedMillis: Long, plannedMillis: Long? = null): Float {
    val span = (plannedMillis ?: LOTUS_OPEN_MILLIS).coerceAtLeast(1L)
    return (elapsedMillis.toFloat() / span.toFloat()).coerceIn(0f, 1f)
}

@Composable
fun LotusOnWater(
    elapsedMillis: Long,
    resting: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reduced = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val ink = HaoTheme.colors.ink
    val water = HaoTheme.colors.inkSoft
    var openness by remember { mutableFloatStateOf(lotusOpenness(elapsedMillis)) }
    var ripple by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(elapsedMillis) {
        val target = lotusOpenness(elapsedMillis)
        if (reduced) {
            openness = target
        } else {
            val start = openness
            val steps = 8
            repeat(steps) { step ->
                openness = start + (target - start) * ((step + 1) / steps.toFloat())
                delay(250)
            }
        }
    }
    LaunchedEffect(resting, reduced) {
        if (resting || reduced) return@LaunchedEffect
        while (true) {
            ripple = (ripple + 0.04f) % 1f
            delay(400)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(280.dp),
    ) {
        val cx = size.width / 2f
        val waterY = size.height * 0.62f
        val stroke = 1.15.dp.toPx()
        val fine = Stroke(width = stroke, cap = StrokeCap.Round)

        // Still water: a few quiet horizontal lines.
        for (i in 0 until 5) {
            val y = waterY + 10.dp.toPx() + i * 14.dp.toPx()
            val inset = (18 + i * 8).dp.toPx()
            drawLine(
                water.copy(alpha = 0.45f - i * 0.05f),
                Offset(inset, y),
                Offset(size.width - inset - (i % 2) * 24.dp.toPx(), y),
                strokeWidth = 0.8.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Ripples drift outward, slowly.
        for (ring in 0 until 4) {
            val phase = (ripple + ring * 0.22f) % 1f
            val rx = (28 + phase * 78).dp.toPx()
            val ry = rx * 0.22f
            drawOval(
                color = water.copy(alpha = (0.42f - phase * 0.32f).coerceAtLeast(0.06f)),
                topLeft = Offset(cx - rx, waterY - ry),
                size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
                style = fine,
            )
        }

        fun pad(x: Float, y: Float, w: Float) {
            drawOval(
                color = ink.copy(alpha = 0.55f),
                topLeft = Offset(x, y),
                size = androidx.compose.ui.geometry.Size(w, w * 0.28f),
                style = fine,
            )
        }
        pad(size.width * 0.12f, waterY + 28.dp.toPx(), 54.dp.toPx())
        pad(size.width * 0.62f, waterY + 46.dp.toPx(), 72.dp.toPx())
        pad(size.width * 0.38f, waterY + 78.dp.toPx(), 40.dp.toPx())

        val stemTop = waterY - 78.dp.toPx()
        drawLine(ink, Offset(cx, waterY), Offset(cx, stemTop + 18.dp.toPx()), strokeWidth = stroke, cap = StrokeCap.Round)

        val open = openness.coerceIn(0f, 1f)
        fun petal(angle: Float, length: Float, width: Float, lean: Float) {
            rotate(degrees = angle + lean, pivot = Offset(cx, stemTop + 16.dp.toPx())) {
                val path = Path()
                val base = Offset(cx, stemTop + 16.dp.toPx())
                val tip = Offset(cx, base.y - length)
                path.moveTo(base.x, base.y)
                path.cubicTo(
                    base.x - width, base.y - length * 0.35f,
                    tip.x - width * 0.45f, tip.y + length * 0.18f,
                    tip.x, tip.y,
                )
                path.cubicTo(
                    tip.x + width * 0.45f, tip.y + length * 0.18f,
                    base.x + width, base.y - length * 0.35f,
                    base.x, base.y,
                )
                drawPath(path, ink.copy(alpha = 0.88f), style = fine)
                // A touch of hatching along the petal.
                drawLine(
                    ink.copy(alpha = 0.28f),
                    Offset(cx - width * 0.15f, base.y - length * 0.35f),
                    Offset(cx + width * 0.05f, base.y - length * 0.62f),
                    strokeWidth = 0.7.dp.toPx(),
                )
            }
        }

        // Closed bud: petals stand close. Open: outer petals lean out.
        val outerLean = 18f + open * 46f
        val midLean = 10f + open * 28f
        petal(-outerLean, 62.dp.toPx(), 11.dp.toPx(), 0f)
        petal(outerLean, 62.dp.toPx(), 11.dp.toPx(), 0f)
        petal(-midLean, 74.dp.toPx(), 12.dp.toPx(), 0f)
        petal(midLean, 74.dp.toPx(), 12.dp.toPx(), 0f)
        petal(-4f - open * 8f, 82.dp.toPx(), 11.dp.toPx(), 0f)
        petal(4f + open * 8f, 82.dp.toPx(), 11.dp.toPx(), 0f)
        petal(0f, 88.dp.toPx() + open * 4.dp.toPx(), 10.dp.toPx(), 0f)

        // Lower petals rest nearer the water as the flower opens.
        petal(-28f - open * 22f, 36.dp.toPx(), 9.dp.toPx(), 8f)
        petal(28f + open * 22f, 36.dp.toPx(), 9.dp.toPx(), -8f)
    }
}
