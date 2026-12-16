package io.github.professorengineergit.tentako.features.issues

import android.content.Context
import androidx.annotation.StringRes
import androidx.core.content.edit
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.data.AppGraph
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/** What an issue list shows when opened without a query. */
enum class DefaultList(@StringRes val label: Int, val filter: IssueFilter) {
    OPEN(R.string.issues_default_open, IssueFilter()),
    ASSIGNED(R.string.issues_filter_assigned, IssueFilter(assignedToMe = true)),
    CREATED(R.string.issues_filter_created, IssueFilter(createdByMe = true)),
    MENTIONED(R.string.issues_filter_mentioned, IssueFilter(mentionsMe = true)),
    ALL(R.string.issues_default_all, IssueFilter(state = StateFilter.ALL)),
}

/** What a swipe does in the triage list. */
enum class TriageSwipe(@StringRes val label: Int) {
    ASSIGN_ME(R.string.issues_swipe_assign_me),
    CLOSE_NOT_PLANNED(R.string.issues_close_not_planned),
    LABEL(R.string.issues_swipe_label),
    NONE(R.string.issues_swipe_none),
}

data class IssuesPrefs(
    val defaultList: DefaultList = DefaultList.OPEN,
    val triageUnlabeled: Boolean = true,
    val triageUnassigned: Boolean = true,
    /** A label that marks issues waiting for triage, e.g. "needs triage". Empty: use "no label". */
    val triageLabel: String = "",
    val swipeRight: TriageSwipe = TriageSwipe.ASSIGN_ME,
    val swipeLeft: TriageSwipe = TriageSwipe.CLOSE_NOT_PLANNED,
    /** The last few events in the issue screen, below the details. */
    val recentEvents: Boolean = true,
    /** Mentions and subscriptions in the timeline. */
    val minorEvents: Boolean = false,
    val snippets: List<Snippet> = emptyList(),
    /** Repositories whose issues were opened lately, newest first. */
    val recent: List<String> = emptyList(),
)

/** The issue area's own settings, kept apart from the app-wide ones. */
object IssuesSettings {
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs by lazy { AppGraph.context.getSharedPreferences("issues", Context.MODE_PRIVATE) }
    private val current by lazy { MutableStateFlow(read()) }
    val state: StateFlow<IssuesPrefs> get() = current.asStateFlow()
    val value: IssuesPrefs get() = current.value

    fun update(change: (IssuesPrefs) -> IssuesPrefs) {
        val next = change(current.value)
        current.value = next
        write(next)
    }

    fun remember(repository: String) = update { it.copy(recent = (listOf(repository) + it.recent.filter { r -> r != repository }).take(8)) }

    private inline fun <reified E : Enum<E>> enum(key: String, default: E): E =
        prefs.getString(key, null)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

    private fun read(): IssuesPrefs {
        val d = IssuesPrefs()
        return IssuesPrefs(
            defaultList = enum("defaultList", d.defaultList),
            triageUnlabeled = prefs.getBoolean("triageUnlabeled", d.triageUnlabeled),
            triageUnassigned = prefs.getBoolean("triageUnassigned", d.triageUnassigned),
            triageLabel = prefs.getString("triageLabel", d.triageLabel).orEmpty(),
            swipeRight = enum("swipeRight", d.swipeRight),
            swipeLeft = enum("swipeLeft", d.swipeLeft),
            recentEvents = prefs.getBoolean("recentEvents", d.recentEvents),
            minorEvents = prefs.getBoolean("minorEvents", d.minorEvents),
            snippets = prefs.getString("snippets", null)?.let { runCatching { json.decodeFromString<List<Snippet>>(it) }.getOrNull() } ?: d.snippets,
            recent = prefs.getString("recent", null)?.split('\n')?.filter { it.isNotBlank() } ?: d.recent,
        )
    }

    private fun write(s: IssuesPrefs) = prefs.edit {
        putString("defaultList", s.defaultList.name)
        putBoolean("triageUnlabeled", s.triageUnlabeled)
        putBoolean("triageUnassigned", s.triageUnassigned)
        putString("triageLabel", s.triageLabel)
        putString("swipeRight", s.swipeRight.name)
        putString("swipeLeft", s.swipeLeft.name)
        putBoolean("recentEvents", s.recentEvents)
        putBoolean("minorEvents", s.minorEvents)
        putString("snippets", json.encodeToString(s.snippets))
        putString("recent", s.recent.joinToString("\n"))
    }
}
