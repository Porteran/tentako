package io.github.professorengineergit.tentako.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import io.github.professorengineergit.tentako.core.Hosts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import io.github.professorengineergit.tentako.R

// title, back arrow when there's somewhere to go, actions. use everywhere
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    title: String,
    main: MainViewModel,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    selectionBar: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    // tab root: large title that collapses on scroll; deeper screens: compact bar
    val root = main.stack.size == 1
    val scroll = if (root) TopAppBarDefaults.exitUntilCollapsedScrollBehavior() else TopAppBarDefaults.enterAlwaysScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            // selection bar replaces the top bar while selecting
            if (selectionBar != null) selectionBar()
            else if (root) RootTopBar(
                title = title, subtitle = subtitle, scroll = scroll,
                navigationIcon = { DrawerButton(main) },
                actions = {
                    actions()
                    if (main.stack.first().isTab) LayoutButton(main)
                },
            )
            else TopAppBar(
                title = {
                    Column {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (subtitle != null) {
                            Crumb(subtitle, main, MaterialTheme.typography.labelMedium, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                navigationIcon = {
                    if (main.stack.size > 1) {
                        IconButton(onClick = { main.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                    } else {
                        DrawerButton(main)
                    }
                },
                actions = {
                    actions()
                    // same layout switcher as the inbox
                    if (main.stack.size == 1 && main.stack.first().isTab) LayoutButton(main)
                },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = floatingActionButton,
        bottomBar = bottomBar,
        content = content,
    )
}

// M3 Expressive large title, collapses into a compact bar on scroll
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RootTopBar(
    title: String,
    scroll: TopAppBarScrollBehavior,
    subtitle: String? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    LargeFlexibleTopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
        subtitle = subtitle?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        navigationIcon = navigationIcon,
        actions = actions,
        scrollBehavior = scroll,
    )
}

// for unfinished areas, links to the website
@Composable
fun ComingSoon(main: MainViewModel) {
    ScreenScaffold(stringResource(R.string.app_name), main) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            EmptyState(TentakoIcons.Work, stringResource(R.string.coming_soon), stringResource(R.string.coming_soon_text))
        }
    }
}


private val crumbPattern = Regex("^([A-Za-z0-9][A-Za-z0-9-]*)/([A-Za-z0-9._-]+)(.*)$")

/** "owner/repo rest": the owner opens the profile, the repo opens the repository, the rest stays text */
@Composable
fun Crumb(text: String, main: MainViewModel, style: TextStyle = LocalTextStyle.current, color: Color = Color.Unspecified) {
    val match = crumbPattern.matchEntire(text)
    if (match == null) {
        Text(text, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    val (owner, repo, rest) = match.destructured
    Row {
        Text(owner, style = style, color = color, maxLines = 1, modifier = Modifier.clickable { main.openLink("${Hosts.web}/$owner") })
        Text("/", style = style, color = color, maxLines = 1)
        Text(repo, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { main.openLink("${Hosts.web}/$owner/$repo") })
        if (rest.isNotEmpty()) Text(rest, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
