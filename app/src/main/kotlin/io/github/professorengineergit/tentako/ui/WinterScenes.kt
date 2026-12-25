package io.github.professorengineergit.tentako.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as BitmapCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.professorengineergit.tentako.data.MotionLevel
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.flow.first

@Composable
private fun onDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

private const val STAGES = 14

private fun fern(corner: Offset, heading: Float, reach: Float, seed: Int, into: List<Path>) {
    val random = Random(seed)
    fun grow(start: Offset, angle: Float, length: Float, depth: Int, born: Float) {
        val steps = if (depth == 0) 11 else 6
        var at = start
        var a = angle
        for (i in 0 until steps) {
            a += (random.nextFloat() - 0.5f) * if (depth == 0) 0.16f else 0.1f
            val next = at + Offset(cos(a), sin(a)) * (length / steps)
            val age = born + (1f - born) * (i + 1f) / steps * 0.62f
            into[(age * STAGES).toInt().coerceIn(0, STAGES - 1)].apply { moveTo(at.x, at.y); lineTo(next.x, next.y) }
            // needles stand at sixty degrees and get shorter towards the tip, as ice does
            if (depth < 2 && i >= 1) for (side in listOf(-1f, 1f)) {
                grow(next, a + side * PI.toFloat() / 3f, length * (if (depth == 0) 0.36f else 0.3f) * (1f - i / (steps + 1f)), depth + 1, age)
            }
            at = next
        }
    }
    for (k in 0 until 3) grow(corner, heading + (k - 1) * 0.5f, reach * (if (k == 1) 1f else 0.72f), 0, k * 0.05f)
}

/** window frost in the upper corners. Grows once, after that nothing is drawn again */
@Composable
fun Frost(modifier: Modifier = Modifier, reach: Float = 118f, color: Color = snowColor()) {
    val grown = remember { Animatable(0f) }
    val still = LocalSettings.current.motion == MotionLevel.OFF
    LaunchedEffect(Unit) { if (still) grown.snapTo(1f) else grown.animateTo(1f, tween(3600, 200, LinearOutSlowInEasing)) }
    Canvas(modifier.graphicsLayer().drawWithCache {
        val far = min(reach.dp.toPx(), size.width * 0.34f)
        val stages = List(STAGES) { Path() }
        fern(Offset(-2.dp.toPx(), -2.dp.toPx()), 0.8f, far, 7, stages)
        fern(Offset(size.width + 2.dp.toPx(), -2.dp.toPx()), PI.toFloat() - 0.8f, far * 0.86f, 19, stages)
        val line = Stroke(0.9.dp.toPx(), cap = StrokeCap.Round)
        fun breath(x: Float) = Brush.radialGradient(listOf(color.copy(alpha = 0.16f), Color.Transparent), Offset(x, 0f), far)
        val left = breath(0f)
        val right = breath(size.width)
        onDrawBehind {
            drawRect(left, size = Size(far, far), alpha = grown.value)
            drawRect(right, Offset(size.width - far, 0f), Size(far, far), alpha = grown.value)
            stages.forEachIndexed { i, path ->
                val there = ((grown.value - i.toFloat() / STAGES) * STAGES / 2f).coerceIn(0f, 1f)
                if (there > 0f) drawPath(path, color, alpha = there * (0.62f - 0.42f * i / STAGES), style = line)
            }
        }
    }) {}
}

private fun ridge(x: Float, seed: Float): Float {
    val a = sin(x * 0.021f + seed) * 0.5f + sin(x * 0.047f + seed * 2.3f) * 0.3f + sin(x * 0.103f + seed * 4.1f) * 0.12f
    return (0.55f + 0.5f * a).coerceIn(0.08f, 1f)
}

internal fun DrawScope.drift(base: Float, tall: Float, seed: Float, path: Path): Path = path.apply {
    reset()
    val unit = 1.dp.toPx()
    val step = 4f * unit
    moveTo(0f, base)
    var x = 0f
    while (x <= size.width + step) {
        lineTo(x, base - tall * ridge(x / unit, seed))
        x += step
    }
    lineTo(size.width, base)
    close()
}

