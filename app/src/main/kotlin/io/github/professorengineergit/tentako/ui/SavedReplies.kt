package io.github.professorengineergit.tentako.ui

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.features.repos.Listed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

@Serializable
data class SavedReply(val title: String, val body: String, val fromGitHub: Boolean = false)

/** your own replies, kept on the device, plus the saved replies of your GitHub account (read only there) */
object SavedReplies {
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs by lazy { AppGraph.context.getSharedPreferences("saved_replies", Context.MODE_PRIVATE) }
    private val own = MutableStateFlow<List<SavedReply>>(emptyList())
    private val remote = MutableStateFlow<List<SavedReply>>(emptyList())
    private var loaded = false

    val mine: StateFlow<List<SavedReply>> get() { ensure(); return own.asStateFlow() }
    val github: StateFlow<List<SavedReply>> = remote.asStateFlow()

    private fun ensure() {
        if (loaded) return
        loaded = true
        own.value = runCatching { json.decodeFromString<List<SavedReply>>(prefs.getString("own", "[]")!!) }.getOrDefault(emptyList())
    }

    fun add(body: String) {
        ensure()
        val title = body.lineSequence().first { it.isNotBlank() }.trim().removePrefix("#").trim().take(60)
        own.update { list -> (listOf(SavedReply(title, body)) + list.filter { it.body != body }).take(50) }
        save()
    }

    fun remove(reply: SavedReply) {
        own.update { list -> list.filter { it != reply } }
        save()
    }

    private fun save() = prefs.edit { putString("own", json.encodeToString(own.value)) }

    suspend fun refreshFromGitHub() {
        if (AppGraph.session.demo) return
        val body = buildJsonObject {
            put("query", "query { viewer { savedReplies(first: 50) { nodes { title body } } } }")
            put("variables", buildJsonObject { })
        }.toString()
        val answer = runCatching { withContext(Dispatchers.IO) { AppGraph.api.write("POST", "/graphql", body) } }.getOrNull() ?: return
        val nodes = runCatching {
            json.parseToJsonElement(answer).jsonObject["data"]!!.jsonObject["viewer"]!!.jsonObject["savedReplies"]!!.jsonObject["nodes"]!!.jsonArray
        }.getOrNull() ?: return
        remote.value = nodes.mapNotNull { n ->
            val o = n.jsonObject
            val b = o["body"]?.jsonPrimitive?.content ?: return@mapNotNull null
            SavedReply(o["title"]?.jsonPrimitive?.content ?: b.take(40), b, fromGitHub = true)
        }
    }
}

/** button for a composer: pick a saved reply to insert, or keep what you wrote for next time */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SavedRepliesButton(text: String, onInsert: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    IconButton(onClick = { open = true }) { Icon(TentakoIcons.SavedReply, stringResource(R.string.saved_replies)) }
    if (!open) return
    val mine by SavedReplies.mine.collectAsState()
    val github by SavedReplies.github.collectAsState()
    LaunchedEffect(Unit) { SavedReplies.refreshFromGitHub() }
    ModalBottomSheet(onDismissRequest = { open = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.saved_replies), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(enabled = text.isNotBlank(), onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    SavedReplies.add(text)
                }) { Text(stringResource(R.string.saved_replies_keep)) }
            }
            val all = mine + github.filter { g -> mine.none { it.body == g.body } }
            if (all.isEmpty()) {
                Text(
                    stringResource(R.string.saved_replies_empty), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
            }
            LazyColumn(Modifier.heightIn(max = 460.dp).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(all, key = { (if (it.fromGitHub) "g:" else "m:") + it.body.hashCode() }) { reply ->
                    Listed(all.indexOf(reply), all.size) {
                        Row(
                            Modifier.fillMaxWidth().combinedClickable(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    onInsert(reply.body); open = false
                                },
                            ).padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(reply.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    reply.body.replace('\n', ' '), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                                if (reply.fromGitHub) Text(stringResource(R.string.saved_replies_from_github), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            if (!reply.fromGitHub) IconButton(onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                SavedReplies.remove(reply)
                            }) { Icon(TentakoIcons.Close, stringResource(R.string.saved_replies_remove)) }
                        }
                    }
                }
            }
        }
    }
}
