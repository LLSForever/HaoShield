package com.haoshield.ui.settings

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.haoshield.R
import com.haoshield.data.gong.GongLockPresenter
import com.haoshield.data.wallpaper.InkWallpaperService
import com.haoshield.data.service.accessibility.AccessibilityButtonAction
import com.haoshield.domain.model.BlockingMode
import com.haoshield.domain.model.ThemePreference
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.language.LanguageSettingsSection
import com.haoshield.ui.launcher.HomeScreenSettingsSection
import com.haoshield.ui.launcher.LauncherSettingsSection
import com.haoshield.ui.onboarding.WayInRows
import com.haoshield.ui.components.HaoSelectionDot
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme
import com.haoshield.ui.devnotes.DevNotesSettingsLink
import com.haoshield.ui.devnotes.DevNotesVersionLine
import com.haoshield.ui.update.UpdatesSettingsSection

@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToGuide: () -> Unit,
    onNavigateToPermissions: () -> Unit,
    onNavigateToIntro: () -> Unit,
    onNavigateToWhatItIs: () -> Unit,
    onNavigateToBlockedApps: () -> Unit,
    onNavigateToWebsites: () -> Unit,
    onLeaveWithoutShield: () -> Unit,
    onNavigateToDevNotes: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val way by viewModel.way.collectAsStateWithLifecycle()
    val doNotDisturb by viewModel.doNotDisturbSetting.collectAsStateWithLifecycle()
    val stayOnProtection by viewModel.stayOnProtectionSetting.collectAsStateWithLifecycle()
    val softBlock by viewModel.softBlockSetting.collectAsStateWithLifecycle()
    val context = LocalContext.current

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
            text = "Settings",
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
        )

        SettingsHeading("Protection and blocking")
        ModeRow(
            title = "Software Mode",
            description = "A lighter way to begin",
            selected = uiState.mode == BlockingMode.SOFTWARE,
            onClick = { viewModel.onSelectMode(BlockingMode.SOFTWARE) },
        )
        ModeRow(
            title = "Shield Mode",
            description = "Tap or scan your Shield to begin",
            selected = uiState.mode == BlockingMode.SHIELD,
            onClick = { viewModel.onSelectMode(BlockingMode.SHIELD) },
        )
        AnimatedVisibility(
            visible = uiState.mode == BlockingMode.SHIELD,
            enter = fadeIn(animationSpec = tween(HaoMotion.STANDARD)) +
                expandVertically(animationSpec = tween(HaoMotion.STANDARD)),
            exit = fadeOut(animationSpec = tween(HaoMotion.STANDARD)) +
                shrinkVertically(animationSpec = tween(HaoMotion.STANDARD)),
        ) {
            TextButton(
                onClick = onNavigateToGuide,
                modifier = Modifier.padding(start = HaoTheme.spacing.xl),
            ) {
                Text(
                    text = if (uiState.hasAnyToken) {
                        buildString {
                            append(registeredSummary(uiState.hasNfcToken, uiState.hasQrToken))
                            append(" · Make another")
                        }
                    } else {
                        "Register your Shield"
                    },
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.ink,
                )
            }
        }

        uiState.blockedGroups.forEach { group ->
            InfoRow(
                title = group.name,
                trailing = "${group.count} apps",
            )
        }
        LinkRow(title = "Edit blocked apps", onClick = onNavigateToBlockedApps)

        ToggleRow(
            title = "Soft block social media",
            description = when {
                softBlock.enabled && !softBlock.accessibilityEnabled ->
                    "Waiting for Hǎo Shield to be turned on in Accessibility settings"
                softBlock.enabled && !softBlock.overlayGranted ->
                    "Waiting for permission to show the calm screen over other apps"
                else ->
                    "Rests chosen social apps and sites even when no session is running. " +
                        "A short intention opens one for 15 minutes."
            },
            checked = softBlock.enabled,
            onCheckedChange = { enabled ->
                if (viewModel.onToggleSoftBlockSocial(enabled)) {
                    when {
                        !softBlock.accessibilityEnabled ->
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        else ->
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                    }
                }
            },
        )
        if (softBlock.enabled && !softBlock.accessibilityEnabled) {
            LinkRow(
                title = "Open Accessibility settings",
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
            )
        }
        if (softBlock.enabled && softBlock.accessibilityEnabled && !softBlock.overlayGranted) {
            LinkRow(
                title = "Allow display over other apps",
                onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                },
            )
        }

        LinkRow(title = "Websites in browsers", onClick = onNavigateToWebsites)

        ToggleRow(
            title = "Strict blocking",
            description = if (uiState.rootAvailable) {
                "Truly suspend blocked apps at the system level during a session — they can't open " +
                    "at all. You'll be asked to grant root the first time a session starts. Takes " +
                    "effect from the next session."
            } else {
                "Requires a rooted device. Without root, Hǎo Shield uses the calm cover-screen, " +
                    "which a determined tap can still slip past."
            },
            checked = uiState.strictBlocking,
            onCheckedChange = viewModel::onToggleStrictBlocking,
            enabled = uiState.rootAvailable,
        )

        ToggleRow(
            title = "Snap back if I leave",
            description = when {
                stayOnProtection.locks.snapBackIfLeave && !stayOnProtection.accessibilityEnabled ->
                    "Waiting for Hǎo Shield to be turned on in Accessibility settings"
                else ->
                    "If you swipe to another app or the app switcher during protected time, " +
                        "Hǎo Shield brings you straight back. It uses the accessibility service, " +
                        "with no extra system pop-up."
            },
            checked = stayOnProtection.locks.snapBackIfLeave,
            onCheckedChange = viewModel::onToggleSnapBackIfLeave,
        )
        if (stayOnProtection.locks.snapBackIfLeave && !stayOnProtection.accessibilityEnabled) {
            LinkRow(
                title = "Open Accessibility settings",
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
            )
        }
        ToggleRow(
            title = "Pin screen",
            description = "Locks Home, Recents, and switching apps until the session ends.",
            checked = stayOnProtection.locks.pinScreen,
            onCheckedChange = viewModel::onTogglePinScreen,
        )
        Text(
            text = "Android asks you to confirm with one tap when a session starts, and holding " +
                "Back and Overview still unpins.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(vertical = HaoTheme.spacing.sm),
        )

        Text(
            text = "Accessibility button",
            style = HaoTheme.type.body,
            color = HaoTheme.colors.ink,
            modifier = Modifier.padding(top = HaoTheme.spacing.md, bottom = HaoTheme.spacing.xs),
        )
        ModeRow(
            title = "Open Hǎo Shield",
            description = "A tap brings the app forward",
            selected = uiState.accessibilityButtonAction == AccessibilityButtonAction.OPEN_APP,
            onClick = { viewModel.onSelectAccessibilityButtonAction(AccessibilityButtonAction.OPEN_APP) },
        )
        ModeRow(
            title = "Begin protected time",
            description = if (uiState.mode == BlockingMode.SHIELD) {
                "A tap opens the app ready for your Shield"
            } else {
                "A tap begins a session straight away"
            },
            selected = uiState.accessibilityButtonAction ==
                AccessibilityButtonAction.START_PROTECTED_TIME,
            onClick = {
                viewModel.onSelectAccessibilityButtonAction(
                    AccessibilityButtonAction.START_PROTECTED_TIME,
                )
            },
        )
        Text(
            text = "Optional. To use it, turn on Hǎo Shield button in your phone's Accessibility " +
                "settings; protected time works without it. While a session runs, the button " +
                "returns you to it. It never ends one.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(vertical = HaoTheme.spacing.sm),
        )

        if (way.opensPractice) {
            SettingsHeading("Reading")
            LanguageSettingsSection(showHeading = false)
        }

        SettingsHeading("Practice and sound")
        ToggleRow(
            title = "Ambient sound",
            description = "Soft background tones during a session",
            checked = uiState.ambientSound,
            onCheckedChange = viewModel::onToggleAmbientSound,
        )
        ToggleRow(
            title = "Do Not Disturb",
            description = when {
                doNotDisturb.enabled && !doNotDisturb.accessGranted ->
                    "Waiting for your phone to give Hǎo Shield Do Not Disturb access"
                else ->
                    "Quiet calls and notifications while protected time runs. Alarms can still sound. " +
                        "Each practice has its own switch."
            },
            checked = doNotDisturb.enabled,
            onCheckedChange = { enabled ->
                if (viewModel.onToggleDoNotDisturb(enabled)) {
                    context.startActivity(viewModel.doNotDisturbAccessIntent())
                }
            },
        )
        if (doNotDisturb.enabled && !doNotDisturb.accessGranted) {
            LinkRow(
                title = "Allow Do Not Disturb access",
                onClick = { context.startActivity(viewModel.doNotDisturbAccessIntent()) },
            )
        }

        SettingsHeading("Appearance")
        ModeRow(
            title = "Follow system",
            description = "Match your device's light or dark setting",
            selected = uiState.theme == ThemePreference.SYSTEM,
            onClick = { viewModel.onSelectTheme(ThemePreference.SYSTEM) },
        )
        ModeRow(
            title = "Paper",
            description = "Warm off-white, always",
            selected = uiState.theme == ThemePreference.LIGHT,
            onClick = { viewModel.onSelectTheme(ThemePreference.LIGHT) },
        )
        ModeRow(
            title = "Dusk",
            description = "Warm near-black, always",
            selected = uiState.theme == ThemePreference.DARK,
            onClick = { viewModel.onSelectTheme(ThemePreference.DARK) },
        )

        SettingsHeading("Lock screen")
        LinkRow(
            title = "Use the living ink wallpaper",
            onClick = {
                val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                    .putExtra(
                        WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        ComponentName(context, InkWallpaperService::class.java),
                    )
                context.startActivity(intent)
            },
        )
        Text(
            text = "Android shows a live wallpaper on the home screen and the lock screen.",
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(bottom = HaoTheme.spacing.sm),
        )
        var fullScreenAllowed by remember { mutableStateOf(GongLockPresenter.canUseFullScreen(context)) }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            fullScreenAllowed = GongLockPresenter.canUseFullScreen(context)
        }
        if (!fullScreenAllowed) {
            LinkRow(
                title = "Allow the gong to show over the lock screen",
                onClick = {
                    GongLockPresenter.settingsIntent(context)?.let(context::startActivity)
                },
            )
            Text(
                text = "Until this is allowed, a locked phone keeps the usual gong notice.",
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkSoft,
                modifier = Modifier.padding(bottom = HaoTheme.spacing.sm),
            )
        }

        SettingsHeading("App and updates")
        HomeScreenSettingsSection(showHeading = false)
        LauncherSettingsSection()
        UpdatesSettingsSection(showHeading = false)
        LinkRow(title = "Permissions", onClick = onNavigateToPermissions)

        SettingsHeading("About")
        LinkRow(title = "Make your Hǎo Shield", onClick = onNavigateToGuide)
        WayInRows(selected = way, onSelect = viewModel::onSelectWay)
        if (!way.opensPractice) {
            LinkRow(title = "What Falun Dafa is", onClick = onNavigateToWhatItIs)
        }
        LinkRow(title = "Replay introduction", onClick = onNavigateToIntro)

        DevNotesSettingsLink(onOpen = onNavigateToDevNotes)
        DevNotesVersionLine()

        // The way out, drawn rather than written. It stands at the very foot of the page, unnamed
        // and unexplained; while a Shield session is running it opens, and otherwise it is simply
        // a door in the wall. An emergency exit shouldn't need a signpost — only a door.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = HaoTheme.spacing.xxl, bottom = HaoTheme.spacing.xl),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_door_ajar),
                contentDescription = "End the session without your Shield"
                    .takeIf { uiState.canLeaveWithoutShield },
                modifier = Modifier
                    .size(width = DOOR_WIDTH, height = DOOR_HEIGHT)
                    .then(
                        if (uiState.canLeaveWithoutShield) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onLeaveWithoutShield,
                            )
                        } else {
                            Modifier
                        },
                    ),
                colorFilter = ColorFilter.tint(
                    if (uiState.canLeaveWithoutShield) {
                        HaoTheme.colors.inkSoft
                    } else {
                        HaoTheme.colors.stone
                    },
                ),
            )
        }
    }
}

