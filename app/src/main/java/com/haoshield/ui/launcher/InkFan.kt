package com.haoshield.ui.launcher

import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoshield.data.launcher.InkIconCache
import com.haoshield.data.launcher.stoneFill
import com.haoshield.domain.launcher.FanGeometry
import com.haoshield.domain.launcher.FanPanelLabel
import com.haoshield.domain.launcher.PebblePlacement
import com.haoshield.ui.theme.LocalHaoIsDark
import com.haoshield.ui.theme.NotoSerif
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun InkFan(
    favourites: List<LauncherApp>,
    icons: InkIconCache,
    onTap: () -> Unit,
    onOpen: (LauncherApp) -> Unit,
    onReadout: (FanSkyReadout) -> Unit = {},
) {
    val night = LocalHaoIsDark.current
    val density = LocalDensity.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    val reduced = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val panels = favourites.take(FanGeometry.MAX_PANELS)
    val widths = remember(panels.size) {
        List(panels.size) { Animatable(0f) }
    }
    var open by remember { mutableStateOf(false) }
    var selected by remember { mutableIntStateOf(-1) }
    var shown by remember { mutableIntStateOf(-1) }
    var previous by remember { mutableIntStateOf(-1) }
    var iconAlpha by remember { mutableFloatStateOf(0f) }
    var fadeFrom by remember { mutableFloatStateOf(0f) }
    var bitmaps by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    val lift = remember { Animatable(0f) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val navBottom = WindowInsets.navigationBars.getBottom(density).toFloat()
        val place = PebblePlacement.place(
            widthPx = constraints.maxWidth.toFloat(),
            heightPx = constraints.maxHeight.toFloat(),
            density = density.density,
            navigationBarBottomPx = navBottom,
        ) ?: return@BoxWithConstraints
        val scale = place.scale
        val pivotX = place.pivotX
        val pivotY = place.pivotY
        val stoneR = place.stoneRadius
        val sizePx = with(density) { (48f * scale).dp.toPx() }.toInt().coerceAtLeast(48)

        // Coming back to Home folds the fan at once, so a launch or a cancel cannot leave it
        // half open, and the resting stone is what the next show draws.
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            open = false
            selected = -1
            shown = -1
            previous = -1
            iconAlpha = 0f
            fadeFrom = 0f
            scope.launch { widths.forEach { it.snapTo(0f) } }
        }

        LaunchedEffect(panels.map { it.app.key }, night, sizePx) {
            icons.prepare(panels.map { it.app }, night, sizePx)
            bitmaps = panels.associate { it.app.key to icons.cached(it.app, night, sizePx) }
                .filterValues { it != null }
                .mapValues { it.value!! }
        }

        LaunchedEffect(open, selected, shown, iconAlpha, fadeFrom, bitmaps) {
            val current = panels.getOrNull(shown)
            val prior = panels.getOrNull(previous)
            onReadout(
                FanSkyReadout(
                    fanOpen = open || widths.any { it.value > 0.02f },
                    label = current?.app?.label,
                    icon = current?.app?.key?.let { bitmaps[it] },
                    alpha = if (current != null) iconAlpha else 0f,
                    previousLabel = prior?.app?.label,
                    previousIcon = prior?.app?.key?.let { bitmaps[it] },
                    previousAlpha = fadeFrom,
                ),
            )
        }

        LaunchedEffect(selected, reduced) {
            val target = if (selected >= 0) 1f else 0f
            if (reduced) lift.snapTo(target) else lift.animateTo(target, tween(120))
        }

        LaunchedEffect(selected) {
            if (selected >= 0) {
                previous = shown
                shown = selected
                if (reduced) {
                    iconAlpha = 1f
                    fadeFrom = 0f
                } else {
                    fadeFrom = if (previous >= 0 && previous != selected) 1f else 0f
                    iconAlpha = 0f
                    val start = System.nanoTime()
                    while (iconAlpha < 1f) {
                        val t = ((System.nanoTime() - start) / 1_000_000f / 120f).coerceIn(0f, 1f)
                        iconAlpha = t
                        fadeFrom = (1f - t).coerceAtLeast(0f) * if (previous >= 0 && previous != selected) 1f else 0f
                        delay(16)
                    }
                    fadeFrom = 0f
                }
            } else if (shown >= 0) {
                if (reduced) {
                    iconAlpha = 0f
                    shown = -1
                } else {
                    val startAlpha = iconAlpha
                    val start = System.nanoTime()
                    while (iconAlpha > 0f) {
                        val t = ((System.nanoTime() - start) / 1_000_000f / 180f).coerceIn(0f, 1f)
                        iconAlpha = startAlpha * (1f - t)
                        delay(16)
                    }
                    shown = -1
                    previous = -1
                }
            }
        }

        fun unfold() {
            open = true
            scope.launch {
                if (reduced) {
                    widths.forEach { it.snapTo(1f) }
                } else {
                    widths.forEachIndexed { index, anim ->
                        launch {
                            delay(index * 40L)
                            anim.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 227f))
                        }
                    }
                }
            }
        }

        fun fold() {
            selected = -1
            scope.launch {
                if (reduced) {
                    widths.forEach { it.snapTo(0f) }
                } else {
                    widths.indices.reversed().forEach { index ->
                        launch {
                            delay((widths.lastIndex - index) * 40L)
                            widths[index].animateTo(0f, tween(320, easing = FastOutSlowInEasing))
                        }
                    }
                    delay(320L + widths.size * 40L)
                }
                open = false
            }
        }

        val ink = if (night) Color(0xFFA8B5A5) else Color(0xFF3E4A3D)
        val paper = if (night) Color(0xFF606A5D) else Color(0xFFF3F0E7)
        val shade = if (night) Color(0xFF40483E) else Color(0xFFD6D3C7)
        val label = if (night) Color(0xFFC4CEC0) else Color(0xFF2E382D)
        val stone = Color(stoneFill(night))

        val fanOpen = widths.any { it.value > 0.02f } || open
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ribWidths = widths.map { it.value }
            val openEnough = ribWidths.any { it > 0.02f }
            if (openEnough) {
                drawFan(
                    angles = FanGeometry.ribAngles(ribWidths),
                    panels = panels,
                    selected = selected,
                    liftPx = with(density) {
                        (if (constraints.maxHeight < 700.dp.toPx()) 3.5.dp else 6.dp).toPx()
                    } * lift.value,
                    pivot = Offset(pivotX, pivotY),
                    scale = scale * density.density,
                    paper = paper,
                    shade = shade,
                    ink = ink,
                    label = label,
                    night = night,
                    measurer = measurer,
                )
            }
            drawStone(
                pivot = Offset(pivotX, pivotY),
                scale = scale * density.density,
                fill = stone,
                ink = ink,
                night = night,
            )
            val currentIcon = panels.getOrNull(shown)
            val priorIcon = panels.getOrNull(previous)
            if (currentIcon != null && iconAlpha > 0f) {
                bitmaps[currentIcon.app.key]?.let {
                    drawIcon(it, Offset(pivotX, pivotY), scale * density.density, iconAlpha * 0.97f)
                }
            }
            if (priorIcon != null && fadeFrom > 0f && priorIcon.app.key != currentIcon?.app?.key) {
                bitmaps[priorIcon.app.key]?.let {
                    drawIcon(it, Offset(pivotX, pivotY), scale * density.density, fadeFrom * 0.97f)
                }
            }
            drawGrass(Offset(pivotX, pivotY), scale * density.density, ink)
        }

        val hit = stoneR * 1.45f
        val originX = pivotX - hit
        val originY = pivotY - hit
        Box(
            modifier = Modifier
                .offset { IntOffset(originX.toInt(), originY.toInt()) }
                .size(with(density) { (hit * 2f).toDp() })
                .semantics { contentDescription = "Apps. Tap to open the list. Swipe up and hold for favourites." }
                .pointerInput(panels.map { it.app.key }, pivotX, pivotY, stoneR) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val x = down.position.x + originX
                        val y = down.position.y + originY
                        if (hypot(x - pivotX, y - pivotY) > stoneR * 1.35f) {
                            return@awaitEachGesture
                        }
                        down.consume()
                        var unfolded = false
                        var chosen = -1
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.first()
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (!unfolded && dy < -28f && panels.isNotEmpty()) {
                                unfolded = true
                                unfold()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            if (unfolded) {
                                val next = FanGeometry.panelAt(
                                    change.position.x + originX,
                                    change.position.y + originY,
                                    pivotX,
                                    pivotY,
                                    panels.size,
                                    stoneR,
                                ) ?: -1
                                if (next != chosen) {
                                    chosen = next
                                    selected = next
                                    if (next >= 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            change.consume()
                            if (!change.pressed) {
                                if (!unfolded && hypot(dx, dy) < 18f) {
                                    onTap()
                                } else if (unfolded) {
                                    val launch = panels.getOrNull(chosen)
                                    fold()
                                    if (launch != null && chosen >= 0) onOpen(launch)
                                }
                                break
                            }
                        }
                    }
                },
        )
    }
}

