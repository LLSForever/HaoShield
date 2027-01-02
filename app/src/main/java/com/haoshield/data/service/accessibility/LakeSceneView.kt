package com.haoshield.data.service.accessibility

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.util.AttributeSet
import android.os.SystemClock
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import com.haoshield.R
import kotlin.math.sin

/**
 * Edge-to-edge still lake behind the blocking overlay. Layers are black ink with
 * tone in the alpha channel, tinted for light and Dusk. Ambient motion pauses
 * when the view is not visible. Reduced motion keeps the scene still.
 */
class LakeSceneView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val ink = ContextCompat.getColor(context, R.color.hao_ink)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN)
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = resources.displayMetrics.density * 1.2f
        color = ink
    }

    private val peaks = decode(R.drawable.lake_peaks)
    private val reflection = decode(R.drawable.lake_reflection)
    private val water = decode(R.drawable.lake_water)
    private val boat = decode(R.drawable.lake_boat)
    private val reeds = decode(R.drawable.lake_reeds)
    private val mist = decode(R.drawable.lake_mist)
    private val ripple = decode(R.drawable.lake_ripple)

    private var breath = 0f
    private var breathRunning = false
    private var rippleFade = 1f
    private var ambientStart = 0L
    private var melt = 0f
    private var meltX = 0f
    private var meltY = 0f
    private var reduceMotion = false
    private var motionAllowed = true

    private var breathAnimator: ValueAnimator? = null
    private var fadeAnimator: ValueAnimator? = null
    private var ambientAnimator: ValueAnimator? = null
    private var meltAnimator: ValueAnimator? = null

    fun beginBreath(durationMs: Long, reduceMotion: Boolean) {
        this.reduceMotion = reduceMotion
        cancelBreath()
        rippleFade = 1f
        breathRunning = true
        if (reduceMotion) {
            breath = 1f
            invalidate()
            return
        }
        breath = 0f
        breathAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                breath = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        startAmbient()
    }

    fun settle(reduceMotion: Boolean) {
        this.reduceMotion = reduceMotion
        breathRunning = false
        breathAnimator?.cancel()
        breath = 1f
        if (reduceMotion) {
            rippleFade = 0f
            invalidate()
            startAmbient()
            return
        }
        fadeAnimator?.cancel()
        fadeAnimator = ValueAnimator.ofFloat(rippleFade, 0f).apply {
            duration = RIPPLE_FADE_MS
            addUpdateListener {
                rippleFade = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        startAmbient()
    }

    fun showSettledStill(reduceMotion: Boolean) {
        this.reduceMotion = reduceMotion
        cancelBreath()
        breathRunning = false
        breath = 0f
        rippleFade = 0f
        melt = 0f
        startAmbient()
        invalidate()
    }

    fun playMelt(x: Float, y: Float, reduceMotion: Boolean, onEnd: () -> Unit) {
        this.reduceMotion = reduceMotion
        meltX = x
        meltY = y
        meltAnimator?.cancel()
        if (reduceMotion) {
            melt = 1f
            invalidate()
            onEnd()
            return
        }
        meltAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = MELT_MS
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                melt = it.animatedValue as Float
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    onEnd()
                }
            })
            start()
        }
    }

    fun resetMelt() {
        meltAnimator?.cancel()
        meltAnimator = null
        melt = 0f
        invalidate()
    }

    fun pauseMotion() {
        motionAllowed = false
        ambientAnimator?.cancel()
        ambientAnimator = null
    }

    fun resumeMotion() {
        motionAllowed = true
        if (!reduceMotion) startAmbient()
    }

    override fun onDetachedFromWindow() {
        pauseMotion()
        cancelBreath()
        meltAnimator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && isShown) resumeMotion() else pauseMotion()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return
        val scale = maxOf(width / ART_W, height / ART_H)
        val dx = (width - ART_W * scale) / 2f
        val dy = (height - ART_H * scale) / 2f
        val density = resources.displayMetrics.density

        val ambient = if (ambientStart == 0L) 0f else (SystemClock.uptimeMillis() - ambientStart) / 1000f
        val mistShift = if (reduceMotion) 0f else mistOffset(density, ambient)
        val boatBob = if (reduceMotion) 0f else boatOffset(density, ambient)
        val reflectionShift = if (reduceMotion) 0f else reflectionOffset(density, ambient)
        val reflectionAlpha = if (reduceMotion) 1f else reflectionOpacity(ambient)

        val boatGlide = melt * 28f * density
        val boatSink = melt * 10f * density
        val mistRise = -melt * 36f * density
        val mistCover = (melt * 1.4f).coerceAtMost(1f)

        drawLayer(canvas, peaks, dx, dy, scale, 1f, 0f, 0f)
        drawLayer(canvas, reflection, dx, dy, scale, reflectionAlpha * (1f - melt * 0.35f), reflectionShift, 0f)
        drawLayer(canvas, water, dx, dy, scale, 1f - melt * 0.15f, 0f, 0f)
        drawLayer(canvas, boat, dx, dy, scale, 1f - melt, boatGlide, boatBob + boatSink)
        drawLayer(canvas, reeds, dx, dy, scale, 1f, 0f, 0f)

        val mistAlpha = when {
            breathRunning && !reduceMotion -> 0.72f + 0.28f * breath
            else -> 0.62f + 0.12f * mistBreath(ambient)
        }
        drawLayer(canvas, mist, dx, dy, scale, (mistAlpha + mistCover * 0.5f).coerceAtMost(1f), mistShift, mistRise)

        if (rippleFade > 0.01f && (breathRunning || breath > 0f)) {
            val spread = if (reduceMotion) 1f else breath.coerceIn(0.08f, 1f)
            drawRipple(canvas, dx, dy, scale, spread, rippleFade * (1f - melt))
        }

        if (melt > 0.01f && !reduceMotion) {
            drawMeltRings(canvas)
        }

        if (melt > 0.55f) {
            val veil = ((melt - 0.55f) / 0.45f).coerceIn(0f, 1f)
            paint.alpha = (veil * 210).toInt()
            // Mist clearing: a soft paper veil rises, then the caller leaves.
            paint.colorFilter = null
            paint.color = ContextCompat.getColor(context, R.color.hao_paper)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.colorFilter = PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN)
            paint.alpha = 255
        }
    }

    private fun mistOffset(density: Float, ambient: Float): Float {
        val breathDrift = if (breathRunning) breath * 10f * density else 0f
        val ambientDrift = sin(ambient * Math.PI * 2.0 / 28.0).toFloat() * 7f * density
        return breathDrift + ambientDrift
    }

    private fun boatOffset(density: Float, ambient: Float): Float =
        sin(ambient * Math.PI * 2.0 / 3.8).toFloat() * 1.2f * density

    private fun reflectionOffset(density: Float, ambient: Float): Float =
        sin(ambient * Math.PI * 2.0 / 5.6).toFloat() * 0.6f * density

    private fun reflectionOpacity(ambient: Float): Float {
        val wave = (sin(ambient * Math.PI * 2.0 / 5.6).toFloat() + 1f) / 2f
        return 0.82f + 0.18f * wave
    }

    private fun mistBreath(ambient: Float): Float =
        (sin(ambient * Math.PI * 2.0 / 28.0).toFloat() + 1f) / 2f

    private fun drawRipple(canvas: Canvas, dx: Float, dy: Float, scale: Float, spread: Float, alpha: Float) {
        val boatX = dx + BOAT_X * scale
        val boatY = dy + BOAT_Y * scale
        canvas.save()
        canvas.scale(spread, spread, boatX, boatY)
        drawLayer(canvas, ripple, dx, dy, scale, alpha, 0f, 0f)
        canvas.restore()
    }

    private fun drawMeltRings(canvas: Canvas) {
        for (i in 0..2) {
            val t = (melt - i * 0.12f).coerceIn(0f, 1f)
            if (t <= 0f) continue
            ringPaint.alpha = ((1f - t) * 140).toInt()
            val radius = (18f + t * 92f) * resources.displayMetrics.density
            canvas.drawOval(meltX - radius, meltY - radius * 0.28f, meltX + radius, meltY + radius * 0.28f, ringPaint)
        }
    }

    private fun drawLayer(
        canvas: Canvas,
        bitmap: Bitmap,
        dx: Float,
        dy: Float,
        scale: Float,
        alpha: Float,
        shiftX: Float,
        shiftY: Float,
    ) {
        paint.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
        canvas.save()
        canvas.translate(dx + shiftX, dy + shiftY)
        canvas.scale(scale, scale)
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        canvas.restore()
        paint.alpha = 255
    }

    private fun startAmbient() {
        if (reduceMotion || !motionAllowed || ambientAnimator != null) return
        if (ambientStart == 0L) ambientStart = SystemClock.uptimeMillis()
        ambientAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { invalidate() }
            start()
        }
    }

    private fun cancelBreath() {
        breathAnimator?.cancel()
        breathAnimator = null
        fadeAnimator?.cancel()
        fadeAnimator = null
    }

    private fun decode(id: Int): Bitmap {
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ALPHA_8
            inScaled = false
        }
        return BitmapFactory.decodeResource(resources, id, options)
    }

    companion object {
        const val MELT_MS = 1000L
        const val RIPPLE_FADE_MS = 700L
        private const val ART_W = 1080f
        private const val ART_H = 2400f
        // Boat centre from the design canvas: about (166, 607) dp on a 408 × 907 dp screen.
        private const val BOAT_X = 439f
        private const val BOAT_Y = 1607f
    }
}
