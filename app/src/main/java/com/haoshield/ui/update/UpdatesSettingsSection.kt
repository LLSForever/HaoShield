package com.haoshield.ui.update

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.data.update.UpdateState
import com.haoshield.ui.components.HaoSectionLabel
import com.haoshield.ui.theme.HaoTheme

/**
 * Settings' "Updates" section: which build this is, whether to look for newer test builds when
 * the app opens, and a way to look now. A build made on a computer has nothing to compare, so
 * it only says so.
 */
@Composable
fun UpdatesSettingsSection(
    showHeading: Boolean = true,
    viewModel: UpdateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val autoCheck by viewModel.autoCheck.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    if (showHeading) {
        HaoSectionLabel("UPDATES", topDivider = true)
    }
    Text(
        text = "This phone has ${viewModel.installedVersionName}",
        style = HaoTheme.type.body,
        color = HaoTheme.colors.ink,
        modifier = Modifier.padding(vertical = HaoTheme.spacing.sm),
    )
    if (!viewModel.enabled) {
        Text(
            text = "Updates come with the test builds from GitHub. This copy was built on a " +
                "computer, so it doesn't look for them.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(bottom = HaoTheme.spacing.sm),
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = HaoTheme.spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "Look for new builds", style = HaoTheme.type.body, color = HaoTheme.colors.ink)
            Text(
                text = "When the app opens, at most every few hours, it asks GitHub for the " +
                    "newest test build. Nothing about you is sent.",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
        }
        Switch(
            checked = autoCheck,
            onCheckedChange = viewModel::setAutoCheck,
            colors = SwitchDefaults.colors(
                checkedTrackColor = HaoTheme.colors.ink,
                checkedThumbColor = HaoTheme.colors.paper,
                uncheckedTrackColor = HaoTheme.colors.stone,
                uncheckedThumbColor = HaoTheme.colors.paperRaised,
                uncheckedBorderColor = HaoTheme.colors.inkSoft,
            ),
        )
    }

    UpdateLine(
        state = state,
        viewModel = viewModel,
        centred = false,
        offerNotNow = false,
        modifier = Modifier.padding(vertical = HaoTheme.spacing.xs),
    )

    val busy = state is UpdateState.Checking || state is UpdateState.CheckingAgain ||
        state is UpdateState.Downloading || state is UpdateState.Installing
    if (!busy) {
        Text(
            text = "Look now",
            style = HaoTheme.type.body,
            color = HaoTheme.colors.ink,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = viewModel::checkNow)
                .padding(vertical = HaoTheme.spacing.sm),
        )
    }
}
