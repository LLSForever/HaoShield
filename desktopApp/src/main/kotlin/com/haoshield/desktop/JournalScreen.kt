package com.haoshield.desktop

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import com.haoshield.domain.model.JournalFocalFade
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoSectionLabel
import com.haoshield.ui.journal.JournalDateFormatter
import com.haoshield.ui.journal.toUiModel
import com.haoshield.ui.theme.HaoTheme

/**
 * What was written down, newest first, under the day it was written.
 *
 * Writing belongs during protected time and on the end-of-session reflection, not on this page.
 * Entries stay for a season — the same retention the phone applies, since the rule lives in the
 * domain and neither app decides it alone. Nothing here is editable: a journal you can go back
 * and tidy is a journal you will argue with.
 */
@Composable
fun JournalScreen(graph: DesktopGraph, onBack: () -> Unit) {
    val entries by graph.journalRepository.observeEntries().collectAsState(initial = emptyList())
    val newestFirst = entries.sortedByDescending { it.createdAtEpochMillis }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        HaoBackLink(onClick = onBack)

        Text(
            text = "Reflections",
            style = HaoTheme.type.heading,
            color = HaoTheme.colors.ink,
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
        )
        Text(
            text = "Kept for a season, then let go.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(top = HaoTheme.spacing.xs, bottom = HaoTheme.spacing.md),
        )

        if (newestFirst.isEmpty()) {
            Text(
                text = "Nothing yet.\n\nWhat you write when you unblock something, and what you " +
                    "make of a time once it has ended, is kept here.",
                style = HaoTheme.type.body,
                color = HaoTheme.colors.inkFaint,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HaoTheme.spacing.xxl),
            )
            return@Column
        }

        val rows = buildList {
            var lastDay: String? = null
            newestFirst.forEach { entry ->
                val day = JournalDateFormatter.formatDay(entry.createdAtEpochMillis)
                if (day != lastDay) {
                    lastDay = day
                    add(JournalRow.Day(day = day, key = "day-$day-${entry.id}"))
                }
                add(JournalRow.Entry(entryId = entry.id, key = "entry-${entry.id}"))
            }
        }
        val entriesById = newestFirst.associateBy { it.id }
        val listState = rememberLazyListState()
        val firstVisible = listState.layoutInfo.visibleItemsInfo.firstOrNull()
        val firstIndex = firstVisible?.index ?: listState.firstVisibleItemIndex
        val firstOffset = listState.firstVisibleItemScrollOffset
        val firstSize = firstVisible?.size ?: 0

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = maxHeight),
            ) {
                itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
                    val opacity = JournalFocalFade.opacityForItem(
                        itemIndex = index,
                        firstVisibleIndex = firstIndex,
                        firstVisibleOffset = firstOffset,
                        firstVisibleSize = firstSize,
                    )
                    when (row) {
                        is JournalRow.Day -> {
                            HaoSectionLabel(
                                text = row.day,
                                topDivider = true,
                                modifier = Modifier.graphicsLayer { alpha = opacity },
                            )
                        }
                        is JournalRow.Entry -> {
                            val model = entriesById.getValue(row.entryId).toUiModel()
                            Column(
                                modifier = Modifier
                                    .padding(top = HaoTheme.spacing.md)
                                    .graphicsLayer { alpha = opacity },
                            ) {
                                Text(
                                    text = buildString {
                                        append(model.formattedTime)
                                        append(" · ")
                                        append(model.typeLabel)
                                        model.appLabel?.let { append(" · $it") }
                                    },
                                    style = HaoTheme.type.label,
                                    color = HaoTheme.colors.inkFaint,
                                )
                                Text(
                                    text = model.content,
                                    style = HaoTheme.type.body,
                                    color = HaoTheme.colors.ink,
                                    modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private sealed class JournalRow {
    abstract val key: String

    data class Day(val day: String, override val key: String) : JournalRow()
    data class Entry(val entryId: Long, override val key: String) : JournalRow()
}
