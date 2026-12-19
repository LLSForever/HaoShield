package com.haoshield.ui.journal

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.haoshield.ui.art.FullBleedArt
import com.haoshield.ui.components.GrowingNote
import com.haoshield.ui.components.GrowingNoteField
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.theme.HaoTheme

@Composable
fun JournalScreen(
    onNavigateBack: () -> Unit,
    viewModel: JournalViewModel = hiltViewModel(),
) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val showsEncouragement by viewModel.showsEncouragement.collectAsStateWithLifecycle()
    val header by viewModel.header.collectAsStateWithLifecycle()
    val filling = GrowingNote.fillsThePage(draft)
    val showHeader = showsEncouragement && header.visible && !filling

    fun leave() {
        val wasFilling = filling
        if (draft.isNotBlank()) viewModel.keepDraft()
        if (!wasFilling) onNavigateBack()
    }

    // A long note is the page. Leaving it brings the page back; it does not leave Reflections.
    BackHandler(enabled = filling, onBack = ::leave)

    Box(modifier = Modifier.fillMaxSize()) {
        if (sessions.isNotEmpty() && !filling) {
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
            HaoBackLink(onClick = ::leave, label = if (filling) "Done" else "Back")

            AnimatedVisibility(
                visible = !filling,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column {
                    Text(
                        text = "Reflections",
                        modifier = Modifier.padding(top = HaoTheme.spacing.sm, bottom = HaoTheme.spacing.sm),
                        style = HaoTheme.type.display,
                        color = HaoTheme.colors.ink,
                    )
                    Text(
                        text = "A quiet record of your intentions and reflections. Words are kept for a " +
                            "season, then let go.",
                        modifier = Modifier.padding(bottom = HaoTheme.spacing.md),
                        style = HaoTheme.type.body,
                        color = HaoTheme.colors.inkSoft,
                    )
                    if (showHeader) {
                        header.reading?.let { line ->
                            Text(
                                text = line,
                                style = HaoTheme.type.caption,
                                color = HaoTheme.colors.inkFaint,
                            )
                            header.direction?.let { direction ->
                                DirectionStroke(
                                    direction = direction,
                                    modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                                )
                            }
                        }
                        header.sitting?.let { line ->
                            Text(
                                text = line,
                                modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                                style = HaoTheme.type.caption,
                                color = HaoTheme.colors.inkFaint,
                            )
                        }
                    }
                }
            }

            GrowingNoteField(
                value = draft,
                onValueChange = viewModel::onDraftChange,
                placeholder = "A few words, or none",
                fill = filling,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HaoTheme.spacing.sm)
                    .then(if (filling) Modifier.weight(1f).fillMaxHeight() else Modifier),
            )

            if (!filling) {
                if (sessions.isEmpty()) {
                    JournalEmptyState(modifier = Modifier.weight(1f))
                } else {
                    LazyColumn(modifier = Modifier.weight(1f).padding(top = HaoTheme.spacing.lg)) {
                        items(sessions, key = { it.key }) { group ->
                            Column(modifier = Modifier.animateItem()) {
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
    Column(modifier = modifier.fillMaxWidth().graphicsLayer { alpha = entry.alpha }) {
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
