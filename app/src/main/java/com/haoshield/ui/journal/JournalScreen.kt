package com.haoshield.ui.journal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.R
import com.haoshield.domain.model.DayRidge
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.theme.HaoTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

@Composable
fun JournalScreen(
    onNavigateBack: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenEntry: (Long) -> Unit,
    viewModel: JournalViewModel = hiltViewModel(),
) {
    val days by viewModel.days.collectAsStateWithLifecycle()
    val showsPractice by viewModel.showsPractice.collectAsStateWithLifecycle()
    val journal by viewModel.journal.collectAsStateWithLifecycle()
    var selected by remember { mutableIntStateOf(0) }
    var landed by remember { mutableIntStateOf(-1) }
    LaunchedEffect(days.size) {
        if (days.isNotEmpty() && landed != days.size) {
            selected = days.lastIndex
            landed = days.size
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.openEditor.collect { onOpenEntry(it) }
    }
    val index = selected.coerceIn(0, (days.size - 1).coerceAtLeast(0))
    val day = days.getOrNull(index)
    val haptic = LocalHapticFeedback.current
    var drag by remember { mutableFloatStateOf(0f) }

    fun move(delta: Int) {
        if (days.isEmpty()) return
        val next = (index + delta).coerceIn(0, days.lastIndex)
        if (next != index) {
            selected = next
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val swipe = Modifier.pointerInput(days.size, index) {
        detectHorizontalDragGestures(
            onDragEnd = { drag = 0f },
            onHorizontalDrag = { _, amount ->
                drag += amount
                if (abs(drag) > 48f) {
                    move(if (drag < 0f) 1 else -1)
                    drag = 0f
                }
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.ill_home_landscape),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding(),
            alignment = Alignment.BottomCenter,
            contentScale = ContentScale.FillWidth,
            alpha = 0.28f,
            colorFilter = ColorFilter.tint(HaoTheme.colors.ink),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = HaoTheme.spacing.screenH)
                .padding(bottom = 120.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HaoBackLink(onClick = onNavigateBack)
                JournalBookIcon(onClick = onOpenLibrary)
            }
            Text(
                text = "Reflections",
                modifier = Modifier.padding(top = HaoTheme.spacing.sm, bottom = HaoTheme.spacing.xs),
                style = HaoTheme.type.display,
                color = HaoTheme.colors.ink,
            )
            Text(
                text = "A quiet look at the days, one at a time.",
                modifier = Modifier.padding(bottom = HaoTheme.spacing.md),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
            Text(
                text = "Reading and practice, day by day",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkFaint,
            )
            DayRidgeChart(
                days = days,
                showsPractice = showsPractice,
                selected = index,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HaoTheme.spacing.sm)
                    .then(swipe),
            )
            if (day != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = HaoTheme.spacing.lg)
                        .then(swipe),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = day.dateLabel,
                        style = HaoTheme.type.heading,
                        color = HaoTheme.colors.ink,
                    )
                    Text(
                        text = "swipe sideways to move through the days",
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkFaint,
                    )
                }
                day.rows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = HaoTheme.spacing.sm),
                    ) {
                        Text(
                            text = row.label,
                            modifier = Modifier.weight(0.38f),
                            style = HaoTheme.type.body,
                            color = HaoTheme.colors.inkSoft,
                        )
                        Text(
                            text = row.value,
                            style = HaoTheme.type.body,
                            color = HaoTheme.colors.ink,
                        )
                    }
                }
                val ruleGold = HaoTheme.colors.gold
                Row(
                    modifier = Modifier.padding(top = HaoTheme.spacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(end = HaoTheme.spacing.sm)
                            .size(width = 28.dp, height = 1.dp)
                            .semantics { contentDescription = "Journal this day" },
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawLine(
                                ruleGold,
                                Offset(0f, size.height / 2f),
                                Offset(size.width, size.height / 2f),
                                strokeWidth = 1.5.dp.toPx(),
                            )
                        }
                    }
                    Text(
                        text = "Journal · this day",
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkSoft,
                    )
                }
                val pages = journal[day.epochDay].orEmpty()
                if (pages.isEmpty()) {
                    Text(
                        text = "Nothing written this day.",
                        modifier = Modifier.padding(top = HaoTheme.spacing.sm),
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkFaint,
                    )
                } else {
                    pages.forEach { page ->
                        Text(
                            text = page.timeLabel,
                            modifier = Modifier.padding(top = HaoTheme.spacing.md),
                            style = HaoTheme.type.caption,
                            color = HaoTheme.colors.inkFaint,
                        )
                        Text(
                            text = page.text,
                            modifier = Modifier
                                .padding(top = HaoTheme.spacing.xs)
                                .clickable { onOpenEntry(page.id) },
                            style = HaoTheme.type.body,
                            color = HaoTheme.colors.ink,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = HaoTheme.spacing.lg),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Write about this day",
                        modifier = Modifier.clickable { viewModel.writeAbout(day.epochDay) },
                        style = HaoTheme.type.body,
                        color = HaoTheme.colors.ink,
                    )
                    Text(
                        text = "Journal library",
                        modifier = Modifier.clickable(onClick = onOpenLibrary),
                        style = HaoTheme.type.body,
                        color = HaoTheme.colors.ink,
                    )
                }
            }
        }
    }
}

