package com.haoshield.ui.rest

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import com.haoshield.domain.Hao
import com.haoshield.domain.ScreenRest
import com.haoshield.ui.theme.HaoMotion
import com.haoshield.ui.theme.HaoTheme

/**
 * The rest overlay, faded in over the page. Last child of the screen, and outside every inset,
 * so the dark covers the system bars too.
 */
@Composable
fun ScreenRestOverlay(
    resting: Boolean,
    onWake: () -> Unit,
    wakeLabel: String,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = resting,
        enter = fadeIn(animationSpec = tween(HaoMotion.SLOW)),
        exit = fadeOut(animationSpec = tween(HaoMotion.SLOW)),
        modifier = modifier,
    ) {
        RestingSurface(onWake = onWake, wakeLabel = wakeLabel)
    }
}

/**
 * The screen at rest: black, with a barely-there 好 breathing so it reads as still held rather
 * than off or crashed. Swallows every tap so none reaches the controls beneath.
 */
@Composable
fun RestingSurface(
    onWake: () -> Unit,
    wakeLabel: String,
) {
    val transition = rememberInfiniteTransition(label = "resting")
    val glyphAlpha by transition.animateFloat(
        initialValue = 0.20f,
        targetValue = 0.38f,
        animationSpec = infiniteRepeatable(
            animation = tween(HaoMotion.BREATH, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glyphAlpha",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Deliberately true black, not the Dusk ground: this is a screen at rest, and black is
            // what actually turns OLED pixels off. A palette sweep should leave this alone.
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = wakeLabel,
                onClick = onWake,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = Hao.GOOD.toString(),
            style = HaoTheme.type.glyphSmall,
            color = HaoTheme.colors.inkSoft,
            modifier = Modifier.graphicsLayer { alpha = glyphAlpha },
        )
    }
}

/**
 * Shown once, early, then gone. The gesture only needs teaching the first time. The line stays
 * reserved as it fades, so the still centre above does not step down when the words go.
 */
@Composable
fun RestHint(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val restHintAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = HaoMotion.GENTLE),
        label = "restHint",
    )
    Text(
        text = ScreenRest.HINT,
        modifier = modifier.graphicsLayer { alpha = restHintAlpha },
        style = HaoTheme.type.caption,
        color = HaoTheme.colors.inkFaint,
        textAlign = TextAlign.Center,
    )
}
