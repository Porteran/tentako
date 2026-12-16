package io.github.professorengineergit.tentako

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.professorengineergit.tentako.core.Destination
import io.github.professorengineergit.tentako.core.DeviceFlow
import io.github.professorengineergit.tentako.core.GitHubApi
import io.github.professorengineergit.tentako.core.GitHubException
import io.github.professorengineergit.tentako.core.GitHubLinks
import io.github.professorengineergit.tentako.core.Notification
import io.github.professorengineergit.tentako.core.Thread
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface Screen {
    data object SignIn : Screen
    data object Inbox : Screen
    data class Detail(val repository: String, val number: Int, val title: String) : Screen
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val tokens = TokenStore(application)
    private val prefs = application.getSharedPreferences("settings", 0)
    @Volatile private var token = tokens.load()
    private val api = GitHubApi({ token })
    private var demo = false
    private var authJob: Job? = null
    private var inboxJob: Job? = null
    private var detailJob: Job? = null
    private val changes = mutableSetOf<Job>()

    var screen: Screen by mutableStateOf(if (token == null) Screen.SignIn else Screen.Inbox)
        private set
    var items by mutableStateOf(emptyList<Notification>())
        private set
    var thread by mutableStateOf<Thread?>(null)
        private set
    var signingIn by mutableStateOf(false)
        private set
    var signInError by mutableStateOf<String?>(null)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var inboxError by mutableStateOf<String?>(null)
        private set
    var loadingThread by mutableStateOf(false)
        private set
    var threadError by mutableStateOf<String?>(null)
        private set
    var deviceCode by mutableStateOf<DeviceFlow.Code?>(null)
        private set
    var exactDates by mutableStateOf(prefs.getBoolean(EXACT_DATES, false))
        private set
    /** A link that has no native screen yet; the UI opens it and clears it. */
    var webLink by mutableStateOf<String?>(null)

    val canUseBrowserSignIn = BuildConfig.GITHUB_CLIENT_ID.isNotBlank()

    init {
        if (token != null) refresh()
    }

    fun signInWithBrowser() = authenticate {
        val flow = DeviceFlow(BuildConfig.GITHUB_CLIENT_ID)
        val code = flow.start()
        deviceCode = code
        signIn(flow.await(code))
    }

    fun useToken(value: String) = authenticate { signIn(value.trim()) }

    private fun authenticate(block: suspend () -> Unit) {
        authJob?.cancel()
        signingIn = true
        signInError = null
        authJob = viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                signInError = describe(e)
            }
            deviceCode = null
            signingIn = false
        }
    }

    private suspend fun signIn(value: String) {
        token = value
        try {
            items = api.notifications()
        } catch (e: Exception) {
            token = null
            throw e
        }
        tokens.save(value)
        demo = false
        deviceCode = null
        screen = Screen.Inbox
    }

    fun startDemo() {
        stopWork()
        demo = true
        items = Demo.notifications()
        screen = Screen.Inbox
    }

    fun signOut() {
        stopWork()
        tokens.clear()
        token = null
        demo = false
        items = emptyList()
        screen = Screen.SignIn
    }

    private fun stopWork() {
        (listOfNotNull(authJob, inboxJob, detailJob) + changes).forEach { it.cancel() }
        changes.clear()
        signingIn = false
        refreshing = false
        loadingThread = false
        deviceCode = null
        signInError = null
        inboxError = null
        threadError = null
    }

    fun refresh() {
        inboxJob?.cancel()
        refreshing = true
        inboxError = null
        inboxJob = viewModelScope.launch {
            try {
                items = if (demo) Demo.notifications() else api.notifications()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                inboxError = describe(e)
            }
            refreshing = false
        }
    }

    fun toggleExactDates() {
        exactDates = !exactDates
        prefs.edit { putBoolean(EXACT_DATES, exactDates) }
    }

    fun markDone(item: Notification) {
        val index = items.indexOfFirst { it.id == item.id }
        if (index < 0) return
        items = items.filterNot { it.id == item.id }
        sync({ items = items.toMutableList().apply { add(index.coerceAtMost(size), item) } }) { api.markDone(item.id) }
    }

    fun markRead(item: Notification) {
        setUnread(item.id, false)
        sync({ setUnread(item.id, item.unread) }) { api.markRead(item.id) }
    }

    private fun setUnread(id: String, unread: Boolean) {
        items = items.map { if (it.id == id) it.copy(unread = unread) else it }
    }

    /** The list changes at once; only the affected entry is put back if GitHub refuses. */
    private fun sync(undo: () -> Unit, remote: suspend () -> Unit) {
        if (demo) return
        val job = viewModelScope.launch {
            try {
                remote()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                undo()
                inboxError = describe(e)
            }
        }
        changes += job
        job.invokeOnCompletion { changes -= job }
    }

    fun open(item: Notification) {
        if (item.unread) markRead(item)
        val number = item.number
        if (number != null) show(Screen.Detail(item.repository, number, item.title)) else webLink = item.webUrl
    }

    fun openLink(url: String) {
        when (val target = GitHubLinks.route(url)) {
            is Destination.Thread -> show(Screen.Detail(target.repository, target.number, "#${target.number}"))
            is Destination.Web -> webLink = target.url
        }
    }

    private fun show(detail: Screen.Detail) {
        thread = null
        screen = detail
        loadDetail()
    }

    fun loadDetail() {
        val detail = screen as? Screen.Detail ?: return
        detailJob?.cancel()
        loadingThread = true
        threadError = null
        detailJob = viewModelScope.launch {
            try {
                thread = if (demo) Demo.thread(detail.repository, detail.number, detail.title)
                else api.thread(detail.repository, detail.number)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                threadError = describe(e)
            }
            loadingThread = false
        }
    }

    fun back() {
        detailJob?.cancel()
        loadingThread = false
        threadError = null
        screen = if (token != null || demo) Screen.Inbox else Screen.SignIn
    }

    private fun describe(e: Exception) =
        if (e is GitHubException && e.code == 401) "Token rejected (401)" else e.message

    private companion object {
        const val EXACT_DATES = "exactDates"
    }
}
