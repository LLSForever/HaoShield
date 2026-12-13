package com.haoshield.ui.websites

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.domain.websites.WebsitePresets
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoSectionLabel
import com.haoshield.ui.components.HaoSelectionDot
import com.haoshield.ui.components.HaoTextField
import com.haoshield.ui.theme.HaoTheme
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Websites in browsers. The blocking service reads the address bar of the phone's browsers and
 * rests the listed sites during protected time, during set hours, and once the day's allowance is
 * spent. A written note opens a site for fifteen minutes, as it does for an app.
 */
@Composable
fun WebsitesScreen(
    onNavigateBack: () -> Unit,
    viewModel: WebsitesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val rules = uiState.rules
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    var typed by rememberSaveable { mutableStateOf("") }
    var typedWrong by rememberSaveable { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        HaoBackLink(onClick = onNavigateBack)

        Text(
            text = "Websites",
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
        )
        Text(
            text = "Rest the sites you choose in your phone's browsers, the way blocked apps rest.",
            style = HaoTheme.type.body,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(top = HaoTheme.spacing.xs, bottom = HaoTheme.spacing.md),
        )

        if (!uiState.loaded) return@Column

        WebsiteToggleRow(
            title = "Rest websites",
            description = "The sites below rest during protected time, and as you set here",
            checked = rules.enabled,
            onCheckedChange = viewModel::onEnabled,
        )
        if (rules.enabled && !uiState.serviceOn) {
            Text(
                text = "The blocking service is off, so nothing rests yet. Turn it on in Permissions.",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.ink,
                modifier = Modifier.padding(vertical = HaoTheme.spacing.xs),
            )
        }

        // --- SITES ---
        HaoSectionLabel("SITES", topDivider = true)
        WebsitePresets.groups.forEach { group ->
            val allOn = group.hosts.all { it in rules.hosts }
            WebsiteDotRow(
                title = group.displayName,
                description = if (allOn) "All on" else null,
                selected = allOn,
                onClick = { viewModel.onToggleGroup(group) },
                emphasis = true,
            )
            group.hosts.forEach { host ->
                WebsiteDotRow(
                    title = host,
                    selected = host in rules.hosts,
                    onClick = { viewModel.onToggleHost(host) },
                    modifier = Modifier.padding(start = HaoTheme.spacing.lg),
                )
            }
        }
        if (uiState.ownHosts.isNotEmpty()) {
            Text(
                text = "Your own",
                style = HaoTheme.type.body,
                color = HaoTheme.colors.ink,
                modifier = Modifier.padding(top = HaoTheme.spacing.sm),
            )
            uiState.ownHosts.forEach { host ->
                WebsiteDotRow(
                    title = host,
                    description = "Tap to take it off the list",
                    selected = true,
                    onClick = { viewModel.onToggleHost(host) },
                    modifier = Modifier.padding(start = HaoTheme.spacing.lg),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = HaoTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HaoTextField(
                value = typed,
                onValueChange = {
                    typed = it
                    typedWrong = false
                },
                placeholder = "Add a site, like example.com",
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    if (viewModel.onAddHost(typed)) typed = "" else typedWrong = true
                },
                enabled = typed.isNotBlank(),
            ) {
                Text(text = "Add", style = HaoTheme.type.body, color = HaoTheme.colors.ink)
            }
        }
        if (typedWrong) {
            Text(
                text = "That doesn't look like a site's address. Try something like example.com.",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.ink,
            )
        }
        Text(
            text = "A site's own subdomains rest with it, so m.facebook.com rests with facebook.com.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(top = HaoTheme.spacing.xs),
        )

        // --- SET HOURS ---
        HaoSectionLabel("SET HOURS", topDivider = true)
        WebsiteToggleRow(
            title = "Also rest them at set hours",
            description = "Even when no session is running",
            checked = rules.restHours.enabled,
            onCheckedChange = viewModel::onHoursEnabled,
        )
        if (rules.restHours.enabled) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = HaoTheme.spacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                DayOfWeek.entries.forEach { day ->
                    WebsiteRoundChoice(
                        text = day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        selected = day in rules.restHours.days,
                        onClick = { viewModel.onToggleDay(day) },
                        contentDescription = day.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                    )
                }
            }
            val start = minuteToTime(rules.restHours.startMinute)
            val end = minuteToTime(rules.restHours.endMinute)
            WebsiteValueRow(title = "From", value = formatTime(start), onClick = { picking = "start" })
            WebsiteValueRow(title = "Until", value = formatTime(end), onClick = { picking = "end" })
            val note = when {
                start == end -> "The whole day, on the days chosen."
                end < start -> "Runs past midnight into the next morning."
                else -> null
            }
            note?.let { Text(text = it, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft) }
        }

        // --- DAILY ALLOWANCE ---
        HaoSectionLabel("DAILY ALLOWANCE", topDivider = true)
        WebsiteToggleRow(
            title = "A little time each day",
            description = "Outside protected time and set hours, the sites stay open until it's used",
            checked = rules.allowance.enabled,
            onCheckedChange = viewModel::onAllowanceEnabled,
        )
        if (rules.allowance.enabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Each day", style = HaoTheme.type.body, color = HaoTheme.colors.ink)
                    Text(
                        text = "Used today: ${uiState.usedTodayMillis / 60_000L} min",
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkSoft,
                    )
                }
                WebsiteStepper(
                    value = "${rules.allowance.minutes} min",
                    onDecrease = { viewModel.onAllowanceStep(up = false) },
                    onIncrease = { viewModel.onAllowanceStep(up = true) },
                    canDecrease = rules.allowance.minutes > WebsitesViewModel.STEP_MINUTES,
                    canIncrease = rules.allowance.minutes < WebsitesViewModel.MAX_SHOWN_MINUTES,
                )
            }
        }

        // --- GOOD TO KNOW ---
        HaoSectionLabel("GOOD TO KNOW", topDivider = true)
        Text(
            text = "This works in Chrome, Samsung Internet, Firefox, Edge, Brave, Opera, DuckDuckGo " +
                "and similar browsers, by reading the address bar. Links opened inside other apps, " +
                "and browsers it doesn't know, may slip past. A written note opens a site for " +
                "fifteen minutes. Nothing it reads leaves your phone.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(bottom = HaoTheme.spacing.xl),
        )
    }

    picking?.let { which ->
        val initial = minuteToTime(
            if (which == "start") rules.restHours.startMinute else rules.restHours.endMinute,
        )
        WebsiteTimeDialog(
            title = if (which == "start") "Rest from" else "Rest until",
            initial = initial,
            onDismiss = { picking = null },
            onConfirm = { hour, minute ->
                if (which == "start") viewModel.onStart(hour, minute) else viewModel.onEnd(hour, minute)
                picking = null
            },
        )
    }
}

