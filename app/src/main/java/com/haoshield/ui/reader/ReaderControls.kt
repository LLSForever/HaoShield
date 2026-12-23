package com.haoshield.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.haoshield.domain.reader.ReaderMargin
import com.haoshield.domain.reader.ReaderSettings
import com.haoshield.domain.reader.ReaderTheme
import com.haoshield.ui.components.HaoSelectionDot
import com.haoshield.ui.components.HaoTextLink
import com.haoshield.ui.theme.HaoTheme
import kotlin.math.roundToInt

/**
 * The panel a tap brings up: text size, line and paragraph spacing, margins and the page.
 * Every change shows at once on the page behind it and is kept for that language.
 */
@Composable
fun ReaderControls(
    chapterTitle: String,
    settings: ReaderSettings,
    lockHint: String,
    onChange: ((ReaderSettings) -> ReaderSettings) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(HaoTheme.colors.paperRaised)
            // Swallow taps so they don't fall through and close the panel.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .navigationBarsPadding()
            .padding(horizontal = HaoTheme.spacing.screenH, vertical = HaoTheme.spacing.md),
    ) {
        Text(
            text = chapterTitle,
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = HaoTheme.spacing.xs),
        )
        Text(
            text = lockHint,
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = HaoTheme.spacing.sm),
        )

        Stepper(
            label = "Text size",
            value = "${settings.textSizeSp}",
            onLess = { onChange { it.withTextSize(it.textSizeSp - 1) } },
            onMore = { onChange { it.withTextSize(it.textSizeSp + 1) } },
            canLess = settings.textSizeSp > ReaderSettings.MIN_TEXT_SP,
            canMore = settings.textSizeSp < ReaderSettings.MAX_TEXT_SP,
        )
        Stepper(
            label = "Line spacing",
            value = formatOneDecimal(settings.lineSpacing),
            onLess = { onChange { it.withLineSpacing(it.lineSpacing - ReaderSettings.LINE_SPACING_STEP) } },
            onMore = { onChange { it.withLineSpacing(it.lineSpacing + ReaderSettings.LINE_SPACING_STEP) } },
            canLess = settings.lineSpacing > ReaderSettings.MIN_LINE_SPACING + EPSILON,
            canMore = settings.lineSpacing < ReaderSettings.MAX_LINE_SPACING - EPSILON,
        )
        Stepper(
            label = "Between paragraphs",
            value = paragraphSpacingLabel(settings.paragraphSpacing),
            onLess = {
                onChange { it.withParagraphSpacing(it.paragraphSpacing - ReaderSettings.PARAGRAPH_SPACING_STEP) }
            },
            onMore = {
                onChange { it.withParagraphSpacing(it.paragraphSpacing + ReaderSettings.PARAGRAPH_SPACING_STEP) }
            },
            canLess = settings.paragraphSpacing > EPSILON,
            canMore = settings.paragraphSpacing < ReaderSettings.MAX_PARAGRAPH_SPACING - EPSILON,
        )

        Choices(
            label = "Margins",
            options = listOf(
                ReaderMargin.NARROW to "Narrow",
                ReaderMargin.MEDIUM to "Medium",
                ReaderMargin.WIDE to "Wide",
            ),
            selected = settings.margin,
            onSelect = { margin -> onChange { it.copy(margin = margin) } },
        )
        Choices(
            label = "Page",
            options = listOf(
                ReaderTheme.SYSTEM to "Follow phone",
                ReaderTheme.PAPER to "Paper",
                ReaderTheme.SEPIA to "Sepia",
                ReaderTheme.NIGHT to "Night",
                ReaderTheme.BLACK to "Black",
            ),
            selected = settings.theme,
            onSelect = { theme -> onChange { it.copy(theme = theme) } },
        )
    }
}

@Composable
private fun Stepper(
    label: String,
    value: String,
    onLess: () -> Unit,
    onMore: () -> Unit,
    canLess: Boolean,
    canMore: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = HaoTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = HaoTheme.type.body,
            color = HaoTheme.colors.ink,
            modifier = Modifier.weight(1f),
        )
        HaoTextLink(
            text = "−",
            onClick = { if (canLess) onLess() },
            style = HaoTheme.type.heading,
            color = if (canLess) HaoTheme.colors.ink else HaoTheme.colors.stone,
            modifier = Modifier.semantics { contentDescription = "Less $label" },
        )
        Text(
            text = value,
            style = HaoTheme.type.label,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.padding(horizontal = HaoTheme.spacing.md),
        )
        HaoTextLink(
            text = "+",
            onClick = { if (canMore) onMore() },
            style = HaoTheme.type.heading,
            color = if (canMore) HaoTheme.colors.ink else HaoTheme.colors.stone,
            modifier = Modifier.semantics { contentDescription = "More $label" },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Text(
        text = label,
        style = HaoTheme.type.body,
        color = HaoTheme.colors.ink,
        modifier = Modifier.padding(top = HaoTheme.spacing.md),
    )
    // Wraps onto a second line when the choices outgrow one, as the five pages do on a phone.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(HaoTheme.spacing.md),
    ) {
        options.forEach { (value, name) ->
            Row(
                modifier = Modifier
                    .heightIn(min = HaoTheme.spacing.xl)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton,
                    ) { onSelect(value) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HaoSelectionDot(selected = value == selected)
                Spacer(modifier = Modifier.width(HaoTheme.spacing.xs))
                Text(text = name, style = HaoTheme.type.caption, color = HaoTheme.colors.ink)
            }
        }
    }
}

private fun formatOneDecimal(value: Float): String {
    val tenths = (value * 10).roundToInt()
    return "${tenths / 10}.${tenths % 10}"
}

private fun paragraphSpacingLabel(lines: Float): String = when ((lines * 4).roundToInt()) {
    0 -> "None"
    1 -> "¼ line"
    2 -> "½ line"
    3 -> "¾ line"
    else -> "1 line"
}

private const val EPSILON = 0.001f
