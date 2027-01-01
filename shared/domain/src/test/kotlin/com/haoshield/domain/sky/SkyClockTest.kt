package com.haoshield.domain.sky

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkyClockTest {

    @Test
    fun `fixed windows match the fallback hours`() {
        assertEquals(SkyPhase.NIGHT, SkyClock.fixedPhase(LocalTime.of(4, 59)))
        assertEquals(SkyPhase.DAWN, SkyClock.fixedPhase(LocalTime.of(5, 0)))
        assertEquals(SkyPhase.DAWN, SkyClock.fixedPhase(LocalTime.of(7, 59)))
        assertEquals(SkyPhase.DAY, SkyClock.fixedPhase(LocalTime.of(8, 0)))
        assertEquals(SkyPhase.DAY, SkyClock.fixedPhase(LocalTime.of(16, 59)))
        assertEquals(SkyPhase.DUSK, SkyClock.fixedPhase(LocalTime.of(17, 0)))
        assertEquals(SkyPhase.DUSK, SkyClock.fixedPhase(LocalTime.of(19, 29)))
        assertEquals(SkyPhase.NIGHT, SkyClock.fixedPhase(LocalTime.of(19, 30)))
    }

    @Test
    fun `Brisbane in January has a morning sunrise and an evening sunset`() {
        val zone = ZoneId.of("Australia/Brisbane")
        val solar = SkyClock.solarDay(LocalDate.of(2027, 1, 1), SkyClock.placeForZone(zone.id), zone)
        assertNotNull(solar)
        assertTrue(solar!!.sunriseMinute in (4 * 60 + 30)..(5 * 60 + 30))
        assertTrue(solar.sunsetMinute in (18 * 60)..(19 * 60))
    }

    @Test
    fun `midday sits high and near the centre, dawn low and left`() {
        val solar = SolarDay(sunriseMinute = 5 * 60, sunsetMinute = 18 * 60 + 40)
        val noon = SkyClock.moment(LocalTime.of(12, 0), solar)
        assertEquals(SkyPhase.DAY, noon.phase)
        assertTrue(noon.arcY < 0.40f)
        assertTrue(noon.arcX in 0.40f..0.60f)

        val dawn = SkyClock.moment(LocalTime.of(5, 0), solar)
        assertEquals(SkyPhase.DAWN, dawn.phase)
        assertTrue(dawn.arcX < 0.40f)
        assertTrue(dawn.arcY > 0.55f)
    }

    @Test
    fun `without a solar day the fixed windows place the sky`() {
        val night = SkyClock.moment(LocalTime.of(21, 40), solar = null)
        assertEquals(SkyPhase.NIGHT, night.phase)
        val day = SkyClock.moment(LocalTime.of(14, 18), solar = null)
        assertEquals(SkyPhase.DAY, day.phase)
    }

    @Test
    fun `Australia Brisbane resolves to Brisbane`() {
        val place = SkyClock.placeForZone("Australia/Brisbane")
        assertEquals(-27.4698, place.latitude, 0.001)
        assertEquals(153.0251, place.longitude, 0.001)
    }
}
