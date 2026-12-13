package com.haoshield.domain.websites

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek

class WebsiteRulesCodecTest {

    @Test
    fun `rules come back as they went in`() {
        val rules = WebsiteRules(
            enabled = true,
            customHosts = setOf("instagram.com", "youtube.com"),
            restHours = RestHours(true, setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY), 21 * 60, 6 * 60),
            allowance = DailyAllowance(true, 25),
        )
        assertEquals(rules, WebsiteRulesCodec.decode(WebsiteRulesCodec.encode(rules)))
    }

    @Test
    fun `untouched presets stay untouched`() {
        val rules = WebsiteRules(enabled = true)
        val decoded = WebsiteRulesCodec.decode(WebsiteRulesCodec.encode(rules))
        assertEquals(null, decoded.customHosts)
        assertEquals(WebsitePresets.defaultHosts, decoded.hosts)
    }

    @Test
    fun `an emptied list stays empty`() {
        val rules = WebsiteRules(enabled = true, customHosts = emptySet())
        assertEquals(emptySet<String>(), WebsiteRulesCodec.decode(WebsiteRulesCodec.encode(rules)).customHosts)
    }

    @Test
    fun `nothing stored or damaged reads as the defaults, which are off`() {
        assertEquals(WebsiteRules(), WebsiteRulesCodec.decode(null))
        assertEquals(WebsiteRules(), WebsiteRulesCodec.decode("web-v1\u001F1"))
        assertEquals(WebsiteRules(), WebsiteRulesCodec.decode("something else"))
    }

    @Test
    fun `bad hosts and wild values are cleaned on the way in`() {
        val rules = WebsiteRules(
            customHosts = setOf("https://www.Reddit.com/r/x", "not a site", "a\u001Fb.com"),
            restHours = RestHours(startMinute = -5, endMinute = 5000),
            allowance = DailyAllowance(minutes = 99999),
        )
        val decoded = WebsiteRulesCodec.decode(WebsiteRulesCodec.encode(rules))
        assertEquals(setOf("reddit.com"), decoded.customHosts)
        assertEquals(0, decoded.restHours.startMinute)
        assertEquals(1439, decoded.restHours.endMinute)
        assertEquals(DailyAllowance.MAX_MINUTES, decoded.allowance.minutes)
    }
}
