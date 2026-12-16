package io.github.professorengineergit.tentako.ui

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.professorengineergit.tentako.AppViewModel
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.core.Notification
import io.github.professorengineergit.tentako.core.Reason
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

private enum class Filter(@StringRes val label: Int, val reason: Reason?) {
    ALL(R.string.all, null),
    REVIEWS(R.string.reviews, Reason.REVIEW_REQUESTED),
    MENTIONS(R.string.mentions, Reason.MENTION),
    ASSIGNED(R.string.assigned, Reason.ASSIGN),
    MINE(R.string.mine, Reason.AUTHOR),
    CI(R.string.ci, Reason.CI),
    WATCHING(R.string.other, Reason.SUBSCRIBED),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(model: AppViewModel) {
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val visible = model.items.filter { filter.reason == null || it.reason == filter.reason }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.inbox)) },
                actions = {
                    TextButton(onClick = model::toggleExactDates) {
                        Text((if (model.exactDates) "✓ " else "") + stringResource(R.string.dates))
                    }
                    TextButton(onClick = model::signOut) { Text(stringResource(R.string.sign_out)) }
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(Filter.entries) {
                    FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(stringResource(it.label)) })
                }
            }
            model.inboxError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            }
            PullToRefreshBox(isRefreshing = model.refreshing, onRefresh = model::refresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize()) {
                    if (visible.isEmpty() && !model.refreshing) {
                        item { Text(stringResource(R.string.empty_inbox), Modifier.padding(24.dp)) }
                    }
                    items(visible, key = { it.id }) { item ->
                        SwipeRow(model, item, Modifier.animateItem())
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

/** Swipe right: done. Swipe left: read. */
@Composable
private fun SwipeRow(model: AppViewModel, item: Notification, modifier: Modifier) {
    val state = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        onDismiss = {
            if (it == SwipeToDismissBoxValue.StartToEnd) {
                model.markDone(item)
            } else {
                model.markRead(item)
                scope.launch { state.reset() }
            }
        },
        backgroundContent = {
            val toRight = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 24.dp),
                contentAlignment = if (toRight) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Text(stringResource(if (toRight) R.string.done else R.string.mark_read))
            }
        },
    ) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .clickable { model.open(item) }.padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            val dot = if (item.unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
            Box(Modifier.padding(top = 6.dp).size(8.dp).background(dot, CircleShape))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.repository + (item.number?.let { " #$it" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (item.unread) FontWeight.SemiBold else FontWeight.Normal,
                )
                Text(
                    formatTime(item.updatedAt, model.exactDates),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

fun formatTime(millis: Long, exact: Boolean): String =
    if (exact) DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))
    else DateUtils.getRelativeTimeSpanString(millis).toString()
