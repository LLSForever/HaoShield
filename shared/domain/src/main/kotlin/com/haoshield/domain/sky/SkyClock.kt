package com.haoshield.domain.sky

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

enum class SkyPhase { DAWN, DAY, DUSK, NIGHT }

data class SkyPlace(val latitude: Double, val longitude: Double)

data class SolarDay(
    val sunriseMinute: Int,
    val sunsetMinute: Int,
    /** Civil dawn: sun 6° below the horizon, before sunrise. */
    val civilDawnMinute: Int = sunriseMinute - 30,
    /** Civil dusk: sun 6° below the horizon, after sunset. Night begins here. */
    val civilDuskMinute: Int = sunsetMinute + 30,
)

data class SkyMoment(
    val phase: SkyPhase,
    /** 0 at the start of [phase], 1 at its end. */
    val phaseProgress: Float,
    /** Horizontal place on the arc, 0 left to 1 right. */
    val arcX: Float,
    /** Vertical place, 0 high in the sky to 1 near the hills. */
    val arcY: Float,
    val blendTo: SkyPhase,
    val blend: Float,
)

/** A point on the sun or moon's path, as fractions of the screen. */
data class SkyArc(val x: Float, val y: Float)

/**
 * Where the sun and moon sit, and which sky is showing.
 *
 * Sunrise and sunset come from a standard solar approximation. If that cannot be worked out,
 * fixed windows are used: dawn 5:00–7:59, day 8:00–16:59, dusk 17:00–19:29, night 19:30–4:59.
 */
object SkyClock {

    fun placeForZone(zoneId: String): SkyPlace = ZONE_PLACES[zoneId] ?: run {
        val offsetHours = ZoneId.of(zoneId).rules.getOffset(java.time.Instant.EPOCH).totalSeconds / 3600.0
        SkyPlace(latitude = 0.0, longitude = (offsetHours * 15.0).coerceIn(-180.0, 180.0))
    }

    fun solarDay(date: LocalDate, place: SkyPlace, zone: ZoneId): SolarDay? {
        val sunrise = eventMinute(date, place, zone, rising = true, zenith = 90.833) ?: return null
        val sunset = eventMinute(date, place, zone, rising = false, zenith = 90.833) ?: return null
        val civilDawn = eventMinute(date, place, zone, rising = true, zenith = 96.0) ?: return null
        val civilDusk = eventMinute(date, place, zone, rising = false, zenith = 96.0) ?: return null
        if (sunset <= sunrise) return null
        if (civilDusk <= sunset || civilDawn >= sunrise) return null
        return SolarDay(sunrise, sunset, civilDawn, civilDusk)
    }

    fun moment(time: LocalTime, solar: SolarDay?): SkyMoment {
        val minute = time.hour * 60 + time.minute
        return if (solar != null) solarMoment(minute, solar) else fixedMoment(minute)
    }

    fun fixedPhase(time: LocalTime): SkyPhase {
        val minute = time.hour * 60 + time.minute
        return when (minute) {
            in 5 * 60 until 8 * 60 -> SkyPhase.DAWN
            in 8 * 60 until 17 * 60 -> SkyPhase.DAY
            in 17 * 60 until 19 * 60 + 30 -> SkyPhase.DUSK
            else -> SkyPhase.NIGHT
        }
    }

    private fun solarMoment(minute: Int, solar: SolarDay): SkyMoment {
        val dawnStart = solar.civilDawnMinute
        val dawnEnd = solar.sunriseMinute + 60
        val duskStart = solar.sunsetMinute - 60
        val duskEnd = solar.civilDuskMinute
        val phase = when {
            minute in dawnStart until dawnEnd -> SkyPhase.DAWN
            minute in dawnEnd until duskStart -> SkyPhase.DAY
            minute in duskStart until duskEnd -> SkyPhase.DUSK
            else -> SkyPhase.NIGHT
        }
        val (start, end) = bounds(phase, dawnStart, dawnEnd, duskStart, duskEnd)
        val span = ((end - start + 1440) % 1440).coerceAtLeast(1)
        val into = ((minute - start + 1440) % 1440).coerceIn(0, span)
        val progress = into / span.toFloat()
        val blend = ((progress - 0.82f) / 0.18f).coerceIn(0f, 1f)
        val arc = arc(phase, progress)
        return SkyMoment(
            phase = phase,
            phaseProgress = progress,
            arcX = arc.x,
            arcY = arc.y,
            blendTo = next(phase),
            blend = blend,
        )
    }

