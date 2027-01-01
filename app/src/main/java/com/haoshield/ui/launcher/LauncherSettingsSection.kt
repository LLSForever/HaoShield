package com.haoshield.ui.launcher

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.data.launcher.BubbleSide
import com.haoshield.ui.components.HaoSelectionDot
import com.haoshield.ui.theme.HaoTheme

/** Home-screen bubble settings. Shown under App and updates, beside the home-screen switch. */
@Composable
fun LauncherSettingsSection(
    viewModel: LauncherViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Text(
        text = "Bubble side",
        style = HaoTheme.type.body,
        color = HaoTheme.colors.ink,
        modifier = Modifier.padding(top = HaoTheme.spacing.md),
    )
    Text(
        text = "The faint sliver sits on this edge. Right is the default.",
        style = HaoTheme.type.caption,
        color = HaoTheme.colors.inkSoft,
    )
    SideRow("Right", state.bubbleSide == BubbleSide.RIGHT) { viewModel.setBubbleSide(BubbleSide.RIGHT) }
    SideRow("Left", state.bubbleSide == BubbleSide.LEFT) { viewModel.setBubbleSide(BubbleSide.LEFT) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = HaoTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Show the quiet line", style = HaoTheme.type.body, color = HaoTheme.colors.ink)
            Text(
                text = "The next gong, or the session line, under the clock.",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
        }
        Switch(
            checked = state.quietLine,
            onCheckedChange = viewModel::setQuietLine,
            colors = SwitchDefaults.colors(
                checkedTrackColor = HaoTheme.colors.ink,
                checkedThumbColor = HaoTheme.colors.paper,
                uncheckedTrackColor = HaoTheme.colors.stone,
                uncheckedThumbColor = HaoTheme.colors.paperRaised,
                uncheckedBorderColor = HaoTheme.colors.inkSoft,
            ),
        )
    }

    Text(
        text = "Hidden apps",
        style = HaoTheme.type.body,
        color = HaoTheme.colors.ink,
        modifier = Modifier.padding(top = HaoTheme.spacing.sm),
    )
    if (state.hidden.isEmpty()) {
        Text(
            text = "None hidden. A long press in the app panel can hide one.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(bottom = HaoTheme.spacing.sm),
        )
    } else {
        state.hidden.forEach { app ->
            Text(
                text = "Show ${app.label}",
                style = HaoTheme.type.body,
                color = HaoTheme.colors.ink,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { viewModel.restore(app) }
                    .padding(vertical = HaoTheme.spacing.sm),
            )
        }
    }
}

@Composable
private fun SideRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = HaoTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HaoSelectionDot(selected = selected)
        Text(
            text = label,
            style = HaoTheme.type.body,
            color = HaoTheme.colors.ink,
            modifier = Modifier.padding(start = HaoTheme.spacing.md),
        )
    }
}
