package io.github.professorengineergit.tentako.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import io.github.professorengineergit.tentako.data.MotionLevel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/** the swipe field's blue to violet to pink, the app's own colours */
val BrandBurst = listOf(Color(0xFF3B82F6), Color(0xFF4F6EF7), Color(0xFF8B5CF6), Color(0xFFDB4FD0), Color(0xFF14A3A3))

private class Pixel(
    val x: Float, val y: Float, val nx: Float, val ny: Float,
    val tx: Float, val ty: Float,
    val speed: Float, val delay: Float, val late: Float, val color: Color,
    val jx: Float, val jy: Float, val wobble: Float,
)

/**
 * The swipe field's pixels (rounded squares on a grid) break off a button when [key] changes.
 * With a [symbol] (see [Symbols]) they gather into that shape on the button, hold for a moment and
 * crumble away; without one they drift out and fade. Draws outside the bounds. Nothing on first
 * show or with motion off; the haptic still plays.
 */
@Composable
fun Modifier.particleBurst(key: Any?, palette: List<Color> = BrandBurst, symbol: Int? = null, haptic: Boolean = true, within: Boolean = false): Modifier {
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
        val full = if (within) 1500 else if (symbol != null) 1500 else 900
        progress.animateTo(1f, tween(if (motion == MotionLevel.REDUCED) full * 6 / 10 else full, easing = LinearEasing))
    }
    return drawWithContent {
        drawContent()
        val p = progress.value
        if (p >= 1f) return@drawWithContent
        if (within) {
            drawSweep(p, palette, density)
            return@drawWithContent
        }
        val pixels = pixels(size.width, size.height, palette, symbol, seed[0], density)
        val cell = round(4.4f * density)
        val corner = CornerRadius(1.2f * density)
        pixels.forEach { s -> if (symbol != null) drawFormed(s, p, cell, corner, density) else drawDrift(s, p, cell, corner, density) }
    }
}

private fun hash(a: Int, b: Int): Float {
    var h = a * 374761393 + b * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)) and 0xffff) / 65535f
}

// inside the button: a wave of pixels rolls across it, burns out, and leaves a pixel star at the icon
private fun DrawScope.drawSweep(p: Float, palette: List<Color>, density: Float) {
    val w = size.width
    // the button is 40dp tall inside its 48dp touch area, the pixels stay in the visible part
    val h = minOf(size.height, 40f * density)
    val top = (size.height - h) / 2f
    val pitch = 4f * density
    val cell = 3f * density
    val corner = CornerRadius(1f * density)
    val cols = (w / pitch).toInt() + 1
    val rows = (h / pitch).toInt() + 1
    val cx = 25f * density
    val cy = top + h / 2f
    val half = 13f * density
    val star = Symbols.lines(Symbols.STAR).first().map { Offset(cx + it.x * half, cy + it.y * half) }
    val front = (p / 0.55f).coerceIn(0f, 1f) * (w + 80f * density) - 20f * density
    val out = androidx.compose.ui.graphics.Path().apply {
        addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, top, w, top + h, CornerRadius(h / 2f)))
    }
    clipPath(out) {
        val gap = 12f * density
        for (c in 0 until cols) for (r in 0 until rows) {
            val x = c * pitch + pitch / 2f
            val y = top + r * pitch + pitch / 2f
            val color = sample(palette, (x / w).coerceIn(0f, 1f))
            val isStar = inside(star, x, y)
            if (isStar) {
                val a = ((p - 0.5f) / 0.18f - hash(c, r) * 0.6f).coerceIn(0f, 1f) * (if (p > 0.88f) ((1f - p) / 0.12f).coerceIn(0f, 1f) else 1f)
                square(color, a, x, y, cell * (0.5f + 0.5f * a), corner)
            } else {
                val d = front - x
                if (d <= 0f) continue
                val appear = (d / gap).coerceIn(0f, 1f)
                val burn = ((d - 30f * density) / (60f * density)).coerceIn(0f, 1f)
                val a = appear * (1f - burn) * (0.45f + 0.55f * hash(r, c))
                val jitter = (1f - appear) * pitch * (hash(c, r + 9) - 0.5f)
                square(color, a, x + jitter, y, cell * (0.55f + 0.45f * appear) * (1f - 0.4f * burn), corner)
            }
        }
    }
}

