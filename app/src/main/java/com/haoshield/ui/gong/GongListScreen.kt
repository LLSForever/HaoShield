package com.haoshield.ui.gong

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.data.gong.GongTimeFormat
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoSectionLabel
import com.haoshield.ui.theme.HaoTheme
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Composable
fun GongListScreen(
    onNavigateBack: () -> Unit,
    onOpenSchedule: (String) -> Unit,
    viewModel: GongListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshPermission() }

    LaunchedEffect(viewModel) {
        viewModel.openSchedule.collect(onOpenSchedule)
    }

    // The notice that names the part under way needs this on Android 13+. Asked when a schedule is
    // switched on, which is when it starts to mean something; the gong sounds either way.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    fun toggle(schedule: GongSchedule, enabled: Boolean) {
        if (enabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.onToggle(schedule, enabled)
    }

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
            text = "Schedules",
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
        )
        Text(
            text = "A gong at the times you keep. It sounds at your alarm volume.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
        )

        if (!uiState.ringsOnTime && uiState.schedules.any { it.enabled }) {
            GongNoticePanel(
                text = "Android needs your permission to sound the gong on the minute. Without " +
                    "it a gong can arrive several minutes late, and the parts of a sitting " +
                    "won't keep time.",
                action = "Allow exact timing",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        }
                    }
                },
            )
        }

        uiState.nextRing?.let { ring ->
            val schedule = uiState.schedules.firstOrNull { it.id == ring.sitting.scheduleId }
            if (schedule != null) {
                Text(
                    text = "Next: ${schedule.name} at ${GongTimeFormat.format(context, ring.at)}" +
                        dayHint(ring.at),
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.ink,
                    modifier = Modifier.padding(top = HaoTheme.spacing.md),
                )
            }
        }

        HaoSectionLabel("SCHEDULES", topDivider = true)
        if (uiState.loaded && uiState.schedules.isEmpty()) {
            Text(
                text = "No schedules yet. Add one below.",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
                modifier = Modifier.padding(vertical = HaoTheme.spacing.sm),
            )
        }
        uiState.schedules.forEach { schedule ->
            ScheduleRow(
                schedule = schedule,
                onOpen = { onOpenSchedule(schedule.id) },
                onToggle = { toggle(schedule, it) },
            )
        }

        HaoSectionLabel("ADD", topDivider = true)
        uiState.presets.forEach { preset ->
            GongLinkRow(
                title = preset.title,
                description = preset.description,
                onClick = { viewModel.onAddPreset(preset.id) },
            )
        }
        GongLinkRow(
            title = "A schedule of your own",
            description = "Your own times, parts and sound, on any clock.",
            onClick = viewModel::onAddBlank,
        )

        Spacer(modifier = Modifier.height(HaoTheme.spacing.xl))
    }
}

@Composable
private fun ScheduleRow(
    schedule: GongSchedule,
    onOpen: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Edit", onClick = onOpen)
            .padding(vertical = HaoTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = schedule.name.ifBlank { "Untitled gong" },
                style = HaoTheme.type.body,
                color = if (schedule.enabled) HaoTheme.colors.ink else HaoTheme.colors.inkSoft,
            )
            Text(
                text = GongDescriptions.times(context, schedule),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
            )
            Text(
                text = GongDescriptions.shape(schedule),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkFaint,
            )
        }
        Spacer(modifier = Modifier.width(HaoTheme.spacing.md))
        GongSwitch(
            checked = schedule.enabled,
            onCheckedChange = onToggle,
            contentDescription = schedule.name,
        )
    }
}

/** " tomorrow", or nothing for today: enough to tell 1:55 am tonight from 1:55 am tomorrow. */
private fun dayHint(at: Instant): String {
    val zone = ZoneId.systemDefault()
    val days = ChronoUnit.DAYS.between(
        Instant.now().atZone(zone).toLocalDate(),
        at.atZone(zone).toLocalDate(),
    )
    return when (days) {
        0L -> ""
        1L -> " tomorrow"
        else -> " on " + at.atZone(zone).dayOfWeek
            .getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
    }
}
