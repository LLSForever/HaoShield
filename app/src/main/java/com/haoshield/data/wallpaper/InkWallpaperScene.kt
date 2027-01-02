package com.haoshield.data.wallpaper

import com.haoshield.domain.sky.SkyMoment
import com.haoshield.domain.sky.SkyPhase

/**
 * Colours and placement for the living ink wallpaper.
 *
 * The upper sky stays deep so the white system clock can be read. The sun and moon
 * follow [SkyMoment] from the same clock the home screen uses, then sit in the open
 * band below that clock and above the trees. Midday uses a plain ink sun with rays.
 */
object InkWallpaperScene {

    data class Palette(
        val stops: List<Pair<Float, Int>>,
        val land: Int,
        val landOpacity: Float,
        val body: Int,
        val mist: Int,
    )

    fun palette(phase: SkyPhase): Palette = when (phase) {
        SkyPhase.DAWN -> Palette(
            stops = listOf(
                0f to 0xFF354239.toInt(),
                0.30f to 0xFF3C493E.toInt(),
                0.52f to 0xFF55594A.toInt(),
                0.68f to 0xFF8A8266.toInt(),
                0.82f to 0xFF696B52.toInt(),
                1f to 0xFF293429.toInt(),
            ),
            land = 0xFF303A2C.toInt(),
            landOpacity = 0.94f,
            body = 0xFFE0C995.toInt(),
            mist = 0xFFC9C1A4.toInt(),
        )
        SkyPhase.DAY -> Palette(
            stops = listOf(
                0f to 0xFF3E4A3D.toInt(),
                0.30f to 0xFF455343.toInt(),
                0.52f to 0xFF536452.toInt(),
                0.68f to 0xFF819079.toInt(),
                0.82f to 0xFF62715B.toInt(),
                1f to 0xFF2C3A2D.toInt(),
            ),
            land = 0xFF26362A.toInt(),
            landOpacity = 0.93f,
            body = 0xFFF5F3ED.toInt(),
            mist = 0xFFD9DACC.toInt(),
        )
        SkyPhase.DUSK -> Palette(
            stops = listOf(
                0f to 0xFF2C332B.toInt(),
                0.30f to 0xFF30382E.toInt(),
                0.52f to 0xFF454638.toInt(),
                0.68f to 0xFF756B4D.toInt(),
                0.82f to 0xFF514F39.toInt(),
                1f to 0xFF222920.toInt(),
            ),
            land = 0xFF1D251D.toInt(),
            landOpacity = 0.95f,
            body = 0xFFC9B07A.toInt(),
            mist = 0xFFA89D79.toInt(),
        )
        SkyPhase.NIGHT -> Palette(
            stops = listOf(
                0f to 0xFF1F231E.toInt(),
                0.30f to 0xFF1F231E.toInt(),
                0.52f to 0xFF222820.toInt(),
                0.68f to 0xFF2D352B.toInt(),
                0.82f to 0xFF232A21.toInt(),
                1f to 0xFF191D18.toInt(),
            ),
            land = 0xFF7C8975.toInt(),
            landOpacity = 0.82f,
            body = 0xFFC9CEBA.toInt(),
            mist = 0xFF849180.toInt(),
        )
    }

    /** Day draws a plain disc and rays. Other phases use the home sky drawings. */
    fun plainSun(phase: SkyPhase): Boolean = phase == SkyPhase.DAY

    fun bodyX(moment: SkyMoment, width: Float): Float =
        (moment.arcX.coerceIn(0.16f, 0.84f)) * width

    /**
     * Home arcY is 0 high and 1 near the hills. The lock clock occupies the top,
     * so the body is kept in the open sky beneath it.
     */
    fun bodyY(moment: SkyMoment, height: Float): Float {
        val t = ((moment.arcY - 0.28f) / 0.44f).coerceIn(0f, 1f)
        return (0.40f + t * 0.22f) * height
    }

    fun colorAt(stops: List<Pair<Float, Int>>, y: Float): Int {
        val t = y.coerceIn(0f, 1f)
        val upper = stops.indexOfFirst { it.first >= t }.let { if (it < 0) stops.lastIndex else it }
        if (upper == 0) return stops[0].second
        val (y0, c0) = stops[upper - 1]
        val (y1, c1) = stops[upper]
        val span = (y1 - y0).coerceAtLeast(0.0001f)
        val f = ((t - y0) / span).coerceIn(0f, 1f)
        return mix(c0, c1, f)
    }

    fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(shift: Int): Int {
            val av = (a shr shift) and 0xFF
            val bv = (b shr shift) and 0xFF
            return (av + ((bv - av) * t)).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
