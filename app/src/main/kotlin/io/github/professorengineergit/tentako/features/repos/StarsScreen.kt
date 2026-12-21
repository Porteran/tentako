package io.github.professorengineergit.tentako.features.repos

import io.github.professorengineergit.tentako.core.Hosts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.outlined.Clear
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.professorengineergit.tentako.ui.Snack
import io.github.professorengineergit.tentako.ui.Snacks

import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.core.Loaded
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.ui.MainViewModel
import io.github.professorengineergit.tentako.ui.ScreenScaffold
import io.github.professorengineergit.tentako.ui.TentakoIcons
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate

data class StarList(val name: String, val repos: List<RepoSummary>, val id: String = "")

object StarsSource {
    private val json = Json { ignoreUnknownKeys = true }

    private const val LISTS = "query { viewer { lists(first: 50) { nodes { id name items(first: 100) { nodes { " +
        "... on Repository { nameWithOwner description primaryLanguage { name } stargazerCount forkCount isPrivate isArchived } } } } } } }"

    fun parseLists(body: String): List<StarList> {
        fun obj(e: Any?) = e as? JsonObject
        val nodes = obj(obj(obj(obj(json.parseToJsonElement(body))?.get("data"))?.get("viewer"))?.get("lists"))?.get("nodes") as? JsonArray ?: return emptyList()
        return nodes.mapNotNull { n ->
            val o = obj(n) ?: return@mapNotNull null
            val name = (o["name"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            val repos = (obj(o["items"])?.get("nodes") as? JsonArray).orEmpty().mapNotNull { r ->
                val ro = obj(r) ?: return@mapNotNull null
                val full = (ro["nameWithOwner"] as? JsonPrimitive)?.content ?: return@mapNotNull null
                RepoSummary(
                    full, (ro["description"] as? JsonPrimitive)?.takeIf { it.isString }?.content,
                    (obj(ro["primaryLanguage"])?.get("name") as? JsonPrimitive)?.content,
                    (ro["stargazerCount"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0,
                    (ro["forkCount"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0, 0,
                    isPrivate = (ro["isPrivate"] as? JsonPrimitive)?.content == "true",
                    archived = (ro["isArchived"] as? JsonPrimitive)?.content == "true",
                )
            }
            StarList(name, repos, (o["id"] as? JsonPrimitive)?.content.orEmpty())
        }
    }

    private val demoLists by lazy {
        kotlinx.coroutines.flow.MutableStateFlow(listOf(StarList("Compose", ReposDemo.repos.take(2), "d1"), StarList("Tools", ReposDemo.repos.drop(2).take(2), "d2")))
    }

    suspend fun lists(refresh: Boolean = false): List<StarList> {
        if (AppGraph.session.demo) return demoLists.value
        return try {
            parseLists(AppGraph.api.query(LISTS, key = "repos:star-lists").value)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    // no star search in the api, so load them all (max 2000)
    suspend fun allStarred(refresh: Boolean): Loaded<List<RepoSummary>> {
        if (AppGraph.session.demo) return Loaded(ReposDemo.repos, System.currentTimeMillis(), null)
        val all = mutableListOf<RepoSummary>()
        var first: Loaded<List<RepoSummary>>? = null
        for (page in 1..20) {
            val chunk = AppGraph.api.read("/user/starred?per_page=100&page=$page", refresh, parse = ReposJson::repos)
            if (first == null) first = chunk
            all += chunk.value
            if (chunk.value.size < 100) break
        }
        return Loaded(all, first?.fetchedAt ?: System.currentTimeMillis(), first?.stale)
    }

    fun matches(repo: RepoSummary, query: String): Boolean {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val text = listOfNotNull(repo.fullName, repo.description, repo.language).joinToString(" ").lowercase()
        return words.all { it in text }
    }

    private suspend fun mutate(query: String, variables: kotlinx.serialization.json.JsonObject): String {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("query", JsonPrimitive(query)); put("variables", variables)
        }.toString()
        val answer = AppGraph.api.write("POST", "/graphql", body)
        if (answer.contains("\"errors\"")) throw java.io.IOException("GitHub refused")
        return answer
    }

    suspend fun createList(name: String) {
        if (AppGraph.session.demo) { demoLists.value = demoLists.value + StarList(name, emptyList(), "d${demoLists.value.size + 1}"); return }
        mutate(
            "mutation(\$n: String!) { createUserList(input: {name: \$n}) { list { id } } }",
            kotlinx.serialization.json.buildJsonObject { put("n", JsonPrimitive(name)) },
        )
    }

    // replaces the repo's lists, pass all of them
    suspend fun setLists(repo: RepoSummary, listIds: List<String>) {
        if (AppGraph.session.demo) {
            demoLists.value = demoLists.value.map { l ->
                val inside = l.repos.any { it.fullName == repo.fullName }
                when {
                    l.id in listIds && !inside -> l.copy(repos = l.repos + repo)
                    l.id !in listIds && inside -> l.copy(repos = l.repos.filterNot { it.fullName == repo.fullName })
                    else -> l
                }
            }
            return
        }
        val (owner, name) = repo.fullName.split('/')
        val idAnswer = AppGraph.api.query(
            "query(\$o: String!, \$n: String!) { repository(owner: \$o, name: \$n) { id } }",
            kotlinx.serialization.json.buildJsonObject { put("o", JsonPrimitive(owner)); put("n", JsonPrimitive(name)) },
            "repo-id:${repo.fullName}",
        )
        val id = Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(idAnswer.value)?.groupValues?.get(1) ?: throw java.io.IOException("No id")
        mutate(
            "mutation(\$i: ID!, \$l: [ID!]!) { updateUserListsForItem(input: {itemId: \$i, listIds: \$l}) { clientMutationId } }",
            kotlinx.serialization.json.buildJsonObject {
                put("i", JsonPrimitive(id))
                put("l", JsonArray(listIds.map { JsonPrimitive(it) }))
            },
        )
        io.github.professorengineergit.tentako.core.Writes.note()
    }

    suspend fun starred(page: Int, refresh: Boolean): Loaded<Chunk<RepoSummary>> {
        if (AppGraph.session.demo) return Loaded(Chunk(if (page == 1) ReposDemo.repos else emptyList(), more = false), System.currentTimeMillis(), null)
        return AppGraph.api.read("/user/starred?per_page=${ReposSource.PAGE}&page=$page", refresh, parse = ReposJson::repos).chunk()
    }

    /** created in the last [days] days, most stars first */
    fun risingQuery(days: Long, language: String?, today: LocalDate = LocalDate.now()) =
        "created:>${today.minusDays(days)}" + (language?.let { " language:\"$it\"" } ?: "")

    suspend fun rising(days: Long, language: String?, page: Int, refresh: Boolean): Loaded<Chunk<RepoSummary>> {
        val result = ReposSource.search(SearchScope.REPOSITORIES, risingQuery(days, language), "stars:desc", page, refresh)
        val repos = result.value.items.mapNotNull { (it as? SearchHit.RepoHit)?.repo }
        return Loaded(Chunk(repos, result.value.total, more = page < 5 && repos.size >= ReposSource.PAGE), result.fetchedAt, result.stale)
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StarsScreen(main: MainViewModel) {
    var lists by remember { mutableStateOf<List<StarList>>(emptyList()) }
    var listsVersion by remember { mutableStateOf(0) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<RepoSummary?>(null) }
    var creating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(listsVersion) { lists = StarsSource.lists(listsVersion > 0) }
    val model: PagedModel<RepoSummary> = viewModel(key = "repos:stars") { PagedModel { p, r -> StarsSource.starred(p, r) } }
    // loaded on first search
    val everything: LoadModel<List<RepoSummary>> = viewModel(key = "repos:stars:all") { LoadModel(autoLoad = false) { StarsSource.allStarred(it) } }
    val everythingState by everything.state.collectAsStateWithLifecycle()
    LaunchedEffect(query.isNotBlank()) { if (query.isNotBlank() && everythingState.loaded == null && !everythingState.loading) everything.load(false) }
    val canEdit = !AppGraph.session.guest

    fun open(repo: RepoSummary) = main.repos(RepoPaths.repo(repo.fullName))
    val longPress: ((RepoSummary) -> Unit)? = if (canEdit) { r -> editing = r } else null

    ScreenScaffold(
        stringResource(R.string.repos_your_stars), main,
        actions = { IconButton(onClick = { main.webLink = "${Hosts.web}/stars" }) { Icon(TentakoIcons.OpenInNew, stringResource(R.string.open_in_web)) } },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            PillField(
                query, { query = it }, stringResource(R.string.repos_stars_search),
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                trailing = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(androidx.compose.material.icons.Icons.Outlined.Clear, stringResource(R.string.repos_clear_query)) } },
                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
            )
            if (lists.isNotEmpty() || canEdit) {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = chosen == null, onClick = { chosen = null }, label = { Text(stringResource(R.string.repos_stars_all)) }) }
                    items(lists, key = { it.name }) { l ->
                        FilterChip(selected = chosen == l.name, onClick = { chosen = if (chosen == l.name) null else l.name }, label = { Text("${l.name} · ${l.repos.size}") })
                    }
                    if (canEdit) item {
                        androidx.compose.material3.AssistChip(
                            onClick = { creating = true },
                            label = { Text(stringResource(R.string.repos_list_new)) },
                            leadingIcon = { Icon(RepoIcons.Plus, null, Modifier.size(16.dp)) },
                        )
                    }
                }
            }
            val list = lists.firstOrNull { it.name == chosen }
            when {
                query.isNotBlank() -> {
                    val pool = list?.repos ?: everythingState.loaded?.value
                    val hits = pool?.filter { StarsSource.matches(it, query) }
                    when {
                        hits == null && everythingState.problem != null -> Text(
                            everythingState.problem!!.message(), Modifier.padding(24.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        hits == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(32.dp)) }
                        hits.isEmpty() -> Text(stringResource(R.string.repos_stars_none_match), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else -> androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth()) {
                            items(hits, key = { it.fullName }) { repo -> RepoRow(repo, onLongClick = longPress?.let { { it(repo) } }) { open(repo) } }
                        }
                    }
                }
                list == null -> PagedList(model, stringResource(R.string.repos_none_yet), Modifier.fillMaxWidth(), key = { it.fullName }) { repo ->
                    RepoRow(repo, onLongClick = longPress?.let { { it(repo) } }) { open(repo) }
                }
                else -> androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth()) {
                    items(list.repos, key = { it.fullName }) { repo -> RepoRow(repo, onLongClick = longPress?.let { { it(repo) } }) { open(repo) } }
                }
            }
        }
    }

    if (creating) {
        var name by remember { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text(stringResource(R.string.repos_list_new)) },
            text = {
                androidx.compose.material3.OutlinedTextField(name, { name = it.take(32) }, singleLine = true, label = { Text(stringResource(R.string.repos_list_name)) })
            },
            confirmButton = {
                androidx.compose.material3.TextButton(enabled = name.isNotBlank(), onClick = {
                    creating = false
                    scope.launch {
                        runCatching { StarsSource.createList(name.trim()) }
                            .onSuccess { listsVersion++; Snacks.show(Snack(R.string.repos_list_created, listOf(name.trim()))) }
                            .onFailure { Snacks.show(Snack(R.string.repos_lists_failed)) }
                    }
                }) { Text(stringResource(R.string.repos_list_create)) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { creating = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    editing?.let { repo ->
        val start = remember(repo, lists) { lists.filter { l -> l.repos.any { it.fullName == repo.fullName } }.map { it.id }.toSet() }
        var picked by remember(repo, lists) { mutableStateOf(start) }
        val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { editing = null }) {
            Column(Modifier.padding(bottom = 24.dp)) {
                Text(
                    stringResource(R.string.repos_lists_for, repo.fullName), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                if (lists.isEmpty()) Text(
                    stringResource(R.string.repos_lists_none), Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                lists.forEach { l ->
                    androidx.compose.foundation.layout.Row(
                        Modifier.fillMaxWidth().clickable {
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
                            picked = if (l.id in picked) picked - l.id else picked + l.id
                        }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Checkbox(checked = l.id in picked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                        Text(l.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.End) {
                    androidx.compose.material3.TextButton(onClick = { editing = null; creating = true }) { Text(stringResource(R.string.repos_list_new)) }
                    androidx.compose.material3.Button(enabled = picked != start, onClick = {
                        editing = null
                        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                        scope.launch {
                            runCatching { StarsSource.setLists(repo, picked.toList()) }
                                .onSuccess { listsVersion++; Snacks.show(Snack(R.string.repos_lists_saved)) }
                                .onFailure { Snacks.show(Snack(R.string.repos_lists_failed)) }
                        }
                    }) { Text(stringResource(R.string.repos_lists_save)) }
                }
            }
        }
    }
}

@Composable
fun RisingScreen(main: MainViewModel) {
    var days by rememberSaveable { mutableStateOf(7L) }
    var language by rememberSaveable { mutableStateOf<String?>(null) }
    val model: PagedModel<RepoSummary> = viewModel(key = "repos:rising:$days:$language") { PagedModel { p, r -> StarsSource.rising(days, language, p, r) } }
    ScreenScaffold(
        stringResource(R.string.repos_rising), main, subtitle = stringResource(R.string.repos_rising_why),
        actions = { IconButton(onClick = { main.webLink = "${Hosts.web}/trending" }) { Icon(TentakoIcons.OpenInNew, stringResource(R.string.open_in_web)) } },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(1L to R.string.repos_rising_today, 7L to R.string.repos_rising_week, 30L to R.string.repos_rising_month)) { (d, label) ->
                    FilterChip(selected = days == d, onClick = { days = d }, label = { Text(stringResource(label)) })
                }
                items(listOf("Kotlin", "Rust", "TypeScript", "Python", "Go", "Swift")) { l ->
                    FilterChip(selected = language == l, onClick = { language = if (language == l) null else l }, label = { Text(l) })
                }
            }
            PagedList(model, stringResource(R.string.repos_none_yet), Modifier.fillMaxWidth(), key = { it.fullName }) { repo ->
                RepoRow(repo) { main.repos(RepoPaths.repo(repo.fullName)) }
            }
        }
    }
}
