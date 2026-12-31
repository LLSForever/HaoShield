package com.haoshield.ui.language

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.ui.components.HaoSectionLabel
import com.haoshield.ui.theme.HaoTheme

/** Settings' "Language" section: which language's books the Read shelf puts first. */
@Composable
fun LanguageSettingsSection(
    showHeading: Boolean = true,
    viewModel: ReadingLanguageViewModel = hiltViewModel(),
) {
    val language by viewModel.language.collectAsStateWithLifecycle()

    if (showHeading) {
        HaoSectionLabel("LANGUAGE", topDivider = true)
    }
    Text(
        text = "The books in this language come first when you read. The others stay under " +
            "“Other languages”.",
        style = HaoTheme.type.caption,
        color = HaoTheme.colors.inkSoft,
        modifier = Modifier.padding(vertical = HaoTheme.spacing.sm),
    )
    LanguageChoice(selected = language, onSelect = viewModel::select)
}
