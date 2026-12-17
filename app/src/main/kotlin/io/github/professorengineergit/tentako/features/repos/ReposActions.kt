package io.github.professorengineergit.tentako.features.repos

import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.Outbox
import io.github.professorengineergit.tentako.ui.Snack
import io.github.professorengineergit.tentako.ui.Snacks
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Changes this feature makes on GitHub. All go through the outbox: they can be undone for a
 * moment, survive the app being closed, and wait for a connection. In demo mode only the local
 * sample data changes.
 */
object ReposActions {
    private val graph get() = AppGraph
    private val undoMillis get() = graph.settings.value.undoSeconds * 1000L

    fun starTag(repo: String) = "repos:star:$repo"
    fun watchTag(repo: String) = "repos:watch:$repo"
    fun forkTag(repo: String) = "repos:fork:$repo"
    fun branchTag(repo: String) = "repos:branch:$repo"

    /** The star state once pending changes are sent, or null when none are pending. */
    fun pendingStar(items: List<Outbox.Pending>, repo: String): Boolean? =
        items.lastOrNull { it.tag == starTag(repo) && it.error == null }?.let { it.method == "PUT" }

    fun pendingWatch(items: List<Outbox.Pending>, repo: String): WatchState? =
        items.lastOrNull { it.tag == watchTag(repo) && it.error == null }?.let {
            when {
                it.method == "DELETE" -> WatchState.PARTICIPATING
                it.body?.contains("\"ignored\":true") == true -> WatchState.IGNORING
                else -> WatchState.ALL
            }
        }

    fun star(repo: String, on: Boolean) {
        if (graph.session.demo) {
            if (on) ReposDemo.starred += repo else ReposDemo.starred -= repo
            return
        }
        // A newer tap replaces an older one that has not been sent yet.
        graph.outbox.state.value.filter { it.tag == starTag(repo) && it.error == null }.forEach { graph.outbox.cancel(it.id) }
        val pending = graph.outbox.add(
            Outbox.Kind.REQUEST, undoMillis, method = if (on) "PUT" else "DELETE", path = "/user/starred/$repo", tag = starTag(repo),
        )
        undoSnack(if (on) R.string.repos_snack_starred else R.string.repos_snack_unstarred, pending.id)
    }

    fun watch(repo: String, state: WatchState) {
        if (graph.session.demo) {
            ReposDemo.watching[repo] = state
            return
        }
        graph.outbox.state.value.filter { it.tag == watchTag(repo) && it.error == null }.forEach { graph.outbox.cancel(it.id) }
        val pending = when (state) {
            WatchState.PARTICIPATING -> graph.outbox.add(Outbox.Kind.REQUEST, undoMillis, method = "DELETE", path = "/repos/$repo/subscription", tag = watchTag(repo))
            else -> graph.outbox.add(
                Outbox.Kind.REQUEST, undoMillis, method = "PUT", path = "/repos/$repo/subscription",
                body = buildJsonObject { put("subscribed", state == WatchState.ALL); put("ignored", state == WatchState.IGNORING) }.toString(),
                tag = watchTag(repo),
            )
        }
        undoSnack(R.string.repos_snack_watch, pending.id)
    }

    /** GitHub returns the existing fork when there is one, so sending twice does no harm. */
    fun fork(repo: String): Outbox.Pending? {
        if (graph.session.demo) return null
        return graph.outbox.add(Outbox.Kind.REQUEST, 0, method = "POST", path = "/repos/$repo/forks", body = "{}", tag = forkTag(repo))
    }

    fun createBranch(repo: String, name: String, sha: String) {
        if (graph.session.demo) {
            ReposDemo.extraBranches.getOrPut(repo) { mutableListOf() } += Branch(name, sha, false)
            ReposDemo.deletedBranches -= "$repo:$name"
            return
        }
        val body = buildJsonObject { put("ref", "refs/heads/$name"); put("sha", sha) }.toString()
        val pending = graph.outbox.add(
            Outbox.Kind.REQUEST, undoMillis, method = "POST", path = "/repos/$repo/git/refs", body = body, idempotent = false, tag = branchTag(repo),
        )
        undoSnack(R.string.repos_snack_branch_created, pending.id, name)
    }

    fun deleteBranch(repo: String, name: String) {
        if (graph.session.demo) {
            ReposDemo.deletedBranches += "$repo:$name"
            return
        }
        val pending = graph.outbox.add(
            Outbox.Kind.REQUEST, undoMillis, method = "DELETE", path = "/repos/$repo/git/refs/heads/${RepoPaths.encodePath(name)}",
            tag = branchTag(repo),
        )
        undoSnack(R.string.repos_snack_branch_deleted, pending.id, name)
    }

    /** Branch names of pending creates (true) and deletes (false), for showing them right away. */
    fun pendingBranches(items: List<Outbox.Pending>, repo: String): List<Pair<String, Boolean>> =
        items.filter { it.tag == branchTag(repo) && it.error == null }.mapNotNull { item ->
            when (item.method) {
                "POST" -> item.body?.let { Regex("refs/heads/([^\"]+)").find(it)?.groupValues?.get(1) }?.let { it to true }
                "DELETE" -> item.path?.substringAfter("/git/refs/heads/")?.let { java.net.URLDecoder.decode(it, "UTF-8") to false }
                else -> null
            }
        }

    private fun undoSnack(text: Int, id: String, arg: String? = null) {
        Snacks.show(
            Snack(text, listOfNotNull(arg), action = if (undoMillis > 0) R.string.undo else null) {
                if (graph.outbox.cancel(id) == null) Snacks.show(Snack(R.string.too_late_to_undo))
            },
        )
    }
}
