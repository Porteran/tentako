package io.github.professorengineergit.tentako.features.actions

import androidx.annotation.StringRes
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.Outbox
import io.github.professorengineergit.tentako.ui.Snack
import io.github.professorengineergit.tentako.ui.Snacks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** What kind of change an outbox entry of this feature is. Part of its tag, so keep the names. */
enum class Change(val key: String) {
    RERUN("rerun"), RERUN_FAILED("rerun-failed"), RERUN_JOB("rerun-job"), CANCEL("cancel"), FORCE_CANCEL("force-cancel"),
    APPROVE("approve"), DEPLOYMENTS("deployments"), DELETE_LOGS("delete-logs"), DELETE_RUN("delete-run"),
    ENABLE("enable"), DISABLE("disable"), DISPATCH("dispatch"),
}

/**
 * Changes on Actions, all through the outbox: they wait for the undo window, survive closing the
 * app and are not sent twice. Screens find their own pending changes by tag
 * (`actions:owner/repo:cancel:123`). In demo mode a change only marks local state.
 */
object ActionsWrites {
    private const val PREFIX = "actions:"

    fun tag(repo: String, change: Change, id: Long) = "$PREFIX$repo:${change.key}:$id"

    /** "cancel:123" for a tag of [repo], or null for anything else. */
    fun keyOf(repo: String, tag: String?): String? = tag?.takeIf { it.startsWith("$PREFIX$repo:") }?.removePrefix("$PREFIX$repo:")

    fun key(change: Change, id: Long) = "${change.key}:$id"

    fun send(
        repo: String,
        change: Change,
        id: Long,
        method: String,
        path: String,
        body: String? = null,
        idempotent: Boolean = true,
        @StringRes snack: Int,
        snackArgs: List<Any> = emptyList(),
    ) {
        val tag = tag(repo, change, id)
        if (AppGraph.session.demo) {
            ActionsDemo.apply(tag)
            Snacks.show(Snack(snack, snackArgs))
            return
        }
        val delay = AppGraph.settings.value.undoSeconds * 1000L
        val pending = AppGraph.outbox.add(Outbox.Kind.REQUEST, delay, method = method, path = path, body = body, idempotent = idempotent, tag = tag)
        Snacks.show(Snack(snack, snackArgs, action = if (delay > 0) R.string.undo else null) {
            if (AppGraph.outbox.cancel(pending.id) == null) Snacks.show(Snack(R.string.too_late_to_undo))
        })
    }

    /** Keys ("cancel:123") of changes that are on their way, or in the demo, done. */
    fun active(repo: String): Flow<Set<String>> = combine(AppGraph.outbox.state, ActionsDemo.applied) { items, demo ->
        val waiting = items.filter { it.error == null }.mapNotNull { keyOf(repo, it.tag) }
        (waiting + demo.mapNotNull { keyOf(repo, it) }).toSet()
    }

    /** Ids of this repository's outbox entries that are still waiting; when one goes, it was sent. */
    fun waitingIds(repo: String): Flow<Set<String>> = AppGraph.outbox.state.map { items ->
        items.filter { it.error == null && keyOf(repo, it.tag) != null }.map { it.id }.toSet()
    }

    /** Changes GitHub refused, for retry or discard. */
    fun failed(repo: String): Flow<List<Outbox.Pending>> = AppGraph.outbox.state.map { items ->
        items.filter { it.error != null && keyOf(repo, it.tag) != null }
    }

    fun retry(id: String) = AppGraph.outbox.retry(id)
    fun discard(id: String) = AppGraph.outbox.cancel(id)
}
