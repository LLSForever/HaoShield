package com.haoshield.ui.launcher

import android.content.ActivityNotFoundException
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.data.launcher.HomeScreenRole
import com.haoshield.data.launcher.LaunchableApp
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoTextField
import com.haoshield.ui.theme.HaoTheme

/**
 * The home screen's list of apps: names only, in alphabetical order, with a search that reads
 * nothing but the names on the phone. Hǎo Shield itself is left out, since its home is here.
 * A long press opens the phone's own page for the app.
 */
@Composable
fun AppsScreen(
    onNavigateBack: () -> Unit,
    onPassBoundary: (String) -> Unit,
    viewModel: AppsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isHomeScreen = LocalHomeScreen.current
    val role = remember(context) { HomeScreenRole(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        HaoBackLink(onClick = onNavigateBack, label = "Home")

        HaoTextField(
            value = uiState.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = "Search your apps",
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = HaoTheme.spacing.sm, bottom = HaoTheme.spacing.sm),
        )

        LazyColumn(modifier = Modifier.weight(1f)) {
            if (uiState.loaded && uiState.apps.isEmpty() && uiState.rested.isEmpty()) {
                item {
                    Text(
                        text = when {
                            uiState.someAreResting -> "Some apps are resting."
                            uiState.query.isBlank() -> "No apps to show."
                            else -> "No app called “${uiState.query.trim()}”."
                        },
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkSoft,
                        modifier = Modifier.padding(vertical = HaoTheme.spacing.md),
                    )
                }
            }
            items(uiState.apps, key = { it.key }) { app ->
                AppRow(
                    app = app,
                    onOpen = { viewModel.onOpen(app) },
                    onOpenDetails = { viewModel.onOpenDetails(app) },
                )
            }
            // Rested apps leave the ordinary list. The line at the foot holds them, and opening
            // one is the same written sentence as the boundary. Search does not list them while
            // the line is closed.
            if (uiState.rested.isNotEmpty() || uiState.someAreResting) {
                item(key = "rested") {
                    TextButton(
                        onClick = viewModel::onToggleRested,
                        modifier = Modifier.padding(top = HaoTheme.spacing.lg),
                    ) {
                        Text(
                            text = "Rested",
                            style = HaoTheme.type.caption,
                            color = HaoTheme.colors.inkFaint,
                        )
                    }
                }
                if (uiState.restedOpen) {
                    items(uiState.rested, key = { "rested-${it.key}" }) { app ->
                        AppRow(
                            app = app,
                            onOpen = { onPassBoundary(app.packageName) },
                            onOpenDetails = { viewModel.onOpenDetails(app) },
                        )
                    }
                }
            }
            // Always within reach from the home screen itself: the way back to another launcher.
            if (isHomeScreen && uiState.query.isBlank()) {
                item {
                    TextButton(
                        onClick = {
                            try {
                                context.startActivity(role.homeSettingsIntent())
                            } catch (_: ActivityNotFoundException) {
                                context.startActivity(role.fallbackIntent())
                            }
                        },
                        modifier = Modifier.padding(vertical = HaoTheme.spacing.lg),
                    ) {
                        Text(
                            text = "Choose another home screen",
                            style = HaoTheme.type.caption,
                            color = HaoTheme.colors.inkSoft,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(
    app: LaunchableApp,
    onOpen: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    Text(
        text = if (app.isWork) "${app.label} · work" else app.label,
        style = HaoTheme.type.body,
        color = HaoTheme.colors.ink,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Open",
                onLongClickLabel = "App info",
                onLongClick = onOpenDetails,
                onClick = onOpen,
            )
            .padding(vertical = HaoTheme.spacing.sm + HaoTheme.spacing.xs),
    )
}
