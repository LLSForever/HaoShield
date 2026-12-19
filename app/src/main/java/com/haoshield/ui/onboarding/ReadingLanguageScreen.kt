package com.haoshield.ui.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.language.LanguageChoice
import com.haoshield.ui.language.ReadingLanguageViewModel
import com.haoshield.ui.theme.HaoTheme

/**
 * Which language you read in, so that language's books come first. Only the practice path sees
 * this; the guess is kept if it is left as it stands.
 */
@Composable
fun ReadingLanguageScreen(
    onContinue: () -> Unit,
    onBack: () -> Unit,
    viewModel: ReadingLanguageViewModel = hiltViewModel(),
) {
    val language by viewModel.language.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        HaoBackLink(onClick = onBack)
        Text(
            text = "Your Language",
            modifier = Modifier.padding(top = HaoTheme.spacing.sm),
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
        )
        Text(
            text = "Which language do you read in? Its books come first when you open Read.",
            modifier = Modifier.padding(top = HaoTheme.spacing.md),
            style = HaoTheme.type.body,
            color = HaoTheme.colors.inkSoft,
        )
        LanguageChoice(
            selected = language,
            onSelect = viewModel::select,
            modifier = Modifier.padding(top = HaoTheme.spacing.lg),
        )
        Text(
            text = "The books in other languages stay on the shelf, and you can change this in " +
                "Settings.",
            modifier = Modifier.padding(top = HaoTheme.spacing.lg),
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkFaint,
        )
        Spacer(modifier = Modifier.height(HaoTheme.spacing.xl))
        HaoPrimaryButton(
            text = "Continue",
            onClick = {
                language?.let(viewModel::select)
                onContinue()
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(HaoTheme.spacing.lg))
    }
}
