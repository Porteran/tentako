package io.github.professorengineergit.tentako.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.ui.platform.LocalConfiguration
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

            val tabs = listOf(
                Tab(Route.Inbox, R.string.tab_inbox, { Icon(TentakoIcons.Inbox, null) }, inboxState.unread),
                Tab(Route.Work, R.string.tab_work, { Icon(TentakoIcons.Work, null) }),
                Tab(Route.Explore, R.string.tab_explore, { Icon(Icons.Outlined.Search, null) }),
                Tab(Route.You, R.string.tab_you, { Icon(Icons.Outlined.Person, null) }),
            )
            // Phones get a bottom bar on the main tabs; wide screens a rail that is always there.
            val wide = LocalConfiguration.current.screenWidthDp >= 600

            Scaffold(
                snackbarHost = { SnackbarHost(snackbar) },
                contentWindowInsets = WindowInsets(0),
                bottomBar = {
                    if (!wide && top.isTab) {
                        NavigationBar {
                            tabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = top == tab.route,
                                    onClick = { main.selectTab(tab.route) },
                                    icon = { TabIcon(tab) },
                                    label = { Text(stringResource(tab.label)) },
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                Row(Modifier.padding(padding)) {
                if (wide) {
                    NavigationRail(Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))) {
                        Spacer(Modifier.weight(1f))
                        tabs.forEach { tab ->
                            NavigationRailItem(
                                selected = main.stack.first() == tab.route,
                                onClick = { main.selectTab(tab.route) },
                                icon = { TabIcon(tab) },
                                label = { Text(stringResource(tab.label)) },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }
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
                    modifier = Modifier.weight(1f),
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
}

private class Tab(val route: Route, @StringRes val label: Int, val icon: @Composable () -> Unit, val badge: Int = 0)

@Composable
private fun TabIcon(tab: Tab) {
    if (tab.badge > 0) BadgedBox(badge = { Badge { Text("${tab.badge}") } }) { tab.icon() } else tab.icon()
}
