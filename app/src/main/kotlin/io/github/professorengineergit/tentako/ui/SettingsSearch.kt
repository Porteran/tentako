package io.github.professorengineergit.tentako.ui

import java.text.Normalizer
import java.util.Locale

/**
 * Finding a setting by words. No Android in here, so it can be tested on its own; the screen
 * builds the entries from string resources in the user's language.
 */
object SettingsSearch {
    /** One findable setting: [title] is what the row says, [where] the page it is on, [terms] more words that should find it. */
    data class Entry(val id: String, val title: String, val where: String, val terms: String = "")

    /** Lower case without accents, and German umlauts as their base letter, so "farbe" finds "Farbé" and "grosse" finds "Größe". */
    fun normalize(text: String): String {
        val folded = text.lowercase(Locale.ROOT).replace("ß", "ss")
        return Normalizer.normalize(folded, Normalizer.Form.NFD).replace(MARKS, "")
    }

    /**
     * Entries that contain every word of [query], best first: a title that starts with the query,
     * then titles with a word starting with it, then the rest. Equal matches keep their order.
     */
    fun search(entries: List<Entry>, query: String): List<Entry> {
        val words = normalize(query).split(SPACES).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val whole = words.joinToString(" ")
        return entries.mapNotNull { entry ->
            val title = normalize(entry.title)
            val haystack = "$title ${normalize(entry.where)} ${normalize(entry.terms)}"
            if (!words.all { it in haystack }) return@mapNotNull null
            val rank = when {
                title.startsWith(whole) -> 0
                title.split(SPACES).any { w -> w.startsWith(words.first()) } -> 1
                words.all { it in title } -> 2
                else -> 3
            }
            rank to entry
        }.sortedBy { it.first }.map { it.second }.distinctBy { it.id }
    }

    private val MARKS = Regex("\\p{Mn}+")
    private val SPACES = Regex("[\\s,.;:/()-]+")
}
