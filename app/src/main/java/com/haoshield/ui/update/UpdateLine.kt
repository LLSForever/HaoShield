package com.haoshield.ui.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import com.haoshield.data.update.UpdateState
import com.haoshield.domain.update.TestBuild
import com.haoshield.ui.theme.HaoTheme

/**
 * One quiet line about an update and, under it, at most two small text actions. Used on Home,
 * centred, and in Settings, set left. Returns nothing to show for states with nothing to say.
 */
@Composable
fun UpdateLine(
    state: UpdateState,
    viewModel: UpdateViewModel,
    centred: Boolean,
    offerNotNow: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val content = describe(state) ?: return
    val align = if (centred) Alignment.CenterHorizontally else Alignment.Start

    Column(modifier = modifier, horizontalAlignment = align) {
        Text(
            text = content.text,
            style = HaoTheme.type.caption,
            color = HaoTheme.colors.inkSoft,
            textAlign = if (centred) TextAlign.Center else TextAlign.Start,
        )
        val actions = buildList<Pair<String, Act>> {
            content.primary?.let { add(it) }
            if (offerNotNow) content.build?.let { build -> add("Not now" to Act.SetAside(build)) }
        }
        if (actions.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(HaoTheme.spacing.sm)) {
                actions.forEachIndexed { index, (label, act) ->
                    TextButton(onClick = { perform(act, viewModel, context) }) {
                        Text(
                            text = label,
                            style = HaoTheme.type.caption,
                            color = if (index == 0) HaoTheme.colors.ink else HaoTheme.colors.inkSoft,
                        )
                    }
                }
            }
        }
    }
}

private sealed interface Act {
    data class Update(val build: TestBuild) : Act
    data object AllowInstall : Act
    data object ReleasePage : Act
    data object LookAgain : Act
    data class SetAside(val build: TestBuild) : Act
}

private data class LineContent(
    val text: String,
    val primary: Pair<String, Act>?,
    /** The build "Not now" would set aside, when it makes sense to offer it. */
    val build: TestBuild?,
)

private fun buildLabel(build: TestBuild) = "Build ${build.versionCode}"

private fun describe(state: UpdateState): LineContent? = when (state) {
    UpdateState.Idle -> null
    UpdateState.Checking -> LineContent("Looking for a newer build…", null, null)
    UpdateState.CheckingAgain -> LineContent("A newer build just came out. Checking again…", null, null)
    is UpdateState.UpToDate -> LineContent(
        text = state.latest?.let { "Up to date. ${buildLabel(it)} is the newest." } ?: "Up to date.",
        primary = null,
        build = null,
    )
    is UpdateState.Available -> LineContent(
        text = "${buildLabel(state.build)} is ready",
        primary = "Update" to Act.Update(state.build),
        build = state.build,
    )
    is UpdateState.Downloading -> LineContent(
        text = "Downloading ${buildLabel(state.build).lowercase()} · ${(state.fraction * 100).toInt()}%",
        primary = null,
        build = null,
    )
    is UpdateState.NeedsInstallPermission -> LineContent(
        text = "Android asks you to let Hǎo Shield install its own updates, once",
        primary = "Allow" to Act.AllowInstall,
        build = state.build,
    )
    is UpdateState.Installing -> LineContent(
        text = "Opening Android's installer for ${buildLabel(state.build).lowercase()}",
        primary = null,
        build = null,
    )
    is UpdateState.SignedDifferently -> LineContent(
        text = "${buildLabel(state.build)} is signed with a different key, so it can't update " +
            "this copy. Uninstall Hǎo Shield, then install it from the release page.",
        primary = "Release page" to Act.ReleasePage,
        build = state.build,
    )
    is UpdateState.Failed -> LineContent(
        text = state.message,
        primary = state.build?.let { "Try again" to Act.Update(it) } ?: ("Look again" to Act.LookAgain),
        build = state.build,
    )
}

private fun perform(act: Act, viewModel: UpdateViewModel, context: Context) {
    when (act) {
        is Act.Update -> viewModel.update(act.build)
        Act.AllowInstall -> context.startSafely(viewModel.installPermissionIntent())
        Act.ReleasePage -> context.startSafely(viewModel.releasePageIntent())
        Act.LookAgain -> viewModel.checkNow()
        is Act.SetAside -> viewModel.setAside(act.build)
    }
}

private fun Context.startSafely(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Nothing on the phone can open it; the line stays as it is.
    }
}
