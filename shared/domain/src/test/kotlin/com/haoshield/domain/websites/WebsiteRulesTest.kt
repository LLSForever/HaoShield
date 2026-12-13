package com.haoshield.domain.websites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class WebsiteRulesTest {

    // A Monday.
    private val monday = LocalDate.of(2026, 12, 14)
    private fun at(day: LocalDate, hour: Int, minute: Int = 0) = day.atTime(hour, minute)

    private val on = WebsiteRules(enabled = true)

    private fun decide(
        rules: WebsiteRules = on,
        host: String = "www.instagram.com",
        at: LocalDateTime = at(monday, 12),
        session: Boolean = false,
        pass: Boolean = false,
        used: Long = 0L,
    ) = WebsiteDecision.decide(rules, host, at, session, pass, used)

    @Test
    fun `off by default, and off means open`() {
        assertFalse(WebsiteRules().enabled)
        assertEquals(WebsiteVerdict.Open, decide(rules = WebsiteRules(), session = true))
    }

    @Test
    fun `listed sites rest during protected time, others stay open`() {
        assertEquals(WebsiteVerdict.Rest(RestReason.PROTECTED_TIME), decide(session = true))
        assertEquals(WebsiteVerdict.Open, decide(host = "en.falundafa.org", session = true))
        assertEquals(WebsiteVerdict.Open, decide())
    }

    @Test
    fun `a written pass lets the site through`() {
        assertEquals(WebsiteVerdict.Open, decide(session = true, pass = true))
    }

    @Test
    fun `set hours rest the sites without a session`() {
        val hours = on.copy(restHours = RestHours(enabled = true, days = setOf(DayOfWeek.MONDAY)))
        assertEquals(WebsiteVerdict.Rest(RestReason.SET_HOURS), decide(rules = hours, at = at(monday, 9)))
        assertEquals(WebsiteVerdict.Open, decide(rules = hours, at = at(monday, 17)))
        assertEquals(WebsiteVerdict.Open, decide(rules = hours, at = at(monday.plusDays(1), 10)))
    }

    @Test
    fun `hours that end before they start run past midnight`() {
        val night = RestHours(enabled = true, days = setOf(DayOfWeek.MONDAY), startMinute = 21 * 60, endMinute = 6 * 60)
        assertTrue(night.contains(at(monday, 22)))
        assertTrue(night.contains(at(monday.plusDays(1), 5, 59)))
        assertFalse(night.contains(at(monday.plusDays(1), 6)))
        assertFalse(night.contains(at(monday, 5)))
    }

    @Test
    fun `the same start and end covers the whole day`() {
        val allDay = RestHours(enabled = true, days = setOf(DayOfWeek.MONDAY), startMinute = 0, endMinute = 0)
        assertTrue(allDay.contains(at(monday, 0)))
        assertTrue(allDay.contains(at(monday, 23, 59)))
        assertFalse(allDay.contains(at(monday.plusDays(1), 12)))
    }

    @Test
    fun `the allowance counts down and then rests the sites`() {
        val allowance = on.copy(allowance = DailyAllowance(enabled = true, minutes = 20))
        assertEquals(WebsiteVerdict.Counting(20 * 60_000L), decide(rules = allowance))
        assertEquals(WebsiteVerdict.Counting(60_000L), decide(rules = allowance, used = 19 * 60_000L))
        assertEquals(WebsiteVerdict.Rest(RestReason.ALLOWANCE_SPENT), decide(rules = allowance, used = 20 * 60_000L))
        // Protected time comes first: the allowance doesn't open a site inside a session.
        assertEquals(WebsiteVerdict.Rest(RestReason.PROTECTED_TIME), decide(rules = allowance, session = true))
    }

    @Test
    fun `usage starts again each day`() {
        val usage = WebsiteUsage(monday).plus(monday, 5_000L).plus(monday, 5_000L)
        assertEquals(10_000L, usage.usedOn(monday))
        assertEquals(0L, usage.usedOn(monday.plusDays(1)))
        assertEquals(3_000L, usage.plus(monday.plusDays(1), 3_000L).usedOn(monday.plusDays(1)))
    }

    @Test
    fun `a customised list replaces the presets, even when empty`() {
        val custom = on.copy(customHosts = setOf("news.example.com"))
        assertEquals(WebsiteVerdict.Open, decide(rules = custom, session = true))
        assertEquals(
            WebsiteVerdict.Rest(RestReason.PROTECTED_TIME),
            decide(rules = custom, host = "news.example.com", session = true),
        )
        assertEquals(WebsiteVerdict.Open, decide(rules = on.copy(customHosts = emptySet()), session = true))
    }
}
