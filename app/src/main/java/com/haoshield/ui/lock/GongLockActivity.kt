package com.haoshield.ui.lock

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haoshield.MainActivity
import com.haoshield.R
import com.haoshield.data.gong.GongAlarmReceiver
import com.haoshield.data.gong.GongEntryPoint
import com.haoshield.data.gong.GongLockPresenter
import com.haoshield.data.gong.GongNotifications
import com.haoshield.data.gong.GongPlayerService
import com.haoshield.ui.theme.HaoTheme
import dagger.hilt.android.EntryPointAccessors
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/**
 * The gong, shown over the lock screen like an alarm.
 *
 * Join opens the Gong sitting and counts the occurrence through the existing participation
 * recorder. Later stops the ring and leaves the sitting. Manual gongs never open this page.
 */
class GongLockActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLock()
        val sittingKey = intent.getStringExtra(EXTRA_SITTING_KEY).orEmpty()
        val part = intent.getStringExtra(EXTRA_PART).orEmpty()
        setContent {
            HaoTheme(dark = true) {
                GongLockScreen(
                    part = part,
                    onJoin = { join(sittingKey) },
                    onLater = { later(sittingKey) },
                )
            }
        }
    }

    private fun showOverLock() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun join(sittingKey: String) {
        val deps = EntryPointAccessors.fromApplication(applicationContext, GongEntryPoint::class.java)
        deps.scope().launch {
            deps.srtParticipation().consider(gongPageForeground = true, appResumed = true)
        }
        GongLockPresenter.cancel(this)
        val open = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_OPEN_GONG, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
        }
        startActivity(open)
        finish()
    }

    private fun later(sittingKey: String) {
        GongPlayerService.stop(this)
        GongNotifications.cancel(this)
        GongLockPresenter.cancel(this)
        if (sittingKey.isNotBlank()) {
            sendBroadcast(
                Intent(this, GongAlarmReceiver::class.java)
                    .setAction(GongAlarmReceiver.ACTION_SILENCE)
                    .putExtra(GongAlarmReceiver.EXTRA_SITTING_KEY, sittingKey),
            )
        }
        finish()
    }

    companion object {
        const val EXTRA_SITTING_KEY = "gong.lock.sitting"
        const val EXTRA_PART = "gong.lock.part"

        fun intent(context: Context, notice: com.haoshield.data.gong.GongNotice): Intent =
            Intent(context, GongLockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_SITTING_KEY, notice.sittingKey)
                .putExtra(EXTRA_PART, notice.watchLine)
    }
}

@Composable
private fun GongLockScreen(
    part: String,
    onJoin: () -> Unit,
    onLater: () -> Unit,
) {
    val ink = HaoTheme.colors.ink
    val soft = HaoTheme.colors.inkSoft
    val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HaoTheme.colors.paper),
    ) {
        Image(
            painter = painterResource(R.drawable.ill_home_landscape),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            contentScale = ContentScale.FillWidth,
            alpha = 0.55f,
            colorFilter = ColorFilter.tint(HaoTheme.colors.inkSoft),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(36.dp))
            Text(
                text = "Sending righteous thoughts",
                color = ink,
                fontSize = 26.sp,
                fontFamily = FontFamily.Serif,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "The gong is ringing",
                color = soft,
                fontSize = 16.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(28.dp))
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(R.drawable.ill_gong_temple_gong_ink),
                    contentDescription = null,
                    modifier = Modifier.width(240.dp),
                    contentScale = ContentScale.FillWidth,
                    colorFilter = ColorFilter.tint(HaoTheme.colors.ink),
                )
                Text(
                    text = time,
                    color = ink,
                    fontSize = 42.sp,
                    fontFamily = FontFamily.Serif,
                )
            }
            if (part.isNotBlank()) {
                Text(
                    text = part,
                    color = soft,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Text(
                    text = "Join",
                    color = ink,
                    fontSize = 40.sp,
                    fontFamily = FontFamily.Serif,
                    modifier = Modifier
                        .clickable(onClick = onJoin)
                        .padding(12.dp),
                )
                Text(
                    text = "Later",
                    color = soft,
                    fontSize = 40.sp,
                    fontFamily = FontFamily.Serif,
                    modifier = Modifier
                        .clickable(onClick = onLater)
                        .padding(12.dp),
                )
            }
            Text(
                text = "Joining counts toward today's Reflections.",
                color = soft,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 28.dp),
            )
        }
    }
}
