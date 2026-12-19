package com.haoshield.ui.journal

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.R
import com.haoshield.domain.encouragement.EncouragementHeader
import com.haoshield.domain.model.JournalFocalFade
import com.haoshield.ui.art.FullBleedArt
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.theme.HaoTheme

@Composable
fun JournalScreen(
    onNavigateBack: () -> Unit,
    viewModel: JournalViewModel = hiltViewModel(),
) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val showsEncouragement by viewModel.showsEncouragement.collectAsStateWithLifecycle()
    val header by viewModel.header.collectAsStateWithLifecycle()
    val showHeader = showsEncouragement && header.visible

    Box(modifier = Modifier.fillMaxSize()) {
        if (sessions.isNotEmpty()) {
            FullBleedArt(
                drawable = R.drawable.ill_mountains,
                tint = HaoTheme.colors.stone,
                alignment = Alignment.BottomCenter,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding(),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = HaoTheme.spacing.screenH),
        ) {
            HaoBackLink(onClick = onNavigateBack)

            Text(
                text = "Reflections",
                modifier = Modifier.padding(top = HaoTheme.spacing.sm, bottom = HaoTheme.spacing.xs),
                style = HaoTheme.type.display,
                color = HaoTheme.colors.ink,
            )
            Text(
                text = "Kept for a season, then let go.",
                modifier = Modifier.padding(bottom = HaoTheme.spacing.md),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )

            if (showHeader) {
                RhythmBand(header = header)
            }

            if (sessions.isEmpty()) {
                JournalEmptyState(modifier = Modifier.weight(1f))
            } else {
                ReflectionsList(
                    sessions = sessions,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun RhythmBand(header: EncouragementHeader) {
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
        header.direction?.let { direction ->
            DirectionStroke(
                direction = direction,
                modifier = Modifier.padding(top = HaoTheme.spacing.sm),
            )
        }
    }
}

@Composable
private fun ReflectionsList(
    sessions: List<JournalSessionGroup>,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val firstVisible = listState.layoutInfo.visibleItemsInfo.firstOrNull()
    val firstIndex = firstVisible?.index ?: listState.firstVisibleItemIndex
    val firstOffset = listState.firstVisibleItemScrollOffset
    val firstSize = firstVisible?.size ?: 0

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            // Enough room below the oldest reflection that it can rise into the top reading
            // slot, fully opaque, above the mountains.
            contentPadding = PaddingValues(bottom = maxHeight),
        ) {
            itemsIndexed(sessions, key = { _, group -> group.key }) { index, group ->
                val opacity = JournalFocalFade.opacityForItem(
                    itemIndex = index,
                    firstVisibleIndex = firstIndex,
                    firstVisibleOffset = firstOffset,
                    firstVisibleSize = firstSize,
                )
                Column(
                    modifier = Modifier
                        .animateItem()
                        .graphicsLayer { alpha = opacity },
                ) {
                    JournalSession(group = group)
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = HaoTheme.spacing.lg),
                        color = HaoTheme.colors.stone,
                    )
                }
            }
        }
    }
}

@Composable
private fun JournalSession(group: JournalSessionGroup) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = group.dateLabel,
            style = HaoTheme.type.label,
            color = HaoTheme.colors.inkFaint,
        )
        group.entries.forEach { entry ->
            JournalEntryRow(
                entry = entry,
                modifier = Modifier.padding(top = HaoTheme.spacing.md),
            )
        }
    }
}

private val ILLUSTRATION_SIZE = 180.dp

@Composable
private fun JournalEmptyState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.ill_open_window),
                contentDescription = null,
                modifier = Modifier.size(ILLUSTRATION_SIZE),
                colorFilter = ColorFilter.tint(HaoTheme.colors.inkSoft),
            )
            Text(
                text = "Nothing here yet.",
                modifier = Modifier.padding(top = HaoTheme.spacing.md),
                style = HaoTheme.type.body,
                color = HaoTheme.colors.ink,
            )
            Text(
                text = "Your intentions and reflections, and the notes you write\n" +
                    "to pass a boundary, are kept here.",
                modifier = Modifier.padding(top = HaoTheme.spacing.sm),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun JournalEntryRow(entry: JournalEntryUiModel, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "${entry.formattedTime} · ${entry.typeLabel}",
            style = HaoTheme.type.label,
            color = HaoTheme.colors.inkFaint,
        )

        if (entry.isUnblockEntry) {
            Text(
                text = entry.appLabel.orEmpty(),
                modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                style = HaoTheme.type.heading,
                color = HaoTheme.colors.ink,
            )
        }

        Text(
            text = entry.content,
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
            style = HaoTheme.type.body,
            color = HaoTheme.colors.ink,
        )
    }
}