/** snow that settles along the top edge of a bar while the app is open */
@Composable
fun Modifier.snowDrift(): Modifier {
    val dark = onDark()
    val top = Color.White
    val shade = if (dark) Color(0xFF9FBDE4) else Color(0xFFB4D0F0)
    val grown = remember { Animatable(0f) }
    val still = LocalSettings.current.motion == MotionLevel.OFF
    LaunchedEffect(Unit) { if (still) grown.snapTo(1f) else grown.animateTo(1f, tween(5200, 600, FastOutSlowInEasing)) }
    return drawWithCache {
        val back = Path()
        val front = Path()
        val unit = 1.dp.toPx()
        val light = Brush.verticalGradient(listOf(top, shade), -8f * unit, 4f * unit)
        onDrawWithContent {
            drawContent()
            val g = grown.value
            if (g <= 0f) return@onDrawWithContent
            drawPath(drift(3f * unit, 12f * unit * g, 1.7f, back), shade, alpha = 0.55f * g)
            drawPath(drift(3.5f * unit, 9f * unit * g, 4.2f, front), light, alpha = min(1f, g * 1.6f))
        }
    }
}

/** one ray: a long violet fade above, a bright green lower edge, soft on both sides so that neighbours melt together */
private val ray by lazy {
    ImageBitmap(32, 256).also {
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, BitmapCanvas(it), Size(32f, 256f)) {
            drawRect(
                Brush.verticalGradient(
                    0f to Color(0x007A5CF0), 0.35f to Color(0x557A5CF0), 0.62f to Color(0x9938B6E8), 0.86f to Color(0xFF3DE0A0), 0.94f to Color(0x883DE0A0), 1f to Color(0x003DE0A0),
                ),
            )
            drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.5f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
        }
    }
}

internal fun DrawScope.aurora(t: Float, strength: Float) {
    val columns = 72
    val w = ceil(size.width / columns).toInt()
    for (k in 0 until 3) {
        for (i in 0 until columns) {
            val u = i / (columns - 1f)
            val hem = size.height * (0.4f + 0.1f * k) + (sin(u * 4.2f + t * 0.19f + k * 2.1f) * 0.085f + sin(u * 9.5f - t * 0.31f + k) * 0.03f) * size.height
            val tall = size.height * (0.3f + 0.1f * sin(u * 6f + t * 0.22f + k * 1.7f))
            val rays = 0.5f + 0.28f * sin(u * 23f - t * 0.7f + k * 3f) + 0.22f * sin(u * 57f + t * 1.1f + k)
            val edge = sin(u * PI.toFloat() * 0.92f + 0.12f)
            drawImage(
                ray, IntOffset.Zero, IntSize(32, 256), IntOffset(i * w - w, (hem - tall).roundToInt()), IntSize(w * 3, tall.roundToInt()),
                alpha = (strength * 0.72f * rays * edge * (1f - 0.22f * k)).coerceIn(0f, 1f),
            )
        }
    }
}

@Composable
fun Aurora(modifier: Modifier = Modifier) {
    val clock = rememberSnowClock()
    val strength = if (onDark()) 0.5f else 0.3f
    Canvas(modifier) { aurora(clock.time, strength) }
}

/** where the last snow burst was thrown from, in window pixels. [count] starts a new one */
object SnowBurst {
    var count by mutableIntStateOf(0)
        private set
    var from = Offset.Zero
        private set

    fun fire(at: Offset) {
        from = at
        count++
    }
}

private class Thrown(val vx: Float, val vy: Float, val depth: Float, val phase: Float, val crystal: Int, val life: Float)

