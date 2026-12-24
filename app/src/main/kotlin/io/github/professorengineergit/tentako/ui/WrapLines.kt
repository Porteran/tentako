package io.github.professorengineergit.tentako.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** as many [items] on a line as fit. What needs more than [lines] waits behind [button], which stands at the end, also while [open] */
@Composable
fun WrapLines(open: Boolean, button: @Composable () -> Unit, modifier: Modifier = Modifier, lines: Int = 3, gap: Dp = 8.dp, items: @Composable () -> Unit) {
    Layout(contents = listOf(items, { Box { button() } }), modifier = modifier) { (each, last), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val all = each.map { it.measure(loose) }
        val end = last.single().measure(loose)
        val room = constraints.maxWidth
        val between = gap.roundToPx()
        val widths = all.map { it.width }
        val fits = lineOf(widths, room, between).lastOrNull().let { it == null || it < lines }
        val shown = if (fits) all else all.take(if (open) all.size else shownBefore(widths, end.width, room, between, lines)) + end
        val line = lineOf(shown.map { it.width }, room, between)
        val heights = shown.indices.groupBy { line[it] }.toSortedMap().values.map { on -> on.maxOf { shown[it].height } }
        layout(room, heights.sum().coerceIn(constraints.minHeight, constraints.maxHeight)) {
            var x = 0
            shown.forEachIndexed { i, item ->
                if (i > 0 && line[i] != line[i - 1]) x = 0
                item.placeRelative(x, heights.take(line[i]).sum() + (heights[line[i]] - item.height) / 2)
                x += item.width + between
            }
        }
    }
}

/** the line each of the [widths] ends up on */
internal fun lineOf(widths: List<Int>, room: Int, gap: Int): List<Int> {
    var line = 0
    var x = 0
    return widths.mapIndexed { i, width ->
        if (i > 0 && x + width > room) { line++; x = 0 }
        x += width + gap
        line
    }
}

/** how many go before a [button] so that both stay within [lines] */
internal fun shownBefore(widths: List<Int>, button: Int, room: Int, gap: Int, lines: Int): Int =
    (widths.size downTo 1).firstOrNull { lineOf(widths.take(it) + button, room, gap).last() < lines } ?: 0
