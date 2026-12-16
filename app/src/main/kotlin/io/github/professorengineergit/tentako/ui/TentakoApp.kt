package io.github.professorengineergit.tentako.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.Session
import io.github.professorengineergit.tentako.features.Features
import io.github.professorengineergit.tentako.openWeb

@Composable
fun TentakoApp(main: MainViewModel) {
    val settings by AppGraph.settings.state.collectAsStateWithLifecycle()
    val session by main.session.collectAsStateWithLifecycle()
    val context = LocalContext.current

    TentakoTheme(settings) {
        val colors = MaterialTheme.colorScheme
        LaunchedEffect(main.webLink) {
            main.webLink?.let {
                openWeb(context, it, colors.surfaceContainer.toArgb(), colors.surfaceContainer.toArgb())
                main.webLink = null
            }
        }
        val snackbar = remember { SnackbarHostState() }
        val resources = LocalResources.current
        LaunchedEffect(resources) {
            Snacks.flow.collect { snack ->
                val text = resources.getString(snack.text, *snack.args.toTypedArray())
                val result = snackbar.showSnackbar(
                    message = text,
                    actionLabel = snack.action?.let(resources::getString),
                    duration = if (snack.action != null) SnackbarDuration.Long else SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) snack.onAction?.invoke()
            }
        }
        // Links inside Markdown go through the same router as every other link.
        val links = remember(main) {
            object : UriHandler {
                override fun openUri(uri: String) = main.openLink(uri)
            }
        }

        CompositionLocalProvider(LocalUriHandler provides links) {
            if (session == Session.Kind.SIGNED_OUT) {
                Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
                    SignInScreen(main, Modifier.padding(padding))
                }
                return@CompositionLocalProvider
            }

            val inbox: InboxViewModel = viewModel { InboxViewModel() }
            val work: WorkViewModel = viewModel { WorkViewModel() }
            val inboxState by inbox.state.collectAsStateWithLifecycle()
            val top = main.stack.last()
            BackHandler(enabled = main.stack.size > 1) { main.back() }

            Scaffold(
                snackbarHost = { SnackbarHost(snackbar) },
                contentWindowInsets = WindowInsets(0),
                bottomBar = {
                    if (top.isTab) {
                        NavigationBar {
                            NavigationBarItem(
                                selected = top == Route.Inbox,
                                onClick = { main.selectTab(Route.Inbox) },
                                icon = {
                                    BadgedBox(badge = { if (inboxState.unread > 0) Badge { Text("${inboxState.unread}") } }) {
                                        Icon(TentakoIcons.Inbox, null)
                                    }
                                },
                                label = { Text(stringResource(R.string.tab_inbox)) },
                            )
                            NavigationBarItem(
                                selected = top == Route.Work,
                                onClick = { main.selectTab(Route.Work) },
                                icon = { Icon(TentakoIcons.Work, null) },
                                label = { Text(stringResource(R.string.tab_work)) },
                            )
                            NavigationBarItem(
                                selected = top == Route.Explore,
                                onClick = { main.selectTab(Route.Explore) },
                                icon = { Icon(Icons.Outlined.Search, null) },
                                label = { Text(stringResource(R.string.tab_explore)) },
                            )
                            NavigationBarItem(
                                selected = top == Route.You,
                                onClick = { main.selectTab(Route.You) },
                                icon = { Icon(Icons.Outlined.Person, null) },
                                label = { Text(stringResource(R.string.tab_you)) },
                            )
                        }
                    }
                },
            ) { padding ->
                AnimatedContent(
                    targetState = main.stack,
                    transitionSpec = {
                        when {
                            targetState.size > initialState.size ->
                                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 6 } + fadeOut())
                            targetState.size < initialState.size ->
                                (slideInHorizontally { -it / 6 } + fadeIn()) togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
                            else -> fadeIn() togetherWith fadeOut()
                        }
                    },
                    contentKey = { it.last() },
                    modifier = Modifier.padding(padding),
                    label = "screens",
                ) { stack ->
                    when (val route = stack.last()) {
                        Route.Inbox -> InboxScreen(inbox, main)
                        Route.Work -> WorkScreen(work, main)
                        Route.Settings -> SettingsScreen(main)
                        is Route.SettingsPage -> SettingsPageScreen(main, route.page)
                        is Route.Screen -> Features.byId(route.feature)?.Screen(route.path, main) ?: ComingSoon(main)
                        is Route.Thread -> {
                            val detail: DetailViewModel = viewModel(key = "thread:${route.repository}#${route.number}") {
                                DetailViewModel(route.repository, route.number, route.title)
                            }
                            DetailScreen(detail, main)
                        }
                    }
                }
            }
        }
    }
}
