package io.github.professorengineergit.tentako.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.professorengineergit.tentako.BuildConfig
import io.github.professorengineergit.tentako.core.Destination
import io.github.professorengineergit.tentako.core.DeviceFlow
import io.github.professorengineergit.tentako.core.GitHubLinks
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.StartTab
import io.github.professorengineergit.tentako.features.Features
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
sealed interface Route {
    @Serializable data object Inbox : Route
    @Serializable data object Work : Route
    @Serializable data object Settings : Route
    @Serializable data class SettingsPage(val page: String) : Route
    @Serializable data class Thread(val repository: String, val number: Int, val title: String? = null) : Route
    /** A screen of a [io.github.professorengineergit.tentako.features.Feature]. */
    @Serializable data class Screen(val feature: String, val path: List<String> = emptyList()) : Route

    val isTab: Boolean get() = this == Inbox || this == Work || this == Explore || this == You

    companion object {
        val Explore = Screen("repos")
        val You = Screen("people")
    }
}

/**
 * Navigation and sign-in. The back stack and an unfinished browser sign-in are kept in the
 * saved state, so Android closing the app in the background loses neither.
 */
class MainViewModel(private val handle: SavedStateHandle) : ViewModel() {
    private val graph = AppGraph
    val session = graph.session.state
    private val json = Json { ignoreUnknownKeys = true }

    var stack by mutableStateOf(restoreStack())
        private set
    var signingIn by mutableStateOf(false)
        private set
    var signInError by mutableStateOf<Problem?>(null)
        private set
    var deviceCode by mutableStateOf<DeviceFlow.Code?>(null)
        private set
    /** A web page for the UI to open (it knows the colours for the toolbar). */
    var webLink by mutableStateOf<String?>(null)
    val canUseBrowserSignIn = BuildConfig.GITHUB_CLIENT_ID.isNotBlank()
    private var auth: Job? = null

    init {
        // Resume a browser sign-in that was interrupted when Android closed the app.
        handle.get<String>(DEVICE)?.let { saved ->
            val code = runCatching { json.decodeFromString<DeviceFlow.Code>(saved) }.getOrNull()
            val started = handle.get<Long>(DEVICE_AT) ?: 0
            if (code != null && System.currentTimeMillis() < started + code.expiresIn * 1000L) resumeDeviceFlow(code)
        }
    }

    private fun restoreStack(): List<Route> =
        handle.get<String>(STACK)?.let { runCatching { json.decodeFromString<List<Route>>(it) }.getOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(if (graph.settings.value.startTab == StartTab.WORK) Route.Work else Route.Inbox)

    private fun replaceStack(next: List<Route>) {
        stack = next
        handle[STACK] = json.encodeToString(next)
    }

    fun navigate(route: Route) = replaceStack(stack + route)

    fun selectTab(route: Route) = replaceStack(listOf(route))

    fun back(): Boolean {
        if (stack.size <= 1) return false
        replaceStack(stack.dropLast(1))
        return true
    }

    /** github.com links open natively where Tentako has a screen for them, the rest on the web. */
    fun openLink(url: String) {
        val target = if (graph.settings.value.linksInApp) GitHubLinks.route(url) else Destination.Web(url)
        when (target) {
            is Destination.Thread -> navigate(Route.Thread(target.repository, target.number))
            is Destination.Web -> featureRoute(url)?.let(::navigate) ?: run { webLink = target.url }
        }
    }

    /** Asks each feature whether it has a native screen for a github.com link. */
    private fun featureRoute(url: String): Route? {
        if (!graph.settings.value.linksInApp) return null
        val uri = runCatching { java.net.URI(url.trim()) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()
        if (uri.scheme != "https" || host !in setOf("github.com", "www.github.com", "gist.github.com")) return null
        // Gists live on their own host; features see them as ["gist", user, id].
        val parts = (if (host == "gist.github.com") listOf("gist") else emptyList()) +
            uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
        if (parts.any { it == "." || it == ".." }) return null
        val query = uri.query.orEmpty().split('&').filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }
            .let { q -> uri.fragment?.takeIf { it.isNotEmpty() }?.let { q + ("#" to it) } ?: q }
        for (feature in Features.all) {
            val path = runCatching { feature.route(parts, query) }.getOrNull() ?: continue
            return Route.Screen(feature.id, path)
        }
        return null
    }

    fun signInWithBrowser() = authenticate {
        val flow = DeviceFlow(BuildConfig.GITHUB_CLIENT_ID)
        val code = flow.start()
        handle[DEVICE] = json.encodeToString(code)
        handle[DEVICE_AT] = System.currentTimeMillis()
        deviceCode = code
        finishSignIn(flow.await(code))
    }

    private fun resumeDeviceFlow(code: DeviceFlow.Code) = authenticate {
        deviceCode = code
        finishSignIn(DeviceFlow(BuildConfig.GITHUB_CLIENT_ID).await(code))
    }

    fun useToken(value: String) = authenticate { finishSignIn(value.trim()) }

    private suspend fun finishSignIn(token: String) {
        graph.session.tryToken(token)
        try {
            graph.api.viewer()
        } catch (e: Exception) {
            graph.session.tryToken(null)
            throw e
        }
        graph.session.signIn(token)
    }

    private fun authenticate(block: suspend () -> Unit) {
        auth?.cancel()
        signingIn = true
        signInError = null
        auth = viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                signInError = e.problem(graph.context)
            } finally {
                deviceCode = null
                handle.remove<String>(DEVICE)
                signingIn = false
            }
        }
    }

    fun cancelSignIn() {
        auth?.cancel()
    }

    fun startDemo() {
        graph.session.startDemo()
        replaceStack(listOf(Route.Inbox))
    }

    fun signOut() {
        graph.session.signOut()
        graph.clearAccountData()
        replaceStack(listOf(Route.Inbox))
    }

    private companion object {
        const val STACK = "stack"
        const val DEVICE = "deviceCode"
        const val DEVICE_AT = "deviceCodeAt"
    }
}
