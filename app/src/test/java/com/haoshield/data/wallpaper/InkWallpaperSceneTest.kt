package com.haoshield.data.wallpaper

import com.haoshield.domain.sky.SkyMoment
import com.haoshield.domain.sky.SkyPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InkWallpaperSceneTest {

    @Test
    fun `midday uses a plain sun with rays`() {
        assertTrue(InkWallpaperScene.plainSun(SkyPhase.DAY))
        assertFalse(InkWallpaperScene.plainSun(SkyPhase.DAWN))
        assertFalse(InkWallpaperScene.plainSun(SkyPhase.DUSK))
        assertFalse(InkWallpaperScene.plainSun(SkyPhase.NIGHT))
    }

    @Test
    fun `the sun stays below the clock and above the trees`() {
        val noon = SkyMoment(SkyPhase.DAY, 0.5f, 0.5f, 0.30f, SkyPhase.DUSK, 0f)
        val y = InkWallpaperScene.bodyY(noon, 1000f)
        assertTrue(y > 360f)
        assertTrue(y < 640f)
        assertEquals(500f, InkWallpaperScene.bodyX(noon, 1000f), 0.1f)
    }

    @Test
    fun `the upper sky stays the deep stop of each palette`() {
        SkyPhase.entries.forEach { phase ->
            val palette = InkWallpaperScene.palette(phase)
            assertEquals(palette.stops.first().second, InkWallpaperScene.colorAt(palette.stops, 0f))
        }
    }
}
