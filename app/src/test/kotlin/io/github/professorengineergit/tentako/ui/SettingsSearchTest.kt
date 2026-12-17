package io.github.professorengineergit.tentako.ui

import io.github.professorengineergit.tentako.ui.SettingsSearch.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {
    private val entries = listOf(
        Entry("pure", "Pure black", "Appearance", "In dark mode, for OLED screens"),
        Entry("theme", "Theme", "Appearance", "dark light night mode system"),
        Entry("text", "Textgröße", "Text und Bewegung", "schrift größe"),
        Entry("font", "Font size", "Pull requests"),
        Entry("dates", "Dates", "Appearance", "time relative exact"),
    )

    private fun ids(query: String) = SettingsSearch.search(entries, query).map { it.id }

    @Test
    fun emptyQueryFindsNothing() {
        assertEquals(emptyList<String>(), ids("   "))
    }

    @Test
    fun findsByTitlePageAndExtraWords() {
        assertEquals(listOf("font"), ids("font"))
        assertTrue("theme" in ids("night"))
        assertTrue(ids("pull requests").contains("font"))
    }

    @Test
    fun titleMatchesComeFirst() {
        val list = listOf(
            Entry("terms", "Pure black", "Appearance", "wrap long lines"),
            Entry("inside", "Soft wrap", "Code"),
            Entry("start", "Wrap lines", "Diffs"),
        )
        assertEquals(listOf("start", "inside", "terms"), SettingsSearch.search(list, "wrap").map { it.id })
    }

    @Test
    fun everyWordMustMatch() {
        assertEquals(listOf("pure"), ids("black oled"))
        assertEquals(emptyList<String>(), ids("black font"))
    }

    @Test
    fun ignoresCaseAccentsAndUmlauts() {
        assertEquals(listOf("text"), ids("TEXTGROSSE"))
        assertEquals(listOf("text"), ids("textgrösse"))
        assertEquals("pure", ids("PÜRE").first())
        assertEquals("grosse", SettingsSearch.normalize("Größe"))
    }
}
