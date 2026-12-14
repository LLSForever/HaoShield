package com.haoshield.ui.gong

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.data.gong.GongTimeFormat
import com.haoshield.domain.gong.GongPlanner
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.GongSound
import com.haoshield.domain.gong.GongTime
import com.haoshield.domain.gong.GongTimeBasis
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoSectionLabel
import com.haoshield.ui.components.HaoTextField
import com.haoshield.ui.theme.HaoTheme
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun GongEditorScreen(
    onNavigateBack: () -> Unit,
    viewModel: GongEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) { viewModel.closed.collect { onNavigateBack() } }
    DisposableEffect(Unit) { onDispose { viewModel.onStopListening() } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        HaoBackLink(onClick = onNavigateBack)

        val schedule = uiState.schedule
        when {
            !uiState.loaded -> Unit
            schedule == null -> Text(
                text = "This schedule has been removed.",
                style = HaoTheme.type.body,
                color = HaoTheme.colors.inkSoft,
                modifier = Modifier.padding(top = HaoTheme.spacing.lg),
            )
            else -> EditorContent(schedule = schedule, viewModel = viewModel)
        }
        Spacer(modifier = Modifier.height(HaoTheme.spacing.xl))
    }
}

@Composable
private fun EditorContent(schedule: GongSchedule, viewModel: GongEditorViewModel) {
    val context = LocalContext.current
    var editingTime by remember { mutableStateOf<GongTime?>(null) }
    var addingTime by rememberSaveable { mutableStateOf(false) }
    var pickingZone by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    Text(
        text = schedule.name.ifBlank { "Untitled gong" },
        style = HaoTheme.type.display,
        color = HaoTheme.colors.ink,
        modifier = Modifier.padding(top = HaoTheme.spacing.sm),
    )

    HaoSectionLabel("NAME")
    HaoTextField(
        value = schedule.name,
        onValueChange = viewModel::onName,
        placeholder = "What this gong is for",
        modifier = Modifier.fillMaxWidth(),
    )
    GongToggleRow(
        title = "On",
        description = if (schedule.enabled) "Sounds at the times below" else "Kept, but silent",
        checked = schedule.enabled,
        onCheckedChange = viewModel::onEnabled,
    )

    // --- TIMES ---
    HaoSectionLabel("TIMES", topDivider = true)
    val now = Instant.now()
    val phoneZone = ZoneId.systemDefault()
    schedule.times.forEach { time ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = HaoTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(role = Role.Button, onClickLabel = "Change time") { editingTime = time },
            ) {
                Text(
                    text = GongTimeFormat.format(context, LocalTime.of(time.hour, time.minute)),
                    style = HaoTheme.type.heading,
                    color = if (time.enabled) HaoTheme.colors.ink else HaoTheme.colors.inkSoft,
                )
                if (schedule.basis is GongTimeBasis.Zone) {
                    val yours = GongPlanner.nextLocalTime(schedule, time, now, phoneZone)
                    Text(
                        text = "${GongTimeFormat.format(context, yours)} your time",
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkSoft,
                    )
                }
            }
            GongSmallLink(
                text = "Remove",
                onClick = { viewModel.onRemoveTime(time.id) },
                contentDescription = "Remove ${GongTimeFormat.format(context, LocalTime.of(time.hour, time.minute))}",
            )
            GongSwitch(
                checked = time.enabled,
                onCheckedChange = { viewModel.onTimeEnabled(time.id, it) },
                contentDescription = GongTimeFormat.format(context, LocalTime.of(time.hour, time.minute)),
            )
        }
    }
    if (schedule.times.isEmpty()) {
        Text(
            text = "No times yet.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(vertical = HaoTheme.spacing.xs),
        )
    }
    if (schedule.times.size < GongSchedule.MAX_TIMES) {
        GongLinkRow(title = "Add a time", onClick = { addingTime = true })
    }

    // --- CLOCK ---
    HaoSectionLabel("CLOCK", topDivider = true)
    GongChoiceRow(
        title = "Your phone's time",
        description = "The time stays the same wherever you travel",
        selected = schedule.basis == GongTimeBasis.Local,
        onClick = { viewModel.onBasis(GongTimeBasis.Local) },
    )
    val zone = schedule.basis as? GongTimeBasis.Zone
    GongChoiceRow(
        title = zone?.let { GongDescriptions.clock(it) } ?: "A set time zone",
        description = "One moment kept around the world. Your phone works out the local time, " +
            "with daylight saving",
        selected = zone != null,
        onClick = { if (zone == null) pickingZone = true },
        trailing = { GongSmallLink(text = "Change", onClick = { pickingZone = true }) },
    )

    // --- DAYS ---
    HaoSectionLabel("DAYS", topDivider = true)
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = HaoTheme.spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        DayOfWeek.entries.forEach { day ->
            GongRoundChoice(
                text = day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                selected = day in schedule.days,
                onClick = { viewModel.onToggleDay(day) },
                contentDescription = day.getDisplayName(TextStyle.FULL, Locale.getDefault()),
            )
        }
    }
    if (zone != null) {
        Text(
            text = "Days are read on ${GongDescriptions.zoneName(zone.zoneId)} time.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
        )
    }

    // --- SITTING ---
    HaoSectionLabel("SITTING", topDivider = true)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "Parts", style = HaoTheme.type.body, color = HaoTheme.colors.ink)
            Text(
                text = GongDescriptions.sitting(schedule),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
        }
        GongStepper(
            value = schedule.segments.size.toString(),
            onDecrease = { viewModel.onSegmentCount(schedule.segments.size - 1) },
            onIncrease = { viewModel.onSegmentCount(schedule.segments.size + 1) },
            canDecrease = schedule.segments.isNotEmpty(),
            canIncrease = schedule.segments.size < GongSchedule.MAX_SEGMENTS,
            what = "parts",
        )
    }
    schedule.segments.forEachIndexed { index, segment ->
        Column(modifier = Modifier.padding(top = HaoTheme.spacing.sm)) {
            HaoTextField(
                value = segment.label,
                onValueChange = { viewModel.onSegmentLabel(index, it) },
                placeholder = "Part ${index + 1}",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Length",
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.inkSoft,
                    modifier = Modifier.weight(1f),
                )
                GongStepper(
                    value = GongDescriptions.minutes(segment.minutes),
                    onDecrease = { viewModel.onSegmentMinutes(index, segment.minutes - 1) },
                    onIncrease = { viewModel.onSegmentMinutes(index, segment.minutes + 1) },
                    canDecrease = segment.minutes > 1,
                    canIncrease = segment.minutes < GongSchedule.MAX_SEGMENT_MINUTES,
                    what = "time for part ${index + 1}",
                )
            }
        }
    }
    if (schedule.segments.isNotEmpty()) {
        GongToggleRow(
            title = "Gong at the start",
            description = null,
            checked = schedule.gongAtStart,
            onCheckedChange = viewModel::onGongAtStart,
        )
        if (schedule.segments.size > 1) {
            GongToggleRow(
                title = "Gong at each change",
                description = "Between one part and the next",
                checked = schedule.gongBetweenSegments,
                onCheckedChange = viewModel::onGongBetween,
            )
        }
        GongToggleRow(
            title = "Gong at the end",
            description = null,
            checked = schedule.gongAtEnd,
            onCheckedChange = viewModel::onGongAtEnd,
        )
    }

    Text(
        text = "A reminder beforehand",
        style = HaoTheme.type.body,
        color = HaoTheme.colors.ink,
        modifier = Modifier.padding(top = HaoTheme.spacing.md),
    )
    Text(
        text = if (schedule.preAlertMinutes == 0) {
            "None"
        } else {
            "A notice and a softer sound, ${GongDescriptions.minutes(schedule.preAlertMinutes)} before"
        },
        style = HaoTheme.type.caption,
        color = HaoTheme.colors.inkSoft,
    )
    Row(
        modifier = Modifier.padding(vertical = HaoTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(HaoTheme.spacing.sm),
    ) {
        GongSchedule.PRE_ALERT_CHOICES.forEach { minutes ->
            GongRoundChoice(
                text = if (minutes == 0) "–" else minutes.toString(),
                selected = schedule.preAlertMinutes == minutes,
                onClick = { viewModel.onPreAlert(minutes) },
                contentDescription = if (minutes == 0) {
                    "No reminder beforehand"
                } else {
                    "${GongDescriptions.minutes(minutes)} before"
                },
            )
        }
    }

    // The reminder's own sound, so it is never taken for the sitting's first gong.
    if (schedule.preAlertMinutes > 0) {
        Text(
            text = "Reminder sound",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
        )
        GongSound.entries.forEach { sound ->
            GongChoiceRow(
                title = sound.displayName,
                description = null,
                selected = schedule.preAlertSound == sound,
                onClick = { viewModel.onPreAlertSound(sound) },
                trailing = {
                    GongSmallLink(
                        text = "Listen",
                        onClick = { viewModel.onListen(sound) },
                        contentDescription = "Listen to ${sound.displayName} as the reminder",
                    )
                },
            )
        }
    }

    // --- SOUND ---
    HaoSectionLabel("SOUND", topDivider = true)
    GongSound.entries.forEach { sound ->
        GongChoiceRow(
            title = sound.displayName,
            description = sound.description,
            selected = schedule.sound == sound,
            onClick = { viewModel.onSound(sound) },
            trailing = {
                GongSmallLink(
                    text = "Listen",
                    onClick = { viewModel.onListen(sound) },
                    contentDescription = "Listen to ${sound.displayName}",
                )
            },
        )
    }
    Text(
        text = "Volume · ${(schedule.volume * 100).roundToInt()}% of your alarm volume",
        style = HaoTheme.type.caption,
        color = HaoTheme.colors.inkSoft,
        modifier = Modifier.padding(top = HaoTheme.spacing.md),
    )
    Slider(
        value = schedule.volume,
        onValueChange = viewModel::onVolume,
        onValueChangeFinished = { viewModel.onListen(schedule.sound) },
        valueRange = 0.1f..1f,
        colors = SliderDefaults.colors(
            thumbColor = HaoTheme.colors.ink,
            activeTrackColor = HaoTheme.colors.ink,
            inactiveTrackColor = HaoTheme.colors.stone,
        ),
    )
    GongToggleRow(
        title = "Sound when the phone is silent",
        description = if (schedule.ringWhenSilent) {
            "Like an alarm, it sounds through silent and Do Not Disturb"
        } else {
            "On silent or Do Not Disturb, only the notice appears"
        },
        checked = schedule.ringWhenSilent,
        onCheckedChange = viewModel::onRingWhenSilent,
    )

    // --- DELETE ---
    Spacer(modifier = Modifier.height(HaoTheme.spacing.lg))
    TextButton(onClick = { confirmingDelete = true }) {
        Text(text = "Delete this schedule", style = HaoTheme.type.caption, color = HaoTheme.colors.seal)
    }

    // --- Dialogs ---
    editingTime?.let { time ->
        GongTimeDialog(
            title = "Change time",
            initial = LocalTime.of(time.hour, time.minute),
            onDismiss = { editingTime = null },
            onConfirm = { hour, minute ->
                viewModel.onChangeTime(time.id, hour, minute)
                editingTime = null
            },
        )
    }
    if (addingTime) {
        GongTimeDialog(
            title = "Add a time",
            initial = LocalTime.of(7, 0),
            onDismiss = { addingTime = false },
            onConfirm = { hour, minute ->
                viewModel.onAddTime(hour, minute)
                addingTime = false
            },
        )
    }
    if (pickingZone) {
        GongZoneDialog(
            zones = remember { viewModel.zoneChoices() },
            current = zone?.zoneId,
            onDismiss = { pickingZone = false },
            onPick = {
                viewModel.onBasis(GongTimeBasis.Zone(it))
                pickingZone = false
            },
        )
    }
    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(text = "Delete ${schedule.name.ifBlank { "this schedule" }}?", style = HaoTheme.type.heading) },
            text = {
                Text(
                    text = "Its times and settings go with it. You can add the preset again later.",
                    style = HaoTheme.type.body,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDelete = false
                    viewModel.onDelete()
                }) {
                    Text(text = "Delete", color = HaoTheme.colors.seal)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) {
                    Text(text = "Keep", color = HaoTheme.colors.ink)
                }
            },
            containerColor = HaoTheme.colors.paperRaised,
            titleContentColor = HaoTheme.colors.ink,
            textContentColor = HaoTheme.colors.inkSoft,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GongTimeDialog(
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

@Composable
private fun GongZoneDialog(
    zones: List<String>,
    current: String?,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(query, zones) {
        val q = query.trim().replace(' ', '_')
        if (q.isEmpty()) {
            zones
        } else {
            // Search by the name people use as well as the zone's own: "Beijing" finds Asia/Shanghai.
            zones.filter { it.contains(q, ignoreCase = true) || GongDescriptions.zoneName(it).contains(query.trim(), ignoreCase = true) }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Which time zone?", style = HaoTheme.type.heading) },
        text = {
            Column {
                HaoTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search a city",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(HaoTheme.spacing.sm))
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(shown, key = { it }) { id ->
                        GongChoiceRow(
                            title = GongDescriptions.zoneName(id),
                            description = id,
                            selected = id == current,
                            onClick = { onPick(id) },
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "Cancel", color = HaoTheme.colors.inkSoft) }
        },
        containerColor = HaoTheme.colors.paperRaised,
        titleContentColor = HaoTheme.colors.ink,
    )
}
