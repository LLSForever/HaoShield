package com.haoshield.domain.websites

import java.time.DayOfWeek

/**
 * The website setting to and from one string, for a preferences store, in the same plain style as
 * the gong timer's schedules. Hosts are normalised before they are written, so they hold only
 * letters, digits, dots and hyphens, and a separator can never appear inside one.
 *
 * Decoding forgives: anything unreadable falls back to the defaults, which leave the setting off.
 */
object WebsiteRulesCodec {

    private const val VERSION = "web-v1"
    private const val FIELD = '\u001F'
    private const val ITEM = '\u001D'

    fun encode(rules: WebsiteRules): String {
        val clean = rules.sanitised()
        return listOf(
            VERSION,
            clean.enabled.flag(),
            (clean.customHosts != null).flag(),
            clean.customHosts.orEmpty().sorted().joinToString(ITEM.toString()),
            clean.restHours.enabled.flag(),
            clean.restHours.days.sorted().joinToString(",") { it.value.toString() },
            clean.restHours.startMinute.toString(),
            clean.restHours.endMinute.toString(),
            clean.allowance.enabled.flag(),
            clean.allowance.minutes.toString(),
        ).joinToString(FIELD.toString())
    }

    fun decode(raw: String?): WebsiteRules {
        if (raw.isNullOrEmpty()) return WebsiteRules()
        return runCatching {
            val f = raw.split(FIELD)
            require(f[0] == VERSION)
            WebsiteRules(
                enabled = f[1] == "1",
                customHosts = if (f[2] == "1") {
                    f[3].split(ITEM).filter { it.isNotEmpty() }.toSet()
                } else {
                    null
                },
                restHours = RestHours(
                    enabled = f[4] == "1",
                    days = f[5].split(',').filter { it.isNotEmpty() }
                        .map { DayOfWeek.of(it.toInt()) }.toSet(),
                    startMinute = f[6].toInt(),
                    endMinute = f[7].toInt(),
                ),
                allowance = DailyAllowance(enabled = f[8] == "1", minutes = f[9].toInt()),
            ).sanitised()
        }.getOrDefault(WebsiteRules())
    }

    private fun Boolean.flag(): String = if (this) "1" else "0"
}
