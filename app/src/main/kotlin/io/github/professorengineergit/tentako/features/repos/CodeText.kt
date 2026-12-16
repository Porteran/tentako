package io.github.professorengineergit.tentako.features.repos

/** Text handling of the code viewer that needs no Android, so it can be tested. */
object CodeText {
    /** Files larger than this are shown without colours, to stay quick. */
    const val HIGHLIGHT_LIMIT = 1_000_000
    /** Lines longer than this are always wrapped; a page that wide cannot be scrolled sideways. */
    const val WIDE_LINE = 2_000

    /** Replaces tabs with spaces up to the next tab stop, like an editor would show them. */
    fun expandTabs(text: String, width: Int): String {
        if ('\t' !in text) return text
        val out = StringBuilder(text.length + 64)
        var column = 0
        for (c in text) {
            when (c) {
                '\t' -> {
                    val spaces = width - column % width
                    repeat(spaces) { out.append(' ') }
                    column += spaces
                }
                '\n' -> {
                    out.append(c)
                    column = 0
                }
                else -> {
                    out.append(c)
                    column++
                }
            }
        }
        return out.toString()
    }

    /** Start offsets of each line in [text]; there is always at least one line. */
    fun lineStarts(text: String): IntArray {
        val starts = ArrayList<Int>()
        starts += 0
        text.forEachIndexed { i, c -> if (c == '\n') starts += i + 1 }
        // A final newline does not start another line.
        if (starts.size > 1 && starts.last() == text.length) starts.removeAt(starts.size - 1)
        return starts.toIntArray()
    }

    /** The lines of [text], without a last empty line after a final newline. */
    fun lines(text: String): List<String> {
        val starts = lineStarts(text)
        return starts.indices.map { i ->
            val end = if (i + 1 < starts.size) starts[i + 1] - 1 else text.length
            text.substring(starts[i], end).removeSuffix("\n").removeSuffix("\r")
        }
    }

    /** Where [query] occurs, as (line, start, end) inside the line, ignoring case. */
    fun find(lines: List<String>, query: String): List<Match> {
        if (query.isEmpty()) return emptyList()
        val out = ArrayList<Match>()
        lines.forEachIndexed { index, line ->
            var from = 0
            while (true) {
                val at = line.indexOf(query, from, ignoreCase = true)
                if (at < 0) break
                out += Match(index, at, at + query.length)
                from = at + maxOf(1, query.length)
            }
        }
        return out
    }

    data class Match(val line: Int, val start: Int, val end: Int)

    /** Splits tokens of the whole text into tokens per line, with offsets inside each line. */
    fun tokensPerLine(text: String, tokens: List<Token>): List<List<Token>> {
        val starts = lineStarts(text)
        val out = List(starts.size) { ArrayList<Token>() }
        val n = starts.size
        var line = 0
        for (token in tokens) {
            while (line + 1 < n && starts[line + 1] <= token.start) line++
            var l = line
            while (l < n && starts[l] < token.end) {
                val lineEnd = if (l + 1 < n) starts[l + 1] - 1 else text.length
                val s = maxOf(token.start, starts[l])
                val e = minOf(token.end, lineEnd)
                if (e > s) out[l] += Token(s - starts[l], e - starts[l], token.type)
                l++
            }
        }
        return out
    }

    /** Whether bytes look like a binary file: a zero byte near the start, as git decides. */
    fun isBinary(bytes: ByteArray): Boolean {
        val n = minOf(bytes.size, 8000)
        for (i in 0 until n) if (bytes[i] == 0.toByte()) return true
        return false
    }

    enum class Kind { TEXT, MARKDOWN, IMAGE, SVG, PDF, BINARY }

    fun kindOf(name: String, bytes: ByteArray?): Kind {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            ext == "svg" -> Kind.SVG
            ext in setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "avif", "heic") -> Kind.IMAGE
            ext == "pdf" -> Kind.PDF
            ext in setOf("md", "markdown", "mdown", "mkd", "mdx") -> Kind.MARKDOWN
            bytes != null && isBinary(bytes) -> Kind.BINARY
            ext in setOf("zip", "jar", "aar", "apk", "so", "dll", "exe", "bin", "class", "dex", "ttf", "otf", "woff", "woff2", "mp3", "mp4", "mov", "gz", "tgz", "7z", "rar", "keystore", "jks") -> Kind.BINARY
            else -> Kind.TEXT
        }
    }
}
