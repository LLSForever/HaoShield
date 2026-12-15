package com.haoshield.ui.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoshield.domain.reader.ReaderLanguage
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * The way on to the next chapter: the page's bottom-right corner, lifted as if a thumb had
 * caught it, at the foot of the screen.
 *
 * It is drawn the way the rest of the app's art is: one fine line in the quiet ink, flat paper
 * and no shading. The corner runs off the right and bottom edges of the screen, and the turned
 * flap shows the next sheet beneath it in stone.
 *
 * Its label is set the way old books set a catchword, the first words of the next page printed
 * at the foot of this one: right-aligned, just before the turn. A small caption ("Next", or
 * 下一章 for Chinese books) sits above the next chapter's title, which is in the reader's own
 * bold serif, as the site sets its titles.
 *
 * The whole area is the button, so the right thumb finds it without looking. Pressing lifts the
 * corner a little; letting go lifts it further, and then the next chapter opens.
 *
 * Expects to be as wide as the screen, with its right and bottom edges on the screen's edges.
 * [textStart] is where the page's text margin falls inside it.
 */
@Composable
fun PageTurn(
    nextTitle: String,
    language: ReaderLanguage,
    titleStyle: TextStyle,
    textStart: Dp,
    onTurn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val caption = nextCaption(language)
    val colors = HaoTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    var turning by remember { mutableStateOf(false) }

    LaunchedEffect(pressed) {
        if (!turning) lift.animateTo(if (pressed) PRESSED_LIFT else 1f, tween(HaoMotion.QUICK))
    }

    // Keep the title to the reader's size, but never so large that it crowds the turn.
    val title = if (titleStyle.fontSize.isSp && titleStyle.fontSize.value > MAX_TITLE_SP) {
        val ratio = MAX_TITLE_SP / titleStyle.fontSize.value
        titleStyle.copy(
            fontSize = MAX_TITLE_SP.sp,
            lineHeight = if (titleStyle.lineHeight.isSp) (titleStyle.lineHeight.value * ratio).sp else titleStyle.lineHeight,
        )
    } else {
        titleStyle
    }

    Layout(
        modifier = modifier.clickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
            onClickLabel = "$caption: $nextTitle",
        ) {
            if (turning) return@clickable
            turning = true
            scope.launch {
                lift.animateTo(TURNED_LIFT, tween(HaoMotion.QUICK))
                onTurn()
                lift.snapTo(1f)
                turning = false
            }
        },
        content = {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawTurnedCorner(
                    lift = lift.value,
                    line = colors.inkSoft,
                    faintLine = colors.inkFaint,
                    flap = colors.paperRaised,
                    beneath = colors.stone,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = caption,
                    style = HaoTheme.type.caption,
                    color = colors.inkSoft,
                    textAlign = TextAlign.End,
                )
                Text(
                    text = nextTitle,
                    style = title.copy(textAlign = TextAlign.End),
                    color = colors.ink,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val start = textStart.roundToPx()
        val gap = TEXT_GAP.roundToPx()
        val resting = cornerGeometry(width.toFloat(), 0f, 1f)
        // The label ends a little before the flap's tip, where the eye lands on its way to it.
        val textRight = (resting.tip.x - gap).roundToInt().coerceAtLeast(start + 1)
        val textWidth = textRight - start
        val label = measurables[1].measure(Constraints(maxWidth = textWidth))
        // The label's middle sits just under the tip; the drawing grows taller if the label needs it.
        val belowTip = width * LABEL_BELOW_TIP
        val tipFromFoot = -resting.tip.y // resting geometry is built with its foot at y = 0
        val labelMiddleFromFoot = tipFromFoot - belowTip
        val height = max(
            (width * HEIGHT_SHARE).roundToInt(),
            (labelMiddleFromFoot + label.height / 2f + TOP_AIR.toPx()).roundToInt(),
        )
        val canvas = measurables[0].measure(Constraints.fixed(width, height))
        layout(width, height) {
            canvas.place(0, 0)
            val labelTop = (height - labelMiddleFromFoot - label.height / 2f).roundToInt()
            label.place(textRight - label.width, labelTop)
        }
    }
}

private fun nextCaption(language: ReaderLanguage): String = when (language) {
    ReaderLanguage.ENGLISH -> "Next"
    ReaderLanguage.CHINESE_SIMPLIFIED -> "下一章"
}

/** Where the fold sits for a page [width] wide, with the page's corner at (width, foot). */
internal data class CornerGeometry(
    /** On the bottom edge, where the fold starts. */
    val onFoot: Offset,
    /** On the right edge, where the fold ends. */
    val onSide: Offset,
    /** The page's own corner, now hidden under the flap. */
    val corner: Offset,
    /** Where the folded corner lands on the page. */
    val tip: Offset,
)

/**
 * The fold runs from a point on the bottom edge to a point on the right edge; the flap is the
 * corner reflected across that line. [lift] above 1 folds more of the corner over.
 */
internal fun cornerGeometry(width: Float, foot: Float, lift: Float): CornerGeometry {
    val along = width * FOLD_ALONG_FOOT * lift
    val up = width * FOLD_UP_SIDE * lift
    val corner = Offset(width, foot)
    val a = Offset(width - along, foot)
    val b = Offset(width, foot - up)
    val d = b - a
    val t = ((corner - a).x * d.x + (corner - a).y * d.y) / (d.x * d.x + d.y * d.y)
    val onLine = a + d * t
    val tip = onLine * 2f - corner
    return CornerGeometry(onFoot = a, onSide = b, corner = corner, tip = tip)
}

private fun DrawScope.drawTurnedCorner(
    lift: Float,
    line: Color,
    faintLine: Color,
    flap: Color,
    beneath: Color,
) {
    val g = cornerGeometry(size.width, size.height, lift)
    val a = g.onFoot
    val b = g.onSide
    val tip = g.tip
    val foldLength = hypot(b.x - a.x, b.y - a.y)
    // A unit vector across the fold, pointing at the hidden corner: the paper rolls that way.
    val towardCorner = (g.corner - (a + b) / 2f).let { it / it.getDistance() }
    val foldBow = (a + b) / 2f + towardCorner * (foldLength * FOLD_BOW)

    // The next sheet, showing where the corner has lifted away.
    val uncovered = Path().apply {
        moveTo(a.x, a.y)
        lineTo(g.corner.x, g.corner.y)
        lineTo(b.x, b.y)
        quadraticTo(foldBow.x, foldBow.y, a.x, a.y)
        close()
    }
    drawPath(uncovered, beneath)

    // The flap: two edges that ease into a softened tip, and the rolled fold.
    val tipToA = tip - a
    val tipToB = tip - b
    val awayA = Offset(tipToA.y, -tipToA.x).let { it / it.getDistance() }
    val awayB = Offset(-tipToB.y, tipToB.x).let { it / it.getDistance() }
    val edgeA = (a + tip) / 2f + awayA * (tipToA.getDistance() * EDGE_BOW)
    val edgeB = (b + tip) / 2f + awayB * (tipToB.getDistance() * EDGE_BOW)
    val flapPath = Path().apply {
        moveTo(a.x, a.y)
        quadraticTo(edgeA.x, edgeA.y, tip.x, tip.y)
        quadraticTo(edgeB.x, edgeB.y, b.x, b.y)
        quadraticTo(foldBow.x, foldBow.y, a.x, a.y)
        close()
    }
    drawPath(flapPath, flap)
    drawPath(
        flapPath,
        line,
        style = Stroke(width = LINE.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // One faint stroke inside the fold, so the paper reads as rolled rather than creased.
    val inset = (tip - (a + b) / 2f) * CURL_INSET
    val curlStart = a + (b - a) * 0.22f + inset
    val curlEnd = a + (b - a) * 0.78f + inset
    val curlBow = foldBow + inset
    drawPath(
        Path().apply {
            moveTo(curlStart.x, curlStart.y)
            quadraticTo(curlBow.x, curlBow.y, curlEnd.x, curlEnd.y)
        },
        faintLine,
        style = Stroke(width = FAINT_LINE.toPx(), cap = StrokeCap.Round),
    )
}

/** How far along the bottom edge the fold starts, as a share of the width. */
private const val FOLD_ALONG_FOOT = 0.50f

/** How far up the right edge the fold ends, as a share of the width. */
private const val FOLD_UP_SIDE = 0.33f

/** The drawing's height as a share of its width: about a quarter of a phone's screen. */
private const val HEIGHT_SHARE = 0.56f

/** How far below the flap's tip the label's middle sits, as a share of the width. */
private const val LABEL_BELOW_TIP = 0.06f

private const val FOLD_BOW = 0.06f
private const val EDGE_BOW = 0.035f
private const val CURL_INSET = 0.12f

private const val PRESSED_LIFT = 1.06f
private const val TURNED_LIFT = 1.18f

private const val MAX_TITLE_SP = 24f

private val LINE = 1.dp
private val FAINT_LINE = 0.8.dp
private val TEXT_GAP = 20.dp
private val TOP_AIR = 16.dp