private fun DrawScope.square(color: Color, alpha: Float, x: Float, y: Float, side: Float, corner: CornerRadius) {
    if (alpha <= 0f || side <= 0.5f) return
    drawRoundRect(color.copy(alpha = alpha.coerceIn(0f, 1f)), Offset(x - side / 2f, y - side / 2f), Size(side, side), corner)
}

private fun DrawScope.drawDrift(s: Pixel, p: Float, cell: Float, corner: CornerRadius, density: Float) {
    val t = ((p - s.delay) / (1f - s.delay)).coerceIn(0f, 1f)
    if (t <= 0f || t >= 1f) return
    val ease = 1f - (1f - t) * (1f - t) * (1f - t)
    val d = s.speed * ease
    val sway = sin(t * PI.toFloat() * 2f + s.wobble) * 4f * density * t
    val x = s.x + s.nx * d - s.ny * sway
    val y = s.y + s.ny * d + s.nx * sway - 6f * density * t * t
    val fade = if (t < 0.15f) t / 0.15f else 1f - (t - 0.15f) / 0.85f
    square(s.color, fade * 0.95f, x, y, cell * (1f - 0.5f * t), corner)
}

// fly in crumbled, settle on the grid, hold, then crumble away
private fun DrawScope.drawFormed(s: Pixel, p: Float, cell: Float, corner: CornerRadius, density: Float) {
    val fly = ((p - s.delay) / 0.4f).coerceIn(0f, 1f)
    if (fly <= 0f) return
    val ease = 1f - (1f - fly) * (1f - fly) * (1f - fly)
    val dissolve = ((p - 0.62f - s.late) / 0.2f).coerceIn(0f, 1f)
    if (dissolve >= 1f) return
    val crumble = 1f - ease
    var x = s.x + (s.tx - s.x) * ease + s.jx * crumble
    var y = s.y + (s.ty - s.y) * ease + s.jy * crumble
    var side = cell * (0.45f + 0.55f * ease)
    var alpha = (fly / 0.25f).coerceIn(0f, 1f)
    if (fly >= 1f && dissolve == 0f) alpha *= 0.88f + 0.12f * sin(p * 40f + s.wobble)
    if (dissolve > 0f) {
        x += s.nx * s.speed * dissolve + sin(dissolve * 6f + s.wobble) * 2f * density
        y += s.ny * s.speed * dissolve - 10f * density * dissolve * dissolve
        side *= 1f - 0.6f * dissolve
        alpha *= 1f - dissolve
    }
    square(s.color, alpha, x, y, side, corner)
}

// same seed, same pixels for every frame of one burst
private val cache = HashMap<Long, List<Pixel>>()

