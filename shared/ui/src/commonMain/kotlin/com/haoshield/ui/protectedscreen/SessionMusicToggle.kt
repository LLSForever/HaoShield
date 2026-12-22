package com.haoshield.ui.protectedscreen

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haoshield.ui.theme.HaoTheme

/** The quiet note and pause marks for the session's sound. */
@Composable
fun SessionMusicToggle(
    isPlaying: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onToggle,
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics {
                contentDescription = if (isPlaying) "Pause the session's sound" else "Play the session's sound"
            },
    ) {
        Text(
            text = if (isPlaying) "❚❚" else "♪",
            style = if (isPlaying) HaoTheme.type.caption else HaoTheme.type.voice,
            color = if (isPlaying) HaoTheme.colors.ink else HaoTheme.colors.inkFaint,
        )
    }
}
