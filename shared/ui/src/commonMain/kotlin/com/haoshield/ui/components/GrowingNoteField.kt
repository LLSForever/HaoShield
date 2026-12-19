package com.haoshield.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.haoshield.domain.model.NoteWriting
import kotlin.math.max

/**
 * The one writing field: a few lines to begin, and the same box growing as the words need the
 * room. There is no second mode and no control that turns a short note into an editor.
 */
object GrowingNote {
    fun fillsThePage(text: String): Boolean {
        if (text.isBlank()) return false
        val breaks = text.count { it == '\n' }
        return breaks >= 7 || text.length >= 280
    }
}

@Composable
fun GrowingNoteField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
) {
    val lines = remember(value) {
        val hard = value.count { it == '\n' } + 1
        val soft = value.length / 42
        max(hard, soft).coerceAtLeast(3)
    }
    HaoTextField(
        value = value,
        onValueChange = { next ->
            if (next.length <= NoteWriting.MAX_CHARS) onValueChange(next)
        },
        modifier = modifier,
        placeholder = placeholder,
        minLines = if (fill) max(lines, 12) else lines.coerceAtMost(8),
    )
}
