package com.haoshield.ui.reader

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.haoshield.domain.reader.ReaderLanguage
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Tap to toggle the menu, or press and hold to lock it. Movement past the touch slop is left
 * for the list to scroll, and a child that takes the press — Previous, Next — is left alone.
 */
fun Modifier.readerMenuGestures(
    onTap: () -> Unit,
    onHoldProgress: (progress: Float, position: Offset) -> Unit,
    onHoldFinished: () -> Unit,
    onHoldCompleted: () -> Unit,
): Modifier = pointerInput(Unit) {
    val holdMs = ReaderMenuChrome.HOLD_MS
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        val origin = down.position
        val startedAt = down.uptimeMillis
        var outcome = ReaderPointerOutcome.CANCEL

        try {
            while (true) {
                val elapsed = SystemClock.uptimeMillis() - startedAt
                if (elapsed >= holdMs) {
                    outcome = ReaderPointerOutcome.HOLD
                    onHoldCompleted()
                    waitForUpOrCancellation()
                    break
                }
                val slice = (holdMs - elapsed).coerceAtMost(16L).coerceAtLeast(1L)
                val event = withTimeoutOrNull(slice) {
                    awaitPointerEvent(PointerEventPass.Main)
                }
                val progress = readerHoldProgress(SystemClock.uptimeMillis() - startedAt, holdMs)
                if (progress >= ReaderMenuChrome.HOLD_REVEAL) {
                    onHoldProgress(progress, origin)
                }
                if (event == null) continue
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null) break
                val moved = (change.position - origin).getDistance() > slop
                val consumed = change.isConsumed && (change.positionChanged() || moved)
                if (moved || consumed) break
                if (change.changedToUp() || !change.pressed) {
                    outcome = classifyReaderPointer(
                        durationMs = change.uptimeMillis - startedAt,
                        movedBeyondSlop = false,
                        consumedByChild = false,
                        released = true,
                        holdMs = holdMs,
                    )
                    break
                }
            }
            if (outcome == ReaderPointerOutcome.TAP) onTap()
        } finally {
            onHoldFinished()
        }
    }
}

/**
 * The quiet marks of the lock: a ring that fills around a still finger, a faint padlock in the
 * top-right while locked, and a brief line beside it that says the menu has locked or opened.
 * The Reader hides the status bar, and the camera sits in the centre, so these marks can live
 * in the top-right corner band.
 */
@Composable
fun ReaderMenuLockOverlay(
    locked: Boolean,
    holdProgress: Float,
    holdPosition: Offset?,
    cue: String?,
    modifier: Modifier = Modifier,
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val ringRadius = with(density) { HOLD_RING_RADIUS.toPx() }
    val track = HaoTheme.colors.stone
    val seal = HaoTheme.colors.seal
    val inkSoft = HaoTheme.colors.inkSoft
    val lockInk = inkSoft.copy(alpha = LOCK_MARK_ALPHA)
    val drawnProgress by animateFloatAsState(
        targetValue = if (holdProgress >= ReaderMenuChrome.HOLD_REVEAL) holdProgress else 0f,
        animationSpec = tween(durationMillis = HOLD_RING_SMOOTH_MS, easing = LinearEasing),
        label = "readerHoldRing",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it },
    ) {
        if (drawnProgress > 0f && holdPosition != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxX = (canvasSize.width - ringRadius).coerceAtLeast(ringRadius)
                val maxY = (canvasSize.height - ringRadius).coerceAtLeast(ringRadius)
                val center = Offset(
                    x = holdPosition.x.coerceIn(ringRadius, maxX),
                    y = holdPosition.y.coerceIn(ringRadius, maxY),
                )
                drawCircle(
                    color = track,
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = HOLD_RING_STROKE.toPx()),
                )
                drawArc(
                    color = seal,
                    startAngle = -90f,
                    sweepAngle = 360f * drawnProgress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                    size = Size(ringRadius * 2f, ringRadius * 2f),
                    style = Stroke(width = HOLD_RING_STROKE.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = LOCK_CORNER_TOP, end = LOCK_CORNER_END),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(
                visible = cue != null,
                enter = fadeIn(tween(HaoMotion.QUICK)),
                exit = fadeOut(tween(HaoMotion.QUICK)),
            ) {
                Text(
                    text = cue.orEmpty(),
                    style = HaoTheme.type.caption,
                    color = inkSoft,
                    modifier = Modifier.padding(end = HaoTheme.spacing.sm),
                )
            }
            if (locked) {
                Canvas(
                    modifier = Modifier
                        .size(width = LOCK_MARK_WIDTH, height = LOCK_MARK_HEIGHT)
                        .semantics { contentDescription = "Menu locked" },
                ) {
                    drawPadlock(lockInk)
                }
            }
        }
    }
}

