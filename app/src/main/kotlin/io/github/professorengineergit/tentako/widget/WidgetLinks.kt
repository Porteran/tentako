package io.github.professorengineergit.tentako.widget

import io.github.professorengineergit.tentako.core.GitHubLinks
import java.net.URLEncoder
import java.time.LocalDate

/**
 * Where a tap goes. A [Url] is a github.com link the app routes to a native screen (or the web);
 * a [Section] is a place in the app that has no link of its own, passed as an extra.
 */
sealed interface WidgetTarget {
    data class Url(val url: String) : WidgetTarget
    data class Section(val name: String) : WidgetTarget

    companion object {
        val Inbox = Section(WidgetLinks.INBOX)
        val App = Section(WidgetLinks.HOME)
    }
}

/** Pure link building for widgets. */
object WidgetLinks {
    /** The intent extra MainActivity reads to open a section: inbox, work, search, explore, you. */
    const val EXTRA_SECTION = "io.github.professorengineergit.tentako.extra.SECTION"
    const val INBOX = "inbox"
    const val WORK = "work"
    const val SEARCH = "search"
    const val EXPLORE = "explore"
    const val YOU = "you"
    const val HOME = "home"

    fun profile(login: String): WidgetTarget = if (GitHubLinks.isLogin(login)) WidgetTarget.Url("https://github.com/$login") else WidgetTarget.App

    /** The profile showing contributions of one stretch of time, like a click on GitHub's graph. */
    fun contributions(login: String, from: LocalDate, to: LocalDate): WidgetTarget =
        if (GitHubLinks.isLogin(login)) WidgetTarget.Url("https://github.com/$login?tab=overview&from=$from&to=$to")
        else WidgetTarget.App

    fun actions(repository: String): WidgetTarget =
        if (GitHubLinks.isRepository(repository)) WidgetTarget.Url("https://github.com/$repository/actions") else WidgetTarget.App

    /** The search a list widget shows, as GitHub's own search page (which the app routes natively). */
    fun search(type: SearchType, query: String): WidgetTarget {
        if (query.isBlank()) return WidgetTarget.Section(SEARCH)
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val kind = if (type == SearchType.REPOSITORIES) "repositories" else "issues"
        return WidgetTarget.Url("https://github.com/search?q=$q&type=$kind")
    }

    fun pulls(scope: PullsScope): WidgetTarget = search(SearchType.ISSUES, WidgetApi.pullsQuery(scope))

    fun quick(action: QuickAction, issueRepo: String, login: String?): WidgetTarget = when (action) {
        QuickAction.NEW_ISSUE ->
            if (GitHubLinks.isRepository(issueRepo)) WidgetTarget.Url("https://github.com/$issueRepo/issues/new")
            else WidgetTarget.Section(WORK)
        QuickAction.NEW_REPO -> WidgetTarget.Url("https://github.com/new")
        QuickAction.SEARCH -> WidgetTarget.Section(SEARCH)
        QuickAction.INBOX -> WidgetTarget.Inbox
        QuickAction.PULLS -> WidgetTarget.Section(WORK)
        QuickAction.EXPLORE -> WidgetTarget.Section(EXPLORE)
        QuickAction.PROFILE -> login?.let(::profile) ?: WidgetTarget.Section(YOU)
        QuickAction.REFRESH -> WidgetTarget.App
    }
}