private fun DrawScope.drawFan(
    angles: List<Float>,
    panels: List<LauncherApp>,
    selected: Int,
    liftPx: Float,
    pivot: Offset,
    scale: Float,
    paper: Color,
    shade: Color,
    ink: Color,
    label: Color,
    night: Boolean,
    measurer: androidx.compose.ui.text.TextMeasurer,
) {
    val radius = FanGeometry.RADIUS * scale
    val inner = FanGeometry.INNER * scale
    for (i in panels.indices) {
        val a0 = angles[i]
        val a1 = angles[i + 1]
        if (kotlin.math.abs(a0 - a1) < 0.4f) continue
        val mid = (a0 + a1) / 2f
        val shift = if (i == selected) liftPx else 0f
        val lifted = liftPx > 0.4f
        val panelPivot = Offset(
            pivot.x + shift * cos(Math.toRadians(mid.toDouble())).toFloat(),
            pivot.y - shift * sin(Math.toRadians(mid.toDouble())).toFloat(),
        )
        val path = wedge(panelPivot, inner, radius, a1, a0)
        if (i == selected && lifted) {
            val shadow = wedge(
                Offset(panelPivot.x, panelPivot.y + 1.6f * scale),
                inner,
                radius,
                a1,
                a0,
            )
            drawPath(shadow, ink.copy(alpha = 0.16f))
        }
        drawPath(path, paper)
        drawPath(path, shade.copy(alpha = 0.28f))
        if (selected >= 0 && i != selected) {
            drawPath(path, shade.copy(alpha = if (night) 0.30f else 0.22f))
        }
        if (i == selected) {
            drawPath(path, shade.copy(alpha = if (night) 0.34f else 0.20f))
        }
        val width = kotlin.math.abs(a0 - a1)
        val full = FanGeometry.SPAN / panels.size
        val fade = ((width / full - 0.68f) / 0.22f).coerceIn(0f, 1f)
        if (fade > 0f) {
            drawPanelLabel(
                FanPanelLabel.of(panels[i].app.label),
                i,
                panels.size,
                (a0 + a1) / 2f,
                panelPivot,
                scale,
                label.copy(alpha = fade * if (i == selected) 1f else 0.91f),
                selected = i == selected,
                measurer = measurer,
            )
        }
    }
    for (i in angles.indices) {
        val guard = i == 0 || i == angles.lastIndex
        drawLine(
            color = ink.copy(alpha = if (guard) 0.78f else 0.58f),
            start = point(pivot, inner * 0.6f, angles[i]),
            end = point(pivot, radius + FanGeometry.RIB_EXTRA * scale, angles[i]),
            strokeWidth = (if (guard) 1.15f else 0.8f) * scale,
        )
    }
}

