package io.github.professorengineergit.tentako.features.issues

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.core.GitHubApi
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.Outbox
import io.github.professorengineergit.tentako.features.people.OwnMutation
import io.github.professorengineergit.tentako.ui.Snack
import io.github.professorengineergit.tentako.ui.Snacks
import io.github.professorengineergit.tentako.ui.Ticks
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/** Boxes in discussions, reviews and their comments. All of them are edited by node id, see [IssuesStore.tick] for the rest */
internal object TextTicks {
    data class Box(val node: String, val index: Int)

    /** what a text says after our ticks, for as long as the loaded one is still one from [before] */
    data class Edit(val before: Set<String>, val after: String) {
        fun over(loaded: String) = if (loaded in before) after else loaded
    }

    private val tapped = MutableStateFlow<Set<Box>>(emptySet())
    val ticking: StateFlow<Set<Box>> = tapped.asStateFlow()
    private val edited = MutableStateFlow<Map<String, Edit>>(emptyMap())
    val edits: StateFlow<Map<String, Edit>> = edited.asStateFlow()
    private val one = Mutex()

    /** [send] gets the new text, and the title of an edit of ours that it takes the place of */
    fun tap(box: Box, task: TaskItem, shown: String, send: (body: String, title: String?) -> Unit) {
        if (box in tapped.getAndUpdate { it + box }) return
        AppGraph.scope.launch {
            try {
                one.withLock { tick(box, task, shown, send) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Snacks.show(Snack(R.string.issues_snack_tick_failed))
            } finally {
                tapped.update { it - box }
            }
        }
    }

    private suspend fun tick(box: Box, task: TaskItem, shown: String, send: (String, String?) -> Unit) {
        val demo = AppGraph.session.demo
        val mine = AppGraph.outbox.state.value.filter { it.error == null }.mapNotNull { item -> editOf(item.body, box.node)?.let { item to it } }
        val now = if (demo) shown else mine.lastOrNull()?.second?.get("body") ?: load(box.node) ?: return Snacks.show(Snack(R.string.issues_snack_tick_failed))
        val found = TaskList.find(now, task, box.index) ?: return Snacks.show(Snack(R.string.issues_snack_tick_changed))
        val body = TaskList.toggled(now, found)
        // still in their undo time they would go out after this one and take the tick back
        val title = mine.filter { AppGraph.outbox.cancel(it.first.id) != null }.mapNotNull { it.second["title"] }.lastOrNull()
        edited.update { it + (box.node to Edit(it[box.node]?.before.orEmpty() + shown + now, body)) }
        send(body, title)
        if (!demo) AppGraph.scope.launch { forgetIfRefused(box.node) }
    }

    private suspend fun forgetIfRefused(node: String) {
        fun List<Outbox.Pending>.ours() = filter { editOf(it.body, node) != null }
        val done = AppGraph.outbox.state.first { items -> items.ours().none { it.error == null } }
        if (done.ours().isNotEmpty()) forget(node)
    }

    fun forget(node: String) = edited.update { it - node }

    /** an edit of this very text, not a comment below it */
    fun editOf(body: String?, node: String): OwnMutation? = OwnMutation.of(body)?.takeIf { m ->
        IDS.any { m[it] == node } && m["body"] != null && UPDATE.containsMatchIn(m.query)
    }

    private suspend fun load(node: String): String? = parse(AppGraph.api.query(QUERY, buildJsonObject { put("id", node) }, null).value)

    /** null if it is gone or not ours to change */
    fun parse(answer: String): String? {
        val data = (GitHubApi.decoder.parseToJsonElement(answer) as? JsonObject)?.get("data") as? JsonObject
        val text = data?.get("node") as? JsonObject ?: return null
        if ((text["viewerCanUpdate"] as? JsonPrimitive)?.booleanOrNull != true) return null
        return (text["body"] as? JsonPrimitive)?.contentOrNull
    }

    private val IDS = listOf("discussionId", "commentId", "pullRequestReviewId", "pullRequestReviewCommentId")
    private val UPDATE = Regex("\\bupdate[A-Z]")
    private val QUERY = "query(\$id: ID!) { node(id: \$id) { " +
        listOf("Discussion", "DiscussionComment", "PullRequestReview", "PullRequestReviewComment").joinToString(" ") { "... on $it { body viewerCanUpdate }" } + " } }"
}

/** the loaded text with the ticks that GitHub has not shown us yet */
@Composable
internal fun tickedText(node: String, loaded: String): String {
    val edit = TextTicks.edits.collectAsState().value[node] ?: return loaded
    // GitHub knows it by now
    LaunchedEffect(node, loaded, edit) { if (loaded == edit.after && !AppGraph.session.demo) TextTicks.forget(node) }
    return edit.over(loaded)
}

/** null when [may] is false or there is nothing to tick */
@Composable
internal fun rememberTextTicks(node: String, shown: String, may: Boolean, send: (body: String, title: String?) -> Unit): Ticks? {
    val tasks = remember(shown) { TaskList.of(shown) }
    if (tasks.isEmpty() || !may || node.isEmpty() || AppGraph.session.guest) return null
    val busy by TextTicks.ticking.collectAsState()
    return remember(tasks, busy, node, send) {
        Ticks(tasks, busy.filter { it.node == node }.map { it.index }.toSet()) { index -> TextTicks.tap(TextTicks.Box(node, index), tasks[index], shown, send) }
    }
}

/** the author, and whoever can write to the repository */
@Composable
internal fun mayEdit(repository: String, number: Int, author: String): Boolean {
    LaunchedEffect(Unit) { IssuesStore.loadViewer() }
    val me by IssuesStore.viewer.collectAsState()
    val meta by remember(repository, number) { IssuesStore.meta(repository, number) }.collectAsState(IssuesStore.MetaState())
    return author == me || (meta.loaded?.value?.permission ?: IssuesStore.knownPermission(repository)).canWrite
}
