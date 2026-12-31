package com.haoshield.domain.websites

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Set hours when listed sites rest even without a session, such as weekday mornings. The window
 * belongs to the day it starts on; one that ends earlier than it starts runs past midnight into the
 * next day. A window that starts and ends at the same minute covers the whole day.
 */
data class RestHours(
    val enabled: Boolean = false,
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 17 * 60,
) {
    fun contains(at: LocalDateTime): Boolean {
        if (!enabled || days.isEmpty()) return false
        val minute = at.hour * 60 + at.minute
        val today = at.dayOfWeek
        return when {
            startMinute == endMinute -> today in days
            startMinute < endMinute -> today in days && minute >= startMinute && minute < endMinute
            else -> (today in days && minute >= startMinute) ||
                (today.minus(1) in days && minute < endMinute)
        }
    }

    fun sanitised(): RestHours = copy(
        startMinute = startMinute.coerceIn(0, MINUTES_IN_DAY - 1),
        endMinute = endMinute.coerceIn(0, MINUTES_IN_DAY - 1),
    )

    private companion object {
        const val MINUTES_IN_DAY = 24 * 60
    }
}

/**
 * Minutes a day on listed sites outside protected time and set hours. Once they are spent, the
 * sites rest until the day turns.
 */
data class DailyAllowance(
    val enabled: Boolean = false,
    val minutes: Int = 20,
) {
    val millis: Long get() = minutes * 60_000L

    fun sanitised(): DailyAllowance = copy(minutes = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES))

    companion object {
        const val MIN_MINUTES = 1
        const val MAX_MINUTES = 12 * 60
    }
}

/**
 * The whole website setting. Off until chosen. [customHosts] is null until the person edits the
 * list, so the presets can be refined in later versions without overwriting anyone's own choice.
 */
data class WebsiteRules(
    val enabled: Boolean = false,
    val customHosts: Set<String>? = null,
    val restHours: RestHours = RestHours(),
    val allowance: DailyAllowance = DailyAllowance(),
) {
    val hosts: Set<String> get() = customHosts ?: WebsitePresets.defaultHosts

    fun sanitised(): WebsiteRules = copy(
        customHosts = customHosts?.mapNotNull(WebsiteHosts::normaliseEntry)?.toSet(),
        restHours = restHours.sanitised(),
        allowance = allowance.sanitised(),
    )
}

/** Time spent on listed sites on one day. A new day starts from nothing. */
data class WebsiteUsage(
    val date: LocalDate,
    val millis: Long = 0L,
) {
    fun usedOn(day: LocalDate): Long = if (day == date) millis else 0L

    fun plus(day: LocalDate, more: Long): WebsiteUsage =
        WebsiteUsage(date = day, millis = usedOn(day) + more.coerceAtLeast(0L))
}

enum class RestReason {
    /** A protected session is running. */
    PROTECTED_TIME,

    /** Inside the set hours. */
    SET_HOURS,

    /** Today's minutes are spent. */
    ALLOWANCE_SPENT,

    /** Social media is resting outside a session, because that switch is on. */
    SOFT_BLOCK,
}

sealed interface WebsiteVerdict {
    /** Not a listed site, the setting is off, or a written pass is running. */
    data object Open : WebsiteVerdict

    /** Open, and the time counts toward today's allowance, of which [remainingMillis] is left. */
    data class Counting(val remainingMillis: Long) : WebsiteVerdict

    /** The site rests, behind the boundary. */
    data class Rest(val reason: RestReason) : WebsiteVerdict
}

object WebsiteDecision {

    /**
     * Whether [host] may show now. A written pass lets a site through whatever the reason, for its
     * fifteen minutes, as an unblock does for an app. Time on a pass doesn't count toward the
     * allowance: the sentence was the price.
     */
    fun decide(
        rules: WebsiteRules,
        host: String,
        at: LocalDateTime,
        sessionActive: Boolean,
        passActive: Boolean,
        usedTodayMillis: Long,
    ): WebsiteVerdict {
        if (!rules.enabled) return WebsiteVerdict.Open
        if (WebsiteHosts.matchingEntry(host, rules.hosts) == null) return WebsiteVerdict.Open
        if (passActive) return WebsiteVerdict.Open
        if (sessionActive) return WebsiteVerdict.Rest(RestReason.PROTECTED_TIME)
        if (rules.restHours.contains(at)) return WebsiteVerdict.Rest(RestReason.SET_HOURS)
        if (rules.allowance.enabled) {
            val remaining = rules.allowance.millis - usedTodayMillis
            return if (remaining > 0) {
                WebsiteVerdict.Counting(remaining)
            } else {
                WebsiteVerdict.Rest(RestReason.ALLOWANCE_SPENT)
            }
        }
        return WebsiteVerdict.Open
    }
}