private fun DrawScope.drawPanelLabel(
    name: String,
    panel: Int,
    panels: Int,
    mid: Float,
    pivot: Offset,
    scale: Float,
    color: Color,
    selected: Boolean,
    measurer: androidx.compose.ui.text.TextMeasurer,
) {
    val letters = FanGeometry.lettersRimToHub(name.ifEmpty { "?" }, panel, panels)
    var size = 13.5f
    var step = 13.4f
    val outer = FanGeometry.RADIUS - 13f
    val innerLimit = 59.5f
    if (letters.length > 1) {
        val available = (outer - innerLimit) / (letters.length - 1)
        if (available < step) {
            step = available
            size = min(size, step / 0.97f)
        }
    }
    if (selected) size += 0.3f
    val first = if (FanGeometry.readsOutward(panel, panels)) letters.lastIndex else 0
    letters.forEachIndexed { index, ch ->
        val slot = index
        val radius = (outer - slot * step) * scale
        val at = point(pivot, radius, mid)
        val font = if (index == first) size + 0.8f else size
        val layout = measurer.measure(
            ch.toString(),
            TextStyle(
                fontFamily = NotoSerif,
                fontSize = font.sp,
                fontWeight = FontWeight(if (selected) 560 else if (index == first) 520 else 500),
                color = color,
            ),
        )
        drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
    }
}

