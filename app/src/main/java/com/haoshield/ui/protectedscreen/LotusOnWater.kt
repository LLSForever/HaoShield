package com.haoshield.ui.protectedscreen

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.haoshield.ui.theme.HaoTheme
import kotlin.math.abs
import kotlinx.coroutines.delay

/** A session with no planned length opens the lotus fully at one hour. */
const val LOTUS_OPEN_MILLIS = 60 * 60 * 1000L

/** The approved mockup is drawn at 18:24, partly open. */
private const val MOCKUP_OPENNESS = 18.4f / 60f

fun lotusOpenness(elapsedMillis: Long, plannedMillis: Long? = null): Float {
    val span = (plannedMillis ?: LOTUS_OPEN_MILLIS).coerceAtLeast(1L)
    return (elapsedMillis.toFloat() / span.toFloat()).coerceIn(0f, 1f)
}

private data class Petal(
    val closedAngle: Float,
    val midAngle: Float,
    val openAngle: Float,
    val closedLength: Float,
    val midLength: Float,
    val openLength: Float,
    val width: Float,
)

// Degrees from upright. The middle pose is the mockup at 18:24; the last pose is fully open.
private val PETALS = listOf(
    Petal(-14f, -70f, -92f, 0.34f, 0.36f, 0.34f, 0.22f),
    Petal(-8f, -48f, -68f, 0.52f, 0.58f, 0.54f, 0.20f),
    Petal(-4f, -28f, -42f, 0.70f, 0.78f, 0.74f, 0.185f),
    Petal(-2f, -13f, -20f, 0.86f, 0.93f, 0.90f, 0.17f),
    Petal(0f, 0f, 0f, 1.00f, 1.00f, 0.96f, 0.155f),
    Petal(2f, 13f, 20f, 0.86f, 0.93f, 0.90f, 0.17f),
    Petal(4f, 28f, 42f, 0.70f, 0.78f, 0.74f, 0.185f),
    Petal(8f, 48f, 68f, 0.52f, 0.58f, 0.54f, 0.20f),
    Petal(14f, 70f, 92f, 0.34f, 0.36f, 0.34f, 0.22f),
)

