package io.github.professorengineergit.tentako.ui

import io.github.professorengineergit.tentako.core.Hosts
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import io.github.professorengineergit.tentako.core.Comment
import io.github.professorengineergit.tentako.features.repos.Avatar
import io.github.professorengineergit.tentako.features.repos.profileTap
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.core.ItemState
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.Outbox
import io.github.professorengineergit.tentako.features.Action
import io.github.professorengineergit.tentako.features.Features
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DetailScreen(model: DetailViewModel, main: MainViewModel, focusComment: Long? = null) {
    val state by model.state.collectAsStateWithLifecycle()
    KeepFresh(
        state.loaded?.fetchedAt, failed = state.loaded == null && state.problem != null, busy = state.loading,
        scopes = remember(model) { setOf(io.github.professorengineergit.tentako.data.Freshness.thread(model.repository, model.number)) },
    ) { model.revalidate(it) }
    val context = LocalContext.current
    val thread = state.loaded?.value
    val webUrl = thread?.webUrl ?: "${Hosts.web}/${model.repository}/issues/${model.number}"
    var composing by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Outbox.Kind?>(null) }
    val draftBumps by AppGraph.drafts.changes.collectAsStateWithLifecycle()
    val draft = remember(composing, draftBumps) { AppGraph.drafts.get(model.draftKey) }
    var sheet by remember { mutableStateOf<Action?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = { main.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                title = {
                    Text("${model.repository} #${model.number}", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                actions = {
                    IconButton(onClick = { main.webLink = webUrl }) { Icon(TentakoIcons.OpenInNew, stringResource(R.string.open_in_web)) }
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, webUrl)
                        context.startActivity(Intent.createChooser(send, null))
                    }) { Icon(Icons.Filled.Share, stringResource(R.string.share)) }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.more)) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            val current = state.state
                            if (thread != null && current != null) {
                                if (current == ItemState.OPEN || current == ItemState.DRAFT) {
                                    DropdownMenuItem(text = { Text(stringResource(if (thread.isPullRequest) R.string.close_pull_request else R.string.close_completed)) }, onClick = {
                                        menu = false
                                        if (thread.isPullRequest) confirm = Outbox.Kind.CLOSE else model.change(Outbox.Kind.CLOSE)
                                    })
                                    if (!thread.isPullRequest) {
                                        DropdownMenuItem(text = { Text(stringResource(R.string.close_not_planned)) }, onClick = {
                                            menu = false
                                            model.change(Outbox.Kind.CLOSE_NOT_PLANNED)
                                        })
                                    }
                                } else if (current != ItemState.MERGED) {
                                    DropdownMenuItem(text = { Text(stringResource(R.string.reopen)) }, onClick = {
                                        menu = false
                                        model.change(Outbox.Kind.REOPEN)
                                    })
                                }
                            }
                            thread?.let { t ->
                                Features.all.flatMap { it.threadActions(t) }.forEach { action ->
                                    DropdownMenuItem(text = { Text(stringResource(action.label)) }, onClick = {
                                        menu = false
                                        if (action.sheet != null) sheet = action else action.run(main)
                                    })
                                }
                            }
                            DropdownMenuItem(text = { Text(stringResource(R.string.copy_link)) }, onClick = {
                                menu = false
                                context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("link", webUrl))
                            })
                        }
                    }
                },
            )
        },
        bottomBar = {
            val block = thread?.let { t -> Features.all.firstNotNullOfOrNull { it.commentBlock(t) } }
            if (thread != null && block != null) {
                Surface(tonalElevation = 3.dp, modifier = Modifier.navigationBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(io.github.professorengineergit.tentako.features.issues.IssueIcons.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(block, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            } else if (thread != null) {
                Surface(tonalElevation = 3.dp, modifier = Modifier.navigationBarsPadding()) {
                    Row(Modifier.fillMaxWidth().clickable { composing = true }.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (draft.isBlank()) stringResource(R.string.write_comment) else stringResource(R.string.continue_draft),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                        )
                        Icon(Icons.AutoMirrored.Filled.Send, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
    ) { padding ->
        RefreshBox(
            isRefreshing = state.loading && thread != null, onRefresh = { model.load(refresh = true) },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            when {
                thread == null && state.problem != null -> EmptyState(
                    TentakoIcons.CloudOff, state.problem!!.message(), stringResource(R.string.not_saved_yet),
                    stringResource(R.string.retry),
                ) { model.load(refresh = true) }
                thread == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { TentakoLoader() }
                else -> {
                val list = rememberLazyListState()
                val extras = Features.all.flatMap { it.entries(thread, main) }.sortedBy { it.time }
                var focused by rememberSaveable(focusComment) { mutableStateOf(false) }
                LaunchedEffect(thread.comments, focusComment) {
                    if (focused || focusComment == null) return@LaunchedEffect
                    val i = thread.comments.indexOfFirst { it.id == focusComment }
                    if (i >= 0) { list.animateScrollToItem(i + 1); focused = true }
                }
                LazyColumn(
                    Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 840.dp), state = list,
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    item {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            StaleBanner(state.loaded?.stale, state.loaded?.fetchedAt)
                            val shownState = state.state ?: thread.state
                            // closed issues get the same woven field of their mark as merged pull requests
                            Box(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                                if (!thread.isPullRequest && (shownState == ItemState.CLOSED || shownState == ItemState.NOT_PLANNED)) {
                                    StateField(
                                        stateIcon(shownState, false), LocalStateColors.current.of(shownState),
                                        Modifier.matchParentSize(), celebrate = state.changing,
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(thread.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        StatePill(shownState, thread.isPullRequest)
                                        Row(
                                            Modifier.padding(start = 10.dp).clip(RoundedCornerShape(12.dp)).profileTap(thread.author, true).padding(2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Avatar(thread.author, null, 20.dp)
                                            Text(
                                                stringResource(R.string.opened_by, thread.author, timeText(thread.createdAt)),
                                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(start = 6.dp),
                                            )
                                        }
                                        RoleBadge(thread.authorAssociation, author = false, Modifier.padding(start = 6.dp))
                                        Spacer(Modifier.weight(1f))
                                        if (thread.body.isNotBlank()) {
                                            val opening = remember(thread) { Comment(thread.author, thread.body, thread.createdAt, url = thread.webUrl) }
                                            CommentMenu(Features.all.flatMap { it.commentActions(thread, opening) }, main) { sheet = it }
                                        }
                                    }
                                }
                            }
                            if (thread.labels.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    thread.labels.forEach { l ->
                                        LabelChip(l.name, l.color, Modifier.clip(RoundedCornerShape(50)).clickable(onClickLabel = l.name) {
                                            main.openLink("${Hosts.web}/${thread.repository}/labels/${android.net.Uri.encode(l.name)}")
                                        })
                                    }
                                }
                            }
                            if (thread.body.isNotBlank()) MarkdownText(thread.body) else Text(
                                stringResource(R.string.no_description), color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        // PR details, assignees, checks etc. come from the features
                        Features.all.forEach { it.ThreadSection(thread, main) }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    items(extras.filter { it.time < (thread.comments.firstOrNull()?.createdAt ?: Long.MAX_VALUE) }, key = { it.key }) { e ->
                        e.content()
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    itemsIndexed(thread.comments, key = { i, c -> if (c.id != 0L) c.id else i.toLong() }) { i, comment ->
                        Column(
                            Modifier.then(if (comment.id != 0L && comment.id == focusComment) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)) else Modifier)
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Row(
                                    Modifier.weight(1f, fill = false).clip(RoundedCornerShape(12.dp)).profileTap(comment.author, true).padding(2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Avatar(comment.author, null, 24.dp)
                                    Text(
                                        comment.author, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp),
                                    )
                                }
                                Text(
                                    " · " + timeText(comment.createdAt) + if (comment.edited) " · " + stringResource(R.string.comment_edited) else "",
                                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                )
                                RoleBadge(comment.association, author = comment.author == thread.author, Modifier.padding(start = 6.dp))
                                Spacer(Modifier.weight(1f))
                                CommentMenu(Features.all.flatMap { it.commentActions(thread, comment) }, main) { sheet = it }
                            }
                            val body: @Composable () -> Unit = { MarkdownText(comment.body) }
                            if (Features.all.none { it.CommentBody(thread, comment, body) }) body()
                            Features.all.forEach { it.CommentFooter(thread, comment, main) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val until = thread.comments.getOrNull(i + 1)?.createdAt ?: Long.MAX_VALUE
                        extras.filter { it.time >= comment.createdAt && it.time < until }.forEach { e ->
                            androidx.compose.runtime.key(e.key) { e.content() }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                    items(state.pending, key = { it.id }) { pending -> PendingComment(pending, model) }
                }
                }
            }
        }
    }

    sheet?.let { action -> ActionSheet(action) { sheet = null } }
    if (composing) Composer(model, onDismiss = { composing = false }, onUploadOnWeb = { main.webLink = webUrl })
    confirm?.let { kind ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.confirm_close_pr)) },
            text = { Text(stringResource(R.string.confirm_close_pr_text, "${model.repository} #${model.number}")) },
            confirmButton = { TextButton(onClick = { model.change(kind); confirm = null }) { Text(stringResource(R.string.close_pr)) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** our comment that isn't on GitHub yet */
@Composable
private fun PendingComment(item: Outbox.Pending, model: DetailViewModel) {
    val online by AppGraph.connectivity.state.collectAsStateWithLifecycle()
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(16.dp), modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                when {
                    item.error != null -> stringResource(R.string.pending_failed, item.error)
                    !online.online -> stringResource(R.string.pending_offline)
                    item.notBefore > System.currentTimeMillis() -> stringResource(R.string.pending_soon)
                    else -> stringResource(R.string.pending_sending)
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (item.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val change = item.kind != Outbox.Kind.COMMENT
            if (change) Text(stringResource(when (item.kind) {
                Outbox.Kind.REOPEN -> R.string.reopen
                Outbox.Kind.CLOSE_NOT_PLANNED -> R.string.close_not_planned
                else -> R.string.close_completed
            }), style = MaterialTheme.typography.bodyMedium)
            else MarkdownText(item.body.orEmpty())
            Row {
                if (item.error != null) TextButton(onClick = { model.retry(item.id) }) { Text(stringResource(R.string.retry)) }
                TextButton(onClick = { model.discard(item) }) { Text(stringResource(if (change) R.string.discard else R.string.back_to_draft)) }
            }
        }
    }
}

/** draft is saved while typing; send is undoable for a few seconds */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Composer(model: DetailViewModel, onDismiss: () -> Unit, onUploadOnWeb: () -> Unit) {
    val drafts = AppGraph.drafts
    var text by rememberSaveable { mutableStateOf(drafts.get(model.draftKey)) }
    var preview by rememberSaveable { mutableStateOf(false) }
    var attach by remember { mutableStateOf(false) }
    val context = LocalContext.current
    LaunchedEffect(text) {
        delay(300)
        drafts.put(model.draftKey, text)
    }
    ModalBottomSheet(
        onDismissRequest = {
            drafts.put(model.draftKey, text)
            onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(selected = !preview, onClick = { preview = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                    Text(stringResource(R.string.write))
                }
                SegmentedButton(selected = preview, onClick = { preview = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                    Text(stringResource(R.string.preview))
                }
            }
            if (preview) {
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    if (text.isBlank()) Text(stringResource(R.string.nothing_to_preview), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else MarkdownText(text)
                }
            } else {
                TextField(
                    shape = MaterialTheme.shapes.extraLarge, colors = softFieldColors(),
                    value = text, onValueChange = { text = it }, minLines = 6, maxLines = 14,
                    placeholder = { Text(stringResource(R.string.comment_placeholder)) }, modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { attach = true }) { Icon(TentakoIcons.Attach, stringResource(R.string.attach)) }
                SavedRepliesButton(text) { reply -> text += (if (text.isEmpty() || text.endsWith("\n")) "" else "\n\n") + reply; preview = false }
                Text(
                    if (text.isBlank()) "" else stringResource(R.string.draft_saved),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                )
                Button(onClick = { model.send(text); text = ""; onDismiss() }, enabled = text.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.comment))
                }
            }
        }
    }
    if (attach) {
        // no upload API for apps, so explain and offer the two workarounds
        AlertDialog(
            onDismissRequest = { attach = false },
            title = { Text(stringResource(R.string.attach_title)) },
            text = { Text(stringResource(R.string.attach_text)) },
            confirmButton = {
                TextButton(onClick = {
                    attach = false
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("comment", text))
                    drafts.put(model.draftKey, text)
                    Snacks.show(Snack(R.string.copied_for_web))
                    onUploadOnWeb()
                }) { Text(stringResource(R.string.attach_on_web)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    attach = false
                    text += (if (text.isEmpty() || text.endsWith("\n")) "" else "\n") + "[](https://)"
                }) { Text(stringResource(R.string.attach_link)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionSheet(action: Action, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        action.sheet?.invoke(onDismiss)
    }
}

@Composable
private fun CommentMenu(actions: List<Action>, main: MainViewModel, onSheet: (Action) -> Unit) {
    if (actions.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Filled.MoreVert, stringResource(R.string.more), Modifier.size(18.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { action ->
                DropdownMenuItem(text = { Text(stringResource(action.label)) }, onClick = {
                    open = false
                    if (action.sheet != null) onSheet(action) else action.run(main)
                })
            }
        }
    }
}

/** owner, member... like on github. [author] also marks the thread's opener */
@Composable
fun RoleBadge(association: String, author: Boolean, modifier: Modifier = Modifier) {
    val role = when (association) {
        "OWNER" -> R.string.role_owner
        "MEMBER" -> R.string.role_member
        "COLLABORATOR" -> R.string.role_collaborator
        "CONTRIBUTOR" -> R.string.role_contributor
        else -> if (author) R.string.role_author else return
    }
    Surface(
        shape = RoundedCornerShape(50), color = Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = modifier,
    ) {
        Text(
            stringResource(role), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}
