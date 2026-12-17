package io.github.professorengineergit.tentako.data

import android.content.Context
import io.github.professorengineergit.tentako.background.BackgroundSync
import io.github.professorengineergit.tentako.core.GitHubApi
import io.github.professorengineergit.tentako.core.Http
import io.github.professorengineergit.tentako.core.RateLimits
import io.github.professorengineergit.tentako.core.ResponseStore
import io.github.professorengineergit.tentako.widget.Widgets
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The app's shared objects, made once per process. Screens, widgets and background work all use
 * the same HTTP cache and rate limit bookkeeping, so they never compete for GitHub's limits.
 */
object AppGraph {
    lateinit var context: Context
        private set
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var settings: SettingsStore
        private set
    lateinit var session: Session
        private set
    lateinit var connectivity: Connectivity
        private set
    lateinit var snoozes: Snoozes
        private set
    lateinit var drafts: Drafts
        private set
    lateinit var outbox: Outbox
        private set
    val limits = RateLimits()
    lateinit var api: GitHubApi
        private set
    private lateinit var store: ResponseStore
    private lateinit var http: okhttp3.OkHttpClient

    fun init(app: Context) {
        context = app.applicationContext
        settings = SettingsStore(context)
        session = Session(context)
        connectivity = Connectivity(context)
        snoozes = Snoozes(context)
        drafts = Drafts(context)
        store = ResponseStore(File(context.filesDir, "responses"))
        http = Http.client(File(context.cacheDir, "http"), limits)
        api = GitHubApi({ session.token }, http, store)
        outbox = Outbox(context, api, scope)

        // Back online: send what waited.
        scope.launch {
            connectivity.state.map { it.online }.distinctUntilChanged().drop(1).filter { it }.collect { outbox.flush() }
        }
        scope.launch {
            kotlinx.coroutines.flow.combine(settings.state, session.state, ::Pair).collect { (s, kind) -> BackgroundSync.schedule(context, s, kind == Session.Kind.ACCOUNT) }
        }
        scope.launch { outbox.flush() }
    }

    /** Everything of the previous account goes, including cached answers. */
    fun clearAccountData() {
        outbox.clear()
        drafts.clearAll()
        store.clear()
        io.github.professorengineergit.tentako.features.pulls.PullsStore.clear()
        runCatching { http.cache?.evictAll() }
        BackgroundSync.schedule(context, settings.value, signedIn = false)
        scope.launch { Widgets.refreshAll(context) }
    }

    fun cacheBytes(): Long = runCatching { http.cache?.size() ?: 0L }.getOrDefault(0L)

    fun clearCache() {
        runCatching { http.cache?.evictAll() }
        store.clear()
    }
}
