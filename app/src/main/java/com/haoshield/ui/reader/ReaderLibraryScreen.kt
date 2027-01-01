package com.haoshield.ui.reader

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.domain.reader.ReaderEdition
import com.haoshield.R
import com.haoshield.ui.art.ChapterHead
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoTextLink
import com.haoshield.ui.theme.HaoTheme

/** The reader's front page: the books on the shelf, each edition, and where you are in each. */
@Composable
fun ReaderLibraryScreen(
    onNavigateBack: () -> Unit,
    onOpenEdition: (ReaderEdition) -> Unit,
    onOpenContents: (ReaderEdition) -> Unit,
    viewModel: ReaderLibraryViewModel = hiltViewModel(),
) {
    val shelf by viewModel.shelf.collectAsStateWithLifecycle()
    // Other languages start closed each time Read opens; that's the point of choosing one.
    var othersOpen by rememberSaveable { mutableStateOf(false) }
    val soundPlaying by viewModel.soundPlaying.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.syncSound()
        onPauseOrDispose { }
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
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            HaoBackLink(onClick = onNavigateBack, modifier = Modifier.weight(1f))
            soundPlaying?.let { playing ->
                SessionSoundToggle(isPlaying = playing, onToggle = viewModel::toggleSound)
            }
        }

        ChapterHead(
            title = "Read",
            motif = R.drawable.ill_branch_plum_ink,
            modifier = Modifier.padding(bottom = HaoTheme.spacing.sm),
        )
        Text(
            text = "Each book opens where you left off.",
            modifier = Modifier.padding(bottom = HaoTheme.spacing.xl),
            style = HaoTheme.type.body,
            color = HaoTheme.colors.inkSoft,
        )

        EditionEntries(shelf.yours, onOpenEdition, onOpenContents, viewModel::keepOffline)

        // The books in other languages, a tap away. Your language is set in Settings.
        if (shelf.others.isNotEmpty()) {
            HaoTextLink(
                text = if (othersOpen) "Hide other languages" else "Other languages",
                onClick = { othersOpen = !othersOpen },
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.ink,
            )
            if (othersOpen) {
                shelf.others.forEach { (language, rows) ->
                    Text(
                        text = language.nativeName,
                        modifier = Modifier.padding(top = HaoTheme.spacing.lg, bottom = HaoTheme.spacing.md),
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkSoft,
                    )
                    EditionEntries(rows, onOpenEdition, onOpenContents, viewModel::keepOffline)
                }
            }
        }

        // Plainly said, because the app otherwise never touches the network.
        Text(
            text = "The books are loaded from falundafa.org when you open them, and the copy " +
                "is kept only on this phone. Nothing about you is sent.",
            modifier = Modifier.padding(top = HaoTheme.spacing.lg, bottom = 120.dp),
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkFaint,
        )
    }
    }
}

@Composable
private fun EditionEntries(
    rows: List<EditionRow>,
    onOpenEdition: (ReaderEdition) -> Unit,
    onOpenContents: (ReaderEdition) -> Unit,
    onKeepOffline: (ReaderEdition) -> Unit,
) {
    rows.forEach { row ->
        EditionEntry(
            row = row,
            onOpen = { onOpenEdition(row.edition) },
            onContents = { onOpenContents(row.edition) },
            onKeepOffline = { onKeepOffline(row.edition) },
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = HaoTheme.spacing.lg),
            color = HaoTheme.colors.stone,
        )
    }
}

@Composable
private fun EditionEntry(
    row: EditionRow,
    onOpen: () -> Unit,
    onContents: () -> Unit,
    onKeepOffline: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClickLabel = "Open ${row.edition.bookTitle}",
                    onClick = onOpen,
                ),
        ) {
            Text(
                text = row.edition.bookTitle,
                style = HaoTheme.type.heading,
                color = HaoTheme.colors.ink,
            )
            Text(
                text = row.edition.editionLabel,
                modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
            Text(
                text = row.resumeChapterTitle?.let { "Continue · $it" } ?: "Begin",
                modifier = Modifier.padding(top = HaoTheme.spacing.md),
                style = HaoTheme.type.body,
                color = HaoTheme.colors.ink,
            )
            if (row.progress > 0f) ProgressLine(row.progress)
        }

        HaoTextLink(
            text = "Contents",
            onClick = onContents,
            modifier = Modifier.padding(top = HaoTheme.spacing.xs),
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.ink,
        )

        val offline = row.offline
        when {
            offline == null -> Unit
            offline.saving -> Text(
                text = "Saving to this phone · ${offline.saved} of ${offline.total}",
                modifier = Modifier.padding(top = HaoTheme.spacing.md),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
            offline.complete -> Text(
                text = "Kept on this phone, for reading offline",
                modifier = Modifier.padding(top = HaoTheme.spacing.md),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
            else -> HaoTextLink(
                text = if (offline.failed) {
                    "The site couldn't be reached. Try saving again"
                } else {
                    "Keep the whole book on this phone"
                },
                onClick = onKeepOffline,
                modifier = Modifier.padding(top = HaoTheme.spacing.xs),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.ink,
            )
        }
    }
}

/** A thin gold line: how far through the book your place is. */
@Composable
private fun ProgressLine(progress: Float) {
    Box(
        modifier = Modifier
            .padding(top = HaoTheme.spacing.sm)
            .fillMaxWidth()
            .height(2.dp)
            .background(HaoTheme.colors.stone),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .background(HaoTheme.colors.gold),
        )
    }
}
