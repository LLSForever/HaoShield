package com.haoshield.data.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.UserManager
import android.util.LruCache
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Ink versions of favourite icons, drawn once and kept. The fan only paints these bitmaps.
 */
@Singleton
class InkIconCache @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val launcherApps = context.getSystemService(android.content.pm.LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val cache = object : LruCache<String, Bitmap>(cacheBytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun key(app: LaunchableApp, night: Boolean, sizePx: Int): String {
        val serial = users.getSerialNumberForUser(app.user)
        val theme = if (night) "dusk" else "light"
        return "${app.packageName}/${app.component.flattenToShortString()}/$serial/$theme/$sizePx/v1"
    }

    fun cached(app: LaunchableApp, night: Boolean, sizePx: Int): Bitmap? =
        cache.get(key(app, night, sizePx))

    suspend fun prepare(apps: List<LaunchableApp>, night: Boolean, sizePx: Int) {
        withContext(Dispatchers.Default) {
            apps.forEach { app ->
                val key = key(app, night, sizePx)
                if (cache.get(key) == null) {
                    render(app, night, sizePx)?.let { cache.put(key, it) }
                }
            }
        }
    }

    fun invalidate(packageName: String) {
        cache.snapshot().keys.filter { it.startsWith("$packageName/") }.forEach { cache.remove(it) }
    }

    fun clear() {
        cache.evictAll()
    }

    private fun render(app: LaunchableApp, night: Boolean, sizePx: Int): Bitmap? {
        val drawable = runCatching {
            launcherApps.getActivityList(app.component.packageName, app.user)
                .firstOrNull { it.componentName == app.component }
                ?.getBadgedIcon(context.resources.displayMetrics.densityDpi)
        }.getOrNull() ?: return null
        val fill = if (night) 0xFF1F231E.toInt() else 0xFFF5F3ED.toInt()
        val prepared = prepareIcon(drawable, sizePx, fill)
        val (lo, hi) = percentiles(prepared)
        return duotone(prepared, night, lo, hi)
    }

    private fun cacheBytes(): Int {
        val memory = Runtime.getRuntime().maxMemory()
        return (memory / 16L).toInt().coerceAtLeast(2 * 1024 * 1024)
    }
}

internal fun prepareIcon(drawable: Drawable, size: Int, fallbackFill: Int): Bitmap {
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(fallbackFill)
    if (Build.VERSION.SDK_INT >= 26 && drawable is AdaptiveIconDrawable && drawable.foreground != null) {
        val edge = size * 108f / 72f
        val inset = (edge - size) / 2f
        drawable.foreground.setBounds(
            (-inset).roundToInt(),
            (-inset).roundToInt(),
            (size + inset).roundToInt(),
            (size + inset).roundToInt(),
        )
        drawable.foreground.draw(canvas)
    } else {
        val iw = drawable.intrinsicWidth.takeIf { it > 0 } ?: size
        val ih = drawable.intrinsicHeight.takeIf { it > 0 } ?: size
        val scale = min(size.toFloat() / iw, size.toFloat() / ih)
        val w = (iw * scale).roundToInt()
        val h = (ih * scale).roundToInt()
        drawable.setBounds((size - w) / 2, (size - h) / 2, (size + w) / 2, (size + h) / 2)
        drawable.draw(canvas)
    }
    return out
}

internal fun percentiles(bitmap: Bitmap): Pair<Float, Float> {
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val lum = FloatArray(pixels.size)
    for (i in pixels.indices) {
        val c = pixels[i]
        val r = ((c shr 16) and 255) / 255f
        val g = ((c shr 8) and 255) / 255f
        val b = (c and 255) / 255f
        lum[i] = 0.2126f * r + 0.7152f * g + 0.0722f * b
    }
    lum.sort()
    var lo = lum[(lum.size * 0.05f).toInt().coerceIn(0, lum.lastIndex)]
    var hi = lum[(lum.size * 0.95f).toInt().coerceIn(0, lum.lastIndex)]
    if (hi - lo < 0.30f) {
        val mid = (hi + lo) / 2f
        lo = (mid - 0.15f).coerceAtLeast(0f)
        hi = (mid + 0.15f).coerceAtMost(1f)
    }
    return lo to hi.coerceAtLeast(lo + 0.01f)
}

internal fun duotone(source: Bitmap, night: Boolean, lo: Float, hi: Float): Bitmap {
    val dark = if (night) 0xFF1F231E.toInt() else 0xFF3E4A3D.toInt()
    val light = if (night) 0xFFA8B5A5.toInt() else 0xFFF5F3ED.toInt()
    val scale = 1f / (hi - lo)
    val desaturate = ColorMatrix().apply { setSaturation(0f) }
    val duo = FloatArray(20)
    val shifts = intArrayOf(16, 8, 0)
    for (c in 0..2) {
        val d = ((dark shr shifts[c]) and 255).toFloat()
        val l = ((light shr shifts[c]) and 255).toFloat()
        duo[c * 5 + c] = (l - d) / 255f * scale
        duo[c * 5 + 4] = d - (l - d) * lo * scale
    }
    duo[18] = 1f
    val combined = ColorMatrix(duo)
    combined.preConcat(desaturate)
    val painted = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(painted)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(combined)
    }
    canvas.drawBitmap(source, 0f, 0f, paint)
    grain(painted, night)
    return painted
}

/** Fixed grain and hatching, baked once so the fan never filters a frame. */
private fun grain(bitmap: Bitmap, night: Boolean) {
    val w = bitmap.width
    val h = bitmap.height
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    val density = w / 48f
    for (y in 0 until h) {
        for (x in 0 until w) {
            val i = y * w + x
            val c = pixels[i]
            val a = (c ushr 24) and 255
            if (a == 0) continue
            var r = ((c shr 16) and 255) / 255f
            var g = ((c shr 8) and 255) / 255f
            var b = (c and 255) / 255f
            val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
            val phase = (x + 0.65f * y) / (1.45f * density)
            val wave = 0.5f + 0.5f * kotlin.math.cos(6.2831853f * phase)
            val stroke = ((wave - 0.72f) / 0.28f).coerceIn(0f, 1f)
            val darker = (1f - lum).coerceIn(0f, 1f)
            val hatch = 0.13f * stroke * darker * sqrt(darker)
            val noise = 0.022f * (hash(x, y) - 0.5f) * 2f
            val lift = hatch + noise
            r = (r + lift * if (night) 0.04f else -0.05f).coerceIn(0f, 1f)
            g = (g + lift * if (night) 0.04f else -0.05f).coerceIn(0f, 1f)
            b = (b + lift * if (night) 0.03f else -0.04f).coerceIn(0f, 1f)
            pixels[i] = Color.argb(a, (r * 255).roundToInt(), (g * 255).roundToInt(), (b * 255).roundToInt())
        }
    }
    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
}

private fun hash(x: Int, y: Int): Float {
    val n = kotlin.math.sin(x * 12.9898f + y * 78.233f) * 43758.5453f
    return n - kotlin.math.floor(n)
}

internal fun stoneFill(night: Boolean): Int {
    if (!night) return 0xFFD5D2C4.toInt()
    // Night paper mixed 32% toward night ink.
    val paper = intArrayOf(0x1F, 0x23, 0x1E)
    val ink = intArrayOf(0xA8, 0xB5, 0xA5)
    val mixed = paper.indices.map { i ->
        (paper[i] + (ink[i] - paper[i]) * 0.32f).roundToInt()
    }
    return Color.rgb(mixed[0], mixed[1], mixed[2])
}