private fun DrawScope.drawStone(pivot: Offset, scale: Float, fill: Color, ink: Color, night: Boolean) {
    val path = stonePath(pivot, scale)
    drawPath(path, fill)
    drawPath(path, ink.copy(alpha = if (night) 0.72f else 0.55f), style = Stroke(width = 1.1f * scale))
    clipPath(path) {
        for (i in 0 until 7) {
            val y = pivot.y - 10f * scale + i * 3.2f * scale
            drawLine(
                ink.copy(alpha = 0.16f),
                Offset(pivot.x - 16f * scale, y),
                Offset(pivot.x + 14f * scale, y + 2f * scale),
                strokeWidth = 0.6f * scale,
            )
        }
    }
}

private fun DrawScope.drawIcon(bitmap: Bitmap, pivot: Offset, scale: Float, alpha: Float) {
    val path = stonePath(pivot, scale, inset = 2.4f * scale)
    clipPath(path) {
        val w = (50f * scale).toInt()
        drawImage(
            bitmap.asImageBitmap(),
            dstOffset = IntOffset((pivot.x - w / 2f).toInt(), (pivot.y - w / 2f).toInt()),
            dstSize = IntSize(w, w),
            alpha = alpha,
        )
    }
}

private fun DrawScope.drawGrass(pivot: Offset, scale: Float, ink: Color) {
    val base = pivot.y + 24f * scale
    for (i in 0 until 17) {
        val t = (i + 0.5f) / 17f
        val x = pivot.x + (t - 0.5f) * 62f * scale
        val lean = if (i % 2 == 0) 3.2f else -2.6f
        val h = (6f + (i % 5)) * scale
        drawLine(
            ink.copy(alpha = 0.62f),
            Offset(x, base),
            Offset(x + lean * scale, base - h),
            strokeWidth = 0.9f * scale,
        )
    }
}

private fun stonePath(pivot: Offset, scale: Float, inset: Float = 0f): Path {
    val path = Path()
    val rx = 27.5f * scale - inset
    val ry = 26.5f * scale - inset
    val steps = 48
    for (i in 0..steps) {
        val theta = (i / steps.toFloat()) * (Math.PI * 2).toFloat()
        val wobble = 1f + 0.014f * sin(3 * theta + 0.6f) + 0.011f * cos(2 * theta - 0.4f)
        val x = pivot.x + rx * wobble * cos(theta)
        val y = pivot.y + ry * wobble * sin(theta)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun wedge(pivot: Offset, inner: Float, outer: Float, a0: Float, a1: Float): Path {
    val path = Path()
    val steps = 18
    val start = point(pivot, inner, a0)
    path.moveTo(start.x, start.y)
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val a = a0 + (a1 - a0) * t
        val p = point(pivot, inner, a)
        path.lineTo(p.x, p.y)
    }
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val a = a1 + (a0 - a1) * t
        val scallop = FanGeometry.SCALLOP * sin(Math.PI * t).toFloat()
        val p = point(pivot, outer - scallop, a)
        path.lineTo(p.x, p.y)
    }
    path.close()
    return path
}

private fun point(pivot: Offset, radius: Float, degrees: Float): Offset {
    val a = Math.toRadians(degrees.toDouble())
    return Offset(
        pivot.x + radius * cos(a).toFloat(),
        pivot.y - radius * sin(a).toFloat(),
    )
}
