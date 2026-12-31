package com.haoshield.ui.journal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.R
import com.haoshield.domain.model.UnblockPolicy
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.components.HaoTextField
import com.haoshield.ui.theme.HaoTheme
import com.haoshield.ui.art.FullBleedArt

@Composable
fun UnblockAppScreen(
    onComplete: () -> Unit,
    onCancel: () -> Unit,
    viewModel: UnblockAppViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.isCompleted) {
        if (uiState.isCompleted) {
            // The intention is written and the app is allowed for this session — take the user
            // straight into it, so unblocking feels like opening the app, not filling a form.
            // For a site, that is the browser it was resting in, which comes back on the same page.
            val launchIntent = uiState.openPackage
                ?.let(context.packageManager::getLaunchIntentForPackage)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (launchIntent != null) {
                context.startActivity(launchIntent)
            }
            onComplete()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        HaoBackLink(onClick = onCancel, label = "Cancel")

        Text(
            text = when {
                uiState.isSite -> "Unblock this site"
                uiState.isSoftBlock -> "Unblock this app"
                else -> "Unblock for this session"
            },
            style = HaoTheme.type.heading,
            color = HaoTheme.colors.ink,
        )

        Text(
            text = uiState.appLabel,
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
        )

        Text(
            text = if (uiState.isSite) {
                "Why do you need this site right now?"
            } else {
                "Why do you need this app right now?"
            },
            modifier = Modifier.padding(top = HaoTheme.spacing.lg, bottom = HaoTheme.spacing.md),
            style = HaoTheme.type.body,
            color = HaoTheme.colors.inkSoft,
        )

        HaoTextField(
            value = uiState.intentionNote,
            onValueChange = viewModel::onIntentionNoteChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = "A short, honest intention…",
            minLines = 4,
            enabled = uiState.canUnblock && !uiState.isSubmitting,
        )

        Text(
            text = "This unblock lasts ${UnblockPolicy.windowMinutes} minutes, then the boundary " +
                "returns.",
            modifier = Modifier.padding(top = HaoTheme.spacing.md),
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkFaint,
        )

        uiState.errorMessage?.let { message ->
            Text(
                text = message,
                modifier = Modifier.padding(top = HaoTheme.spacing.md),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.ink,
            )
        }

        // Brush and inkstone beside a blank sheet, edge to edge in the room between the field and
        // the act — the writing things, waiting. If the room runs short the drawing is cropped
        // to fit rather than shrunk, keeping the brush and the top of the sheet.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            FullBleedArt(
                drawable = R.drawable.ill_unblock_brush,
                tint = HaoTheme.colors.inkSoft,
                bleed = HaoTheme.spacing.screenH,
                alignment = Alignment.TopCenter,
            )
        }

        HaoPrimaryButton(
            text = if (uiState.isSubmitting) "Saving…" else "Unblock with intention",
            onClick = viewModel::onSubmitUnblock,
            enabled = uiState.canUnblock && !uiState.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}