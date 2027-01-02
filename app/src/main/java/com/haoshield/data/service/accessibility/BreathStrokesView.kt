package com.haoshield.data.service.accessibility

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import com.haoshield.R

/**
 * Short ink strokes beside the overlay bell. During the breath they sit close in,
 * then spread outward and fade, like sound leaving the bell. Reduce-motion keeps
 * them still and only fades them.
 */
class BreathStrokesView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = resources.displayMetrics.density * 1.4f
        color = ContextCompat.getColor(context, R.color.hao_ink_soft)
    }

    private var progress = 0f
    private var spread = true
    private var animator: ValueAnimator? = null

    fun play(durationMs: Long, reduceMotion: Boolean) {
        cancel()
        spread = !reduceMotion
        progress = 0f
        visibility = VISIBLE
        alpha = 1f
        invalidate()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun settle() {
        cancel()
        progress = 1f
        visibility = INVISIBLE
        invalidate()
    }

    fun cancel() {
        animator?.cancel()
        animator = null
    }

    override fun onDetachedFromWindow() {
        cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (visibility != VISIBLE) return
        val fade = (1f - progress).coerceIn(0f, 1f)
        if (fade <= 0.01f) return
        paint.alpha = (fade * 200).toInt().coerceIn(0, 255)

        // The bell asset is square and fit-centred in this view. Strokes sit beside the
        // cup and the striker, below the beam, then drift outward.
        val drawn = minOf(width, height).toFloat()
        val originX = (width - drawn) / 2f
        val originY = (height - drawn) / 2f
        val cy = originY + drawn * (330f / 480f)
        val left = originX + drawn * (188f / 480f)
        val right = originX + drawn * (432f / 480f)
        val density = resources.displayMetrics.density
        val drift = if (spread) 16f * density * progress else 0f
        val stroke = 10f * density

        drawSide(canvas, left - drift, cy, -1f, stroke)
        drawSide(canvas, right + drift, cy, 1f, stroke)
    }

    private fun drawSide(canvas: Canvas, x: Float, cy: Float, dir: Float, stroke: Float) {
        val gap = stroke * 0.85f
        for (i in -1..1) {
            val y = cy + i * gap
            val bend = dir * stroke * 0.35f
            canvas.drawLine(x, y - stroke * 0.15f, x + bend, y + stroke * 0.55f, paint)
        }
    }
}
