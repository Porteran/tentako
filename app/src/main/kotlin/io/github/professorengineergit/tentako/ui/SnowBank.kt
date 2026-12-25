package io.github.professorengineergit.tentako.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** a strip of fallen snow, worked out pixel by pixel once: heaps, crumbs, light from the upper left */
internal object SnowBank {
    /** dp above and below the edge it lies on */
    const val UP = 22f
    const val DOWN = 11f

    fun draw(width: Int, density: Float, dark: Boolean): ImageBitmap {
        val height = ((UP + DOWN) * density).roundToInt()
        val pixels = IntArray(width * height)
        val crest = FloatArray(width) { crest(it / density) }
        val hem = FloatArray(width) { hem(it / density) }
        for (y in 0 until height) for (x in 0 until width) {
            val u = x / density
            val v = UP - y / density
            // loose flakes along the edge instead of a clean line
            val crumbs = (noise(u * 1.5f, v * 1.5f) - 0.5f) * 1.9f + (noise(u * 3.4f + 40f, v * 3.4f) - 0.5f) * 1.1f
            val inside = crest[x] - v + crumbs
            val below = v - hem[x] + crumbs * 0.4f
            val cover = smooth(-0.25f, 0.6f, inside) * smooth(-0.2f, 0.5f, below)
            // the bank throws a soft shadow on what it lies on
            val shadow = if (v < hem[x] + 1f) (1f - (hem[x] - v) / 3.5f).coerceIn(0f, 1f) * 0.22f else 0f
            if (cover <= 0f) {
                pixels[y * width + x] = (shadow * 255).roundToInt() shl 24
                continue
            }
            val e = 0.35f
            val here = lumps(u, v)
            val dx = (lumps(u + e, v) - here) / e - slope(crest, x) * 0.35f
            val dy = (lumps(u, v + e) - here) / e + 0.75f * smooth(5f, 0f, inside)
            val lit = (-0.5f * dx + 0.75f * dy + 0.62f) / sqrt(1f + dx * dx + dy * dy)
            val deep = smooth(0f, 13f, inside) * 0.16f + smooth(2.2f, 0f, below) * 0.16f
            val grain = (hash(x, y) - 0.5f) * 0.035f
            var bright = (if (dark) 0.77f else 0.80f) + 0.26f * lit.coerceIn(0f, 1f) - deep + grain
            if (hash(x + 977, y + 31) > 0.9965f) bright += 0.2f
            bright = bright.coerceIn(0f, 1f)
            // shadows in snow are only a touch cooler than its light
            val cool = (1f - bright) * 0.16f
            val alpha = cover + shadow * (1f - cover)
            bright *= cover / alpha
            val r = ((bright - cool) * 253).roundToInt().coerceIn(0, 255)
            val g = ((bright - cool * 0.45f) * 254).roundToInt().coerceIn(0, 255)
            val b = (bright * 255).roundToInt().coerceIn(0, 255)
            pixels[y * width + x] = ((alpha * 255).roundToInt() shl 24) or (r shl 16) or (g shl 8) or b
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private fun crest(u: Float): Float = 2.2f + 11f * smooth(0.22f, 0.85f, noise(u / 58f + 3f, 1f)) + 4.2f * noise(u / 17f, 7f) + 1.6f * noise(u / 5.5f, 11f)

    /** where it hangs over the edge */
    private fun hem(u: Float): Float = -0.6f - 4.6f * smooth(0.45f, 0.95f, noise(u / 23f + 9f, 3f)) - 1.1f * noise(u / 5f, 5f)
    private fun lumps(u: Float, v: Float): Float = 2.2f * noise(u / 6.5f, v / 5f + 20f) + 0.55f * noise(u / 2.3f, v / 2.3f + 50f) + 0.12f * noise(u * 1.4f, v * 1.4f + 90f)
    private fun slope(crest: FloatArray, x: Int): Float = crest[minOf(x + 3, crest.lastIndex)] - crest[max(x - 3, 0)]

    private fun smooth(from: Float, to: Float, x: Float): Float = ((x - from) / (to - from)).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

    private fun hash(x: Int, y: Int): Float {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFFFF) / 16777215f
    }

    private fun noise(x: Float, y: Float): Float {
        val i = floor(x).toInt()
        val j = floor(y).toInt()
        val s = smooth(0f, 1f, x - i)
        val t = smooth(0f, 1f, y - j)
        val a = hash(i, j) + (hash(i + 1, j) - hash(i, j)) * s
        val b = hash(i, j + 1) + (hash(i + 1, j + 1) - hash(i, j + 1)) * s
        return a + (b - a) * t
    }
}