private fun pixels(w: Float, h: Float, palette: List<Color>, symbol: Int?, seed: Int, density: Float): List<Pixel> {
    val key = (seed.toLong() shl 40) xor (w.toLong() shl 20) xor h.toLong() xor (((symbol ?: -1) + 2).toLong() shl 56)
    return cache.getOrPut(key) {
        if (cache.size > 24) cache.clear()
        val rnd = java.util.Random(seed * 7919L + (symbol ?: 99))
        val pitch = round(6f * density)
        val r = h / 2f
        val straight = max(0f, w - 2 * r)
        val perimeter = 2 * straight + 2 * PI.toFloat() * r
        val targets = if (symbol == null) emptyList() else symbolCells(symbol, w, h, pitch, density)
        val count = if (symbol == null) 46 else targets.size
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
            val target = targets.getOrNull(i)
            val along = (target?.x ?: pt.x) / w.coerceAtLeast(1f)
            val c = sample(palette, (along + rnd.nextFloat() * 0.25f).coerceIn(0f, 1f))
            val out = if (target != null) Offset(target.x - w / 2f, target.y - h / 2f) else Offset(nx, ny)
            val outLen = sqrt(out.x * out.x + out.y * out.y).coerceAtLeast(0.001f)
            Pixel(
                // with a symbol the pixels start spread over the button, so they seem to come out of it
                if (target != null) w * (0.15f + 0.7f * rnd.nextFloat()) else pt.x,
                if (target != null) h * (0.2f + 0.6f * rnd.nextFloat()) else pt.y,
                if (target != null) out.x / outLen else nx / len, if (target != null) out.y / outLen else ny / len,
                target?.x ?: 0f, target?.y ?: 0f,
                speed = if (target != null) (10f + rnd.nextFloat() * 16f) * density else (10f + rnd.nextFloat() * 22f) * density,
                delay = rnd.nextFloat() * if (target != null) 0.12f else 0.22f,
                late = rnd.nextFloat() * 0.14f,
                color = c,
                jx = (rnd.nextFloat() - 0.5f) * 40f * density, jy = (rnd.nextFloat() - 0.5f) * 30f * density,
                wobble = rnd.nextFloat() * 6f,
            )
        }
    }
}

/** the symbol as grid cells (the same pitch as the swipe field) centred on the button */
private fun symbolCells(symbol: Int, w: Float, h: Float, pitch: Float, density: Float): List<Offset> {
    val cx = w / 2f
    val cy = h / 2f
    val seen = HashSet<Long>()
    val out = ArrayList<Offset>()
    fun add(x: Float, y: Float) {
        val gx = round(x / pitch)
        val gy = round(y / pitch)
        if (seen.add((gx.toLong() shl 32) xor (gy.toLong() and 0xffffffffL))) out += Offset(gx * pitch, gy * pitch)
    }
    if (symbol == Symbols.STAR) {
        // a solid star: every grid cell whose middle lies inside the outline
        val size = (h * 1.9f).coerceIn(56f * density, 88f * density)
        val poly = Symbols.lines(symbol).first().map { Offset(cx + it.x * size / 2f, cy + it.y * size / 2f) }
        val from = Offset(cx - size / 2f, cy - size / 2f)
        var y = round(from.y / pitch) * pitch
        while (y <= cy + size / 2f) {
            var x = round(from.x / pitch) * pitch
            while (x <= cx + size / 2f) {
                if (inside(poly, x, y)) add(x, y)
                x += pitch
            }
            y += pitch
        }
        return out
    }
    val size = (h * 1.5f).coerceIn(44f * density, 64f * density)
    val t = Symbols.targets(symbol, cx, cy, size, pitch * 0.9f, 140)
    for (i in t.x.indices) add(t.x[i], t.y[i])
    return out
}

private fun inside(poly: List<Offset>, x: Float, y: Float): Boolean {
    var in_ = false
    var j = poly.size - 1
    for (i in poly.indices) {
        val a = poly[i]
        val b = poly[j]
        if ((a.y > y) != (b.y > y) && x < (b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x) in_ = !in_
        j = i
    }
    return in_
}

private fun sample(palette: List<Color>, at: Float): Color {
    if (palette.size == 1) return palette[0]
    val f = at * (palette.size - 1)
    val i = f.toInt().coerceIn(0, palette.size - 2)
    return lerp(palette[i], palette[i + 1], f - i)
}

/** bursts only when [on] turns true after the first show, not when it turns off */
@Composable
fun Modifier.burstWhenOn(on: Boolean?, palette: List<Color> = BrandBurst, haptic: Boolean = true, symbol: Int? = null, within: Boolean = false): Modifier {
    val last = remember { arrayOfNulls<Boolean>(1) }
    val count = remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(on) {
        if (on == true && last[0] == false) count.intValue++
        if (on != null) last[0] = on
    }
    return particleBurst(count.intValue, palette, symbol, haptic = haptic, within = within)
}