private val DOOR_WIDTH = 34.dp
private val DOOR_HEIGHT = 48.dp
private val TAP_MIN = 48.dp

@Composable
private fun SettingsHeading(text: String) {
    HorizontalDivider(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = HaoTheme.spacing.xl),
        thickness = 1.dp,
        color = HaoTheme.colors.stone,
    )
    Text(
        text = text,
        style = HaoTheme.type.heading,
        color = HaoTheme.colors.ink,
        modifier = Modifier.padding(
            top = HaoTheme.spacing.lg,
            bottom = HaoTheme.spacing.sm,
        ),
    )
}

@Composable
private fun ModeRow(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TAP_MIN)
            .clickable(onClick = onClick)
            .padding(vertical = HaoTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HaoSelectionDot(selected = selected)
        Spacer(modifier = Modifier.width(HaoTheme.spacing.md))
        Column {
            Text(text = title, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
            Text(text = description, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
        }
    }
}

@Composable
private fun InfoRow(title: String, trailing: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TAP_MIN)
            .padding(vertical = HaoTheme.spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
        Text(text = trailing, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
    }
}

@Composable
private fun ToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TAP_MIN)
            .padding(vertical = HaoTheme.spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = HaoTheme.type.body,
                color = if (enabled) HaoTheme.colors.ink else HaoTheme.colors.inkSoft,
            )
            Text(text = description, style = HaoTheme.type.caption, color = HaoTheme.colors.inkSoft)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            // Quieted to the palette so it doesn't shout "Material" next to the bespoke radios.
            colors = SwitchDefaults.colors(
                checkedTrackColor = HaoTheme.colors.ink,
                checkedThumbColor = HaoTheme.colors.paper,
                uncheckedTrackColor = HaoTheme.colors.stone,
                uncheckedThumbColor = HaoTheme.colors.paperRaised,
                uncheckedBorderColor = HaoTheme.colors.inkSoft,
            ),
        )
    }
}

@Composable
private fun LinkRow(title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TAP_MIN)
            .clickable(onClick = onClick)
            .padding(vertical = HaoTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
    }
}

private fun registeredSummary(hasNfc: Boolean, hasQr: Boolean): String = when {
    hasNfc && hasQr -> "NFC + printed registered"
    hasNfc -> "NFC tag registered"
    hasQr -> "Printed code registered"
    else -> "Registered"
}
