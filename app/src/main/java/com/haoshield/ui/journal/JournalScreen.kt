package com.haoshield.ui.journal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.R
import com.haoshield.domain.encouragement.EncouragementHeader
import com.haoshield.ui.art.FullBleedArt
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.theme.HaoTheme

@Composable
fun JournalScreen(
    onNavigateBack: () -> Unit,
    onOpenLibrary: () -> Unit,
    viewModel: JournalViewModel = hiltViewModel(),
) {
    val days by viewModel.days.collectAsStateWithLifecycle()
    val showsPractice by viewModel.showsPractice.collectAsStateWithLifecycle()
    val header by viewModel.header.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { days.size.coerceAtLeast(1) },
    )
    var landedOnToday by remember { mutableStateOf(false) }
    LaunchedEffect(days.size) {
        if (!landedOnToday && days.isNotEmpty()) {
            pagerState.scrollToPage(days.lastIndex)
            landedOnToday = true
        }
    }
    val focusedIndex = pagerState.currentPage.coerceIn(0, (days.size - 1).coerceAtLeast(0))

    Box(modifier = Modifier.fillMaxSize()) {
        FullBleedArt(
            drawable = R.drawable.ill_mountains,
            tint = HaoTheme.colors.stone,
            alignment = Alignment.BottomCenter,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = HaoTheme.spacing.screenH),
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

            RhythmBand(
                header = header,
                showsPractice = showsPractice,
                dayCount = days.size.coerceAtLeast(1),
                focusedIndex = focusedIndex,
            )

            if (days.isEmpty()) {
                DayCard(
                    card = ReflectionsDayCard(
                        epochDay = 0L,
                        dateLabel = "Today",
                        lines = if (showsPractice) {
                            listOf("Reading · none yet", "Gong · none yet", "Practice · none yet")
                        } else {
                            listOf("Quiet time · none yet")
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = HaoTheme.spacing.md),
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = HaoTheme.spacing.md),
                    contentPadding = PaddingValues(end = HaoTheme.spacing.xl),
                    pageSpacing = HaoTheme.spacing.md,
                ) { page ->
                    DayCard(
                        card = days[page],
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun RhythmBand(
    header: EncouragementHeader,
    showsPractice: Boolean,
    dayCount: Int,
    focusedIndex: Int,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = HaoTheme.spacing.md)
            .border(
                width = 1.dp,
                color = HaoTheme.colors.stone,
                shape = HaoTheme.shapes.panel,
            )
            .padding(horizontal = HaoTheme.spacing.md, vertical = HaoTheme.spacing.sm),
    ) {
        if (showsPractice) {
            header.reading?.let { line ->
                Text(
                    text = line,
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkFaint,
                )
            }
            header.sitting?.let { line ->
                Text(
                    text = line,
                    modifier = Modifier.padding(
                        top = if (header.reading != null) HaoTheme.spacing.xs else 0.dp,
                    ),
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkFaint,
                )
            }
        }
        DirectionStroke(
            direction = header.direction,
            dayCount = dayCount,
            focusedIndex = focusedIndex,
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
        )
    }
}

@Composable
private fun DayCard(
    card: ReflectionsDayCard,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .border(
                width = 1.dp,
                color = HaoTheme.colors.stone,
                shape = HaoTheme.shapes.card,
            )
            .padding(horizontal = HaoTheme.spacing.lg, vertical = HaoTheme.spacing.lg),
    ) {
        Text(
            text = card.dateLabel,
            style = HaoTheme.type.label,
            color = HaoTheme.colors.inkFaint,
        )
        card.lines.forEach { line ->
            Text(
                text = line,
                modifier = Modifier.padding(top = HaoTheme.spacing.md),
                style = HaoTheme.type.body,
                color = HaoTheme.colors.ink,
            )
        }
    }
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
            // An open book, drawn as two hairline pages.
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
