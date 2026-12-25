package io.github.professorengineergit.tentako.ui

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.data.MotionLevel
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

internal fun newYearOf(date: LocalDate): Int = if (date.monthValue == 12) date.year + 1 else date.year

/** what is left until midnight as the eve shows it: hours and minutes, in the last minute only seconds */
internal fun countdown(secondsLeft: Int): String =
    if (secondsLeft <= 60) secondsLeft.toString()
    else "%02d:%02d".format(Locale.ROOT, secondsLeft / 3600, secondsLeft / 60 % 60)

/**
 * 31 December waits: gold, rising bubbles and a countdown. 1 January has begun: colour, confetti and the year.
 * A greeting once a day. Takes no touches.
 */
@Composable
fun NewYear(modifier: Modifier = Modifier) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val today = now.toLocalDate()
    val setting = LocalSettings.current.winter
    val party = setting.party(today)
    // midnight has to happen while the app is open, so keep an eye on the clock on the two days
    LaunchedEffect(party) {
        while (party) {
            delay(1000L - System.currentTimeMillis() % 1000L)
            now = LocalDateTime.now()
        }
    }
    if (!party) return
    val eve = today.monthValue == 12
    val context = LocalContext.current
    LaunchedEffect(today) {
        if (Onboarding.greet(today)) {
            // GitHub's own Octoverse names 1 January as its quietest day
            Toast.makeText(context, if (eve) R.string.newyear_eve else R.string.newyear_day, Toast.LENGTH_LONG).show()
        }
    }
    if (LocalSettings.current.motion == MotionLevel.OFF) return
    val left = if (eve) Duration.between(now, today.plusDays(1).atStartOfDay()).seconds.toInt() + 1 else 0
    key(today) { Fireworks(eve, if (eve) countdown(left) else newYearOf(today).toString(), lastMinute = eve && left <= 60, modifier) }
}

/** [born] in seconds, [x] and [y] as parts of the screen */
private class Rocket(val born: Float, val x: Float, val y: Float, val color: Int, val sparks: Int, val reach: Float, val felt: Boolean)

private val Night = listOf(Color(0xFFFFD166), Color(0xFFDB4FD0), Color(0xFF8B5CF6), Color(0xFF4FB8FF), Color(0xFF3DDC97), Color(0xFFFF7A70))
private val Day = listOf(Color(0xFFC98A00), Color(0xFFB0249F), Color(0xFF6D3FE0), Color(0xFF1F74D0), Color(0xFF0E8F5C), Color(0xFFD13B30))

private val Champagne = listOf(Color(0xFFFFE3A3), Color(0xFFFFC857), Color(0xFFE8A33D), Color(0xFFFFF4D6))
private val ChampagneDay = listOf(Color(0xFFB07A00), Color(0xFFC98A00), Color(0xFF9A6400), Color(0xFFD9A521))

private const val RISE = 0.85f
private const val GLOW = 2.1f

/** an opening show of [show] rockets, after that one every [rest] seconds */
private fun rocket(i: Int, show: Int, rest: Float): Rocket {
    val random = Random(i * 31 + 7)
    val opening = i < show
    val born = if (opening) 0.2f + i * 0.55f else 0.2f + show * 0.55f + (i - show) * rest + random.nextFloat()
    return Rocket(
        born, 0.12f + 0.76f * random.nextFloat(), 0.12f + 0.3f * random.nextFloat(), i % Night.size,
        if (opening) 110 else 60, (if (opening) 130f else 90f) + 60f * random.nextFloat(), opening,
    )
}

/** 5 by 7 dots for the digits of the year */
private val Digits = listOf(
    "01110100011001110101110011000101110", "00100011000010000100001000010001110", "01110100010000100110010001000011111",
    "11110000010000101110000010000111110", "00010001100101010010111110001000010", "11111100001111000001000011000101110",
    "00110010001000011110100011000101110", "11111000010001000100010000100001000", "01110100011000101110100011000101110",
    "01110100011000101111000010001001100",
)

