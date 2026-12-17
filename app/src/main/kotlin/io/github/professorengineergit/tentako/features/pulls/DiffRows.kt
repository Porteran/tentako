package io.github.professorengineergit.tentako.features.pulls

/** A file's diff, parsed once and ready to show. */
class FileView(val file: FileChange) {
    val hunks: List<Hunk> = Diff.parse(file.patch)
    val splitRows: List<List<SplitRow>> = hunks.map(Diff::split)
    val changes: Map<Int, IntRange> = Diff.changes(hunks)
    val lineCount: Int = hunks.sumOf { it.lines.size }
    /** The longest line in characters, so all lines of the file scroll sideways together. */
    val maxChars: Int = hunks.maxOfOrNull { h -> h.lines.maxOfOrNull { Diff.expandTabs(it.text, 8).length } ?: 0 } ?: 0
    val maxNumber: Int = hunks.maxOfOrNull { maxOf(it.oldStart + it.oldCount, it.newStart + it.newCount) } ?: 0
    val path: String get() = file.filename
    /** Big diffs wait for a tap, so opening a large pull request stays quick. */
    val large: Boolean get() = lineCount > LARGE_LINES

    fun line(index: Int): DiffLine? = hunks.firstNotNullOfOrNull { h -> h.lines.firstOrNull { it.index == index } }

    companion object {
        const val LARGE_LINES = 400
    }
}

/** One row of the diff list. Keys are stable so the list animates and keeps its place. */
sealed interface DiffRow {
    val key: String
    val file: Int

    data class Header(override val file: Int) : DiffRow { override val key get() = "f$file" }
    /** No patch (binary or too large), or a large diff not loaded yet. */
    data class Notice(override val file: Int, val large: Boolean) : DiffRow { override val key get() = "n$file" }
    data class Outdated(override val file: Int) : DiffRow { override val key get() = "o$file" }
    data class HunkHeader(override val file: Int, val hunk: Int) : DiffRow { override val key get() = "h$file:$hunk" }
    data class Whitespace(override val file: Int, val hunk: Int) : DiffRow { override val key get() = "w$file:$hunk" }
    data class Unified(override val file: Int, val line: DiffLine) : DiffRow { override val key get() = "l$file:${line.index}" }
    data class Split(override val file: Int, val hunk: Int, val row: Int, val pair: SplitRow) : DiffRow { override val key get() = "s$file:$hunk:$row" }
    /** Conversations and pending comments that end on [line]. */
    data class Comments(override val file: Int, val line: Int) : DiffRow { override val key get() = "c$file:$line" }
    data class End(override val file: Int) : DiffRow { override val key get() = "e$file" }
}

object DiffRows {
    /**
     * The flat list of rows for [files]. [collapsed] files show only their header; [anchored]
     * gives, per path, the line indexes that have comments below them.
     */
    fun build(
        files: List<FileView>,
        collapsed: Set<String>,
        loadedLarge: Set<String>,
        split: Boolean,
        showWhitespace: Boolean,
        anchored: (String) -> Set<Int>,
        hasOutdated: (String) -> Boolean,
    ): List<DiffRow> {
        val rows = ArrayList<DiffRow>()
        files.forEachIndexed { f, view ->
            rows += DiffRow.Header(f)
            if (view.path in collapsed) return@forEachIndexed
            if (hasOutdated(view.path)) rows += DiffRow.Outdated(f)
            if (view.hunks.isEmpty() || (view.large && view.path !in loadedLarge)) {
                rows += DiffRow.Notice(f, large = view.hunks.isNotEmpty())
                rows += DiffRow.End(f)
                return@forEachIndexed
            }
            val marks = anchored(view.path)
            view.hunks.forEachIndexed { h, hunk ->
                rows += DiffRow.HunkHeader(f, h)
                if (!showWhitespace && hunk.whitespaceOnly) {
                    rows += DiffRow.Whitespace(f, h)
                    return@forEachIndexed
                }
                if (split) {
                    view.splitRows[h].forEachIndexed { r, pair ->
                        rows += DiffRow.Split(f, h, r, pair)
                        val left = pair.left?.index
                        val right = pair.right?.index
                        if (left != null && left in marks) rows += DiffRow.Comments(f, left)
                        if (right != null && right != left && right in marks) rows += DiffRow.Comments(f, right)
                    }
                } else {
                    hunk.lines.forEach { line ->
                        rows += DiffRow.Unified(f, line)
                        if (line.index in marks) rows += DiffRow.Comments(f, line.index)
                    }
                }
            }
            rows += DiffRow.End(f)
        }
        return rows
    }

    /** The file a row index belongs to, for "which file am I in" and jumping. */
    fun headerIndex(rows: List<DiffRow>, file: Int): Int = rows.indexOfFirst { it is DiffRow.Header && it.file == file }
}
