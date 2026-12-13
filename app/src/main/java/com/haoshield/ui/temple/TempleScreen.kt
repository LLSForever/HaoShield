package com.haoshield.ui.temple

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.haoshield.R
import com.haoshield.ui.art.FullBleedArt
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.theme.HaoTheme

/**
 * Inside the temple on Home: the two rooms for the practice itself, Read and Practise, each a
 * drawing laid edge to edge that is itself the way in. The name sits above each drawing so it is
 * plain what a tap does, and each room reads to a screen reader as one button.
 */
@Composable
fun TempleScreen(
    onNavigateBack: () -> Unit,
    onOpenRead: () -> Unit,
    onOpenPractise: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        HaoBackLink(
            onClick = onNavigateBack,
            modifier = Modifier.padding(horizontal = HaoTheme.spacing.screenH),
        )

        // The moon gate and its path: a way through, into the book.
        TempleRoom(
            name = "Read",
            description = "Read: open the book",
            drawable = R.drawable.ill_intro_space,
            alignment = Alignment.Center,
            onClick = onOpenRead,
        )

        // The open pavilion with its stone table: shelter for the exercises and your own sessions.
        TempleRoom(
            name = "Practise",
            description = "Practise: open your sessions",
            drawable = R.drawable.ill_intro_offers,
            alignment = Alignment.Center,
            onClick = onOpenPractise,
        )
    }
}

@Composable
private fun ColumnScope.TempleRoom(
    name: String,
    description: String,
    @DrawableRes drawable: Int,
    alignment: Alignment,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = "Open $name",
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Text(
            text = name,
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
            modifier = Modifier.padding(
                start = HaoTheme.spacing.screenH,
                end = HaoTheme.spacing.screenH,
                top = HaoTheme.spacing.md,
                bottom = HaoTheme.spacing.sm,
            ),
        )
        // The room's drawing fills all the room that is left, cropped to it rather than shrunk,
        // and runs out to both edges of the screen.
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            FullBleedArt(
                drawable = drawable,
                tint = HaoTheme.colors.inkSoft,
                alignment = alignment,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
