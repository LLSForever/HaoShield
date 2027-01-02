package com.haoshield.data.service.accessibility

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/** Soft horizontal ink-wash under Step away, like a reflection on the water. */
class StepAwayWashDrawable(private val ink: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val cx = bounds.exactCenterX()
        val cy = bounds.bottom - bounds.height() * 0.28f
        val rx = bounds.width() * 0.42f
        val ry = bounds.height() * 0.16f
        for (i in 3 downTo 1) {
            paint.color = ink
            paint.alpha = 18 * i
            canvas.drawOval(cx - rx * i / 3f, cy - ry * i / 3f, cx + rx * i / 3f, cy + ry * i / 3f, paint)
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
