package io.github.professorengineergit.tentako.core

/** Image handling for Markdown from GitHub. */
object Images {
    private val imgTag = Regex("<img\\s[^>]*>", RegexOption.IGNORE_CASE)

    /**
     * Swaps image addresses in [markdown] for the ones in GitHub's rendered [html]. Those go
     * through GitHub's image proxy, so the image's host does not learn who reads the text.
     */
    fun proxied(markdown: String, html: String?): String {
        if (html.isNullOrEmpty()) return markdown
        var out = markdown
        imgTag.findAll(html).forEach { tag ->
            val src = attribute(tag.value, "src")
            val original = attribute(tag.value, "data-canonical-src")
            if (src != null && original != null && src != original && src.startsWith("https://")) {
                out = out.replace(original, src)
            }
        }
        return out
    }

    private val markdownImage = Regex("!\\[([^\\]]*)]\\(([^)\\s]+)[^)]*\\)")

    /** Replaces images by plain links, for "do not load images". */
    fun asLinks(markdown: String): String =
        markdownImage.replace(markdown) { "[\uD83D\uDDBC ${it.groupValues[1].ifBlank { "image" }}](${it.groupValues[2]})" }
            .replace(imgTag) { tag ->
                val src = attribute(tag.value, "src") ?: return@replace ""
                "[\uD83D\uDDBC ${attribute(tag.value, "alt")?.ifBlank { null } ?: "image"}]($src)"
            }

    private fun attribute(tag: String, name: String): String? =
        Regex("\\s$name=\"([^\"]*)\"", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1)
            ?.replace("&amp;", "&")?.replace("&quot;", "\"")
}
