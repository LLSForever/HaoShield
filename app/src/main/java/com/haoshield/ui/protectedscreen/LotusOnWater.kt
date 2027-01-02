package com.haoshield.ui.protectedscreen

import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.haoshield.R
import com.haoshield.ui.theme.HaoTheme
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** One flower frame for each half minute. Frame 120 is full bloom, and it stays there. */
const val LOTUS_LAST_FRAME = 120

fun lotusFrameIndex(elapsedMillis: Long): Int {
    val halfMinutes = elapsedMillis.coerceAtLeast(0L) / 30_000L
    return halfMinutes.toInt().coerceIn(0, LOTUS_LAST_FRAME)
}

private const val ART_ASPECT = 707f / 720f
private const val CROSSFADE_MS = 1_500

/** Water line on the 707 px canvas, and the lowest ripple line just under it. */
private const val WATER_LINE = 400f / 707f
private const val RIPPLE_BOTTOM = 516f / 707f

/** Where the old mud sat, as a fraction of the canvas. The water line moves down to here. */
private const val OLD_MUD_CENTRE = 650.5f / 707f
private const val OLD_ART_TOP = 1000f / 2400f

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
    val paper = HaoTheme.colors.paper
    val target = lotusFrameIndex(elapsedMillis)
    var shown by remember { mutableIntStateOf(target) }
    var incoming by remember { mutableIntStateOf(target) }
    var blend by remember { mutableFloatStateOf(1f) }
    var water by remember { mutableStateOf<ImageBitmap?>(null) }
    var leaves by remember { mutableStateOf<ImageBitmap?>(null) }
    var currentFlower by remember { mutableStateOf<ImageBitmap?>(null) }
    var nextFlower by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.Default) {
            listOf(
                R.drawable.lotus_water,
                R.drawable.lotus_leaves,
            ).map { decode(context, it) }
        }
        water = loaded[0]
        leaves = loaded[1]
    }

    LaunchedEffect(target, reduced, resting) {
        if (target == shown && blend >= 1f) {
            incoming = target
            return@LaunchedEffect
        }
        // A jump of more than one frame, or a resting screen, snaps. Only neighbours crossfade.
        if (reduced || resting || target != shown + 1) {
            shown = target
            incoming = target
            blend = 1f
            return@LaunchedEffect
        }
        incoming = target
        blend = 0f
        val start = System.nanoTime()
        while (blend < 1f) {
            blend = ((System.nanoTime() - start) / 1_000_000f / CROSSFADE_MS).coerceIn(0f, 1f)
            delay(32)
        }
        shown = target
        blend = 1f
    }

    LaunchedEffect(shown, incoming) {
        val ahead = if (incoming != shown) incoming else (shown + 1).coerceAtMost(LOTUS_LAST_FRAME)
        val pair = withContext(Dispatchers.Default) {
            decode(context, LOTUS_FLOWER_FRAMES[shown]) to
                decode(context, LOTUS_FLOWER_FRAMES[ahead])
        }
        currentFlower = pair.first
        nextFlower = pair.second
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val naturalHeight = size.width * ART_ASPECT
        val hintReserve = 112.dp.toPx()
        // Shift down so the water line sits where the mud used to be centred, then lift
        // just enough that the ripples stay clear of the intention hint.
        val oldTop = size.height * OLD_ART_TOP
        val shiftedTop = oldTop + naturalHeight * (OLD_MUD_CENTRE - WATER_LINE)
        val rippleBottomLimit = size.height - hintReserve
        val artHeight = min(naturalHeight, (rippleBottomLimit / RIPPLE_BOTTOM).coerceAtLeast(1f))
        val top = min(shiftedTop, rippleBottomLimit - artHeight * RIPPLE_BOTTOM).coerceAtLeast(0f)
        val artWidth = artHeight / ART_ASPECT
        val left = (size.width - artWidth) / 2f
        val dstOffset = IntOffset(left.roundToInt(), top.roundToInt())
        val dstSize = IntSize(artWidth.roundToInt(), artHeight.roundToInt())
        val tint = ColorFilter.tint(ink, BlendMode.SrcIn)
        val waterY = top + artHeight * WATER_LINE
        val rippleY = top + artHeight * RIPPLE_BOTTOM

        fun layer(image: ImageBitmap?, alpha: Float = 1f) {
            if (image == null || alpha <= 0f) return
            drawImage(
                image = image,
                dstOffset = dstOffset,
                dstSize = dstSize,
                alpha = alpha,
                colorFilter = tint,
            )
        }

        clipRect(left, top, left + artWidth, rippleY) {
            layer(water)
        }
        // Stalks stop at the water. The small floating leaf sits on the surface below it.
        clipRect(left, top, left + artWidth, waterY + artHeight * (4f / 707f)) {
            layer(leaves)
            if (blend < 1f) {
                layer(currentFlower, 1f - blend)
                layer(nextFlower, blend)
            } else {
                layer(currentFlower)
            }
        }
        clipRect(
            left + artWidth * (130f / 720f),
            waterY,
            left + artWidth * (310f / 720f),
            rippleY,
        ) {
            layer(leaves)
        }
        fadeIntoPaper(paper, left, top, artWidth, rippleY - top)
    }
}

private fun decode(context: android.content.Context, id: Int): ImageBitmap {
    val options = BitmapFactory.Options().apply {
        inScaled = false
        inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
    }
    return BitmapFactory.decodeResource(context.resources, id, options).asImageBitmap()
}

/** Soften the top and bottom of the drawing so it meets the paper without a seam. */
private fun DrawScope.fadeIntoPaper(
    paper: Color,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
) {
    drawRect(
        brush = Brush.verticalGradient(
            0f to paper,
            0.05f to Color.Transparent,
            0.94f to Color.Transparent,
            1f to paper,
            startY = top,
            endY = top + height,
        ),
        topLeft = Offset(left, top),
        size = Size(width, height),
    )
}
