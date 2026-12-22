package com.haoshield.ui.protectedscreen

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme

/**
 * Names under the incense on a running session, set straight on the paper. The practice path
 * keeps Read, Gong and Practise, with Journal last, in one centred row. The quiet path and the
 * learn-more path show Journal alone, still centred.
 *
 * The row uses the same caption type, muted ink, and even spacing as Home's ways in. Each name
 * is a thumb-sized target. A press eases the word down a little and deepens the ink, with a
 * light tick — enough to feel the touch, quiet enough to leave the page still.
 */
@Composable
fun PracticeDock(
    onRead: () -> Unit,
    onGong: () -> Unit,
    onPractice: () -> Unit,
    onJournal: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showsPracticeTools: Boolean = true,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showsPracticeTools) {
            DockLink("Read", enabled, onRead)
            DockLink("Gong", enabled, onGong)
            DockLink("Practise", enabled, onPractice)
        }
        DockLink("Journal", enabled, onJournal)
    }
}

@Composable
private fun DockLink(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled) PRESS_SCALE else 1f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 480f),
        label = "dockScale",
    )
    val ink by animateColorAsState(
        targetValue = when {
            !enabled -> HaoTheme.colors.inkSoft.copy(alpha = DISABLED_INK_ALPHA)
            pressed -> HaoTheme.colors.ink
            else -> HaoTheme.colors.inkSoft
        },
        animationSpec = tween(HaoMotion.QUICK),
        label = "dockInk",
    )
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .heightIn(min = DOCK_ITEM_MIN_HEIGHT)
            .widthIn(min = DOCK_ITEM_MIN_WIDTH)
            .padding(horizontal = HaoTheme.spacing.sm, vertical = HaoTheme.spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            modifier = Modifier.graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
            style = HaoTheme.type.caption,
            color = ink,
        )
    }
}

/** Thumb-friendly, matching the rest of the app's 48.dp links. */
private val DOCK_ITEM_MIN_HEIGHT = 48.dp

/** At least a thumb wide, without a plate behind the word. */
private val DOCK_ITEM_MIN_WIDTH = 48.dp

private const val PRESS_SCALE = 0.96f
private const val DISABLED_INK_ALPHA = 0.40f
