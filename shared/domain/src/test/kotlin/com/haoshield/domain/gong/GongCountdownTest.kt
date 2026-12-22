package com.haoshield.domain.gong

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration

class GongCountdownTest {

    @Test
    fun `the countdown rounds up so the last second still reads`() {
        assertEquals("0:01", GongCountdown.format(Duration.ofMillis(1)))
        assertEquals("0:01", GongCountdown.format(Duration.ofSeconds(1)))
        assertEquals("4:59", GongCountdown.format(Duration.ofSeconds(299)))
        assertEquals("5:00", GongCountdown.format(Duration.ofMinutes(5)))
        assertEquals("1:04:59", GongCountdown.format(Duration.ofSeconds(3899)))
    }

    @Test
    fun `spoken minutes round up and keep the singular`() {
        assertEquals("1 minute", GongCountdown.spokenMinutes(Duration.ofSeconds(1)))
        assertEquals("1 minute", GongCountdown.spokenMinutes(Duration.ofSeconds(60)))
        assertEquals("2 minutes", GongCountdown.spokenMinutes(Duration.ofSeconds(61)))
    }
}
