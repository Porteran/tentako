package io.github.professorengineergit.tentako.features.actions

/** What the log list shows, given which steps and groups are open. */
sealed interface LogRow {
    val key: String

    data class Section(val section: LogSection, val open: Boolean) : LogRow {
        override val key get() = "s${section.id}"
    }

    data class GroupHeader(val group: LogBlock.Group, val open: Boolean) : LogRow {
        override val key get() = "g${group.id}"
    }

    data class Line(val line: LogLine, val inGroup: Boolean) : LogRow {
        override val key get() = "l${line.number}"
    }
}

/** Where a line lives, so search and "first error" can open what hides it. */
data class LinePlace(val section: Int, val group: Int?)

object LogRows {
    /** Steps get headers only when there are steps; a log without them is shown flat. */
    fun hasSections(log: ParsedLog) = log.sections.any { it.name != null }

    fun visible(log: ParsedLog, openSections: Set<Int>, openGroups: Set<Int>): List<LogRow> {
        val sections = hasSections(log)
        val rows = ArrayList<LogRow>(log.lineCount + log.sections.size)
        for (section in log.sections) {
            val open = !sections || section.id in openSections
            if (sections) rows += LogRow.Section(section, open)
            if (!open) continue
            for (block in section.blocks) {
                when (block) {
                    is LogBlock.Line -> rows += LogRow.Line(block.line, false)
                    is LogBlock.Group -> {
                        val groupOpen = block.id in openGroups
                        rows += LogRow.GroupHeader(block, groupOpen)
                        if (groupOpen) block.lines.forEach { rows += LogRow.Line(it, true) }
                    }
                }
            }
        }
        return rows
    }

    fun places(log: ParsedLog): Map<Int, LinePlace> {
        val out = HashMap<Int, LinePlace>()
        for (section in log.sections) {
            for (block in section.blocks) {
                when (block) {
                    is LogBlock.Line -> out[block.line.number] = LinePlace(section.id, null)
                    is LogBlock.Group -> {
                        out[block.header.number] = LinePlace(section.id, null)
                        block.lines.forEach { out[it.number] = LinePlace(section.id, block.id) }
                    }
                }
            }
        }
        return out
    }

    /** Numbers of the lines containing [query], ignoring case. */
    fun search(log: ParsedLog, query: String): List<Int> {
        if (query.isBlank()) return emptyList()
        return log.allLines.filter { it.text.contains(query, ignoreCase = true) }.map { it.number }
    }

    fun firstError(log: ParsedLog): Int? = log.allLines.firstOrNull { it.kind == LineKind.ERROR }?.number

    /** Sections that start open: failed steps, or all when nothing failed and there are few. */
    fun initiallyOpen(log: ParsedLog): Set<Int> {
        val failed = log.sections.filter { it.state?.isFailure == true }.map { it.id }.toSet()
        return failed.ifEmpty { if (log.sections.size <= 1) log.sections.map { it.id }.toSet() else emptySet() }
    }

    /** Index of the row showing [line] in [rows], or -1. */
    fun indexOf(rows: List<LogRow>, line: Int): Int = rows.indexOfFirst {
        (it is LogRow.Line && it.line.number == line) || (it is LogRow.GroupHeader && it.group.header.number == line)
    }
}
