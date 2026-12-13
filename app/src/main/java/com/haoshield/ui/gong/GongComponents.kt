package com.haoshield.ui.gong

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haoshield.ui.components.HaoSelectionDot
import com.haoshield.ui.theme.HaoTheme

/** The Settings switch, quieted to the palette. */
@Composable
internal fun GongSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = if (contentDescription != null) {
            Modifier.semantics { this.contentDescription = contentDescription }
        } else {
            Modifier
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

@Composable
internal fun GongToggleRow(
    title: String,
    description: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = HaoTheme.spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
            description?.let {
                Text(text = it, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
            }
        }
        Spacer(modifier = Modifier.width(HaoTheme.spacing.md))
        GongSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun GongChoiceRow(
    title: String,
    description: String?,
    selected: Boolean,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = HaoTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HaoSelectionDot(selected = selected)
        Spacer(modifier = Modifier.width(HaoTheme.spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
            description?.let {
                Text(text = it, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
            }
        }
        trailing?.invoke()
    }
}

@Composable
internal fun GongLinkRow(title: String, description: String? = null, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = HaoTheme.spacing.sm),
    ) {
        Text(text = title, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
        description?.let {
            Text(text = it, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
        }
    }
}

/** A quiet word-link, for "Listen", "Remove", "Change". */
@Composable
internal fun GongSmallLink(text: String, onClick: () -> Unit, contentDescription: String? = null) {
    TextButton(
        onClick = onClick,
        modifier = if (contentDescription != null) {
            Modifier.semantics { this.contentDescription = contentDescription }
        } else {
            Modifier
        },
    ) {
        Text(text = text, style = HaoTheme.type.caption, color = HaoTheme.colors.ink)
    }
}

/** "−  5 minutes  +": a value nudged one step at a time. */
@Composable
internal fun GongStepper(
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    canDecrease: Boolean,
    canIncrease: Boolean,
    what: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            onClick = onDecrease,
            enabled = canDecrease,
            modifier = Modifier.semantics { contentDescription = "Less $what" },
        ) {
            Text(
                text = "−",
                style = HaoTheme.type.heading,
                color = if (canDecrease) HaoTheme.colors.ink else HaoTheme.colors.stone,
            )
        }
        Text(text = value, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
        TextButton(
            onClick = onIncrease,
            enabled = canIncrease,
            modifier = Modifier.semantics { contentDescription = "More $what" },
        ) {
            Text(
                text = "+",
                style = HaoTheme.type.heading,
                color = if (canIncrease) HaoTheme.colors.ink else HaoTheme.colors.stone,
            )
        }
    }
}

/** A small round mark for a day or a choice, filled in ink when chosen. */
@Composable
internal fun GongRoundChoice(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(38.dp)
            .then(
                if (selected) {
                    Modifier.background(HaoTheme.colors.ink, CircleShape)
                } else {
                    Modifier.border(1.dp, HaoTheme.colors.inkSoft, CircleShape)
                },
            )
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription +
                    if (selected) ", chosen" else ", not chosen"
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = HaoTheme.type.caption,
            color = if (selected) HaoTheme.colors.paper else HaoTheme.colors.ink,
        )
    }
}

/** A quiet panel for the one thing on a screen that needs the person to act. */
@Composable
internal fun GongNoticePanel(text: String, action: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = HaoTheme.spacing.md)
            .background(HaoTheme.colors.stone, HaoTheme.shapes.panel)
            .padding(HaoTheme.spacing.md),
    ) {
        Text(text = text, style = HaoTheme.type.caption, color = HaoTheme.colors.ink)
        TextButton(onClick = onAction, modifier = Modifier.padding(top = HaoTheme.spacing.xs)) {
            Text(text = action, style = HaoTheme.type.caption, color = HaoTheme.colors.ink)
        }
    }
}
