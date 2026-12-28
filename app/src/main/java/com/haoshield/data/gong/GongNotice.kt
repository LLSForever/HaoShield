package com.haoshield.data.gong

import android.content.Context
import android.content.Intent
import com.haoshield.R
import com.haoshield.domain.gong.GongRing
import com.haoshield.domain.gong.GongRingKind
import com.haoshield.domain.gong.GongSchedule
import com.haoshield.domain.gong.GongWatchStrikes

/**
 * What the gong's notification says for one ring: which part of the sitting has begun, and until
 * when. Carried to the player service as intent extras.
 */
data class GongNotice(
    val title: String,
    val line: String,
    val subText: String?,
    /** A time the notification counts down to, or 0 for none. */
    val countdownToMillis: Long,
    /** When the notification takes itself away. */
    val timeoutAtMillis: Long,
    /** Whether later rings of this sitting are still to come, so silencing it means something. */
    val silenceable: Boolean,
    /** A lone strike, or the close of a sitting: nothing left to show once the sound is done. */
    val dismissAfterSound: Boolean,
    val sittingKey: String,
    val sittingStartMillis: Long,
    /** Short line a paired watch shows for this strike, such as "Part 1 of 3". */
    val watchLine: String = line,
) {
    fun writeTo(intent: Intent): Intent = intent
        .putExtra(EXTRA_TITLE, title)
        .putExtra(EXTRA_LINE, line)
        .putExtra(EXTRA_SUB, subText)
        .putExtra(EXTRA_COUNTDOWN, countdownToMillis)
        .putExtra(EXTRA_TIMEOUT, timeoutAtMillis)
        .putExtra(EXTRA_SILENCEABLE, silenceable)
        .putExtra(EXTRA_DISMISS, dismissAfterSound)
        .putExtra(EXTRA_KEY, sittingKey)
        .putExtra(EXTRA_START, sittingStartMillis)
        .putExtra(EXTRA_WATCH_LINE, watchLine)

    companion object {
        private const val EXTRA_TITLE = "gong.title"
        private const val EXTRA_LINE = "gong.line"
        private const val EXTRA_SUB = "gong.sub"
        private const val EXTRA_COUNTDOWN = "gong.countdown"
        private const val EXTRA_TIMEOUT = "gong.timeout"
        private const val EXTRA_SILENCEABLE = "gong.silenceable"
        private const val EXTRA_DISMISS = "gong.dismiss"
        private const val EXTRA_KEY = "gong.key"
        private const val EXTRA_START = "gong.start"
        private const val EXTRA_WATCH_LINE = "gong.watch"

        /** A minute's grace after a sitting ends before its notification goes. */
        private const val LINGER_MILLIS = 60_000L

        fun readFrom(intent: Intent): GongNotice? {
            val key = intent.getStringExtra(EXTRA_KEY) ?: return null
            return GongNotice(
                title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                line = intent.getStringExtra(EXTRA_LINE).orEmpty(),
                subText = intent.getStringExtra(EXTRA_SUB),
                countdownToMillis = intent.getLongExtra(EXTRA_COUNTDOWN, 0L),
                timeoutAtMillis = intent.getLongExtra(EXTRA_TIMEOUT, 0L),
                silenceable = intent.getBooleanExtra(EXTRA_SILENCEABLE, false),
                dismissAfterSound = intent.getBooleanExtra(EXTRA_DISMISS, true),
                sittingKey = key,
                sittingStartMillis = intent.getLongExtra(EXTRA_START, 0L),
                watchLine = intent.getStringExtra(EXTRA_WATCH_LINE)
                    ?: intent.getStringExtra(EXTRA_LINE).orEmpty(),
            )
        }

        fun of(context: Context, ring: GongRing, schedule: GongSchedule): GongNotice {
            val sitting = ring.sitting
            val segments = schedule.segments
            val start = sitting.start
            val end = sitting.end
            val time = { at: java.time.Instant -> GongTimeFormat.format(context, at) }
            val base = GongNotice(
                title = schedule.name.ifBlank { context.getString(R.string.gong_notification_default_title) },
                line = "",
                subText = null,
                countdownToMillis = 0L,
                timeoutAtMillis = maxOf(end, start).toEpochMilli() + LINGER_MILLIS,
                silenceable = false,
                dismissAfterSound = true,
                sittingKey = sitting.key,
                sittingStartMillis = start.toEpochMilli(),
            )

            var partLabel = ""
            val notice = when (ring.kind) {
                GongRingKind.PRE_ALERT -> base.copy(
                    line = context.getString(R.string.gong_notification_begins_at, time(start)),
                    countdownToMillis = start.toEpochMilli(),
                    silenceable = true,
                    dismissAfterSound = false,
                )

                GongRingKind.END -> base.copy(
                    line = context.getString(R.string.gong_notification_finished),
                )

                GongRingKind.START, GongRingKind.SEGMENT -> {
                    if (segments.isEmpty()) {
                        // A lone strike: the notice is just the time it marks.
                        base.copy(line = time(start))
                    } else {
                        val index = ring.segmentIndex.coerceIn(0, segments.lastIndex)
                        val moreToCome = (schedule.gongBetweenSegments && index < segments.lastIndex) ||
                            schedule.gongAtEnd
                        val segmentEnd = start.plusSeconds(
                            segments.take(index + 1).sumOf { it.minutes } * 60L,
                        )
                        val showParts = segments.size > 1 && schedule.gongBetweenSegments
                        if (showParts) {
                            val part = segments[index].label.ifBlank {
                                context.getString(R.string.gong_notification_part, index + 1, segments.size)
                            }
                            partLabel = segments[index].label
                            base.copy(
                                line = context.getString(
                                    R.string.gong_notification_part_until,
                                    part,
                                    time(segmentEnd),
                                ),
                                subText = context.getString(R.string.gong_notification_ends, time(end)),
                                countdownToMillis = segmentEnd.toEpochMilli(),
                                silenceable = moreToCome,
                                dismissAfterSound = false,
                            )
                        } else {
                            base.copy(
                                line = context.getString(R.string.gong_notification_until, time(end)),
                                countdownToMillis = end.toEpochMilli(),
                                silenceable = moreToCome,
                                dismissAfterSound = false,
                            )
                        }
                    }
                }
            }
            val watch = GongWatchStrikes.notice(
                scheduleName = notice.title,
                kind = ring.kind,
                segmentIndex = ring.segmentIndex.coerceAtLeast(0),
                segmentCount = segments.size,
                partLabel = partLabel,
                fallbackLine = notice.line,
            )
            return notice.copy(watchLine = watch.line)
        }
    }
}
