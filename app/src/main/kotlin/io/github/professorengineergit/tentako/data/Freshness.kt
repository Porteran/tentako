package io.github.professorengineergit.tentako.data

import io.github.professorengineergit.tentako.core.GitHubLinks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// our own writes, so screens can tell their data is stale
object Freshness {
    data class Delivered(val item: Outbox.Pending, val at: Long, val scopes: Set<String>)

    const val ANY = "*"

    const val STALE_MS = 90_000L

    // 60 requests/h without a token
    const val GUEST_STALE_MS = 15 * 60_000L

    private const val KEEP_MS = 5 * 60_000L

    private val recentFlow = MutableStateFlow<List<Delivered>>(emptyList())
    val recent: StateFlow<List<Delivered>> = recentFlow.asStateFlow()

    fun delivered(item: Outbox.Pending, at: Long = System.currentTimeMillis()) {
        val entry = Delivered(item, at, scopesOf(item))
        recentFlow.update { list -> (list.filter { at - it.at < KEEP_MS } + entry).takeLast(60) }
    }

    fun changedAfter(scopes: Set<String>, since: Long): Long? =
        recentFlow.value.lastOrNull { it.at > since && (ANY in scopes || it.scopes.any { s -> s in scopes }) }?.at

    fun clear() { recentFlow.value = emptyList() }

    fun repo(repository: String) = "repo:$repository"
    fun thread(repository: String, number: Int) = "thread:$repository#$number"
    const val INBOX = "inbox"
    const val STARRED = "starred"
    const val USER = "user"

    fun scopesOf(item: Outbox.Pending): Set<String> {
        val out = mutableSetOf<String>()
        item.repository?.let { out += repo(it) }
        if (item.repository != null && item.number != null) out += thread(item.repository, item.number)
        when (item.kind) {
            Outbox.Kind.READ, Outbox.Kind.DONE -> out += INBOX
            else -> Unit
        }
        val path = item.path?.substringBefore('?')
        if (path != null) {
            val parts = path.trim('/').split('/')
            when {
                parts.size >= 3 && parts[0] == "repos" -> {
                    val r = parts[1] + "/" + parts[2]
                    if (GitHubLinks.isRepository(r)) out += repo(r)
                    val n = parts.getOrNull(4)?.toIntOrNull()
                    if (n != null && parts[3] in setOf("issues", "pulls")) out += thread(r, n)
                    if (parts.size == 3 && item.method == "POST") out += USER // fork, generate
                }
                parts.size >= 4 && parts[0] == "user" && parts[1] == "starred" -> {
                    out += repo(parts[2] + "/" + parts[3]); out += STARRED
                }
                parts.firstOrNull() == "user" || parts.firstOrNull() == "users" -> out += USER
                parts.firstOrNull() == "orgs" -> out += USER
                parts.firstOrNull() == "notifications" -> out += INBOX
                parts.firstOrNull() == "gists" -> out += USER
            }
        }
        if (out.isEmpty()) out += ANY
        return out
    }
}
