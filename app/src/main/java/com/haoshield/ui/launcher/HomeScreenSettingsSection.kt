package com.haoshield.ui.launcher

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.haoshield.data.launcher.HomeScreenRole
import com.haoshield.ui.components.HaoSectionLabel
import com.haoshield.ui.theme.HaoTheme

/**
 * Settings' "Home screen" section. One switch offers Hǎo Shield as a home app and opens Android's
 * own screen to choose it; turning it off withdraws the offer and opens the phone's home app page
 * so another launcher can be picked. The choice itself is only ever made in Android's screens.
 */
@Composable
fun HomeScreenSettingsSection(showHeading: Boolean = true) {
    val context = LocalContext.current
    val role = remember(context) { HomeScreenRole(context) }
    var offered by remember { mutableStateOf(role.isOffered()) }
    var chosen by remember { mutableStateOf(role.isChosen()) }

    fun refresh() {
        offered = role.isOffered()
        chosen = role.isChosen()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }

    val system = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { refresh() }

    fun open(intent: Intent) {
        try {
            system.launch(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                system.launch(role.fallbackIntent())
            } catch (_: ActivityNotFoundException) {
                refresh()
            }
        }
    }

    if (showHeading) {
        HaoSectionLabel("HOME SCREEN", topDivider = true)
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
            Text(
                text = "Use as your home screen",
                style = HaoTheme.type.body,
                color = HaoTheme.colors.ink,
            )
            Text(
                text = when {
                    offered && chosen ->
                        "Home opens on the temple, with your apps one step away. Turn this off " +
                            "to go back to your usual home screen."
                    offered ->
                        "Not chosen yet. Your phone asks which home screen to use."
                    else ->
                        "Optional. Home opens on the temple, with a quiet list of your apps. You " +
                            "can go back to your usual home screen at any time."
                },
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
        }
        Switch(
            checked = offered,
            onCheckedChange = { on ->
                val wasChosen = chosen
                role.setOffered(on)
                if (on) {
                    open(role.chooseIntent())
                } else if (wasChosen) {
                    open(role.homeSettingsIntent())
                }
                refresh()
            },
            colors = SwitchDefaults.colors(
                checkedTrackColor = HaoTheme.colors.ink,
                checkedThumbColor = HaoTheme.colors.paper,
                uncheckedTrackColor = HaoTheme.colors.stone,
                uncheckedThumbColor = HaoTheme.colors.paperRaised,
                uncheckedBorderColor = HaoTheme.colors.inkSoft,
            ),
        )
    }
    if (offered && !chosen) {
        Text(
            text = "Choose Hǎo Shield as your home screen",
            style = HaoTheme.type.body,
            color = HaoTheme.colors.ink,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { open(role.chooseIntent()) }
                .padding(vertical = HaoTheme.spacing.sm),
        )
    }
}
