package com.haoshield.ui.journal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haoshield.domain.encouragement.ReadingDirection
import com.haoshield.ui.theme.HaoTheme

/**
 * One quiet stroke for the reading that has already left the window: up, down, or level.
 * No scale, no numeral, and nothing to tap. Drawn in the theme's warm gold so the direction
 * reads as a mark on the paper rather than another line of caption.
 */
@Composable
fun DirectionStroke(direction: ReadingDirection, modifier: Modifier = Modifier) {
    val gold = HaoTheme.colors.gold
    val description = when (direction) {
        ReadingDirection.UP -> "Reading, lately more"
        ReadingDirection.DOWN -> "Reading, lately less"
        ReadingDirection.STEADY -> "Reading, about the same"
    }
    Canvas(
        modifier = modifier
            .size(width = 72.dp, height = 28.dp)
            .semantics { contentDescription = description },
    ) {
        val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
        val path = Path()
        val pad = 2.dp.toPx()
        val width = size.width
        val height = size.height
        when (direction) {
            ReadingDirection.UP -> {
                path.moveTo(pad, height - pad)
                path.quadraticTo(width * 0.45f, height * 0.7f, width - pad, pad)
            }
            ReadingDirection.DOWN -> {
                path.moveTo(pad, pad)
                path.quadraticTo(width * 0.5f, height * 0.4f, width - pad, height - pad)
            }
            ReadingDirection.STEADY -> {
                val mid = height / 2f
                path.moveTo(pad, mid)
                path.quadraticTo(width * 0.5f, mid - 1.dp.toPx(), width - pad, mid)
            }
        }
        drawPath(path = path, color = gold, style = stroke)
    }
}
