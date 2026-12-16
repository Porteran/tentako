package io.github.professorengineergit.tentako.features.issues

import androidx.annotation.StringRes
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.Drafts
import io.github.professorengineergit.tentako.ui.Snack
import io.github.professorengineergit.tentako.ui.Snacks
import java.net.URLEncoder

/** Small actions shared by menus and screens. */
object IssueActions {
    /** Text as a Markdown quote, the way GitHub's "Quote reply" writes it. */
    fun quoted(text: String): String = text.trim().lines().joinToString("\n") { if (it.isEmpty()) ">" else "> $it" } + "\n\n"

    /**
     * Adds text to the thread's comment draft. The comment box belongs to the issue screen, so
     * the text waits there as a draft, and a message says so.
     */
    fun addToDraft(repository: String, number: Int, text: String, @StringRes message: Int) {
        val key = Drafts.comment(repository, number)
        val draft = AppGraph.drafts.get(key)
        val joined = when {
            draft.isBlank() -> text
            draft.endsWith("\n\n") -> draft + text
            draft.endsWith("\n") -> draft + "\n" + text
            else -> draft + "\n\n" + text
        }
        AppGraph.drafts.put(key, joined)
        Snacks.show(Snack(message))
    }

    fun quote(repository: String, number: Int, body: String) =
        addToDraft(repository, number, quoted(body), R.string.issues_snack_quoted)

    /** GitHub's page to report content; reporting has no API. */
    fun reportUrl(contentUrl: String, author: String): String =
        "https://github.com/contact/report-content?content_url=" + URLEncoder.encode(contentUrl, "UTF-8") +
            "&report=" + URLEncoder.encode("$author (user)", "UTF-8")

    fun commentUrl(threadUrl: String, commentId: Long) = "$threadUrl#issuecomment-$commentId"
}
