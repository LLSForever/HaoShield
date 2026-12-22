package com.haoshield.ui.protectedscreen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.haoshield.ui.theme.HaoTheme

/**
 * A small tab on the lower left of a running session, for the three practice methods.
 * Shown only on the practice path: the quiet path and the learn-more path keep these closed.
 */
@Composable
fun PracticeDock(
    onRead: () -> Unit,
    onGong: () -> Unit,
    onPractice: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
            .background(HaoTheme.colors.paperRaised)
            .padding(vertical = HaoTheme.spacing.sm, horizontal = HaoTheme.spacing.md),
    ) {
        DockLink("Read", enabled, onRead)
        DockLink("Gong", enabled, onGong)
        DockLink("Practise", enabled, onPractice)
    }
}

@Composable
private fun DockLink(label: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        modifier = Modifier
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = label,
                onClick = onClick,
            )
            .padding(vertical = HaoTheme.spacing.sm),
        style = HaoTheme.type.caption,
        color = HaoTheme.colors.inkFaint,
    )
}
