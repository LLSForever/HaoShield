package com.haoshield.ui.onboarding

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haoshield.domain.model.WayIn
import com.haoshield.ui.components.HaoSelectionDot
import com.haoshield.ui.theme.HaoTheme

/** One way in: a title, one line under it, a dot when it is the one chosen. */
data class WayInOption(
    val way: WayIn,
    val title: String,
    val description: String,
)

val WayInOptions = listOf(
    WayInOption(
        way = WayIn.PRACTISE,
        title = "I practise Falun Dafa.",
        description = "The books, the exercises and the gong, along with protected time.",
    ),
    WayInOption(
        way = WayIn.QUIET,
        title = "I'm here for the quiet.",
        description = "Protected time and reflections. Nothing you have to practise.",
    ),
    WayInOption(
        way = WayIn.LEARN,
        title = "I'd like to know what Falun Dafa is.",
        description = "A short explanation, and a place to learn more if you want it. " +
            "The practice tools stay closed.",
    ),
)

@Composable
fun WayInRows(
    selected: WayIn?,
    onSelect: (WayIn) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        WayInOptions.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onSelect(option.way) }
                    .padding(vertical = HaoTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HaoSelectionDot(selected = selected == option.way)
                Spacer(modifier = Modifier.width(HaoTheme.spacing.md))
                Column {
                    Text(text = option.title, style = HaoTheme.type.body, color = HaoTheme.colors.ink)
                    Text(
                        text = option.description,
                        style = HaoTheme.type.caption,
                        color = HaoTheme.colors.inkSoft,
                    )
                }
            }
        }
    }
}
