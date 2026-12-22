@file:OptIn(ExperimentalLayoutApi::class)

package com.haoshield.ui.protectedscreen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme

/**
 * Names under the incense on a running session, set straight on the paper. The practice path
 * keeps Read, Gong and Practise, with Journal last, in one centred row. The quiet path and the
 * learn-more path show Journal alone, still centred.
 *
 * Each name is a thumb-sized target. A press eases the word down a little and deepens the ink,
 * with a light tick — enough to feel the touch, quiet enough to leave the page still. On a
 * narrow phone the row tightens its gaps, and wraps only if the four names still cannot sit
 * comfortably on one line.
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
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val gap = dockGap(maxWidth, showsPracticeTools)
        val itemPad = dockItemPad(maxWidth, showsPracticeTools)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.Center,
        ) {
            if (showsPracticeTools) {
                DockLink("Read", enabled, onRead, itemPad)
                DockLink("Gong", enabled, onGong, itemPad)
                DockLink("Practise", enabled, onPractice, itemPad)
            }
            DockLink("Journal", enabled, onJournal, itemPad)
        }
    }
}

@Composable
private fun DockLink(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    horizontalPad: Dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled) PRESS_SCALE else 1f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 480f),
        label = "dockScale",
    )
    val inkAlpha by animateFloatAsState(
        targetValue = when {
            !enabled -> DISABLED_INK_ALPHA
            pressed -> PRESSED_INK_ALPHA
            else -> IDLE_INK_ALPHA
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
            .padding(horizontal = horizontalPad, vertical = HaoTheme.spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            modifier = Modifier.graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
                alpha = inkAlpha
            },
            style = HaoTheme.type.body,
            color = HaoTheme.colors.ink,
        )
    }
}

/** Comfortable gaps on a wide phone; tighter, still even, when the four names share a narrow row. */
@Composable
private fun dockGap(width: Dp, showsPracticeTools: Boolean): Dp = when {
    !showsPracticeTools -> HaoTheme.spacing.md
    width < 300.dp -> HaoTheme.spacing.xs
    width < 340.dp -> HaoTheme.spacing.sm
    else -> HaoTheme.spacing.md
}

@Composable
private fun dockItemPad(width: Dp, showsPracticeTools: Boolean): Dp = when {
    !showsPracticeTools -> HaoTheme.spacing.md
    width < 300.dp -> HaoTheme.spacing.xs
    width < 340.dp -> HaoTheme.spacing.sm
    else -> HaoTheme.spacing.md
}

/** Thumb-friendly, matching the rest of the app's 48.dp links. */
private val DOCK_ITEM_MIN_HEIGHT = 48.dp

/** At least a thumb wide, without the old 96.dp column measure that would crowd a row of four. */
private val DOCK_ITEM_MIN_WIDTH = 48.dp

private const val PRESS_SCALE = 0.96f
private const val IDLE_INK_ALPHA = 0.72f
private const val PRESSED_INK_ALPHA = 1f
private const val DISABLED_INK_ALPHA = 0.40f
