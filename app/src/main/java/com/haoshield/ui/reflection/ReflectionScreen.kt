package com.haoshield.ui.reflection

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.R
import com.haoshield.ui.art.FullBleedArt
import com.haoshield.ui.components.GrowingNote
import com.haoshield.ui.components.GrowingNoteField
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.theme.HaoTheme

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ReflectionScreen(
    onDone: () -> Unit,
    viewModel: ReflectionViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.doneEvents.collect { onDone() }
    }

    // The app draws edge to edge, so the window does not shrink for the keyboard.
    // Pad for it ourselves and let the page scroll, so the journal box and Done
    // stay above the keyboard while the crane and heading scroll away.
    val noteArea = remember { BringIntoViewRequester() }
    var noteFocused by remember { mutableStateOf(false) }
    val keyboardOpen = WindowInsets.isImeVisible
    val filling = GrowingNote.fillsThePage(uiState.reflectionText)
    LaunchedEffect(noteFocused, keyboardOpen) {
        if (noteFocused && keyboardOpen) noteArea.bringIntoView()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // At least the visible height, so the page stays centred when it fits.
                .heightIn(min = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = HaoTheme.spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // The crane and the prompt give way as the note grows. It is the same field, not a
            // second editor.
            AnimatedVisibility(visible = !filling, enter = fadeIn(), exit = fadeOut()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FullBleedArt(
                        drawable = R.drawable.ill_reflection_crane,
                        tint = HaoTheme.colors.inkSoft,
                        bleed = HaoTheme.spacing.xl,
                        maxHeight = 260.dp,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.padding(bottom = HaoTheme.spacing.lg),
                    )

                    Text(
                        text = "Your protected time is complete.",
                        style = HaoTheme.type.heading,
                        color = HaoTheme.colors.ink,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = durationLine(uiState.minutesProtected),
                        modifier = Modifier.padding(top = HaoTheme.spacing.md),
                        style = HaoTheme.type.voice,
                        color = HaoTheme.colors.inkSoft,
                        textAlign = TextAlign.Center,
                    )

                    val prompt = uiState.intention?.let { intention ->
                        "You set this time aside for $intention.\nDid you return to it?"
                    } ?: "Is there anything you'd like to keep from this time?"
                    Text(
                        text = prompt,
                        modifier = Modifier.padding(top = HaoTheme.spacing.lg),
                        style = HaoTheme.type.body,
                        color = HaoTheme.colors.inkSoft,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(HaoTheme.spacing.lg))
                }
            }

            // The box and Done move as one, so typing never hides the way out.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(noteArea),
            ) {
                GrowingNoteField(
                    value = uiState.reflectionText,
                    onValueChange = viewModel::onReflectionChange,
                    placeholder = "A few words, or none",
                    fill = filling,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { noteFocused = it.isFocused },
                )

                Spacer(modifier = Modifier.height(HaoTheme.spacing.lg))

                HaoPrimaryButton(
                    text = "Done",
                    onClick = viewModel::onDone,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(HaoTheme.spacing.lg))
        }
    }
}

private fun durationLine(minutes: Long): String = when (minutes) {
    0L -> "A few quiet minutes, kept for yourself."
    1L -> "One minute, kept for yourself."
    else -> "$minutes minutes, kept for yourself."
}
