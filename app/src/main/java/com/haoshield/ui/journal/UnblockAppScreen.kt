package com.haoshield.ui.journal

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haoshield.R
import com.haoshield.domain.model.UnblockPolicy
import com.haoshield.ui.components.HaoBackLink
import com.haoshield.ui.components.HaoPrimaryButton
import com.haoshield.ui.theme.HaoTheme
import com.haoshield.ui.theme.LocalHaoIsDark
import com.haoshield.ui.theme.NotoSerif
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun UnblockAppScreen(
    onComplete: () -> Unit,
    onCancel: () -> Unit,
    viewModel: UnblockAppViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val dark = LocalHaoIsDark.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var confirming by remember { mutableStateOf(false) }
    val confirm = remember { Animatable(0f) }

    val question = if (uiState.isSite) {
        "Why do you need this site right now?"
    } else {
        "Why do you need this app right now?"
    }

    LaunchedEffect(uiState.isCompleted) {
        if (!uiState.isCompleted) return@LaunchedEffect
        confirming = true
        if (reduceMotion) {
            confirm.animateTo(1f, tween(220))
        } else {
            confirm.animateTo(1f, tween(WritingTable.CONFIRM_MS))
        }
        // The intention is written and the app is allowed — take the user straight into it.
        // For a site, that is the browser it was resting in, which comes back on the same page.
        val launchIntent = uiState.openPackage
            ?.let(context.packageManager::getLaunchIntentForPackage)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (launchIntent != null) {
            context.startActivity(launchIntent)
        }
        onComplete()
    }

    val keyboardOpen = WindowInsets.isImeVisible
    val keyboardSheet = (
        WritingTable.SHEET_MIN_KEYBOARD_DP * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
        ).dp
    val writing = uiState.intentionNote.isNotBlank()
    val inkDepth = (uiState.intentionNote.trim().length / 48f).coerceIn(0f, 1f)
    val sheetBring = remember { BringIntoViewRequester() }
    val scroll = rememberScrollState()
    var sheetFocused by remember { mutableStateOf(false) }
    LaunchedEffect(sheetFocused, keyboardOpen) {
        if (sheetFocused && keyboardOpen) {
            delay(80)
            sheetBring.bringIntoView()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HaoTheme.colors.paper),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = HaoTheme.spacing.screenH)
                .alpha(if (reduceMotion && confirming) 1f - confirm.value else 1f),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(if (keyboardOpen) Modifier.verticalScroll(scroll) else Modifier),
            ) {
            HaoBackLink(onClick = onCancel, label = "Cancel")

            Text(
                text = when {
                    uiState.isSite -> "Unblock this site"
                    uiState.isSoftBlock -> "Unblock this app"
                    else -> "Unblock for this session"
                },
                style = HaoTheme.type.heading.copy(fontSize = 16.sp),
                color = HaoTheme.colors.ink,
            )

            Text(
                text = uiState.appLabel,
                modifier = Modifier.padding(top = if (keyboardOpen) 2.dp else 4.dp),
                style = HaoTheme.type.display.copy(fontSize = if (keyboardOpen) 24.sp else 32.sp),
                color = HaoTheme.colors.ink,
            )

            Text(
                text = question,
                modifier = Modifier.padding(top = if (keyboardOpen) 4.dp else 8.dp),
                style = HaoTheme.type.body,
                color = HaoTheme.colors.inkSoft,
            )

            DeskBand(
                writing = writing && !reduceMotion,
                inkDepth = inkDepth,
                compact = keyboardOpen,
            )

            WritingSheet(
                value = uiState.intentionNote,
                onValueChange = viewModel::onIntentionNoteChange,
                question = question,
                enabled = uiState.canUnblock && !uiState.isSubmitting && !confirming,
                dark = dark,
                confirm = if (confirming && !reduceMotion) confirm.value else 0f,
                compact = keyboardOpen,
                onFocusChanged = { sheetFocused = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(sheetBring)
                    .then(
                        if (keyboardOpen) {
                            // A bounded height, so the paper is not measured as infinitely tall
                            // inside the scroll, and the field can keep the caret in view.
                            Modifier.height(keyboardSheet)
                        } else {
                            Modifier.weight(1f)
                        },
                    ),
            )
            }

            Text(
                text = "This unblock lasts ${UnblockPolicy.windowMinutes} minutes, then the boundary " +
                    "returns.",
                modifier = Modifier.padding(top = HaoTheme.spacing.md),
                style = HaoTheme.type.caption,
                color = HaoTheme.colors.inkFaint,
            )

            uiState.errorMessage?.let { message ->
                Text(
                    text = message,
                    modifier = Modifier.padding(top = HaoTheme.spacing.sm),
                    style = HaoTheme.type.caption,
                    color = HaoTheme.colors.ink,
                )
            }

            HaoPrimaryButton(
                text = if (uiState.isSubmitting) "Saving…" else "Unblock with intention",
                onClick = viewModel::onSubmitUnblock,
                enabled = uiState.canUnblock && !uiState.isSubmitting && !confirming,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HaoTheme.spacing.sm, bottom = HaoTheme.spacing.sm),
            )
        }

        if (confirming && !reduceMotion) {
            ConfirmLake(
                progress = confirm.value,
                dark = dark,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun DeskBand(writing: Boolean, inkDepth: Float, compact: Boolean) {
    val lift = if (writing) 1f else 0f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // Room above the brush for the typing lift and the rotated tip, so it
            // never meets the question, including at a larger font scale.
            .padding(top = if (compact) 4.dp else WritingTable.BRUSH_CLEARANCE_DP.dp)
            .height(if (compact) 28.dp else 74.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.writing_inkstone_ink),
            contentDescription = null,
            modifier = Modifier
                .size(if (compact) 22.dp else 52.dp)
                .alpha(if (compact) 0.55f else 0.72f + 0.28f * inkDepth),
            colorFilter = ColorFilter.tint(HaoTheme.colors.ink),
        )
        if (!compact) {
            Spacer(Modifier.width(18.dp))
            Image(
                painter = painterResource(R.drawable.writing_brush),
                contentDescription = null,
                modifier = Modifier
                    .width(124.dp)
                    .height(62.dp)
                    .offset(y = (-WritingTable.BRUSH_LIFT_DP * lift).dp)
                    .rotate(-18f - 7f * lift),
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(HaoTheme.colors.inkSoft),
            )
        }
    }
}

