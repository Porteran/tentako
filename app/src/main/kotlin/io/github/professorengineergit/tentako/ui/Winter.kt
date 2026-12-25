package io.github.professorengineergit.tentako.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import io.github.professorengineergit.tentako.data.MotionLevel
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** December to February */
fun isWinter(date: LocalDate): Boolean = date.monthValue == 12 || date.monthValue <= 2

@Composable
fun winterNow(): Boolean {
    val winter = remember { isWinter(LocalDate.now()) }
    return winter && LocalSettings.current.winter
}

/** white does not show on a light screen, so it gets a pale blue there */
@Composable
fun snowColor(): Color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFFE6F2FF) else Color(0xFF7AAEE0)

private class Flake(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float, val crystal: Boolean)

private val flakes = Random(24).let { r ->
    List(64) { i -> Flake(r.nextFloat(), r.nextFloat(), 0.6f + r.nextFloat() * 0.8f, r.nextFloat(), r.nextFloat() * 6.28f, i % 9 == 4) }
}

/** [count] flakes over the area up to [bottom], at [time] seconds. A few of them are little six-armed stars */
fun DrawScope.snow(time: Float, count: Int, color: Color, alpha: Float = 1f, bottom: Float = size.height, scale: Float = 1f) {
    if (bottom <= 0f || alpha <= 0f) return
    val margin = 8.dp.toPx()
    val span = bottom + margin * 2
    for (f in flakes.take(count)) {
        val y = (f.y * span + time * f.speed * 26.dp.toPx()) % span - margin
        val x = f.x * size.width + sin(time * f.speed + f.phase) * 7.dp.toPx()
        val shade = color.copy(alpha = alpha * (0.35f + 0.5f * f.size))
        if (f.crystal) {
            val arm = (3f + 2f * f.size).dp.toPx() * scale
            val turn = time * 0.5f + f.phase
            for (k in 0 until 3) {
                val a = turn + k * PI.toFloat() / 3f
                val d = Offset(cos(a) * arm, sin(a) * arm)
                drawLine(shade, Offset(x, y) - d, Offset(x, y) + d, strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
            }
        } else {
            drawCircle(shade, (0.9f + 1.5f * f.size).dp.toPx() * scale, Offset(x, y))
        }
    }
}

/** quiet snowfall behind or over something. Holds still when animations are off, and never takes touches */
@Composable
fun Snowfall(modifier: Modifier = Modifier, count: Int = 36, alpha: Float = 0.8f, scale: Float = 1f) {
    val motion = LocalSettings.current.motion
    val color = snowColor()
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(motion) {
        if (motion == MotionLevel.OFF) return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { now ->
            if (last != 0L) time += min(0.05f, (now - last) / 1e9f)
            last = now
        }
    }
    val shown = if (motion == MotionLevel.FULL) count else count / 2
    Canvas(modifier) { snow(time, shown, color, alpha, scale = scale) }
}
