package io.github.professorengineergit.tentako.features.repos

import io.github.professorengineergit.tentako.core.Hosts
import io.github.professorengineergit.tentako.ui.PopIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.professorengineergit.tentako.R
import kotlinx.coroutines.delay
import io.github.professorengineergit.tentako.core.Loaded
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.ui.burstWhenOn
import io.github.professorengineergit.tentako.ui.particleBurst
import io.github.professorengineergit.tentako.data.Freshness
import io.github.professorengineergit.tentako.ui.GroupCard
import io.github.professorengineergit.tentako.ui.ProvideAnchors
import io.github.professorengineergit.tentako.ui.LocalSettings
import io.github.professorengineergit.tentako.ui.MainViewModel
import io.github.professorengineergit.tentako.ui.MarkdownText
import io.github.professorengineergit.tentako.ui.Route
import io.github.professorengineergit.tentako.ui.ScreenScaffold
import io.github.professorengineergit.tentako.ui.SectionHeader
import io.github.professorengineergit.tentako.ui.Snack
import io.github.professorengineergit.tentako.ui.Snacks
import io.github.professorengineergit.tentako.ui.TentakoIcons
import io.github.professorengineergit.tentako.ui.isDark
import io.github.professorengineergit.tentako.ui.timeText

private fun <T> now(value: T) = Loaded(value, System.currentTimeMillis(), null)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoScreen(repo: String, main: MainViewModel) {
    val model: LoadModel<Repo> = viewModel(key = RepoModels.repoKey(repo)) { RepoModels.repo(repo) }
    val state by model.state.collectAsStateWithLifecycle()
    val loaded = state.loaded?.value
    val context = LocalContext.current
    val history by ReposHistory.state.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    var watchSheet by rememberSaveable { mutableStateOf(false) }
    var forkDialog by rememberSaveable { mutableStateOf(false) }
    var pulls by remember { mutableIntStateOf(0) }
    val star: LoadModel<Boolean> = viewModel(key = "repos:star:$repo") { LoadModel { now(ReposSource.isStarred(repo)) } }
    val watch: LoadModel<WatchState> = viewModel(key = "repos:watch:$repo") { LoadModel { now(ReposSource.watchState(repo)) } }
    val pending by AppGraph.outbox.state.collectAsStateWithLifecycle()
    val starState by star.state.collectAsStateWithLifecycle()
    val watchState by watch.state.collectAsStateWithLifecycle()
    val sent by Freshness.recent.collectAsStateWithLifecycle()
    val starred = ReposActions.shownStar(pending, sent, repo, starState.loaded?.fetchedAt) ?: starState.loaded?.value
    val watching = ReposActions.shownWatch(pending, sent, repo, watchState.loaded?.fetchedAt) ?: watchState.loaded?.value
    val scopes = remember(repo) { setOf(Freshness.repo(repo)) }
    KeepFresh(star, scopes)
    KeepFresh(watch, scopes)

    LaunchedEffect(loaded?.fullName) { loaded?.let(ReposHistory::visited) }
    io.github.professorengineergit.tentako.ui.PrefetchWhenIdle(loaded?.fullName) { owner ->
        val r = loaded ?: return@PrefetchWhenIdle
        if (r.hasIssues) io.github.professorengineergit.tentako.ui.Prefetch.issues(owner, repo)
        io.github.professorengineergit.tentako.ui.Prefetch.repoDepth(owner, repo, r.defaultBranch)
    }

    fun toggleStar() {
        val next = starred != true
        ReposActions.star(repo, next)
        if (AppGraph.session.demo) star.edit { next }
    }

    ScreenScaffold(
        repo.substringAfter('/'), main, subtitle = repo.substringBefore('/'),
        actions = {
            if (starred != null) {
                IconButton(onClick = ::toggleStar) {
                    PopIcon(
                        starred, RepoIcons.StarFilled, RepoIcons.Star, StarColor, MaterialTheme.colorScheme.onSurfaceVariant,
                        stringResource(if (starred) R.string.repos_unstar else R.string.repos_star),
                    )
                }
            }
            IconButton(onClick = { shareText(context, "${Hosts.web}/$repo") }) { Icon(Icons.Outlined.Share, stringResource(R.string.share)) }
            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more)) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                val pinned = repo in history.pinned
                DropdownMenuItem(text = { Text(stringResource(if (pinned) R.string.repos_unpin else R.string.repos_pin)) }, onClick = {
                    menu = false
                    ReposHistory.togglePin(repo)
                })
                DropdownMenuItem(text = { Text(stringResource(R.string.repos_watch)) }, onClick = { menu = false; watchSheet = true })
                DropdownMenuItem(text = { Text(stringResource(R.string.repos_fork)) }, onClick = { menu = false; forkDialog = true })
                DropdownMenuItem(text = { Text(stringResource(R.string.copy_link)) }, onClick = {
                    menu = false
                    copyText(context, "link", "${Hosts.web}/$repo")
                })
                loaded?.defaultBranch?.let { branch ->
                    DropdownMenuItem(text = { Text(stringResource(R.string.repos_download_zip)) }, onClick = {
                        menu = false
                        val name = repo.substringAfter('/') + "-" + branch + ".zip"
                        if (Downloads.enqueue(context, Downloads.repoZip(repo, branch), name)) {
                            io.github.professorengineergit.tentako.ui.Snacks.show(io.github.professorengineergit.tentako.ui.Snack(R.string.repos_snack_downloading, listOf(name)))
                        } else main.webLink = "${Hosts.web}/$repo/archive/refs/heads/$branch.zip"
                    })
                }
                if (loaded?.isAdmin == true) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.repos_settings_repo)) }, leadingIcon = { Icon(Icons.Outlined.Settings, null) }, onClick = {
                        menu = false
                        main.repos(listOf(repo, "settings"))
                    })
                }
                DropdownMenuItem(text = { Text(stringResource(R.string.open_in_web)) }, onClick = {
                    menu = false
                    main.webLink = "${Hosts.web}/$repo"
                })
            }
        },
    ) { padding ->
        // also reloads counts and readme
        Loadable(
            model, Modifier.padding(padding), onWeb = { main.webLink = "${Hosts.web}/$repo" }, scopes = scopes,
            onRefresh = { model.load(true); star.load(true); watch.load(true); pulls++ },
        ) { r ->
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 720.dp
                val header: @Composable () -> Unit = {
                    RepoHeader(r, starred, watching, main, pulls, onStar = ::toggleStar, onWatch = { watchSheet = true }, onFork = { forkDialog = true })
                    Entries(r, main, pulls)
                }
                if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        Column(Modifier.weight(0.42f).fillMaxSize().verticalScroll(rememberScrollState())) { header() }
                        val readmeScroll = rememberScrollState()
                        ProvideAnchors(readmeScroll, Modifier.weight(0.58f)) {
                            Column(Modifier.fillMaxSize().verticalScroll(readmeScroll).padding(end = 8.dp)) { Readme(r, pulls) }
                        }
                    }
                } else {
                    val scroll = rememberScrollState()
                    ProvideAnchors(scroll) {
                        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                            header()
                            Readme(r, pulls)
                        }
                    }
                }
            }
        }
    }

    if (watchSheet) {
        WatchSheet(repo, watching ?: WatchState.PARTICIPATING, main, onDismiss = { watchSheet = false }) { choice ->
            watchSheet = false
            ReposActions.watch(repo, choice)
            if (AppGraph.session.demo) watch.edit { choice }
        }
    }
    if (forkDialog) ForkDialog(repo, main) { forkDialog = false }
}