@Composable
fun SnowBurstLayer(modifier: Modifier = Modifier) {
    if (LocalSettings.current.motion == MotionLevel.OFF) return
    val count = SnowBurst.count
    // bursts from before this layer existed stay where they were
    val seen = remember { count }
    var time by remember { mutableFloatStateOf(-1f) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val amount = flakes(130)
    val thrown = remember(count, amount) {
        val random = Random(count)
        List(amount) {
            val a = -PI.toFloat() / 2f + (random.nextFloat() - 0.5f) * 2.9f
            val v = 160f + random.nextFloat() * random.nextFloat() * 900f
            Thrown(cos(a) * v, sin(a) * v, random.nextFloat(), random.nextFloat() * 6.28f, if (it % 6 == 0) it / 6 % 3 else -1, 2.6f + random.nextFloat() * 1.6f)
        }
    }
    LaunchedEffect(count) {
        if (count == seen) return@LaunchedEffect
        val start = withFrameNanos { it }
        time = 0f
        while (time < 4.2f) withFrameNanos { time = (it - start) / 1e9f }
        time = -1f
    }
    val color = snowColor()
    Canvas(modifier.onGloballyPositioned { origin = it.positionInWindow() }) {
        val t = time
        if (t < 0f) return@Canvas
        val at = SnowBurst.from - origin
        val unit = 1.dp.toPx()
        val tint = ColorFilter.tint(color)
        if (t < 0.9f) {
            val u = t / 0.9f
            val out = (1f - (1f - u) * (1f - u) * (1f - u)) * 340f * unit
            drawCircle(
                Brush.radialGradient(0.55f to Color.Transparent, 0.93f to color.copy(alpha = 0.4f * (1f - u)), 1f to Color.Transparent, center = at, radius = out.coerceAtLeast(1f)),
                out, at,
            )
        }
        val drag = 3.4f
        val carried = (1f - exp(-drag * t)) / drag
        thrown.forEach { f ->
            val alpha = ((f.life - t) / 1.1f).coerceIn(0f, 1f) * min(1f, t * 9f)
            val x = at.x + (f.vx * carried + sin(t * 1.9f + f.phase) * 16f * min(1f, t)) * unit
            val y = at.y + (f.vy * carried + (46f + 90f * f.depth) * (t - carried)) * unit
            when {
                f.crystal >= 0 -> sprite(SnowArt.crystals[f.crystal], Offset(x, y), (11f + 13f * f.depth) * unit, tint, alpha * 0.95f, t * (1f + f.depth) + f.phase)
                f.depth > 0.86f -> sprite(SnowArt.near, Offset(x, y), 18f * unit, tint, alpha * 0.32f)
                else -> sprite(SnowArt.soft, Offset(x, y), (3.5f + 6.5f * f.depth) * unit, tint, alpha * (0.6f + 0.4f * f.depth))
            }
        }
    }
}

internal class Powder(val at: Offset, val vx: Float, val vy: Float, val size: Float, val born: Float, val crystal: Int)

class PowderState {
    internal val alive = ArrayDeque<Powder>()
    internal var time by mutableFloatStateOf(0f)
    internal var wake by mutableIntStateOf(0)
    private val random = Random(3)

    fun puff(at: Offset, count: Int) {
        repeat(count) {
            val a = random.nextFloat() * 2f * PI.toFloat()
            val v = 20f + 90f * random.nextFloat()
            alive += Powder(at, cos(a) * v, sin(a) * v - 45f, 3f + 5f * random.nextFloat(), time, if (random.nextInt(4) == 0) random.nextInt(3) else -1)
        }
        while (alive.size > 90) alive.removeFirst()
        wake++
    }
}

/** only watches, whatever lies under the finger still gets every touch */
fun Modifier.powder(state: PowderState): Modifier = pointerInput(state) {
    awaitPointerEventScope {
        var last = Offset.Zero
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull() ?: continue
            if (change.changedToDown()) { last = change.position; state.puff(last, 9) }
            else if (change.pressed && (change.position - last).getDistance() > 26.dp.toPx()) { last = change.position; state.puff(last, 2) }
        }
    }
}

@Composable
fun PowderLayer(state: PowderState, modifier: Modifier = Modifier) {
    val color = snowColor()
    LaunchedEffect(state) {
        while (true) {
            // no frames while nothing flies
            snapshotFlow { state.wake }.first { state.alive.isNotEmpty() }
            var last = 0L
            while (state.alive.isNotEmpty()) withFrameNanos { now ->
                if (last != 0L) state.time += min(0.05f, (now - last) / 1e9f)
                last = now
                while (state.alive.isNotEmpty() && state.time - state.alive.first().born > 1f) state.alive.removeFirst()
            }
        }
    }
    Canvas(modifier) {
        val now = state.time
        state.wake
        val unit = 1.dp.toPx()
        val tint = ColorFilter.tint(color)
        state.alive.forEach { p ->
            val t = now - p.born
            val carried = (1f - exp(-4f * t)) / 4f
            val pos = p.at + Offset(p.vx * carried, p.vy * carried + 42f * t * t) * unit
            val alpha = (1f - t).coerceIn(0f, 1f)
            if (p.crystal >= 0) sprite(SnowArt.crystals[p.crystal], pos, (p.size + 5f) * unit, tint, alpha, t * 3f + p.size)
            else sprite(SnowArt.soft, pos, p.size * unit, tint, alpha)
        }
    }
}