@Composable
private fun DayRidgeChart(
    days: List<ReflectionsDayCard>,
    showsPractice: Boolean,
    selected: Int,
    modifier: Modifier = Modifier,
) {
    val ink = HaoTheme.colors.ink
    val gold = HaoTheme.colors.gold
    val wash = HaoTheme.colors.ink.copy(alpha = 0.10f)
    val missed = days.mapIndexedNotNull { i, day -> if (day.missed) i else null }
    Column(modifier = modifier) {
        Box(modifier = Modifier.fillMaxWidth().height(168.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (days.isEmpty()) return@Canvas
                val top = 12.dp.toPx()
                val bottom = size.height - 8.dp.toPx()
                val span = (bottom - top).coerceAtLeast(1f)
                fun x(i: Int): Float =
                    if (days.size == 1) size.width / 2f else size.width * i / (days.size - 1).toFloat()
                fun y(i: Int): Float = bottom - days[i].ridge * span
                val line = Path()
                val fill = Path()
                line.moveTo(x(0), y(0))
                fill.moveTo(x(0), bottom)
                fill.lineTo(x(0), y(0))
                for (i in 1 until days.size) {
                    val mid = (x(i - 1) + x(i)) / 2f
                    line.cubicTo(mid, y(i - 1), mid, y(i), x(i), y(i))
                    fill.cubicTo(mid, y(i - 1), mid, y(i), x(i), y(i))
                }
                fill.lineTo(x(days.lastIndex), bottom)
                fill.close()
                drawPath(fill, wash)
                drawPath(line, ink, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
                days.indices.forEach { i ->
                    drawCircle(ink, radius = 2.2.dp.toPx(), center = Offset(x(i), y(i)))
                }
                val sx = x(selected.coerceIn(0, days.lastIndex))
                val sy = y(selected.coerceIn(0, days.lastIndex))
                drawLine(gold, Offset(sx, top), Offset(sx, bottom), strokeWidth = 1.dp.toPx())
                drawCircle(gold, radius = 7.dp.toPx(), center = Offset(sx, sy), style = Stroke(width = 1.6.dp.toPx()))
            }
            missed.forEach { i ->
                val fraction = if (days.size <= 1) 0.5f else i / (days.size - 1).toFloat()
                Text(
                    text = "missed",
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = (fraction * 280).dp, bottom = 18.dp),
                    style = HaoTheme.type.caption.copy(fontStyle = FontStyle.Italic),
                    color = HaoTheme.colors.inkFaint,
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val ticks = axisTicks(days)
            ticks.forEach { label ->
                Text(text = label, style = HaoTheme.type.caption, color = HaoTheme.colors.inkFaint)
            }
        }
    }
}

private fun axisTicks(days: List<ReflectionsDayCard>): List<String> {
    if (days.isEmpty()) return listOf("Today")
    val labels = mutableListOf<String>()
    val step = (days.size / 4).coerceAtLeast(1)
    days.forEachIndexed { i, day ->
        if (i == 0 || i == days.lastIndex || i % step == 0) {
            labels += if (i == days.lastIndex) "Today" else LocalDate.ofEpochDay(day.epochDay).dayOfMonth.toString()
        }
    }
    return labels.distinct()
}

@Composable
private fun JournalBookIcon(onClick: () -> Unit) {
    val ink = HaoTheme.colors.inkSoft
    Box(
        modifier = Modifier
            .padding(top = HaoTheme.spacing.sm)
            .size(48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "Journal",
                onClick = onClick,
            )
            .semantics { contentDescription = "Journal" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val stroke = 1.4.dp.toPx()
            val w = size.width
            val h = size.height
            drawLine(ink, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.50f, h * 0.86f), stroke, StrokeCap.Round)
            drawLine(ink, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.12f, h * 0.28f), stroke, StrokeCap.Round)
            drawLine(ink, Offset(w * 0.12f, h * 0.28f), Offset(w * 0.12f, h * 0.82f), stroke, StrokeCap.Round)
            drawLine(ink, Offset(w * 0.12f, h * 0.82f), Offset(w * 0.50f, h * 0.86f), stroke, StrokeCap.Round)
            drawLine(ink, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.88f, h * 0.28f), stroke, StrokeCap.Round)
            drawLine(ink, Offset(w * 0.88f, h * 0.28f), Offset(w * 0.88f, h * 0.82f), stroke, StrokeCap.Round)
            drawLine(ink, Offset(w * 0.88f, h * 0.82f), Offset(w * 0.50f, h * 0.86f), stroke, StrokeCap.Round)
        }
    }
}

internal fun ridgeDateLabel(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("EEE d MMM"))
