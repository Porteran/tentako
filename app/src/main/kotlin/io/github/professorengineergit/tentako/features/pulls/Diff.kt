package io.github.professorengineergit.tentako.features.pulls

/** What a line of a diff is. [NOTE] is git's "\ No newline at end of file". */
enum class LineKind { CONTEXT, ADDED, DELETED, NOTE }

/** The side of a diff a review comment belongs to, as GitHub names it. */
enum class Side { LEFT, RIGHT }

/**
 * One line of a file's diff. [index] counts lines across the whole file (hunk headers excluded),
 * [hunk] is the hunk it belongs to. Numbers are null where the line does not exist on that side.
 */
data class DiffLine(
    val kind: LineKind,
    val text: String,
    val oldNumber: Int?,
    val newNumber: Int?,
    val index: Int,
    val hunk: Int,
) {
    /** The side a comment on this line goes to: removed lines on the left, the rest on the right. */
    val side: Side get() = if (kind == LineKind.DELETED) Side.LEFT else Side.RIGHT

    /** The line number on [side]. */
    val number: Int? get() = if (kind == LineKind.DELETED) oldNumber else newNumber

    val commentable: Boolean get() = kind != LineKind.NOTE && number != null
}

data class Hunk(
    val header: String,
    val oldStart: Int,
    val oldCount: Int,
    val newStart: Int,
    val newCount: Int,
    /** The function or section name git prints after the second @@, if any. */
    val section: String,
    val lines: List<DiffLine>,
) {
    /** True when the hunk only changes spaces, tabs or line breaks. */
    val whitespaceOnly: Boolean
        get() {
            val removed = lines.filter { it.kind == LineKind.DELETED }
            val added = lines.filter { it.kind == LineKind.ADDED }
            if (removed.isEmpty() && added.isEmpty()) return false
            return squash(removed) == squash(added)
        }

    private fun squash(lines: List<DiffLine>) = lines.joinToString("") { line -> line.text.filterNot { it.isWhitespace() } }
}

/** A row of the side-by-side view: the old line on the left, the new one on the right. */
data class SplitRow(val left: DiffLine?, val right: DiffLine?)

/** Where a review comment goes, in the terms of GitHub's review comment API. */
data class CommentAnchor(val line: Int, val side: Side, val startLine: Int? = null, val startSide: Side? = null) {
    val isRange: Boolean get() = startLine != null
}

/** Reads unified diffs as GitHub returns them in a file's `patch` field. */
object Diff {
    private val header = Regex("""^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@ ?(.*)$""")

    fun parse(patch: String?): List<Hunk> {
        if (patch.isNullOrEmpty()) return emptyList()
        val raw = patch.replace("\r\n", "\n").split('\n')
        // A patch that ends with a line break leaves one empty string behind; it is not a line.
        val rows = if (raw.isNotEmpty() && raw.last().isEmpty()) raw.dropLast(1) else raw
        val hunks = mutableListOf<Hunk>()
        var lines = mutableListOf<DiffLine>()
        var current: MatchResult? = null
        var old = 0
        var new = 0
        var index = 0

        fun close() {
            val match = current ?: return
            val (oldStart, oldCount, newStart, newCount, section) = match.destructured
            hunks += Hunk(
                header = match.value,
                oldStart = oldStart.toInt(), oldCount = oldCount.ifEmpty { "1" }.toInt(),
                newStart = newStart.toInt(), newCount = newCount.ifEmpty { "1" }.toInt(),
                section = section.trim(), lines = lines,
            )
            lines = mutableListOf()
        }

        for (row in rows) {
            val match = header.matchEntire(row)
            if (match != null) {
                close()
                current = match
                old = match.groupValues[1].toInt()
                new = match.groupValues[3].toInt()
                continue
            }
            if (current == null) continue // "diff --git", "index", "---", "+++" before the first hunk
            val hunk = hunks.size
            val line = when (row.firstOrNull()) {
                '+' -> DiffLine(LineKind.ADDED, row.substring(1), null, new++, index, hunk)
                '-' -> DiffLine(LineKind.DELETED, row.substring(1), old++, null, index, hunk)
                '\\' -> DiffLine(LineKind.NOTE, row.substring(1).trim(), null, null, index, hunk)
                ' ' -> DiffLine(LineKind.CONTEXT, row.substring(1), old++, new++, index, hunk)
                // Some tools strip the single space of an empty context line.
                null -> DiffLine(LineKind.CONTEXT, "", old++, new++, index, hunk)
                else -> DiffLine(LineKind.CONTEXT, row, old++, new++, index, hunk)
            }
            lines += line
            index++
        }
        close()
        return hunks
    }

