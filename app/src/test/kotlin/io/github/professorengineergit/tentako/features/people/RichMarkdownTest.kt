package io.github.professorengineergit.tentako.features.people

import io.github.professorengineergit.tentako.features.people.markdown.AlertKind
import io.github.professorengineergit.tentako.features.people.markdown.Emoji
import io.github.professorengineergit.tentako.features.people.markdown.MathText
import io.github.professorengineergit.tentako.features.people.markdown.MdBlock
import io.github.professorengineergit.tentako.features.people.markdown.MdOptions
import io.github.professorengineergit.tentako.features.people.markdown.RichMarkdown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RichMarkdownTest {
    private val repo = MdOptions(repository = "octo/repo")
    private fun text(markdown: String, options: MdOptions = repo) = (RichMarkdown.parse(markdown, options).single() as MdBlock.Text).markdown

    @Test fun emojiShortcodes() {
        assertEquals("Ship it 🎉🚀", Emoji.replace("Ship it :tada::rocket:"))
        assertEquals("at 10:30:00 :not_an_emoji:", Emoji.replace("at 10:30:00 :not_an_emoji:"))
        assertEquals("👍 done", text(":+1: done"))
    }

    @Test fun mentionsBecomeLinks() {
        assertEquals("Thanks [@mona](https://github.com/mona)!", text("Thanks @mona!"))
        assertEquals("cc [@github/docs](https://github.com/orgs/github/teams/docs)", text("cc @github/docs"))
    }

    @Test fun emailsCodeAndLinksAreLeftAlone() {
        assertEquals("mail me@example.com", text("mail me@example.com"))
        assertEquals("run `npm i @scope/pkg` now", text("run `npm i @scope/pkg` now"))
        assertEquals("[@mona](https://example.com)", text("[@mona](https://example.com)"))
        assertEquals("see https://github.com/o/r/issues/1#issuecomment-2", text("see https://github.com/o/r/issues/1#issuecomment-2"))
        val fenced = "```\n@mona #12 :tada:\n```"
        assertEquals(MdBlock.Code("", "@mona #12 :tada:"), RichMarkdown.parse(fenced, repo).single())
    }

    @Test fun issueReferences() {
        assertEquals("Fixes [#12](https://github.com/octo/repo/issues/12).", text("Fixes #12."))
        assertEquals("Fixes [GH-12](https://github.com/octo/repo/issues/12)", text("Fixes GH-12"))
        assertEquals("Fixes #12.", text("Fixes #12.", MdOptions()))
        assertEquals("See [other/lib#3](https://github.com/other/lib/issues/3)", text("See other/lib#3", MdOptions()))
        assertEquals("# Heading", text("# Heading"))
        assertEquals("&#123; stays", text("&#123; stays"))
    }

    @Test fun smartTextCanBeTurnedOff() {
        assertEquals("@mona #1 :tada:", text("@mona #1 :tada:", repo.copy(smart = false)))
    }

    @Test fun alerts() {
        val blocks = RichMarkdown.parse("Before\n\n> [!WARNING]\n> Careful with **this**.\n> Second line\n\nAfter")
        assertEquals(3, blocks.size)
        val alert = blocks[1] as MdBlock.Alert
        assertEquals(AlertKind.WARNING, alert.kind)
        assertEquals("Careful with **this**.\nSecond line", (alert.blocks.single() as MdBlock.Text).markdown)
        assertEquals(AlertKind.NOTE, (RichMarkdown.parse("> [!note]\n> x").single() as MdBlock.Alert).kind)
        // plain quote, not an alert
        assertTrue(RichMarkdown.parse("> just a quote").single() is MdBlock.Text)
    }

    @Test fun detailsAreCollapsible() {
        val blocks = RichMarkdown.parse("<details>\n<summary><b>Logs</b></summary>\n\n```\nerror\n```\n</details>\n\nEnd")
        val details = blocks[0] as MdBlock.Details
        assertEquals("**Logs**", details.summary)
        assertFalse(details.open)
        assertEquals(MdBlock.Code("", "error"), details.blocks.single())
        assertEquals("End", (blocks[1] as MdBlock.Text).markdown)
        assertTrue((RichMarkdown.parse("<details open><summary>S</summary>\nx\n</details>")[0] as MdBlock.Details).open)
    }

    @Test fun nestedDetails() {
        val outer = RichMarkdown.parse("<details><summary>A</summary>\n<details><summary>B</summary>\ninner\n</details>\n</details>").single() as MdBlock.Details
        assertEquals("A", outer.summary)
        assertEquals("B", (outer.blocks.single() as MdBlock.Details).summary)
    }

    @Test fun mermaidAndMathBlocks() {
        val blocks = RichMarkdown.parse("```mermaid\ngraph TD\nA-->B\n```\n\n```math\nx^2\n```\n\n$$\n\\frac{a}{b}\n$$\n\n\$\$E=mc^2\$\$")
        assertEquals(MdBlock.Mermaid("graph TD\nA-->B"), blocks[0])
        assertEquals(MdBlock.Math("x^2"), blocks[1])
        assertEquals(MdBlock.Math("\\frac{a}{b}"), blocks[2])
        assertEquals(MdBlock.Math("E=mc^2"), blocks[3])
        val off = RichMarkdown.parse("```mermaid\ngraph TD\n```", MdOptions(mermaid = false)).single()
        assertEquals(MdBlock.Code("mermaid", "graph TD"), off)
    }

    @Test fun inlineMath() {
        assertEquals("Area A = πr², done", text("Area \$A = \\pi r^2\$, done"))
        assertEquals("costs \$5 and \$10", text("costs \$5 and \$10"))
        assertEquals("x² code-safe", text("\$`x^2`\$ code-safe"))
        assertEquals("√(x+1)", MathText.toUnicode("\\sqrt{x+1}"))
        assertEquals("(a+b)/2", MathText.toUnicode("\\frac{a+b}{2}"))
        assertEquals("xᵢ ≤ ∑ yⁿ", MathText.toUnicode("x_i \\leq \\sum y^n"))
        assertEquals("ℝ", MathText.toUnicode("\\mathbb{R}"))
        assertEquals("e^(iπ)", MathText.toUnicode("e^{i\\pi}"))
    }

    @Test fun footnotes() {
        val blocks = RichMarkdown.parse("Claim[^1] and more[^note].\n\n[^1]: First source.\n[^note]: Second.")
        assertEquals("Claim¹ and more².", (blocks[0] as MdBlock.Text).markdown)
        assertEquals(MdBlock.Footnotes(listOf("1" to "First source.", "note" to "Second.")), blocks[1])
    }

    @Test fun picturesFollowTheTheme() {
        val picture = """
            <picture>
              <source media="(prefers-color-scheme: dark)" srcset="https://x.test/dark.png">
              <source media="(prefers-color-scheme: light)" srcset="https://x.test/light.png">
              <img alt="Logo" src="https://x.test/fallback.png">
            </picture>
        """.trimIndent()
        fun src(dark: Boolean) = RichMarkdown.parse(picture, MdOptions(dark = dark)).filterIsInstance<MdBlock.Images>().single().items.single()
        assertEquals("https://x.test/dark.png", src(true).src)
        assertEquals("https://x.test/light.png", src(false).src)
        assertEquals("Logo", src(true).alt)
    }

    @Test fun themeOnlyImages() {
        val md = "![a](https://x.test/d.png#gh-dark-mode-only)![b](https://x.test/l.png#gh-light-mode-only)"
        assertEquals("![a](https://x.test/d.png)", text(md, MdOptions(dark = true)))
        assertEquals("![b](https://x.test/l.png)", text(md, MdOptions(dark = false)))
    }

    @Test fun readmeHtml() {
        val html = "<p align=\"center\"><img src=\"https://x.test/a.png\" alt=\"A\" width=\"100\"></p>\n<a href=\"https://x.test\">Site</a><br>\n<!-- hidden -->"
        assertEquals("![A](https://x.test/a.png)\n[Site](https://x.test)  ", RichMarkdown.html(html, false).trimEnd('\n'))
    }

    @Test fun referenceLinksSurviveSplitting() {
        val blocks = RichMarkdown.parse("See [docs][d].\n\n```mermaid\ngraph TD\nA-->B\n```\n\nAgain [docs][d].\n\n[d]: https://x.test")
        val texts = blocks.filterIsInstance<MdBlock.Text>()
        assertTrue(texts.all { it.markdown.contains("[d]: https://x.test") })
    }

    @Test fun relativeReadmeLinks() {
        val out = RichMarkdown.absolute("![x](img/a.png) [doc](./docs/a.md) [abs](https://x.test) [top](#top)", "mona/mona")
        assertEquals(
            "![x](https://raw.githubusercontent.com/mona/mona/HEAD/img/a.png) [doc](https://github.com/mona/mona/blob/HEAD/docs/a.md) [abs](https://x.test) [top](#top)",
            out,
        )
    }

    @Test fun plainTextTakesTheFastPath() {
        assertTrue(RichMarkdown.isPlain("Looks good to me"))
        assertFalse(RichMarkdown.isPlain("cc @mona"))
    }

    @Test fun badgeLineBecomesTappableImageRow() {
        val line = "[![CI](https://img.shields.io/ci.svg)](https://github.com/o/r/actions) [![License: GPL](https://img.shields.io/l.svg \"GPL\")](<https://github.com/o/r/blob/main/LICENSE>) ![plain](https://x.org/p.png)"
        val row = RichMarkdown.imageLine(line)!!
        assertEquals(3, row.items.size)
        assertEquals("https://github.com/o/r/actions", row.items[0].link)
        assertEquals("https://img.shields.io/l.svg", row.items[1].src)
        assertEquals("https://github.com/o/r/blob/main/LICENSE", row.items[1].link)
        assertEquals(null, row.items[2].link)
        val blocks = RichMarkdown.parse("# Title\n\n$line\n\nText", MdOptions())
        assertTrue(blocks.any { it is MdBlock.Images })
    }

    @Test fun imageInsideProseStaysTextButKeepsItsLink() {
        assertEquals(null, RichMarkdown.imageLine("See [![x](https://a/b.png)](https://c/d) here"))
        assertEquals(mapOf("https://a/b.png" to "https://c/d"), RichMarkdown.imageLinks("See [![x](https://a/b.png)](https://c/d) here"))
    }

    @Test fun htmlListsQuotesAndCode() {
        val all = RichMarkdown.parse("<ul><li>one</li><li>two</li></ul>\n\n<ol><li>a</li><li>b</li></ol>", repo).filterIsInstance<MdBlock.Text>().joinToString("\n") { it.markdown }
        assertTrue(all, "- one" in all && "- two" in all && "1. a" in all && "2. b" in all)
        assertTrue(text("<blockquote>wise words</blockquote>").contains("> wise words"))
        assertTrue(text("press <code>ctrl</code> and <s>old</s>").let { "`ctrl`" in it && "~~old~~" in it })
        assertEquals(MdBlock.Code("", "x < y"), RichMarkdown.parse("<pre>x &lt; y</pre>", repo).single())
    }

    @Test fun readmeRewriteKeepsHtmlForTheRenderer() {
        val out = io.github.professorengineergit.tentako.features.repos.ReadmeLinks.rewrite(
            "<details><summary>More</summary>\n\nhidden\n\n</details>\n\n<img src=\"logo.png\" width=\"100px;\">", "o/r", "main", "", true,
        )
        assertTrue(out, "<details>" in out && "<summary>More</summary>" in out)
        assertTrue(out, "src=\"https://raw.githubusercontent.com/o/r/main/logo.png\"" in out && "width=\"100px;\"" in out)
        val blocks = RichMarkdown.parse(out, repo)
        assertTrue(blocks.toString(), blocks.any { it is MdBlock.Details })
        val image = blocks.filterIsInstance<MdBlock.Images>().single().items.single()
        assertEquals(100, image.width)
    }

    @Test fun tablesBecomeBlocks() {
        val t = RichMarkdown.parse("| Name | Notes |\n| :-- | --: |\n| a \\| b | `x|y` |\n| c |", repo).single() as MdBlock.Table
        assertEquals(listOf("Name", "Notes"), t.header)
        assertEquals(listOf('l', 'r'), t.align)
        assertEquals(listOf("a | b", "`x|y`"), t.rows[0])
        assertEquals(listOf("c", ""), t.rows[1])
    }
}