@Composable
private fun PulledWith(pulls: Int, model: LoadModel<*>) {
    val first = remember { pulls }
    LaunchedEffect(pulls) { if (pulls != first) model.load(true) }
}

val StarColor = androidx.compose.ui.graphics.Color(0xFFE3B341)
private val StarBurst = listOf(androidx.compose.ui.graphics.Color(0xFFF2CC60), StarColor, androidx.compose.ui.graphics.Color(0xFFDB8B3A), androidx.compose.ui.graphics.Color(0xFFE3B341))

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepoHeader(r: Repo, starred: Boolean?, watching: WatchState?, main: MainViewModel, pulls: Int, onStar: () -> Unit, onWatch: () -> Unit, onFork: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    // count from this load already includes our star
    val loadedStar = remember(r) { mutableStateOf<Boolean?>(null) }
    if (loadedStar.value == null && starred != null) loadedStar.value = starred
    // reflect a star toggled here right away
    val stars = r.stars + when {
        starred == null || loadedStar.value == null || starred == loadedStar.value -> 0
        starred -> 1
        else -> -1
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { main.openLink("${Hosts.web}/${r.owner}") }) {
            Avatar(r.owner, r.ownerAvatar, 24.dp, profile = true)
            Text(r.owner, style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.fullName.substringAfter('/'), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(8.dp))
            if (r.isPrivate) Badge(stringResource(R.string.repos_private))
            if (r.archived) Badge(stringResource(R.string.repos_archived), colors.error)
        }
        r.parent?.let { parent ->
            Text(
                stringResource(R.string.repos_forked_from, parent), style = MaterialTheme.typography.bodySmall, color = colors.primary,
                modifier = Modifier.clickable { main.repos(RepoPaths.repo(parent)) },
            )
            if (r.canPush && !r.archived) ForkSync(r, parent)
        }
        r.description?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        r.homepage?.let { site ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { main.openLink(if (site.startsWith("http")) site else "https://$site") }) {
                Icon(RepoIcons.Link, null, Modifier.size(16.dp), tint = colors.primary)
                Text(site.removePrefix("https://").removePrefix("http://"), style = MaterialTheme.typography.bodyMedium, color = colors.primary, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
            }
        }
        if (r.topics.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                r.topics.forEach { topic ->
                    Surface(
                        shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
                        modifier = Modifier.clip(CircleShape).clickable { main.repos(RepoPaths.search(SearchScope.REPOSITORIES, "topic:$topic")) },
                    ) {
                        Text(topic, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StatLink(RepoIcons.Star, stringResource(R.string.repos_count_stars, compactCount(stars))) { main.repos(RepoPaths.section(r.fullName, RepoSection.STARGAZERS)) }
            StatLink(RepoIcons.Fork, stringResource(R.string.repos_count_forks, compactCount(r.forks))) { main.repos(RepoPaths.section(r.fullName, RepoSection.FORKS)) }
            StatLink(RepoIcons.Eye, stringResource(R.string.repos_count_watchers, compactCount(r.watchers))) { main.webLink = "${Hosts.web}/${r.fullName}/watchers" }
            r.license?.let { StatLink(RepoIcons.Law, it) { main.repos(RepoPaths.code(r.fullName, CodeKind.TREE, r.defaultBranch)) } }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // gold dust when a star lands, the icon already gives the tap
            FilledTonalButton(onClick = onStar, enabled = starred != null, modifier = Modifier.burstWhenOn(starred, StarBurst, haptic = false, symbol = io.github.professorengineergit.tentako.ui.Symbols.STAR, within = true)) {
                PopIcon(starred == true, RepoIcons.StarFilled, RepoIcons.Star, StarColor, colors.onSecondaryContainer, null, 18.dp)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(if (starred == true) R.string.repos_starred_button else R.string.repos_star))
            }
            OutlinedButton(onClick = onWatch) {
                Icon(RepoIcons.Eye, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(if (watching == WatchState.ALL) R.string.repos_watching else if (watching == WatchState.IGNORING) R.string.repos_ignoring else R.string.repos_watch))
            }
            OutlinedButton(onClick = onFork) {
                Icon(RepoIcons.Fork, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.repos_fork))
            }
        }
        LanguageBar(r.fullName, pulls)
        r.pushedAt?.let { Text(stringResource(R.string.repos_pushed, timeText(it)), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant) }
    }
}

