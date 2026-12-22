package com.haoshield.ui.journal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.domain.model.JournalFocalFade
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.theme.HaoTheme

@Composable
fun JournalLibraryScreen(
    onNavigateBack: () -> Unit,
    onOpenEntry: (Long) -> Unit,
    viewModel: JournalLibraryViewModel = hiltViewModel(),
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<JournalEntryUiModel?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.openEditor.collect { id -> onOpenEntry(id) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
            Text(
                text = "+",
                modifier = Modifier
                    .padding(top = HaoTheme.spacing.sm)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "New page",
                        onClick = viewModel::onNewPage,
                    )
                    .padding(HaoTheme.spacing.sm),
                style = HaoTheme.type.heading,
                color = HaoTheme.colors.inkSoft,
            )
        }

        Text(
            text = "Journal",
            modifier = Modifier.padding(top = HaoTheme.spacing.sm, bottom = HaoTheme.spacing.xs),
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
        )
        Text(
            text = "Kept until you choose to let a page go.",
            modifier = Modifier.padding(bottom = HaoTheme.spacing.md),
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
        )

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Nothing kept yet.\nA new page is the quiet plus above.",
                    style = HaoTheme.type.body,
                    color = HaoTheme.colors.inkSoft,
                )
            }
        } else {
            LibraryList(
                entries = entries,
                onOpen = onOpenEntry,
                onAskDelete = { pendingDelete = it },
                modifier = Modifier.weight(1f),
            )
        }
    }

    pendingDelete?.let { entry ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(HaoTheme.colors.paper)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(HaoTheme.spacing.xl),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Let this page go?",
                style = HaoTheme.type.heading,
                color = HaoTheme.colors.ink,
            )
            Text(
                text = entry.title,
                modifier = Modifier.padding(top = HaoTheme.spacing.sm),
                style = HaoTheme.type.body,
                color = HaoTheme.colors.inkSoft,
            )
            Row(
                modifier = Modifier.padding(top = HaoTheme.spacing.lg),
                horizontalArrangement = Arrangement.spacedBy(HaoTheme.spacing.md),
            ) {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Keep", style = HaoTheme.type.caption, color = HaoTheme.colors.ink)
                }
                TextButton(
                    onClick = {
                        viewModel.onDelete(entry.id)
                        pendingDelete = null
                    },
                ) {
                    Text("Let go", style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
                }
            }
        }
    }
    }
}

@Composable
private fun LibraryList(
    entries: List<JournalEntryUiModel>,
    onOpen: (Long) -> Unit,
    onAskDelete: (JournalEntryUiModel) -> Unit,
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
            contentPadding = PaddingValues(bottom = maxHeight),
        ) {
            itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                val opacity = JournalFocalFade.opacityForItem(
                    itemIndex = index,
                    firstVisibleIndex = firstIndex,
                    firstVisibleOffset = firstOffset,
                    firstVisibleSize = firstSize,
                )
                Column(
                    modifier = Modifier
                        .graphicsLayer { alpha = opacity }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onOpen(entry.id) },
                        ),
                ) {
                    Text(
                        text = JournalDateFormatter.formatDay(entry.updatedAtEpochMillis),
                        style = HaoTheme.type.label,
                        color = HaoTheme.colors.inkFaint,
                    )
                    Text(
                        text = entry.title,
                        modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                        style = HaoTheme.type.journalTitle,
                        color = HaoTheme.colors.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (entry.preview.isNotBlank()) {
                        Text(
                            text = entry.preview,
                            modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                            style = HaoTheme.type.body,
                            color = HaoTheme.colors.inkSoft,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "Let go",
                        modifier = Modifier
                            .padding(top = HaoTheme.spacing.sm)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onAskDelete(entry) },
                            ),
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkFaint,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = HaoTheme.spacing.lg),
                        color = HaoTheme.colors.stone,
                    )
                }
            }
        }
    }
}
