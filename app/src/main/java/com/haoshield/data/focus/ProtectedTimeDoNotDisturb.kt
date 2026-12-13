package com.haoshield.data.focus

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.Condition
import androidx.annotation.RequiresApi
import com.haoshield.MainActivity
import com.haoshield.domain.service.SessionManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The one place the app turns Do Not Disturb on and off. It is on while protected time runs, when
 * you've chosen that in Settings, and while a practice runs whose "quiet the phone" is set.
 *
 * On Android 10 and later the app keeps its own Do Not Disturb rule, named Hǎo Shield, and
 * switches it on and off. Your phone shows it by that name, it follows your own Do Not
 * Disturb exceptions (starred contacts, alarms, and so on), and switching it off never touches a
 * Do Not Disturb you set yourself. On Android 8 and 9, which have no such rules, the app turns
 * Do Not Disturb on only if it was off, and turns it off afterwards only if it is still the one
 * the app turned on.
 *
 * Both need Do Not Disturb access, which only you can grant, in the phone's settings.
 */
@Singleton
class ProtectedTimeDoNotDisturb @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: DoNotDisturbPreferences,
    private val sessionManager: SessionManager,
) {
    private val notificationManager: NotificationManager
        get() = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val applying = Mutex()
    private var scope: CoroutineScope? = null

    @Volatile private var wanted = false

    /** A practice that quiets the phone is under way. */
    private val practiceWants = MutableStateFlow(false)

    fun isAccessGranted(): Boolean = notificationManager.isNotificationPolicyAccessGranted

    /** Opens the phone's list of apps allowed to change Do Not Disturb. */
    fun accessSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Follows the session and the setting for as long as the app runs. */
    fun start(scope: CoroutineScope) {
        this.scope = scope
        combine(
            sessionManager.observeSessionState().map { it != null }.distinctUntilChanged(),
            preferences.observeEnabled(),
            practiceWants,
        ) { active, enabled, practice -> (active && enabled) || practice }
            .distinctUntilChanged()
            .onEach { on ->
                wanted = on
                apply(on)
            }
            .launchIn(scope)
    }

    /**
     * A practice asks for quiet while it runs, or lets it go when it ends. Protected time keeps
     * its own quiet either way. Returns whether the phone can be quieted at all.
     */
    fun holdForPractice(on: Boolean): Boolean {
        practiceWants.value = on
        return isAccessGranted()
    }

    /** Applies the current choice again, for when access was granted partway through a session. */
    fun reapply() {
        scope?.launch { apply(wanted) }
    }

    private suspend fun apply(on: Boolean) = applying.withLock {
        if (!isAccessGranted()) return@withLock
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) applyRule(on) else applyLegacy(on)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun applyRule(on: Boolean) {
        val id = if (on) ensureRule() else existingRule()
        id ?: return
        val state = if (on) Condition.STATE_TRUE else Condition.STATE_FALSE
        notificationManager.setAutomaticZenRuleState(
            id,
            Condition(conditionId(), RULE_NAME, state),
        )
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun existingRule(): String? =
        preferences.ruleId()?.takeIf { notificationManager.getAutomaticZenRule(it) != null }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun ensureRule(): String? {
        existingRule()?.let { return it }
        val rule = AutomaticZenRule(
            RULE_NAME,
            null,
            ComponentName(context, MainActivity::class.java),
            conditionId(),
            null,
            NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            true,
        )
        val id = notificationManager.addAutomaticZenRule(rule) ?: return null
        preferences.setRuleId(id)
        return id
    }

    private fun conditionId(): Uri = Uri.Builder()
        .scheme(Condition.SCHEME)
        .authority(context.packageName)
        .appendPath("protected_time")
        .build()

    private suspend fun applyLegacy(on: Boolean) {
        val current = notificationManager.currentInterruptionFilter
        if (on) {
            if (current == NotificationManager.INTERRUPTION_FILTER_ALL) {
                notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                preferences.setLegacyApplied(true)
            }
        } else if (preferences.isLegacyApplied()) {
            if (current == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
                notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            }
            preferences.setLegacyApplied(false)
        }
    }

    private companion object {
        const val RULE_NAME = "Hǎo Shield"
    }
}