@Composable
fun LotusOnWater(
    elapsedMillis: Long,
    resting: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reduced = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
    val ink = HaoTheme.colors.ink
    val water = HaoTheme.colors.inkSoft
    val elapsed = rememberUpdatedState(elapsedMillis)
    var openness by remember { mutableFloatStateOf(lotusOpenness(elapsedMillis)) }
    var ripple by remember { mutableFloatStateOf(0.2f) }

    LaunchedEffect(reduced, resting) {
        if (reduced) {
            while (true) {
                openness = lotusOpenness(elapsed.value)
                delay(2_000)
            }
        }
        while (true) {
            val target = lotusOpenness(elapsed.value)
            if (!resting) {
                openness += (target - openness) * 0.12f
                if (abs(target - openness) < 0.002f) openness = target
            }
            delay(if (resting) 2_000 else 400)
        }
    }
    LaunchedEffect(resting, reduced) {
        if (resting || reduced) return@LaunchedEffect
        while (true) {
            ripple = (ripple + 0.05f) % 1f
            delay(500)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        drawLotusOnWater(openness = openness, ripple = ripple, ink = ink, water = water)
    }
}

private fun DrawScope.drawLotusOnWater(
    openness: Float,
    ripple: Float,
    ink: Color,
    water: Color,
) {
    val open = openness.coerceIn(0f, 1f)
    val cx = size.width / 2f
    val waterY = size.height * 0.62f
    val flower = size.height * 0.40f
    val line = 1.15.dp.toPx()
    val hair = 0.7.dp.toPx()
    val stroke = Stroke(width = line, cap = StrokeCap.Round)

    drawWaterLines(waterY, water, hair)
    drawRipples(cx, waterY, ripple, water, stroke)
    drawLilyPads(waterY, ink, stroke, hair)

    val heartY = waterY - flower * (0.30f + open * 0.03f)
    drawLine(
        color = ink.copy(alpha = 0.9f),
        start = Offset(cx, waterY),
        end = Offset(cx, heartY + 2.dp.toPx()),
        strokeWidth = line,
        cap = StrokeCap.Round,
    )

    val heart = Offset(cx, heartY)
    // Outer petals first, so the inner petals sit in front of them.
    PETALS.indices.sortedByDescending { abs(it - 4) }.forEach { index ->
        val petal = PETALS[index]
        val (angle, lengthFactor) = petalPose(petal, open)
        drawPetal(
            heart = heart,
            angle = angle,
            length = flower * lengthFactor,
            width = flower * petal.width * (0.42f + open * 0.58f),
            ink = ink,
            strokeWidth = line,
            hair = hair,
        )
    }
}

private fun petalPose(petal: Petal, open: Float): Pair<Float, Float> {
    return if (open <= MOCKUP_OPENNESS) {
        val t = if (MOCKUP_OPENNESS == 0f) 1f else open / MOCKUP_OPENNESS
        lerp(petal.closedAngle, petal.midAngle, t) to lerp(petal.closedLength, petal.midLength, t)
    } else {
        val t = (open - MOCKUP_OPENNESS) / (1f - MOCKUP_OPENNESS)
        lerp(petal.midAngle, petal.openAngle, t) to lerp(petal.midLength, petal.openLength, t)
    }
}

private fun lerp(start: Float, end: Float, t: Float): Float = start + (end - start) * t

private fun DrawScope.drawWaterLines(waterY: Float, water: Color, hair: Float) {
    val rows = listOf(
        Triple(0.015f, 0.00f, 1.00f),
        Triple(0.07f, 0.04f, 0.38f),
        Triple(0.07f, 0.58f, 0.98f),
        Triple(0.14f, 0.00f, 0.28f),
        Triple(0.14f, 0.46f, 0.70f),
        Triple(0.22f, 0.16f, 0.42f),
        Triple(0.22f, 0.64f, 1.00f),
        Triple(0.31f, 0.06f, 0.24f),
        Triple(0.31f, 0.74f, 0.96f),
    )
    rows.forEachIndexed { index, (drop, start, end) ->
        val y = waterY + size.height * drop
        drawLine(
            color = water.copy(alpha = 0.62f - index * 0.03f),
            start = Offset(size.width * start, y),
            end = Offset(size.width * end, y),
            strokeWidth = hair,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawRipples(
    cx: Float,
    waterY: Float,
    ripple: Float,
    water: Color,
    stroke: Stroke,
) {
    for (ring in 0 until 4) {
        val phase = (ripple + ring * 0.23f) % 1f
        val rx = size.width * (0.07f + phase * 0.32f)
        val ry = rx * 0.17f
        drawOval(
            color = water.copy(alpha = (0.48f - phase * 0.34f).coerceAtLeast(0.08f)),
            topLeft = Offset(cx - rx, waterY - ry),
            size = Size(rx * 2f, ry * 2f),
            style = stroke,
        )
    }
}

private fun DrawScope.drawLilyPads(
    waterY: Float,
    ink: Color,
    stroke: Stroke,
    hair: Float,
) {
    fun pad(x: Float, y: Float, w: Float, h: Float) {
        drawOval(
            color = ink.copy(alpha = 0.62f),
            topLeft = Offset(x, y),
            size = Size(w, h),
            style = stroke,
        )
        drawLine(
            color = ink.copy(alpha = 0.32f),
            start = Offset(x + w * 0.24f, y + h * 0.52f),
            end = Offset(x + w * 0.70f, y + h * 0.46f),
            strokeWidth = hair,
            cap = StrokeCap.Round,
        )
    }
    pad(size.width * 0.10f, waterY + size.height * 0.10f, size.width * 0.18f, size.height * 0.040f)
    pad(size.width * 0.63f, waterY + size.height * 0.18f, size.width * 0.22f, size.height * 0.046f)
    pad(size.width * 0.35f, waterY + size.height * 0.30f, size.width * 0.14f, size.height * 0.034f)
}

private fun DrawScope.drawPetal(
    heart: Offset,
    angle: Float,
    length: Float,
    width: Float,
    ink: Color,
    strokeWidth: Float,
    hair: Float,
) {
    rotate(degrees = angle, pivot = heart) {
        val path = Path().apply {
            moveTo(heart.x, heart.y)
            cubicTo(
                heart.x - width * 0.15f,
                heart.y - length * 0.18f,
                heart.x - width,
                heart.y - length * 0.42f,
                heart.x - width * 0.55f,
                heart.y - length * 0.78f,
            )
            cubicTo(
                heart.x - width * 0.28f,
                heart.y - length * 0.96f,
                heart.x - width * 0.08f,
                heart.y - length * 1.01f,
                heart.x,
                heart.y - length,
            )
            cubicTo(
                heart.x + width * 0.08f,
                heart.y - length * 1.01f,
                heart.x + width * 0.28f,
                heart.y - length * 0.96f,
                heart.x + width * 0.55f,
                heart.y - length * 0.78f,
            )
            cubicTo(
                heart.x + width,
                heart.y - length * 0.42f,
                heart.x + width * 0.15f,
                heart.y - length * 0.18f,
                heart.x,
                heart.y,
            )
        }
        drawPath(path, ink.copy(alpha = 0.92f), style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
        drawLine(
            color = ink.copy(alpha = 0.30f),
            start = Offset(heart.x, heart.y - length * 0.20f),
            end = Offset(heart.x, heart.y - length * 0.70f),
            strokeWidth = hair,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = ink.copy(alpha = 0.18f),
            start = Offset(heart.x - width * 0.16f, heart.y - length * 0.40f),
            end = Offset(heart.x + width * 0.04f, heart.y - length * 0.58f),
            strokeWidth = hair,
            cap = StrokeCap.Round,
        )
    }
}
