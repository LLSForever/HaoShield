package com.haoshield.ui.language

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.haoshield.domain.reader.ReaderLanguage
import com.haoshield.domain.reader.ReaderLibrary
import com.haoshield.ui.components.HaoSelectionDot
import com.haoshield.ui.theme.HaoTheme

/**
 * One row for each language the shelf has books in: its name in its own words, its English name
 * where that differs, and the books it holds. Used by the introduction and by Settings, so the
 * choice reads the same in both. A new preset's languages appear here without any change.
 */
@Composable
fun LanguageChoice(
    selected: ReaderLanguage?,
    onSelect: (ReaderLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().selectableGroup()) {
        ReaderLibrary.languages.forEach { language ->
            val isSelected = language == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = { onSelect(language) },
                    )
                    .heightIn(min = 48.dp)
                    .padding(vertical = HaoTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HaoSelectionDot(selected = isSelected)
                Spacer(modifier = Modifier.width(HaoTheme.spacing.md))
                Column {
                    Text(text = language.title(), style = HaoTheme.type.body, color = HaoTheme.colors.ink)
                    Text(
                        text = ReaderLibrary.editionsIn(language).joinToString(" · ") { it.bookTitle },
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkSoft,
                    )
                }
            }
        }
    }
}

private fun ReaderLanguage.title(): String =
    if (nativeName == englishName) nativeName else "$nativeName  ·  $englishName"