    private fun fixedMoment(minute: Int): SkyMoment {
        val phase = fixedPhase(LocalTime.of(minute / 60, minute % 60))
        val (start, end) = when (phase) {
            SkyPhase.DAWN -> 5 * 60 to 8 * 60
            SkyPhase.DAY -> 8 * 60 to 17 * 60
            SkyPhase.DUSK -> 17 * 60 to 19 * 60 + 30
            SkyPhase.NIGHT -> 19 * 60 + 30 to 5 * 60
        }
        val span = ((end - start + 1440) % 1440).coerceAtLeast(1)
        val into = ((minute - start + 1440) % 1440).coerceIn(0, span)
        val progress = into / span.toFloat()
        val blend = ((progress - 0.82f) / 0.18f).coerceIn(0f, 1f)
        val arc = arc(phase, progress)
        return SkyMoment(phase, progress, arc.x, arc.y, next(phase), blend)
    }

    /** Where the sun or moon sits at [progress] through [phase]. */
    fun arc(phase: SkyPhase, progress: Float): SkyArc =
        SkyArc(arcX(phase, progress), arcY(phase, progress))

    private fun bounds(
        phase: SkyPhase,
        dawnStart: Int,
        dawnEnd: Int,
        duskStart: Int,
        duskEnd: Int,
    ): Pair<Int, Int> = when (phase) {
        SkyPhase.DAWN -> dawnStart to dawnEnd
        SkyPhase.DAY -> dawnEnd to duskStart
        SkyPhase.DUSK -> duskStart to duskEnd
        SkyPhase.NIGHT -> duskEnd to dawnStart
    }

    private fun next(phase: SkyPhase): SkyPhase = when (phase) {
        SkyPhase.DAWN -> SkyPhase.DAY
        SkyPhase.DAY -> SkyPhase.DUSK
        SkyPhase.DUSK -> SkyPhase.NIGHT
        SkyPhase.NIGHT -> SkyPhase.DAWN
    }

    /** Dawn low left, midday high centre, dusk low right, night high in the upper sky. */
    private fun arcX(phase: SkyPhase, progress: Float): Float = when (phase) {
        SkyPhase.DAWN -> lerp(0.22f, 0.36f, progress)
        SkyPhase.DAY -> lerp(0.36f, 0.64f, progress)
        SkyPhase.DUSK -> lerp(0.64f, 0.78f, progress)
        SkyPhase.NIGHT -> 0.58f
    }

    private fun arcY(phase: SkyPhase, progress: Float): Float = when (phase) {
        SkyPhase.DAWN -> lerp(0.70f, 0.52f, progress)
        SkyPhase.DAY -> {
            val rise = if (progress < 0.5f) progress * 2f else (1f - progress) * 2f
            lerp(0.52f, 0.30f, rise)
        }
        SkyPhase.DUSK -> lerp(0.48f, 0.70f, progress)
        SkyPhase.NIGHT -> 0.34f
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    /**
     * Sunrise or sunset as minutes from local midnight. NOAA solar approximation.
     */
    private fun eventMinute(
        date: LocalDate,
        place: SkyPlace,
        zone: ZoneId,
        rising: Boolean,
        zenith: Double,
    ): Int? {
        val day = date.dayOfYear
        val gamma = 2.0 * PI / 365.0 * (day - 1)
        val eqTime = 229.18 * (
            0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
                0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma)
            )
        val decl = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
            0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma) -
            0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)
        val lat = Math.toRadians(place.latitude)
        val hourAngle = acos(
            (cos(Math.toRadians(zenith)) / (cos(lat) * cos(decl)) - tan(lat) * tan(decl))
                .coerceIn(-1.0, 1.0),
        )
        if (hourAngle.isNaN()) return null
        val haDeg = Math.toDegrees(hourAngle)
        val offsetMin = zone.rules.getOffset(date.atStartOfDay(zone).toInstant()).totalSeconds / 60.0
        val utcMinutes = if (rising) {
            720 - 4 * (place.longitude + haDeg) - eqTime
        } else {
            720 - 4 * (place.longitude - haDeg) - eqTime
        }
        val local = utcMinutes + offsetMin
        val wrapped = ((local % 1440) + 1440) % 1440
        return wrapped.toInt()
    }

    private val ZONE_PLACES = mapOf(
        "Australia/Brisbane" to SkyPlace(-27.4698, 153.0251),
        "Australia/Sydney" to SkyPlace(-33.8688, 151.2093),
        "Australia/Melbourne" to SkyPlace(-37.8136, 144.9631),
        "Australia/Perth" to SkyPlace(-31.9505, 115.8605),
        "Pacific/Auckland" to SkyPlace(-36.8485, 174.7633),
        "Asia/Tokyo" to SkyPlace(35.6762, 139.6503),
        "Europe/London" to SkyPlace(51.5074, -0.1278),
        "America/New_York" to SkyPlace(40.7128, -74.0060),
        "America/Los_Angeles" to SkyPlace(34.0522, -118.2437),
        "UTC" to SkyPlace(51.4779, 0.0),
    )
}
