package io.github.professorengineergit.tentako.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import io.github.professorengineergit.tentako.data.MotionLevel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** the swipe field's blue to violet to pink, the app's own colours */
val BrandBurst = listOf(Color(0xFF3B82F6), Color(0xFF4F6EF7), Color(0xFF8B5CF6), Color(0xFFDB4FD0), Color(0xFF14A3A3))

private class Ember(val x: Float, val y: Float, val nx: Float, val ny: Float, val speed: Float, val size: Float, val delay: Float, val color: Color, val wobble: Float)

/**
 * Round particles come off the edge of a button when [key] changes, drift out with a little
 * flow and fade. Draws outside the bounds, so it needs nothing around it. Nothing on first show
 * or with motion off; the haptic still plays.
 */
@Composable
fun Modifier.particleBurst(key: Any?, palette: List<Color> = BrandBurst, count: Int = 46, haptic: Boolean = true): Modifier {
    val motion = LocalSettings.current.motion
    val feel = rememberFeel()
    val density = LocalDensity.current.density
    val progress = remember { Animatable(1f) }
    val first = remember { booleanArrayOf(true) }
    val seed = remember { intArrayOf(0) }
    LaunchedEffect(key) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        if (haptic) feel.spark()
        if (motion == MotionLevel.OFF) return@LaunchedEffect
        seed[0]++
        progress.snapTo(0f)
        progress.animateTo(1f, tween(if (motion == MotionLevel.REDUCED) 520 else 900, easing = LinearEasing))
    }
    return drawWithContent {
        drawContent()
        val p = progress.value
        if (p >= 1f) return@drawWithContent
        val sparks = sparks(size.width, size.height, count, palette, seed[0], density)
        sparks.forEach { s ->
            val t = ((p - s.delay) / (1f - s.delay)).coerceIn(0f, 1f)
            if (t <= 0f || t >= 1f) return@forEach
            // fast out, then floating
            val ease = 1f - (1f - t) * (1f - t) * (1f - t)
            val d = s.speed * ease
            val sway = sin(t * PI.toFloat() * 2f + s.wobble) * 4f * density * t
            val x = s.x + s.nx * d - s.ny * sway
            val y = s.y + s.ny * d + s.nx * sway - 6f * density * t * t
            val fade = if (t < 0.15f) t / 0.15f else 1f - (t - 0.15f) / 0.85f
            drawCircle(s.color.copy(alpha = (fade * 0.95f).coerceIn(0f, 1f)), s.size * (1f - 0.55f * t), Offset(x, y))
        }
    }
}

// same seed, same sparks for every frame of one burst
private val cache = HashMap<Long, List<Ember>>()

private fun sparks(w: Float, h: Float, count: Int, palette: List<Color>, seed: Int, density: Float): List<Ember> {
    val key = (seed.toLong() shl 40) xor (w.toLong() shl 20) xor h.toLong() xor (count.toLong() shl 56)
    return cache.getOrPut(key) {
        if (cache.size > 24) cache.clear()
        val rnd = java.util.Random(seed * 7919L + count)
        val r = h / 2f
        val straight = max(0f, w - 2 * r)
        val perimeter = 2 * straight + 2 * PI.toFloat() * r
        List(count) { i ->
            // walk the pill outline, evenly with some jitter
            var at = ((i + rnd.nextFloat() * 0.8f) / count) * perimeter
            val (pt, n) = when {
                at < straight -> Offset(r + at, 0f) to Offset(0f, -1f)
                at < straight + PI.toFloat() * r -> {
                    val a = -PI.toFloat() / 2 + (at - straight) / r
                    Offset(w - r + cos(a) * r, r + sin(a) * r) to Offset(cos(a), sin(a))
                }
                at < 2 * straight + PI.toFloat() * r -> {
                    at -= straight + PI.toFloat() * r
                    Offset(w - r - at, h) to Offset(0f, 1f)
                }
                else -> {
                    val a = PI.toFloat() / 2 + (at - 2 * straight - PI.toFloat() * r) / r
                    Offset(r + cos(a) * r, r + sin(a) * r) to Offset(cos(a), sin(a))
                }
            }
            val spread = (rnd.nextFloat() - 0.5f) * 0.9f
            val nx = n.x * cos(spread) - n.y * sin(spread)
            val ny = n.x * sin(spread) + n.y * cos(spread)
            val len = sqrt(nx * nx + ny * ny).coerceAtLeast(0.001f)
            val along = pt.x / w.coerceAtLeast(1f)
            val c = sample(palette, (along + rnd.nextFloat() * 0.25f).coerceIn(0f, 1f))
            Ember(
                pt.x, pt.y, nx / len, ny / len,
                speed = (10f + rnd.nextFloat() * 22f) * density,
                size = (1.2f + rnd.nextFloat() * 1.8f) * density,
                delay = rnd.nextFloat() * 0.22f,
                color = c, wobble = rnd.nextFloat() * 6f,
            )
        }
    }
}

private fun sample(palette: List<Color>, at: Float): Color {
    if (palette.size == 1) return palette[0]
    val f = at * (palette.size - 1)
    val i = f.toInt().coerceIn(0, palette.size - 2)
    return lerp(palette[i], palette[i + 1], f - i)
}

/** bursts only when [on] turns true after the first show, not when it turns off */
@Composable
fun Modifier.burstWhenOn(on: Boolean?, palette: List<Color> = BrandBurst, haptic: Boolean = true): Modifier {
    val last = remember { arrayOfNulls<Boolean>(1) }
    val count = remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(on) {
        if (on == true && last[0] == false) count.intValue++
        if (on != null) last[0] = on
    }
    return particleBurst(count.intValue, palette, haptic = haptic)
}
