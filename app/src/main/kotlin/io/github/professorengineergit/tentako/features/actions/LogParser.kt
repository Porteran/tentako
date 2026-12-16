package io.github.professorengineergit.tentako.features.actions

import io.github.professorengineergit.tentako.core.RunState
import io.github.professorengineergit.tentako.core.Step
import java.time.Instant

enum class LineKind { NORMAL, ERROR, WARNING, NOTICE, DEBUG, COMMAND, GROUP }

/**
 * One line of a log. [number] counts lines of the downloaded log from 1. [text] is without the
 * timestamp, the `##[...]` marker and escape codes; [spans] colour it.
 */
data class LogLine(
    val number: Int,
    val time: Long?,
    val text: String,
    val spans: List<AnsiSpan>,
    val kind: LineKind,
)

sealed interface LogBlock {
    data class Line(val line: LogLine) : LogBlock
    /** A `##[group]` with its lines; [id] is unique within the log. */
    data class Group(val id: Int, val header: LogLine, val lines: List<LogLine>) : LogBlock
}

/** The part of a log that belongs to one step, or the whole log when steps are unknown. */
data class LogSection(val id: Int, val stepNumber: Int?, val name: String?, val state: RunState?, val blocks: List<LogBlock>) {
    val lines: List<LogLine> get() = blocks.flatMap { b -> if (b is LogBlock.Group) listOf(b.header) + b.lines else listOf((b as LogBlock.Line).line) }
}

data class ParsedLog(val sections: List<LogSection>, val lineCount: Int) {
    val allLines: List<LogLine> get() = sections.flatMap { it.lines }
}

/**
 * Turns a job log as GitHub sends it into steps, groups and coloured lines.
 *
 * Every line starts with an ISO timestamp (`2026-01-15T10:00:00.1234567Z `). A job log does not
 * mark where a step starts, so lines are given to steps by time: a line belongs to the last step
 * that started before it. GitHub's step times only have whole seconds, so when a step starts in
 * the same second as the line, the step's own `##[group]Run ...` line decides.
 */
object LogParser {
    private val timestamp = Regex("""^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{1,9})?Z) ?""")
    private val markers = mapOf(
        "error" to LineKind.ERROR,
        "warning" to LineKind.WARNING,
        "notice" to LineKind.NOTICE,
        "debug" to LineKind.DEBUG,
        "command" to LineKind.COMMAND,
        "group" to LineKind.GROUP,
        "section" to LineKind.NORMAL,
    )

    /** One raw line, or null for `##[endgroup]`, which only closes a group. */
    private class Raw(val line: LogLine?, val endsGroup: Boolean)

    fun parseLine(number: Int, raw: String): LogLine? = read(number, raw).line

    private fun read(number: Int, input: String): Raw {
        var rest = input.trimEnd('\r')
        if (number == 1) rest = rest.removePrefix("\uFEFF")
        var time: Long? = null
        timestamp.find(rest)?.let { match ->
            time = runCatching { Instant.parse(match.groupValues[1]).toEpochMilli() }.getOrNull()
            rest = rest.substring(match.range.last + 1)
        }
        var kind = LineKind.NORMAL
        if (rest.startsWith("##[")) {
            val name = rest.substring(3).substringBefore(']')
            if (name == "endgroup") return Raw(null, true)
            markers[name]?.let {
                kind = it
                rest = rest.substringAfter(']')
            }
        } else if (rest.startsWith("[command]")) {
            kind = LineKind.COMMAND
            rest = rest.removePrefix("[command]")
        }
        val ansi = Ansi.parse(rest)
        return Raw(LogLine(number, time, ansi.text, ansi.spans, kind), false)
    }

    fun parse(text: String, steps: List<Step> = emptyList()): ParsedLog {
        val raw = text.split('\n').let { if (it.lastOrNull()?.isEmpty() == true) it.dropLast(1) else it }
        val lines = raw.mapIndexed { i, s -> read(i + 1, s) }
        val boundaries = steps.filter { it.startedAt != null && it.state != RunState.SKIPPED }.sortedBy { it.number }

        // Split into steps.
        val perStep = mutableListOf<MutableList<Raw>>()
        repeat(boundaries.size.coerceAtLeast(1)) { perStep += mutableListOf<Raw>() }
        var current = 0
        for (r in lines) {
            val t = r.line?.time?.let { it / 1000 * 1000 }
            if (t != null) {
                var markerUsed = false
                while (current + 1 < boundaries.size) {
                    val next = boundaries[current + 1].startedAt!! / 1000 * 1000
                    when {
                        t > next -> current++
                        t == next && !markerUsed && r.line?.let(::isStepStart) == true -> { current++; markerUsed = true }
                        else -> break
                    }
                }
            }
            perStep[current] += r
        }

        // Within each step, gather groups.
        var groupId = 0
        val sections = perStep.mapIndexedNotNull { index, raws ->
            val blocks = mutableListOf<LogBlock>()
            var header: LogLine? = null
            var inGroup = mutableListOf<LogLine>()
            fun closeGroup() {
                header?.let { blocks += LogBlock.Group(groupId++, it, inGroup) }
                header = null
                inGroup = mutableListOf()
            }
            for (r in raws) {
                val line = r.line
                when {
                    r.endsGroup -> closeGroup()
                    line == null -> Unit
                    line.kind == LineKind.GROUP -> { closeGroup(); header = line }
                    header != null -> inGroup += line
                    else -> blocks += LogBlock.Line(line)
                }
            }
            closeGroup()
            val step = boundaries.getOrNull(index)
            if (blocks.isEmpty() && step != null) null
            else LogSection(index, step?.number, step?.name, step?.state, blocks)
        }
        return ParsedLog(sections, raw.size)
    }

    private fun isStepStart(line: LogLine): Boolean =
        (line.kind == LineKind.GROUP && line.text.startsWith("Run ")) || line.text == "Post job cleanup." || line.text == "Cleaning up orphan processes"
}