@Composable
private fun StatLink(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 4.dp))
    }
}

// one bar like github.com
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageBar(repo: String, pulls: Int) {
    val model: LoadModel<List<Pair<String, Long>>> = viewModel(key = "repos:languages:$repo") { LoadModel { ReposSource.languages(repo, it) } }
    PulledWith(pulls, model)
    val state by model.state.collectAsStateWithLifecycle()
    val languages = state.loaded?.value.orEmpty()
    val total = languages.sumOf { it.second }.toDouble()
    if (total <= 0) return
    val shown = languages.filter { it.second / total >= 0.005 }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)) {
            shown.forEach { (name, bytes) -> Spacer(Modifier.weight((bytes / total).toFloat()).fillMaxSize().background(Languages.color(name))) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            shown.take(6).forEach { (name, bytes) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LanguageDot(name, 8.dp)
                    Text(
                        "$name ${"%.1f".format(bytes * 100 / total)}%", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Entries(r: Repo, main: MainViewModel, pulls: Int) {
    val counts: LoadModel<Pair<Int, Int>?> = viewModel(key = RepoModels.countsKey(r.fullName)) { RepoModels.counts(r.fullName) }
    val countState by counts.state.collectAsStateWithLifecycle()
    KeepFresh(counts, remember(r.fullName) { setOf(Freshness.repo(r.fullName)) })
    PulledWith(pulls, counts)
    val (issues, pulls) = countState.loaded?.value ?: (null to null)
    val repo = r.fullName
    val web = "${Hosts.web}/$repo"
    val items = buildList {
        add(Section(RepoIcons.Code, stringResource(R.string.repos_code), r.defaultBranch) { main.repos(RepoPaths.code(repo, CodeKind.TREE, r.defaultBranch)) })
        if (r.hasIssues) add(Section(TentakoIcons.IssueOpen, stringResource(R.string.repos_issues), issues?.toString()) { main.navigate(Route.Screen("issues", listOf(repo, "issues"))) })
        add(Section(TentakoIcons.PullRequest, stringResource(R.string.repos_pulls), pulls?.toString()) { main.repos(RepoPaths.section(repo, RepoSection.PULLS)) })
        add(Section(TentakoIcons.Checks, stringResource(R.string.repos_actions)) { main.navigate(Route.Screen("actions", listOf(repo))) })
        add(Section(TentakoIcons.Release, stringResource(R.string.repos_releases)) { main.repos(RepoPaths.section(repo, RepoSection.RELEASES)) })
        if (r.hasDiscussions) add(Section(TentakoIcons.Discussion, stringResource(R.string.repos_discussions)) { main.openLink("$web/discussions") })
        if (r.hasWiki) add(Section(RepoIcons.Wiki, stringResource(R.string.repos_wiki)) { main.repos(listOf(repo, "wiki")) })
        add(Section(TentakoIcons.Commit, stringResource(R.string.repos_commits)) { main.repos(RepoPaths.code(repo, CodeKind.COMMITS, r.defaultBranch)) })
        add(Section(RepoIcons.Branch, stringResource(R.string.repos_branches)) { main.repos(RepoPaths.section(repo, RepoSection.BRANCHES)) })
        add(Section(RepoIcons.Tag, stringResource(R.string.repos_tags)) { main.repos(RepoPaths.section(repo, RepoSection.TAGS)) })
        add(Section(RepoIcons.People, stringResource(R.string.repos_contributors)) { main.repos(RepoPaths.section(repo, RepoSection.CONTRIBUTORS)) })
        add(Section(RepoIcons.Shield, stringResource(R.string.repos_security)) { main.repos(listOf(repo, "security")) })
        add(Section(RepoIcons.Graph, stringResource(R.string.repos_insights)) { main.repos(listOf(repo, "insights")) })
        if (r.isAdmin) add(Section(Icons.Outlined.Settings, stringResource(R.string.repos_settings_repo)) { main.repos(listOf(repo, "settings")) })
    }
    val bar = ReposSettings.state.collectAsStateWithLifecycle().value.sectionBar
    if (bar) {
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items, key = { it.title }) { item ->
                AssistChip(
                    onClick = item.onClick,
                    label = { Text(if (item.detail != null && item.icon != RepoIcons.Code) "${item.title} ${item.detail}" else item.title) },
                    leadingIcon = { Icon(item.icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary) },
                    shape = RoundedCornerShape(50),
                )
            }
        }
    } else GroupCard { items.forEach { Entry(it.icon, it.title, it.detail, onClick = it.onClick) } }
}

private class Section(val icon: ImageVector, val title: String, val detail: String? = null, val onClick: () -> Unit)

@Composable
private fun Entry(icon: ImageVector, title: String, detail: String? = null, web: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp).weight(1f))
        if (detail != null) Text(detail, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (web) Icon(TentakoIcons.OpenInNew, stringResource(R.string.open_in_web), Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Readme(r: Repo, pulls: Int) {
    val model: LoadModel<Pair<String, String>?> = viewModel(key = RepoModels.readmeKey(r.fullName)) { RepoModels.readme(r.fullName) }
    val state by model.state.collectAsStateWithLifecycle()
    KeepFresh(model, remember(r.fullName) { setOf(Freshness.repo(r.fullName)) })
    PulledWith(pulls, model)
    val readme = state.loaded?.value ?: return
    val dark = isDark(LocalSettings.current, isSystemInDarkTheme())
    val text = remember(readme, dark) {
        ReadmeLinks.rewrite(readme.second, r.fullName, r.defaultBranch, readme.first.substringBeforeLast('/', ""), dark)
    }
    SectionHeader(readme.first.substringAfterLast('/'), Modifier.padding(top = 8.dp))
    Surface(
        shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).padding(bottom = 24.dp),
    ) {
        MarkdownText(text, Modifier.padding(16.dp), repository = null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WatchSheet(repo: String, current: WatchState, main: MainViewModel, onDismiss: () -> Unit, onChoose: (WatchState) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(stringResource(R.string.repos_watch_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            listOf(
                Triple(WatchState.PARTICIPATING, R.string.repos_watch_participating, R.string.repos_watch_participating_text),
                Triple(WatchState.ALL, R.string.repos_watch_all, R.string.repos_watch_all_text),
                Triple(WatchState.IGNORING, R.string.repos_watch_ignore, R.string.repos_watch_ignore_text),
            ).forEach { (state, title, text) ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = current == state, role = Role.RadioButton) { onChoose(state) }.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = current == state, onClick = null)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().clickable { onDismiss(); main.webLink = "${Hosts.web}/$repo" }.padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(TentakoIcons.OpenInNew, null, Modifier.size(20.dp))
                Column(Modifier.padding(start = 16.dp)) {
                    Text(stringResource(R.string.repos_watch_custom), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.repos_watch_custom_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// waits until GitHub finished the copy, then opens it
@Composable
private fun ForkDialog(repo: String, main: MainViewModel, onDismiss: () -> Unit) {
    var sending by remember { mutableStateOf<String?>(null) }
    val pending by AppGraph.outbox.state.collectAsStateWithLifecycle()
    LaunchedEffect(sending, pending) {
        val id = sending ?: return@LaunchedEffect
        val item = pending.firstOrNull { it.id == id }
        when {
            item == null -> {
                val me = ReposSource.viewer()
                onDismiss()
                if (me == null) Snacks.show(Snack(R.string.repos_forked, listOf(repo.substringAfter('/'))))
                else {
                    Snacks.show(Snack(R.string.repos_forked, listOf("$me/${repo.substringAfter('/')}")))
                    main.repos(RepoPaths.repo("$me/${repo.substringAfter('/')}"))
                }
            }
            item.error != null -> {
                onDismiss()
                Snacks.show(Snack(R.string.repos_fork_failed, listOf(item.error)))
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.repos_fork_title, repo)) },
        text = { Text(stringResource(if (sending != null) R.string.repos_forking else R.string.repos_fork_text)) },
        confirmButton = {
            TextButton(enabled = sending == null, onClick = {
                if (AppGraph.session.demo) {
                    onDismiss()
                    Snacks.show(Snack(R.string.repos_demo_not_sent))
                } else {
                    sending = ReposActions.fork(repo)?.id
                }
            }) { Text(stringResource(R.string.repos_fork)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}


/** "3 commits behind" with a sync button, like the banner on github.com */
@Composable
private fun ForkSync(r: Repo, parent: String) {
    val colors = MaterialTheme.colorScheme
    var behind by remember(r.fullName) { mutableStateOf<Int?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var synced by remember { mutableIntStateOf(0) }
    var sending by rememberSaveable(r.fullName) { mutableStateOf<String?>(null) }
    val pending by AppGraph.outbox.state.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(r.fullName, reload) { behind = ReposSource.behindParent(r.fullName, parent, r.defaultBranch, refresh = reload > 0) }
    LaunchedEffect(sending, pending) {
        val id = sending ?: return@LaunchedEffect
        val item = pending.firstOrNull { it.id == id }
        when {
            item == null -> {
                sending = null
                synced++
                Snacks.show(Snack(R.string.repos_synced, listOf(parent)))
                delay(950)
                behind = 0
                reload++
            }
            item.error != null -> {
                sending = null
                haptics.performHapticFeedback(HapticFeedbackType.Reject)
                Snacks.show(Snack(R.string.repos_sync_failed, listOf(item.error)))
            }
        }
    }
    val count = behind ?: return
    if (count == 0 && sending == null) {
        Text(stringResource(R.string.repos_up_to_date, parent), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        return
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.secondaryContainer).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(RepoIcons.Fork, null, Modifier.size(18.dp), tint = colors.onSecondaryContainer)
        Text(
            pluralStringResource(R.plurals.repos_behind, count, count, parent),
            style = MaterialTheme.typography.bodyMedium, color = colors.onSecondaryContainer,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        )
        Button(modifier = Modifier.particleBurst(synced, symbol = 1), onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            sending = ReposActions.syncFork(r.fullName, r.defaultBranch)?.id
            if (sending == null) { behind = 0; Snacks.show(Snack(R.string.repos_synced, listOf(parent))) }
        }, enabled = sending == null) {
            Text(stringResource(if (sending != null) R.string.repos_syncing else R.string.repos_sync_fork))
        }
    }
}
