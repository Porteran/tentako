package io.github.professorengineergit.tentako.features.repos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextToolsTest {
    @Test
    fun readmeImagesAndLinksBecomeAbsolute() {
        val md = "![logo](docs/logo.png) and [guide](../guide.md#start) and [site](https://example.org)"
        val out = ReadmeLinks.rewrite(md, "o/r", "main", "sub", dark = false)
        assertTrue(out, out.contains("(https://raw.githubusercontent.com/o/r/main/sub/docs/logo.png)"))
        assertTrue(out, out.contains("(https://github.com/o/r/blob/main/guide.md#start)"))
        assertTrue(out, out.contains("(https://example.org)"))
    }

    @Test
    fun readmeKeepsCodeFencesAndAnchors() {
        val md = "```\n![x](a.png)\n```\n[top](#top)"
        val out = ReadmeLinks.rewrite(md, "o/r", "main", "", dark = false)
        assertTrue(out, out.contains("![x](a.png)"))
        assertTrue(out, out.contains("(#top)"))
    }

    @Test
    fun readmePicturePicksTheTheme() {
        val md = """<picture><source media="(prefers-color-scheme: dark)" srcset="dark.png"><img alt="Logo" src="light.png"></picture>"""
        val out = ReadmeLinks.rewrite(md, "o/r", "main", "", dark = true)
        fun src(dark: Boolean) = io.github.professorengineergit.tentako.features.people.markdown.RichMarkdown
            .parse(out, io.github.professorengineergit.tentako.features.people.markdown.MdOptions(dark = dark))
            .filterIsInstance<io.github.professorengineergit.tentako.features.people.markdown.MdBlock.Images>().single().items.single().src
        assertEquals("https://raw.githubusercontent.com/o/r/main/dark.png", src(true))
        assertEquals("https://raw.githubusercontent.com/o/r/main/light.png", src(false))
    }

    @Test
    fun normalizePaths() {
        assertEquals("a/c", ReadmeLinks.normalize("a/b/../c"))
        assertEquals("a/b", ReadmeLinks.normalize("./a/./b"))
    }

    @Test
    fun tokenizerFindsKeywordsStringsAndComments() {
        assertNotNull(Highlighter.languageFor("Main.kt"))
        val text = "val s = \"hi\" // note\nfun f() = 42"
        val tokens = Highlighter.tokenize(text, Highlighter.languageFor("Main.kt")!!)
        fun typeOf(word: String) = tokens.firstOrNull { text.substring(it.start, it.end) == word }?.type
        assertEquals(TokenType.KEYWORD, typeOf("val"))
        assertEquals(TokenType.KEYWORD, typeOf("fun"))
        assertEquals(TokenType.STRING, typeOf("\"hi\""))
        assertEquals(TokenType.COMMENT, typeOf("// note"))
        assertEquals(TokenType.NUMBER, typeOf("42"))
        assertNull(Highlighter.languageFor("picture.png"))
    }

    @Test
    fun tokenizerHandlesMarkup() {
        val text = "<a href=\"x\"><!-- c --></a>"
        val tokens = Highlighter.tokenize(text, Highlighter.languageFor("index.html")!!)
        assertTrue(tokens.any { it.type == TokenType.COMMENT && text.substring(it.start, it.end) == "<!-- c -->" })
        assertTrue(tokens.any { it.type == TokenType.ATTRIBUTE })
    }

    @Test
    fun codeText() {
        assertEquals("a   b", CodeText.expandTabs("a\tb", 4))
        assertEquals("        x", CodeText.expandTabs("\t\tx", 4))
        assertEquals(listOf("one", "two"), CodeText.lines("one\ntwo\n"))
        assertEquals(listOf("a", "", "b"), CodeText.lines("a\r\n\nb"))
        assertEquals(listOf(CodeText.Match(1, 0, 3)), CodeText.find(listOf("abc", "Two"), "two"))
        assertTrue(CodeText.isBinary(byteArrayOf(1, 0, 2)))
        assertFalse(CodeText.isBinary("hello".toByteArray()))
        assertEquals(CodeText.Kind.SVG, CodeText.kindOf("logo.svg", null))
        assertEquals(CodeText.Kind.MARKDOWN, CodeText.kindOf("README.md", "# hi".toByteArray()))
    }

    @Test
    fun searchQueryAddsFiltersOnce() {
        assertEquals("ink language:kotlin", SearchQuery.build("ink", SearchScope.REPOSITORIES, SearchFilters(language = "kotlin")))
        assertEquals("ink language:go", SearchQuery.build("ink language:go", SearchScope.REPOSITORIES, SearchFilters(language = "kotlin")))
        assertEquals("crash state:open is:issue", SearchQuery.build("crash", SearchScope.ISSUES, SearchFilters(state = "open", type = "issue")))
        assertEquals("crash is:closed", SearchQuery.build("crash is:closed", SearchScope.ISSUES, SearchFilters(state = "open")))
    }

    @Test
    fun settingsOverlayAndTopics() {
        val base = kotlinx.serialization.json.buildJsonObject {
            put("has_wiki", kotlinx.serialization.json.JsonPrimitive(true))
        }
        val merged = RepoSettingsLogic.effective(base, listOf("""{"has_wiki":false}""", """{"names":["a","b"]}"""))
        assertFalse(RepoSettingsLogic.bool(merged, "has_wiki"))
        assertEquals(listOf("a", "b"), RepoSettingsLogic.list(merged, "topics"))
        assertEquals("jetpack-compose", RepoSettingsLogic.topic(" Jetpack Compose "))
    }

    @Test
    fun createBody() {
        val body = RepoNames.createBody("me", "x", "", "private", fromTemplate = false, readme = true, gitignore = "Kotlin", license = null)
        assertTrue(body, body.contains("\"private\":true") && body.contains("\"auto_init\":true") && body.contains("\"gitignore_template\":\"Kotlin\""))
        val org = RepoNames.createBody("acme", "x", "d", "internal", fromTemplate = false, readme = false, gitignore = null, license = null)
        assertTrue(org, org.contains("\"visibility\":\"internal\"") && org.contains("\"auto_init\":false"))
    }
}