    /** Pairs removed and added lines of a hunk, the way side-by-side views show them. */
    fun split(hunk: Hunk): List<SplitRow> {
        val rows = mutableListOf<SplitRow>()
        val removed = mutableListOf<DiffLine>()
        val added = mutableListOf<DiffLine>()
        fun flush() {
            for (i in 0 until maxOf(removed.size, added.size)) rows += SplitRow(removed.getOrNull(i), added.getOrNull(i))
            removed.clear()
            added.clear()
        }
        for (line in hunk.lines) {
            when (line.kind) {
                LineKind.DELETED -> {
                    if (added.isNotEmpty()) flush()
                    removed += line
                }
                LineKind.ADDED -> added += line
                LineKind.CONTEXT -> {
                    flush()
                    rows += SplitRow(line, line)
                }
                LineKind.NOTE -> Unit
            }
        }
        flush()
        return rows
    }

    /**
     * The anchor for a comment on the lines from [first] to [last] (in either order). GitHub only
     * takes ranges inside one hunk, so lines from different hunks give null.
     */
    fun anchor(first: DiffLine, last: DiffLine): CommentAnchor? {
        if (!first.commentable || !last.commentable || first.hunk != last.hunk) return null
        val (start, end) = if (first.index <= last.index) first to last else last to first
        if (start.index == end.index) return CommentAnchor(end.number!!, end.side)
        return CommentAnchor(end.number!!, end.side, start.number!!, start.side)
    }

    /** The line a comment with [side] and [line] points at, or null if it is not in this diff. */
    fun place(hunks: List<Hunk>, side: Side, line: Int): DiffLine? {
        val all = hunks.asSequence().flatMap { it.lines }
        return when (side) {
            Side.RIGHT -> all.firstOrNull { it.kind != LineKind.DELETED && it.newNumber == line }
            Side.LEFT -> all.firstOrNull { it.kind == LineKind.DELETED && it.oldNumber == line }
                ?: all.firstOrNull { it.kind == LineKind.CONTEXT && it.oldNumber == line }
        }
    }

    /** The lines an anchor covers, in order. Empty if it does not fit this diff. */
    fun covered(hunks: List<Hunk>, anchor: CommentAnchor): List<DiffLine> {
        val end = place(hunks, anchor.side, anchor.line) ?: return emptyList()
        val start = if (anchor.startLine != null) place(hunks, anchor.startSide ?: anchor.side, anchor.startLine) ?: end else end
        return hunks[end.hunk].lines.filter { it.index in start.index..end.index && it.kind != LineKind.NOTE }
    }

    /**
     * A ```suggestion block that starts with the current text of the covered lines, as GitHub's
     * "Add a suggestion" does. Only lines that exist after the change can be replaced.
     */
    fun suggestion(lines: List<DiffLine>): String? {
        val kept = lines.filter { it.kind != LineKind.DELETED }
        if (kept.isEmpty()) return null
        return "```suggestion\n" + kept.joinToString("\n") { it.text } + "\n```"
    }

    /**
     * For each removed line paired with an added line (as in [split]), the part that changed:
     * everything between the common start and the common end. Keyed by line index. Lets the
     * view mark the changed words more strongly than the rest of the line, like GitHub.
     */
    fun changes(hunks: List<Hunk>): Map<Int, IntRange> {
        val out = HashMap<Int, IntRange>()
        for (hunk in hunks) for (row in split(hunk)) {
            val old = row.left ?: continue
            val new = row.right ?: continue
            if (old.kind != LineKind.DELETED || new.kind != LineKind.ADDED) continue
            val a = old.text
            val b = new.text
            var start = 0
            while (start < a.length && start < b.length && a[start] == b[start]) start++
            var end = 0
            while (end < a.length - start && end < b.length - start && a[a.length - 1 - end] == b[b.length - 1 - end]) end++
            // Mostly different lines read better without a highlight.
            val changedA = a.length - start - end
            val changedB = b.length - start - end
            if (start + end < 3) continue
            if (changedA > 0) out[old.index] = start until a.length - end
            if (changedB > 0) out[new.index] = start until b.length - end
        }
        return out
    }

    /** Tabs as spaces, so code lines up with the chosen tab width. */
    fun expandTabs(text: String, width: Int): String {
        if ('\t' !in text) return text
        val out = StringBuilder()
        for (c in text) {
            if (c == '\t') {
                val spaces = width - out.length % width
                repeat(spaces) { out.append(' ') }
            } else {
                out.append(c)
            }
        }
        return out.toString()
    }
}