@Composable
private fun WritingSheet(
    value: String,
    onValueChange: (String) -> Unit,
    question: String,
    enabled: Boolean,
    dark: Boolean,
    confirm: Float,
    compact: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val paper = if (dark) R.drawable.writing_paper_dusk else R.drawable.writing_paper
    val roll = (confirm / 0.7f).coerceIn(0f, 1f)
    val padV = if (compact) 12.dp else 20.dp
    Box(
        modifier = modifier
            .padding(top = 4.dp)
            .alpha(1f - roll),
    ) {
        Image(
            painter = painterResource(paper),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
        Image(
            painter = painterResource(R.drawable.writing_paper_edge),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
            colorFilter = ColorFilter.tint(HaoTheme.colors.inkSoft),
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            textStyle = TextStyle(
                fontFamily = NotoSerif,
                fontSize = 22.sp,
                lineHeight = 30.sp,
                color = HaoTheme.colors.ink,
            ),
            cursorBrush = SolidColor(HaoTheme.colors.ink),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = padV)
                .onFocusChanged { onFocusChanged(it.isFocused) }
                .semantics { contentDescription = question },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            text = "Write a short, honest intention…",
                            style = TextStyle(
                                fontFamily = NotoSerif,
                                fontSize = 22.sp,
                                color = HaoTheme.colors.inkSoft,
                            ),
                        )
                    }
                    inner()
                    if (confirm > 0f && confirm < 0.25f && value.isNotBlank()) {
                        Text(
                            text = "〜",
                            modifier = Modifier.align(Alignment.BottomEnd),
                            color = HaoTheme.colors.ink,
                            style = TextStyle(fontFamily = NotoSerif, fontSize = 18.sp),
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun ConfirmLake(progress: Float, dark: Boolean, modifier: Modifier = Modifier) {
    val ink = HaoTheme.colors.ink
    val lakeAlpha = ((progress - 0.25f) / 0.35f).coerceIn(0f, 1f)
    val drift = ((progress - 0.55f) / 0.45f).coerceIn(0f, 1f)
    Box(modifier = modifier) {
        if (lakeAlpha > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(420.dp)
                    .padding(bottom = 132.dp)
                    .alpha(lakeAlpha),
            ) {
                LakeLayer(R.drawable.lake_peaks, ink)
                LakeLayer(R.drawable.lake_reflection, ink)
                LakeLayer(R.drawable.lake_water, ink)
                LakeLayer(R.drawable.lake_boat, ink)
                LakeLayer(R.drawable.lake_reeds, ink)
                LakeLayer(R.drawable.lake_mist, ink)
            }
        }
        if (progress > 0.2f) {
            Canvas(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (40 + drift * 180).dp)
                    .size(width = 280.dp, height = 46.dp)
                    .alpha((1f - drift * 0.85f).coerceIn(0f, 1f)),
            ) {
                val rollColor = ink.copy(alpha = 0.85f)
                drawRoundRect(
                    color = rollColor,
                    topLeft = Offset(18f, 6f),
                    size = Size(size.width - 36f, size.height - 12f),
                    cornerRadius = CornerRadius(8f, 8f),
                    style = Stroke(width = 2.2f),
                )
                drawOval(
                    color = rollColor,
                    topLeft = Offset(0f, 4f),
                    size = Size(28f, size.height - 8f),
                    style = Stroke(width = 2.2f),
                )
                drawOval(
                    color = rollColor,
                    topLeft = Offset(size.width - 28f, 4f),
                    size = Size(28f, size.height - 8f),
                    style = Stroke(width = 2.2f),
                )
            }
        }
    }
}

@Composable
private fun LakeLayer(drawable: Int, ink: androidx.compose.ui.graphics.Color) {
    Image(
        painter = painterResource(drawable),
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        colorFilter = ColorFilter.tint(ink),
    )
}

internal object WritingTable {
    const val CONFIRM_MS = 1000
    /** Space above the desk so the lifted, rotated brush tip stays clear of the question. */
    const val BRUSH_CLEARANCE_DP = 20
    const val BRUSH_LIFT_DP = 6
    /** While the keyboard is up, the paper stays tall enough for a few lines of ink. */
    const val SHEET_MIN_KEYBOARD_DP = 156
}
