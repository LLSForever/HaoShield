package com.haoshield.ui.gong

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * An ensō: one brushed circle, left open where the brush lifts.
 *
 * Drawn rather than pictured so it stays a clean line at any size and follows the theme's ink.
 * The stroke is a bundle of fine strands that swell where the brush presses and thin to a dry,
 * split tail where it leaves the paper. [drawn] runs from 0 to 1 and draws that much of the
 * stroke, so a sitting can draw its own circle as it goes; [traceColor] lays the whole circle
 * faintly underneath, to show where it will close.
 */
@Composable
fun GongEnso(
    color: Color,
    modifier: Modifier = Modifier,
    drawn: Float = 1f,
    traceColor: Color? = null,
    showPlay: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val radius = min(size.width, size.height) / 2f * 0.86f
        val center = Offset(size.width / 2f, size.height / 2f)
        val weight = radius * 0.11f
        traceColor?.let { drawBrush(center, radius, weight, it, 1f) }
        if (drawn > 0f) drawBrush(center, radius, weight, color, drawn.coerceIn(0f, 1f))
        if (showPlay) drawPlay(center, radius * 0.34f, color, weight * 0.32f)
    }
}

/** Where the brush lands, a little left of the top, and how far round it travels. */
private const val START_DEGREES = -112f
private const val SWEEP_DEGREES = 334f
private const val STRANDS = 9
private const val STEPS = 140

private fun DrawScope.drawBrush(center: Offset, radius: Float, weight: Float, color: Color, drawn: Float) {
    for (strand in 0 until STRANDS) {
        // Each strand sits at its own place across the brush and runs out at its own point in the
        // tail, which is what splits the end of the stroke into dry hairs.
        val across = (strand - (STRANDS - 1) / 2f) / ((STRANDS - 1) / 2f) // -1..1
        val runsOut = 0.84f + 0.16f * hash(strand)
        val strandEnd = min(drawn, runsOut)
        if (strandEnd <= 0f) continue
        val steps = (STEPS * strandEnd).toInt().coerceAtLeast(2)
        val path = Path()
        for (i in 0..steps) {
            val t = strandEnd * i / steps
            val width = pressure(t) * weight
            val wobble = sin(t * 9.0 + strand).toFloat() * weight * 0.04f
            val r = radius + across * width / 2f + wobble
            val angle = (START_DEGREES + SWEEP_DEGREES * t) * PI.toFloat() / 180f
            val point = Offset(center.x + r * cos(angle), center.y + r * sin(angle))
            if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        // Outer hairs are fainter than the heart of the stroke.
        val alpha = (1f - 0.55f * across * across) * color.alpha
        drawPath(
            path = path,
            color = color.copy(alpha = alpha),
            style = Stroke(width = weight / STRANDS * 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** How hard the brush presses along the stroke: lands firm, swells, and lifts away thin. */
private fun pressure(t: Float): Float {
    val landing = (t / 0.06f).coerceAtMost(1f)
    val lifting = (1f - t).coerceAtLeast(0f).pow(0.45f)
    val swell = 0.78f + 0.22f * sin(t * PI.toFloat())
    return (0.35f + 0.65f * landing) * swell * (0.25f + 0.75f * lifting)
}

/** A small, slightly soft triangle in the middle: play, said quietly. */
private fun DrawScope.drawPlay(center: Offset, size: Float, color: Color, stroke: Float) {
    val path = Path().apply {
        moveTo(center.x - size * 0.42f, center.y - size * 0.62f)
        lineTo(center.x + size * 0.62f, center.y)
        lineTo(center.x - size * 0.42f, center.y + size * 0.62f)
        close()
    }
    drawPath(path, color.copy(alpha = color.alpha * 0.9f))
    drawPath(path, color, style = Stroke(width = stroke, join = StrokeJoin.Round))
}

private fun hash(n: Int): Float {
    val x = sin(n * 12.9898 + 78.233) * 43758.5453
    return (x - kotlin.math.floor(x)).toFloat()
}