@Composable
private fun Fireworks(eve: Boolean, figure: String, lastMinute: Boolean, modifier: Modifier) {
    val show = if (eve) 4 else 11
    val rest = if (eve) 7f else 4f
    var time by remember { mutableFloatStateOf(0f) }
    val feel = rememberFeel()
    LaunchedEffect(Unit) {
        var last = 0L
        var felt = 0
        while (true) withFrameNanos { now ->
            // a gap while in the background must not set off everything at once
            if (last != 0L) time += minOf(0.05f, (now - last) / 1e9f)
            last = now
            while (felt < show && time >= rocket(felt, show, rest).born + RISE) {
                feel.play(listOf(Beat(Touch.THUD, 0.55f), Beat(Touch.LOW_TICK, 0.4f, 70), Beat(Touch.LOW_TICK, 0.25f, 90)), HapticFeedbackType.SegmentTick)
                felt++
            }
        }
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = if (eve) (if (dark) Champagne else ChampagneDay) else if (dark) Night else Day
    LaunchedEffect(figure) { if (lastMinute) feel.tick(if (figure.length == 1) 1f else 0.35f) }
    val veil = MaterialTheme.colorScheme.background
    val ink = if (dark) Color.White else Color(0xFF6D3FE0)
    Canvas(modifier) {
        val t = time
        val unit = 1.dp.toPx()
        var i = maxOf(0, show + ((t - show * 0.55f) / rest).toInt() - 2).let { if (t < show * 0.55f + 4f) 0 else it }
        while (true) {
            val r = rocket(i++, show, rest)
            if (r.born > t) break
            val age = t - r.born
            if (age > RISE + GLOW) continue
            val color = palette[r.color % palette.size]
            val top = Offset(r.x * size.width, r.y * size.height)
            if (age < RISE) {
                val u = age / RISE
                val eased = 1f - (1f - u) * (1f - u)
                val y = size.height + (top.y - size.height) * eased
                drawLine(color.copy(alpha = 0.7f), Offset(top.x, y + 34f * unit * (1f - u) + 6f * unit), Offset(top.x, y), 2f * unit, StrokeCap.Round)
                continue
            }
            val b = age - RISE
            val fade = (1f - b / GLOW).coerceIn(0f, 1f)
            val strength = if (r.felt) 1f else 0.6f
            val tint = ColorFilter.tint(color)
            if (b < 0.45f) sprite(SnowArt.soft, top, r.reach * unit * (1f + b * 2.4f), tint, strength * 0.6f * (1f - b / 0.45f))
            val random = Random(i * 101)
            repeat(r.sparks) { k ->
                val a = k * 2f * PI.toFloat() / r.sparks + random.nextFloat() * 0.15f
                val v = r.reach * if (k % 3 == 0) 0.3f + 0.5f * random.nextFloat() else 0.9f + 0.1f * random.nextFloat()
                fun at(s: Float): Offset {
                    val out = (1f - exp(-3.4f * s)) * v
                    return top + Offset(cos(a) * out * unit, (sin(a) * out + 26f * s * s) * unit)
                }
                val twinkle = if (b > 0.9f && (k + (b * 14f).toInt()) % 4 == 0) 0.25f else 1f
                val alpha = strength * fade * twinkle
                val head = at(b)
                drawLine(color.copy(alpha = alpha * 0.75f), at((b - 0.09f).coerceAtLeast(0f)), head, (0.8f + 1.2f * fade) * unit, StrokeCap.Round)
                sprite(SnowArt.soft, head, (4f + 5f * fade) * unit, tint, alpha)
            }
        }
        if (eve) bubbles(t, palette, unit) else confetti(t, palette, unit)
        // the figure gathers out of the show; it drifts away again, only the last minute stays
        val since = t - if (eve) 1.2f else 3.5f
        if (since >= 0f && (lastMinute || since <= 6f)) {
            val glyphs = figure.map { if (it == ':') null else Digits[it - '0'] }
            val columns = glyphs.sumOf { if (it == null) 3L else 6L }.toInt() - 1
            val gap = minOf(size.width * 0.82f / columns, (if (!lastMinute) 13f else if (figure.length > 1) 17f else 30f) * unit)
            var left = (size.width - gap * (columns - 1)) / 2f
            val top = size.height * 0.3f
            val gather = if (lastMinute) 1f else (since / 1.1f).coerceAtMost(1f)
            val eased = 1f - (1f - gather) * (1f - gather) * (1f - gather)
            val leave = if (lastMinute) 0f else ((since - 4.4f) / 1.6f).coerceIn(0f, 1f)
            val shown = gather * (1f - leave)
            // calm behind the figure, or it fights with the list
            val middle = top + gap * 3f
            val half = gap * 3f + 72f * unit
            drawRect(
                Brush.verticalGradient(0f to Color.Transparent, 0.3f to veil.copy(alpha = 0.92f * shown), 0.7f to veil.copy(alpha = 0.92f * shown), 1f to Color.Transparent, startY = middle - half, endY = middle + half),
                Offset(0f, middle - half), Size(size.width, half * 2f),
            )
            val random = Random(2027)
            fun dot(home: Offset, color: Color, twinkle: Boolean) {
                val away = Offset((random.nextFloat() - 0.5f) * size.width, (random.nextFloat() - 0.5f) * size.width)
                val pos = home + away * (1f - eased) + Offset(0f, leave * leave * (60f + 140f * random.nextFloat()) * unit)
                sprite(SnowArt.soft, pos, gap * 2.4f, ColorFilter.tint(color), 0.45f * shown)
                drawCircle(color.copy(alpha = shown), gap * 0.34f, pos)
                if (twinkle) sprite(SnowArt.soft, pos, gap * 0.9f, ColorFilter.tint(ink), shown)
            }
            glyphs.forEachIndexed { d, bits ->
                if (bits == null) {
                    for (row in listOf(2, 4)) dot(Offset(left + gap * 0.5f, top + gap * row), palette[1], false)
                    left += gap * 3
                } else {
                    bits.forEachIndexed { n, bit ->
                        if (bit == '1') dot(Offset(left + gap * (n % 5), top + gap * (n / 5)), palette[(d + n / 5) % palette.size], (n + (t * 9f).toInt()) % 11 == 0)
                    }
                    left += gap * 6
                }
            }
        }
    }
}

private fun DrawScope.bubbles(t: Float, palette: List<Color>, unit: Float) {
    val random = Random(31)
    repeat(34) { i ->
        val x = random.nextFloat()
        val speed = 40f + 70f * random.nextFloat()
        val r = (2f + 4f * random.nextFloat()) * unit
        val phase = random.nextFloat()
        val span = size.height * 0.6f
        val up = (phase * span + t * speed * unit) % span
        val pos = Offset(x * size.width + sin(t * 2f + i) * 6f * unit, size.height - up)
        drawCircle(palette[i % palette.size].copy(alpha = 0.55f * (1f - up / span)), r, pos, style = Stroke(1.2f * unit))
    }
}

private fun DrawScope.confetti(t: Float, palette: List<Color>, unit: Float) {
    val since = t - 1.5f
    if (since < 0f || since > 12f) return
    val random = Random(1)
    repeat(110) { i ->
        val x = random.nextFloat()
        val late = random.nextFloat() * 3.5f
        val speed = 90f + 90f * random.nextFloat()
        val age = since - late
        val y = age * speed * unit - 12f * unit
        if (age < 0f || y > size.height) return@repeat
        val pos = Offset(x * size.width + sin(age * 2.4f + i) * 16f * unit, y)
        val width = (1f + 6f * kotlin.math.abs(cos(age * 5f + i))) * unit
        rotate(age * 140f + i * 37f, pos) {
            drawRect(palette[i % palette.size].copy(alpha = 0.85f), pos - Offset(width / 2, 2.5f * unit), Size(width, 5f * unit))
        }
    }
}