/**
 * A small line padlock: shackle above, body below, drawn in the page's quiet ink.
 * Every stroke is inset by half its width so the shackle crown and the body stay inside the canvas.
 */
private fun DrawScope.drawPadlock(color: Color) {
    val stroke = LOCK_MARK_STROKE.toPx()
    val inset = stroke / 2f + 1f
    val bodyTop = size.height * 0.46f
    val shackleWidth = size.width * 0.50f
    val shackleLeft = (size.width - shackleWidth) / 2f
    // The drawn half is the crown: its ends sit on the body's top edge.
    val shackleHeight = ((bodyTop - inset) * 2f).coerceAtLeast(stroke * 2f)
    drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = -180f,
        useCenter = false,
        topLeft = Offset(shackleLeft, inset),
        size = Size(shackleWidth, shackleHeight),
        style = Stroke(width = stroke, cap = StrokeCap.Round),
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, bodyTop),
        size = Size(size.width - inset * 2f, size.height - bodyTop - inset),
        cornerRadius = CornerRadius(stroke * 1.6f, stroke * 1.6f),
        style = Stroke(width = stroke),
    )
}

fun readerMenuLockCue(locked: Boolean, language: ReaderLanguage): String = when (language) {
    ReaderLanguage.ENGLISH -> if (locked) "Menu locked" else "Menu unlocked"
    ReaderLanguage.CHINESE_SIMPLIFIED -> if (locked) "菜单已锁定" else "菜单已解锁"
}

fun readerMenuLockActionLabel(locked: Boolean, language: ReaderLanguage): String = when (language) {
    ReaderLanguage.ENGLISH -> if (locked) "Unlock menu" else "Lock menu"
    ReaderLanguage.CHINESE_SIMPLIFIED -> if (locked) "解锁菜单" else "锁定菜单"
}

fun readerMenuLockHint(locked: Boolean, language: ReaderLanguage): String = when (language) {
    ReaderLanguage.ENGLISH ->
        if (locked) "Hold the page to unlock the menu." else "Hold the page to lock the menu."
    ReaderLanguage.CHINESE_SIMPLIFIED ->
        if (locked) "按住页面即可解锁菜单。" else "按住页面即可锁定菜单。"
}

@Composable
fun rememberReaderMenuLockHaptic(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) {
        { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    }
}

@Composable
fun ReaderMenuLockCueEffect(cue: String?, onClear: () -> Unit) {
    LaunchedEffect(cue) {
        if (cue == null) return@LaunchedEffect
        delay(CUE_MS)
        onClear()
    }
}

/** Wide enough that the sweep sits around a fingertip, not under it. */
private val HOLD_RING_RADIUS = 40.dp
private val HOLD_RING_STROKE = 2.dp
private const val HOLD_RING_SMOOTH_MS = 80
private val LOCK_MARK_WIDTH = 14.dp
private val LOCK_MARK_HEIGHT = 16.dp
private val LOCK_MARK_STROKE = 1.2.dp
private val LOCK_CORNER_TOP = 12.dp
private val LOCK_CORNER_END = 18.dp
private const val LOCK_MARK_ALPHA = 0.38f
private const val CUE_MS = 1_600L