private fun minuteToTime(minute: Int): LocalTime = LocalTime.of(minute / 60 % 24, minute % 60)

@Composable
private fun formatTime(time: LocalTime): String {
    val pattern = if (DateFormat.is24HourFormat(LocalContext.current)) "H:mm" else "h:mm a"
    return DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).format(time)
}

@Composable
private fun WebsiteSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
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
private fun WebsiteToggleRow(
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
        WebsiteSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun WebsiteDotRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    emphasis: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(vertical = if (emphasis) HaoTheme.spacing.sm else HaoTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HaoSelectionDot(selected = selected)
        Spacer(modifier = Modifier.width(HaoTheme.spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = HaoTheme.type.body,
                color = if (emphasis || selected) HaoTheme.colors.ink else HaoTheme.colors.inkSoft,
            )
            description?.let {
                Text(text = it, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
            }
        }
    }
}

@Composable
private fun WebsiteValueRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = HaoTheme.spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = title, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
        Text(text = value, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
    }
}

@Composable
private fun WebsiteRoundChoice(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
) {
    Box(
        modifier = Modifier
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

@Composable
private fun WebsiteStepper(
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    canDecrease: Boolean,
    canIncrease: Boolean,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            onClick = onDecrease,
            enabled = canDecrease,
            modifier = Modifier.semantics { contentDescription = "Less time" },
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
            modifier = Modifier.semantics { contentDescription = "More time" },
        ) {
            Text(
                text = "+",
                style = HaoTheme.type.heading,
                color = if (canIncrease) HaoTheme.colors.ink else HaoTheme.colors.stone,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebsiteTimeDialog(
    title: String,
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
) {
    val context = LocalContext.current
    val state = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = HaoTheme.type.heading) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour, state.minute) }) {
                Text(text = "Done", color = HaoTheme.colors.ink)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "Cancel", color = HaoTheme.colors.inkSoft) }
        },
        containerColor = HaoTheme.colors.paperRaised,
        titleContentColor = HaoTheme.colors.ink,
    )
}
