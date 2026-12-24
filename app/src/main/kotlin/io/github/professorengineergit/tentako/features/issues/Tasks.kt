package io.github.professorengineergit.tentako.features.issues

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.core.Thread
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.features.repos.LoadModel
import io.github.professorengineergit.tentako.ui.TentakoLoader
import io.github.professorengineergit.tentako.ui.Ticks

/** `- [ ] text`. [at] is the place of the mark between the brackets */
internal data class TaskItem(val text: String, val done: Boolean, val at: Int)

internal object TaskList {
    private val line = Regex("^\\s*(?:>\\s?)*(?:[-*+]|\\d{1,9}[.)])\\s+\\[([ xX])]\\s+(.+?)\\s*$")
    private val fence = Regex("^\\s*(```|~~~)")

    fun of(body: String): List<TaskItem> {
        var at = 0
        var code: String? = null
        var hidden = false
        return buildList {
            for (row in body.split('\n')) {
                if (hidden) hidden = "-->" !in row
                else {
                    val mark = fence.find(row)?.groupValues?.get(1)
                    if (mark != null) code = if (code == null) mark else code.takeIf { it != mark }
                    else if (code == null) {
                        line.find(row)?.let { found ->
                            val text = plain(found.groupValues[2])
                            if (text.isNotEmpty()) add(TaskItem(text, found.groupValues[1] != " ", at + found.groups[1]!!.range.first))
                        }
                        // the rest of a remark over several lines, templates have tasks in them
                        hidden = "<!--" in withoutRemarks(row)
                    }
                }
                at += row.length + 1
            }
        }
    }

    /** [done] are places of ticked tasks, everything else stays letter by letter */
    fun ticked(body: String, done: Set<Int>): String {
        val out = StringBuilder(body)
        of(body).forEach { if (it.done != it.at in done) out[it.at] = if (it.at in done) 'x' else ' ' }
        return out.toString()
    }

    /** [shown] with the ticks of [now], if that is all that differs from [before]. Keeps the picture addresses of [shown] */
    fun follow(shown: String, before: String, now: String): String {
        val done = of(now)
        val boxes = of(shown)
        if (boxes.size != done.size || ticked(before, done.filter { it.done }.map { it.at }.toSet()) != now) return now
        return ticked(shown, boxes.filterIndexed { i, _ -> done[i].done }.map { it.at }.toSet())
    }

    /** the same task in a text that may have changed since, null if it is gone, not clear or ticked the other way by now */
    fun find(body: String, task: TaskItem, index: Int): TaskItem? {
        val all = of(body)
        val same = all.getOrNull(index)?.takeIf { it.text == task.text } ?: all.singleOrNull { it.text == task.text }
        return same?.takeIf { it.done == task.done }
    }

    fun toggled(body: String, task: TaskItem): String = StringBuilder(body).also { it[task.at] = if (task.done) ' ' else 'x' }.toString()

    /** one that is not closed stays */
    private fun withoutRemarks(text: String): String {
        if ("<!--" !in text) return text
        val out = StringBuilder()
        var at = 0
        while (true) {
            val from = text.indexOf("<!--", at)
            val to = if (from < 0) -1 else text.indexOf("-->", from + 4)
            if (to < 0) return out.append(text, at, text.length).toString()
            out.append(text, at, from)
            at = to + 3
        }
    }

    /** without the most common marks, for one line in a list */
    private fun plain(text: String) = withoutRemarks(text).trim().replace(Regex("!?\\[([^]]*)]\\([^)]*\\)"), "$1").replace(Regex("\\*\\*|__|`|~~"), "")
}

/** the boxes of a description, or of the comment [commentId], for whoever may edit it. null for everybody else */
@Composable
internal fun rememberTicks(repository: String, number: Int, commentId: Long?, author: String, written: String): Ticks? {
    val tasks = remember(written) { TaskList.of(written) }
    if (tasks.isEmpty() || commentId == 0L || AppGraph.session.guest) return null
    LaunchedEffect(Unit) { IssuesStore.loadViewer() }
    val me by IssuesStore.viewer.collectAsState()
    val meta by remember(repository, number) { IssuesStore.meta(repository, number) }.collectAsState(IssuesStore.MetaState())
    if (author != me && !(meta.loaded?.value?.permission ?: IssuesStore.knownPermission(repository)).canWrite) return null
    val busy by IssuesStore.ticking.collectAsState()
    return remember(tasks, busy, repository, number, commentId) {
        Ticks(tasks, busy.filter { it.repository == repository && it.number == number && it.commentId == commentId }.map { it.index }.toSet()) { index ->
            IssuesStore.tick(IssuesStore.Tick(repository, number, commentId, index), tasks[index], written)
        }
    }
}

/** how far the task list in the description is. Whoever may edit it gets to the tasks with a tap */
@Composable
internal fun TaskProgress(thread: Thread) {
    val tasks = remember(thread.body) { TaskList.of(thread.body) }
    if (tasks.isEmpty()) return
    val me by IssuesStore.viewer.collectAsState()
    val meta by remember(thread.repository, thread.number) { IssuesStore.meta(thread.repository, thread.number) }.collectAsState(IssuesStore.MetaState())
    val edit = (me != null && thread.author == me) || (meta.loaded?.value?.permission ?: IssuesStore.knownPermission(thread.repository)).canWrite
    var open by rememberSaveable { mutableStateOf(false) }
    val done = tasks.count { it.done }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).then(if (edit) Modifier.clickable(role = Role.Button) { open = true } else Modifier).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(IssueIcons.Tasks, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(pluralStringResource(R.plurals.issues_tasks_done, tasks.size, done, tasks.size), Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(progress = { done / tasks.size.toFloat() }, modifier = Modifier.weight(1f).height(6.dp))
        if (edit) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.padding(start = 8.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) TaskSheet(thread) { open = false }
}

/** ticks go out together with Save. It works on the text GitHub has now, not on the one shown */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskSheet(thread: Thread, onDismiss: () -> Unit) {
    val model = viewModel(key = "issues:tasks:${thread.repository}#${thread.number}") {
        LoadModel(autoLoad = false) { refresh -> IssuesStore.raw(thread.repository, thread.number, refresh) }
    }
    LaunchedEffect(Unit) { if (model.state.value.loaded == null) model.load(true) }
    val state by model.state.collectAsStateWithLifecycle()
    val body = state.loaded?.value?.body
    val tasks = remember(body) { body?.let(TaskList::of) }
    var done by rememberSaveable(body, stateSaver = listSaver<Set<Int>, Int>({ it.toList() }, { it.toSet() })) { mutableStateOf(tasks.orEmpty().filter { it.done }.map { it.at }.toSet()) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.issues_tasks), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Button(enabled = body != null && TaskList.ticked(body, done) != body, onClick = {
                IssuesStore.change(Change.EditThread(thread.repository, thread.number, null, TaskList.ticked(body!!, done)), R.string.issues_snack_edit_saved)
                onDismiss()
            }) { Text(stringResource(R.string.issues_save)) }
        }
        val problem = state.problem
        when {
            tasks == null && problem != null -> Column(Modifier.padding(20.dp)) {
                Text(problem.message(), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { model.load(true) }) { Text(stringResource(R.string.retry)) }
            }
            tasks == null -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { TentakoLoader() }
            else -> LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(tasks, key = { it.at }) { task ->
                    val on = task.at in done
                    Row(
                        Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { done = if (on) done - task.at else done + task.at }
                            .heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(on, onCheckedChange = null)
                        Text(task.text, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}
