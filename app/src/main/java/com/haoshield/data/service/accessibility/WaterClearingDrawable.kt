package com.haoshield.data.service.accessibility

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/** Faint paper clearing so ink text stays readable on the water lines. */
class WaterClearingDrawable(private val paper: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val cx = bounds.exactCenterX()
        val cy = bounds.exactCenterY()
        val rx = bounds.width() * 0.48f
        val ry = bounds.height() * 0.42f
        for (i in 4 downTo 1) {
            paint.color = paper
            paint.alpha = 28 * i
            canvas.drawOval(cx - rx * i / 4f, cy - ry, cx + rx * i / 4f, cy + ry, paint)
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
