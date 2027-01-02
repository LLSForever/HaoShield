package com.haoshield.data.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import com.haoshield.R
import com.haoshield.domain.sky.SkyClock
import com.haoshield.domain.sky.SkyPhase
import com.haoshield.ui.home.readSkyPlace
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.sin

/**
 * The home ink landscape, drawn as a live wallpaper.
 *
 * It redraws once a minute for the sky, and a slow mist only while the wallpaper is
 * visible. Reduced motion keeps the mist still. Nothing is drawn while it is hidden.
 */
class InkWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = InkEngine()

    private inner class InkEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var visible = false
        private var width = 0
        private var height = 0
        private var landscape: Bitmap? = null
        private val bodies = mutableMapOf<SkyPhase, Bitmap>()
        private var mistPhase = 0f

        private val minuteTick = object : Runnable {
            override fun run() {
                drawFrame()
                if (visible) handler.postDelayed(this, MINUTE_MILLIS)
            }
        }

        private val mistTick = object : Runnable {
            override fun run() {
                if (!visible || reducedMotion()) return
                mistPhase = (mistPhase + 0.035f) % 1f
                drawFrame()
                handler.postDelayed(this, MIST_MILLIS)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            this.width = width
            this.height = height
            drawFrame()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            handler.removeCallbacks(minuteTick)
            handler.removeCallbacks(mistTick)
            if (visible) {
                drawFrame()
                handler.postDelayed(minuteTick, MINUTE_MILLIS)
                if (!reducedMotion()) handler.postDelayed(mistTick, MIST_MILLIS)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(minuteTick)
            handler.removeCallbacks(mistTick)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            handler.removeCallbacks(minuteTick)
            handler.removeCallbacks(mistTick)
            landscape?.recycle()
            bodies.values.forEach { it.recycle() }
            super.onDestroy()
        }

        private fun reducedMotion(): Boolean {
            val scale = Settings.Global.getFloat(
                contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            return scale == 0f
        }

        private fun drawFrame() {
            if (width <= 0 || height <= 0) return
            val holder = surfaceHolder
            val canvas = holder.lockCanvas() ?: return
            try {
                paintScene(canvas)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun paintScene(canvas: Canvas) {
            val zone = ZoneId.systemDefault()
            val nowDate = LocalDate.now(zone)
            val nowTime = LocalTime.now(zone)
            val place = readSkyPlace(this@InkWallpaperService)
            val solar = SkyClock.solarDay(nowDate, place, zone)
            val moment = SkyClock.moment(nowTime, solar)
            val palette = InkWallpaperScene.palette(moment.phase)

            val colors = IntArray(palette.stops.size) { palette.stops[it].second }
            val positions = FloatArray(palette.stops.size) { palette.stops[it].first }
            paint.shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                colors, positions, Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.shader = null

            if (moment.phase == SkyPhase.NIGHT) drawStars(canvas, palette.body)

            val cx = InkWallpaperScene.bodyX(moment, width.toFloat())
            val cy = InkWallpaperScene.bodyY(moment, height.toFloat())
            if (InkWallpaperScene.plainSun(moment.phase)) {
                drawPlainSun(canvas, cx, cy, palette.body)
            } else {
                drawBody(canvas, moment.phase, cx, cy, palette.body)
            }

            drawMist(canvas, palette.mist)
            drawLandscape(canvas, palette.land, palette.landOpacity)
        }

        private fun drawPlainSun(canvas: Canvas, cx: Float, cy: Float, color: Int) {
            val radius = width * 0.055f
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = width * 0.0045f
            paint.color = color
            canvas.drawCircle(cx, cy, radius, paint)
            val inner = radius * 1.28f
            val outer = radius * 1.72f
            for (i in 0 until 12) {
                val angle = Math.toRadians(i * 30.0 - 90.0)
                canvas.drawLine(
                    cx + cos(angle).toFloat() * inner,
                    cy + sin(angle).toFloat() * inner,
                    cx + cos(angle).toFloat() * outer,
                    cy + sin(angle).toFloat() * outer,
                    paint,
                )
            }
            paint.style = Paint.Style.FILL
        }

        private fun drawBody(canvas: Canvas, phase: SkyPhase, cx: Float, cy: Float, color: Int) {
            val bitmap = bodyBitmap(phase) ?: return
            val size = width * 0.28f
            paint.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(
                bitmap,
                null,
                RectF(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f),
                paint,
            )
            paint.colorFilter = null
        }

        private fun drawLandscape(canvas: Canvas, color: Int, opacity: Float) {
            val bitmap = landscapeBitmap() ?: return
            val drawHeight = width * bitmap.height / bitmap.width.toFloat()
            val top = height - drawHeight
            paint.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
            paint.alpha = (opacity * 255).toInt()
            canvas.drawBitmap(
                bitmap,
                null,
                RectF(0f, top, width.toFloat(), height.toFloat()),
                paint,
            )
            paint.alpha = 255
            paint.colorFilter = null
        }

        private fun drawMist(canvas: Canvas, color: Int) {
            val shift = if (reducedMotion()) 0f else mistPhase
            paint.style = Paint.Style.FILL
            paint.color = color
            paint.alpha = 28
            val bandTop = height * 0.58f
            canvas.drawOval(
                RectF(
                    -width * 0.2f + shift * width * 0.15f,
                    bandTop,
                    width * 0.7f + shift * width * 0.15f,
                    bandTop + height * 0.16f,
                ),
                paint,
            )
            paint.alpha = 18
            canvas.drawOval(
                RectF(
                    width * 0.25f - shift * width * 0.12f,
                    bandTop + height * 0.04f,
                    width * 1.15f - shift * width * 0.12f,
                    bandTop + height * 0.18f,
                ),
                paint,
            )
            paint.alpha = 255
        }

        private fun drawStars(canvas: Canvas, color: Int) {
            paint.color = color
            paint.alpha = 90
            val stars = arrayOf(
                0.18f to 0.22f, 0.72f to 0.18f, 0.84f to 0.31f,
                0.28f to 0.34f, 0.61f to 0.27f, 0.46f to 0.16f,
            )
            stars.forEach { (x, y) ->
                canvas.drawCircle(x * width, y * height, width * 0.0035f, paint)
            }
            paint.alpha = 255
        }

        private fun landscapeBitmap(): Bitmap? {
            landscape?.let { return it }
            landscape = BitmapFactory.decodeResource(resources, R.drawable.ill_home_landscape)
            return landscape
        }

        private fun bodyBitmap(phase: SkyPhase): Bitmap? {
            bodies[phase]?.let { return it }
            val id = when (phase) {
                SkyPhase.DAWN -> R.drawable.ill_sky_dawn
                SkyPhase.DAY -> R.drawable.ill_sky_day
                SkyPhase.DUSK -> R.drawable.ill_sky_dusk
                SkyPhase.NIGHT -> R.drawable.ill_sky_night
            }
            val decoded = BitmapFactory.decodeResource(resources, id) ?: return null
            bodies[phase] = decoded
            return decoded
        }
    }

    private companion object {
        const val MINUTE_MILLIS = 60_000L
        const val MIST_MILLIS = 2_400L
    }
}
