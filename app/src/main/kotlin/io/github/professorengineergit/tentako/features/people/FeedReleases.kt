package io.github.professorengineergit.tentako.features.people

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.background.ReleaseRules
import io.github.professorengineergit.tentako.background.WatchedRelease
import io.github.professorengineergit.tentako.core.GitHubApi
import io.github.professorengineergit.tentako.core.Staleness
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.features.repos.Badge
import io.github.professorengineergit.tentako.features.repos.PrereleaseColor
import io.github.professorengineergit.tentako.ui.MainViewModel
import io.github.professorengineergit.tentako.ui.Problem
import io.github.professorengineergit.tentako.ui.problem
import io.github.professorengineergit.tentako.ui.timeText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** new versions of everything we starred, newest first */
class StarReleases : ViewModel() {
    data class State(
        val releases: List<WatchedRelease> = emptyList(),
        /** node id to the start of its notes, "" when it has none */
        val notes: Map<String, String> = emptyMap(),
        val loading: Boolean = false,
        val problem: Problem? = null,
        val fetchedAt: Long? = null,
        val stale: Staleness? = null,
    )

    private val current = MutableStateFlow(State())
    val state: StateFlow<State> = current.asStateFlow()
    private var job: Job? = null
    private val asked = mutableSetOf<String>()

    /** one request per 100 stars, so without [refresh] only once in a while */
    fun load(refresh: Boolean) {
        val s = current.value
        if (!refresh && (s.loading || (s.problem == null && System.currentTimeMillis() - (s.fetchedAt ?: 0) < AGAIN_MS))) return
        job?.cancel()
        current.update { it.copy(loading = true, problem = null) }
        job = viewModelScope.launch {
            try {
                if (PeopleApi.demo) {
                    current.value = State(newestFirst(PeopleDemo.releases()), PeopleDemo.releaseNotes(), fetchedAt = System.currentTimeMillis())
                    return@launch
                }
                val found = mutableListOf<WatchedRelease>()
                val first = current.value.fetchedAt == null
                var after: String? = null
                var at = 0L
                var stale: Staleness? = null
                for (page in 1..PAGES) {
                    val variables = buildJsonObject { put("after", after); put("depth", DEPTH) }
                    val answer = AppGraph.api.query(ReleaseRules.STARRED, variables, key = "feed:releases:${after.orEmpty()}", partial = true)
                    if (page == 1) at = answer.fetchedAt
                    stale = stale ?: answer.stale
                    val part = ReleaseRules.parsePage(answer.value)
                    found += part.releases
                    after = part.next
                    // the first time what is there shows at once, later the list only changes when it is whole
                    if (first && after != null) current.update { it.copy(releases = newestFirst(found)) }
                    if (after == null) break
                }
                current.update { it.copy(releases = newestFirst(found), loading = false, fetchedAt = at, stale = stale) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                current.update { it.copy(loading = false, problem = e.problem(AppGraph.context)) }
            }
        }
    }

    /** the notes of what is on screen. They can be long, so never those of all */
    fun notes(of: List<WatchedRelease>) {
        val ids = of.map { it.node }.filter { it.isNotEmpty() && it !in asked && it !in current.value.notes }
        if (ids.isEmpty() || PeopleApi.demo) return
        asked += ids
        viewModelScope.launch {
            try {
                val variables = buildJsonObject { put("ids", buildJsonArray { ids.forEach { add(JsonPrimitive(it)) } }) }
                val answer = AppGraph.api.query(NOTES, variables, key = "feed:notes:${ids.joinToString(",").hashCode()}", partial = true)
                val found = parseNotes(answer.value)
                current.update { it.copy(notes = it.notes + found) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                asked -= ids.toSet()
            }
        }
    }

    companion object {
        private const val AGAIN_MS = 15 * 60_000L
        private const val PAGES = 20
        private const val DEPTH = 10
        private const val MOST = 1000
        private const val NOTES = "query(\$ids: [ID!]!) { nodes(ids: \$ids) { ... on Release { id shortDescriptionHTML(limit: 400) } } }"

        @Serializable private data class Answer(val data: Data? = null)
        @Serializable private data class Data(val nodes: List<Node?> = emptyList())
        @Serializable private data class Node(val id: String = "", val shortDescriptionHTML: String? = null)

        fun newestFirst(found: List<WatchedRelease>): List<WatchedRelease> = found.distinctBy { it.id }.sortedByDescending { it.publishedAt }.take(MOST)

        fun parseNotes(body: String): Map<String, String> =
            GitHubApi.decoder.decodeFromString<Answer>(body).data?.nodes.orEmpty().filterNotNull().filter { it.id.isNotEmpty() }.associate { it.id to plainNotes(it.shortDescriptionHTML.orEmpty()) }

        private val HEADING = Regex("<h[1-6][^>]*>.*?</h[1-6]>", RegexOption.DOT_MATCHES_ALL)

        /** without headings, "What's changed" says nothing */
        fun plainNotes(html: String): String =
            HtmlCompat.fromHtml(html.replace(HEADING, " "), HtmlCompat.FROM_HTML_MODE_COMPACT).toString().replace('\uFFFC', ' ').replace(Regex("\\s+"), " ").trim()
    }
}

/** the name, and the version where the name leaves it out */
internal fun releaseTitle(release: WatchedRelease): String = when {
    release.name.isBlank() -> release.tag
    release.tag.removePrefix("v") in release.name -> release.name
    else -> "${release.name} · ${release.tag}"
}

@Composable
internal fun ReleaseRow(release: WatchedRelease, notes: String?, main: MainViewModel) {
    val colors = MaterialTheme.colorScheme
    val owner = release.repo.substringBefore('/')
    Row(Modifier.fillMaxWidth().clickable { main.openLink(release.url) }.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Avatar(owner, null, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(release.repo, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    releaseTitle(release), Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (release.pre) Badge(stringResource(R.string.repos_prerelease), PrereleaseColor)
            }
            if (!notes.isNullOrEmpty()) Surface(color = colors.surfaceContainerHigh, shape = RoundedCornerShape(10.dp)) {
                Text(
                    notes, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(timeText(release.publishedAt), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}
