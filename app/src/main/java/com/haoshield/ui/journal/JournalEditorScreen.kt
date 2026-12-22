package com.haoshield.ui.journal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.theme.HaoTheme

@Composable
fun JournalEditorScreen(
    onNavigateBack: () -> Unit,
    viewModel: JournalEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    fun leave() {
        viewModel.onLeave()
        onNavigateBack()
    }

    BackHandler(onBack = ::leave)

    LaunchedEffect(uiState.missing) {
        if (uiState.missing) onNavigateBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        HaoBackLink(onClick = ::leave)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = HaoTheme.spacing.md, bottom = HaoTheme.spacing.xxl),
        ) {
            Text(
                text = uiState.dateLabel.uppercase(),
                style = HaoTheme.type.label,
                color = HaoTheme.colors.inkFaint,
            )
            BasicTextField(
                value = uiState.title,
                onValueChange = viewModel::onTitleChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HaoTheme.spacing.md),
                textStyle = HaoTheme.type.journalTitle.copy(color = HaoTheme.colors.ink),
                cursorBrush = SolidColor(HaoTheme.colors.ink),
                decorationBox = { inner ->
                    if (uiState.title.isEmpty()) {
                        Text(
                            text = "Title",
                            style = HaoTheme.type.journalTitle,
                            color = HaoTheme.colors.inkFaint,
                        )
                    }
                    inner()
                },
            )
            BasicTextField(
                value = uiState.body,
                onValueChange = viewModel::onBodyChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HaoTheme.spacing.lg),
                textStyle = HaoTheme.type.journalBody.copy(color = HaoTheme.colors.ink),
                cursorBrush = SolidColor(HaoTheme.colors.ink),
                decorationBox = { inner ->
                    if (uiState.body.isEmpty()) {
                        Text(
                            text = "The page is open.",
                            style = HaoTheme.type.journalBody,
                            color = HaoTheme.colors.inkFaint,
                        )
                    }
                    inner()
                },
            )
        }
    }
}
