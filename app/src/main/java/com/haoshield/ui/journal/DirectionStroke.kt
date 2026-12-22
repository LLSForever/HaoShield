package com.haoshield.ui.journal

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haoshield.domain.encouragement.ReadingDirection
import com.haoshield.domain.model.DayGraphFocus
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme

/**
 * The always-visible reading stroke on Reflections. Up, down, or a calm baseline when history is
 * still thin. A warm gold mark slides along the ink to the day currently in focus.
 */
@Composable
fun DirectionStroke(
    direction: ReadingDirection?,
    dayCount: Int,
    focusedIndex: Int,
    modifier: Modifier = Modifier,
) {
    val gold = HaoTheme.colors.gold
    val seal = HaoTheme.colors.seal
    val resolved = direction ?: ReadingDirection.STEADY
    val description = when (resolved) {
        ReadingDirection.UP -> "Reading, lately more"
        ReadingDirection.DOWN -> "Reading, lately less"
        ReadingDirection.STEADY -> "Reading, about the same"
    }
    val target = DayGraphFocus.markerFraction(focusedIndex, dayCount.coerceAtLeast(1))
    val marker by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(HaoMotion.STANDARD),
        label = "dayMarker",
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .semantics { contentDescription = description },
    ) {
        val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
        val path = Path()
        val pad = 4.dp.toPx()
        val width = size.width
        val height = size.height
        when (resolved) {
            ReadingDirection.UP -> {
                path.moveTo(pad, height - pad)
                path.quadraticTo(width * 0.45f, height * 0.72f, width - pad, pad)
            }
            ReadingDirection.DOWN -> {
                path.moveTo(pad, pad)
                path.quadraticTo(width * 0.5f, height * 0.38f, width - pad, height - pad)
            }
            ReadingDirection.STEADY -> {
                val mid = height / 2f
                path.moveTo(pad, mid)
                path.quadraticTo(width * 0.5f, mid - 1.5.dp.toPx(), width - pad, mid)
            }
        }
        drawPath(path = path, color = gold, style = stroke)

        val x = pad + (width - 2 * pad) * marker
        val y = strokeY(resolved, marker, height, pad)
        drawCircle(color = seal, radius = 3.5.dp.toPx(), center = Offset(x, y))
    }
}

private fun strokeY(
    direction: ReadingDirection,
    t: Float,
    height: Float,
    pad: Float,
): Float {
    val clamped = t.coerceIn(0f, 1f)
    return when (direction) {
        ReadingDirection.UP -> (height - pad) + ((pad) - (height - pad)) * clamped
        ReadingDirection.DOWN -> pad + ((height - pad) - pad) * clamped
        ReadingDirection.STEADY -> height / 2f
    }
}
