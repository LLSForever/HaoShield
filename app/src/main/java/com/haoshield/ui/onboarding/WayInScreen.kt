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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.haoshield.domain.model.WayIn
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.theme.HaoTheme

/**
 * One page, after the five. Nothing is pre-selected, and there is no Skip: a silent default
 * would decide whether the books appear.
 */
@Composable
fun WayInScreen(
    onChosen: (WayIn) -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = WayIn.fromStored(selectedName)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HaoTheme.spacing.screenH),
    ) {
        Spacer(modifier = Modifier.height(HaoTheme.spacing.xl))
        Text(
            text = "How you use it",
            style = HaoTheme.type.display,
            color = HaoTheme.colors.ink,
        )
        WayInRows(
            selected = selected,
            onSelect = { selectedName = it.name },
            modifier = Modifier.padding(top = HaoTheme.spacing.lg),
        )
        Spacer(modifier = Modifier.height(HaoTheme.spacing.xl))
        HaoPrimaryButton(
            text = "Continue",
            enabled = selected != null,
            onClick = {
                val way = selected ?: return@HaoPrimaryButton
                viewModel.choose(way) { onChosen(way) }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(HaoTheme.spacing.lg))
    }
}
