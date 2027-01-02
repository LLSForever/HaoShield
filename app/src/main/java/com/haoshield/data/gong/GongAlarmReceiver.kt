package com.haoshield.data.gong

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.haoshield.domain.gong.GongPlanner
import com.haoshield.domain.gong.GongRingKind
import com.haoshield.domain.gong.GongSound
import com.haoshield.domain.gong.GongStrikePlan
import com.haoshield.domain.gong.GongVibrationStrength
import dagger.hilt.android.EntryPointAccessors
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Where the gong's alarm lands, and where "silence this sitting" is pressed.
 *
 * On a ring it first sets the alarm for the ring after, so nothing that goes wrong while sounding
 * this one can stop the next, then hands the strike to [GongPlayerService].
 */
class GongAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val deps = EntryPointAccessors.fromApplication(
            context.applicationContext,
            GongEntryPoint::class.java,
        )
        val pending = goAsync()
        deps.scope().launch {
            try {
                when (intent.action) {
                    ACTION_RING -> ring(context, deps, intent.getLongExtra(EXTRA_AT, 0L))
                    ACTION_SILENCE -> silence(context, deps, intent.getStringExtra(EXTRA_SITTING_KEY))
                }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun ring(context: Context, deps: GongEntryPoint, atMillis: Long) {
        val now = Instant.now()
        val at = Instant.ofEpochMilli(atMillis)
        val late = Duration.between(at, now) > LATE_LIMIT

        val schedules = deps.store().schedules()
        val rings = GongPlanner.ringsAt(
            schedules = schedules,
            at = at,
            phoneZone = ZoneId.systemDefault(),
            silencedSittings = deps.store().silencedSittings(),
            extra = deps.store().extraSitting(),
        )

        // A late alarm (the phone was off, or Android held it back) sets the next one from now,
        // so a run of missed rings isn't sounded one after another. Presence is still read: a
        // strike that arrives inside the five-minute grace can still count the sitting.
        deps.sessionManager().awaitRestored()
        deps.srtParticipation().consider()
        deps.scheduler().reschedule(after = if (late) now else at)
        if (late) return

        // Two schedules falling together sound once: the first one's gong, the first one's notice.
        // The last gong of a sitting started by hand ends it, so the play button is ready again.
        rings.firstOrNull { it.sitting.isExtra && it.kind == GongRingKind.END }?.let {
            deps.store().setExtraSitting(null)
        }

        val ring = rings.firstOrNull() ?: return
        val schedule = schedules.firstOrNull { it.id == ring.scheduleId } ?: return
        val notice = GongNotice.of(context, ring, schedule)
        val audible = rings.any { r ->
            val s = schedules.firstOrNull { it.id == r.scheduleId } ?: return@any false
            deps.player().shouldSound(s.ringWhenSilent)
        }
        val mode = deps.strikeModeStore().strikeMode()
        val strength = deps.vibrationStrengthStore().vibrationStrength()
        val watch = deps.watchAlertsStore().watchAlerts()
        val plan = GongStrikePlan.of(mode, audible)
        // The reminder before a sitting is softer than the sitting, and in its own sound.
        val reminder = ring.kind == GongRingKind.PRE_ALERT
        val volume = schedule.volume * if (reminder) PRE_ALERT_SCALE else 1f
        val sound = if (reminder) schedule.preAlertSound else schedule.sound

        val started = GongPlayerService.start(
            context, notice, sound, volume, audible, mode, strength, watch,
        )
        GongLockPresenter.maybeShow(context, schedule, ring.kind, notice)
        if (started) return

        // Android refused the service (an inexact alarm can't start one from the background).
        // Post the notice and strike from here: the receiver is given enough time.
        GongNotifications.post(context, notice)
        GongNotifications.postStrike(context, notice, watch)
        playFallback(deps, plan, sound, volume, strength)
        if (notice.dismissAfterSound) GongNotifications.cancel(context, strike = false)
    }

    private suspend fun silence(context: Context, deps: GongEntryPoint, sittingKey: String?) {
        if (sittingKey == null) return
        deps.player().stopAll()
        deps.vibrator().cancel()
        GongPlayerService.stop(context)
        GongLockPresenter.cancel(context)
        deps.store().silence(
            sittingKey = sittingKey,
            pruneBeforeEpochMillis = System.currentTimeMillis() - Duration.ofDays(2).toMillis(),
        )
        // Silencing a sitting started by hand ends it.
        val extra = deps.store().extraSitting()
        if (extra != null && sittingKey == "${extra.scheduleId}@${extra.start.toEpochMilli()}") {
            deps.store().setExtraSitting(null)
        }
        deps.scheduler().reschedule()
    }

    /** Sound, pulse, or both, when the player service could not be started. */
    private suspend fun playFallback(
        deps: GongEntryPoint,
        plan: GongStrikePlan,
        sound: GongSound,
        volume: Float,
        strength: GongVibrationStrength,
    ) {
        if (plan.idle) return
        val soundLeft = AtomicBoolean(plan.playSound)
        val vibrateLeft = AtomicBoolean(plan.vibrate)
        val timeout = if (plan.playSound) FALLBACK_SOUND_MILLIS else FALLBACK_VIBRATE_MILLIS
        withTimeoutOrNull(timeout) {
            suspendCancellableCoroutine { done ->
                fun finished() {
                    if (!soundLeft.get() && !vibrateLeft.get() && done.isActive) done.resume(Unit)
                }
                if (plan.playSound) {
                    deps.player().strike(sound, volume) {
                        soundLeft.set(false)
                        finished()
                    }
                }
                if (plan.vibrate) {
                    deps.vibrator().pulse(sound, strength) {
                        vibrateLeft.set(false)
                        finished()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_RING = "com.haoshield.action.GONG_RING"
        const val ACTION_SILENCE = "com.haoshield.action.GONG_SILENCE"
        const val EXTRA_AT = "gong.at"
        const val EXTRA_SITTING_KEY = "gong.sitting"

        /** A ring this late has missed its moment; it is let go rather than sounded. */
        private val LATE_LIMIT: Duration = Duration.ofMinutes(2)
        private const val PRE_ALERT_SCALE = 0.55f
        private const val FALLBACK_SOUND_MILLIS = 9_000L
        private val FALLBACK_VIBRATE_MILLIS = GongStrikeVibrator.MAX_DURATION_MILLIS + 500L
    }
}

/**
 * The system's hints that the next gong's moment may have moved: a reboot, a new clock time or
 * time zone, an app update, or the exact-alarm permission being granted or taken away.
 */
class GongRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED) return
        val deps = EntryPointAccessors.fromApplication(
            context.applicationContext,
            GongEntryPoint::class.java,
        )
        val pending = goAsync()
        deps.scope().launch {
            try {
                deps.scheduler().reschedule()
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val HANDLED = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
