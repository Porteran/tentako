package io.github.professorengineergit.tentako.features.pulls

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** where you were in a pull request's diff, per head commit: a new push starts from the top again */
internal object DiffResume {
    private val prefs by lazy { AppGraph.context.getSharedPreferences("diff_resume", Context.MODE_PRIVATE) }

    data class Spot(val path: String, val row: Int, val offset: Int)

    fun get(key: String): Spot? = prefs.getString(key, null)?.split('\u0000')?.takeIf { it.size == 3 }?.let {
        Spot(it[0], it[1].toIntOrNull() ?: 0, it[2].toIntOrNull() ?: 0)
    }

    fun put(key: String, spot: Spot?) = prefs.edit {
        if (spot == null) remove(key) else putString(key, listOf(spot.path, spot.row, spot.offset).joinToString("\u0000"))
        // keep it small: the last 200 pull requests
        val all = prefs.all.keys
        if (all.size > 200) all.take(all.size - 200).forEach(::remove)
    }
}

/**
 * Brings you back to the line you were reading and says so in a small pill with a way back to the top. Saves
 * the spot while you scroll.
 */
@Composable
internal fun BoxScope.ResumeDiff(key: String?, pane: DiffPaneState, views: List<FileView>) {
    if (key == null || views.isEmpty()) return
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var resumedAt by remember(key) { mutableStateOf<String?>(null) }
    var restored by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key, pane.rows.isNotEmpty()) {
        if (restored || pane.rows.isEmpty()) return@LaunchedEffect
        restored = true
        val spot = DiffResume.get(key) ?: return@LaunchedEffect
        val file = views.indexOfFirst { it.path == spot.path }.takeIf { it >= 0 } ?: return@LaunchedEffect
        val header = pane.indexOf(file)
        if (header + spot.row <= 1) return@LaunchedEffect
        pane.list.scrollToItem(header + spot.row, spot.offset)
        resumedAt = spot.path.substringAfterLast('/')
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        delay(5000)
        resumedAt = null
    }
    LaunchedEffect(key) {
        @OptIn(kotlinx.coroutines.FlowPreview::class)
        snapshotFlow { pane.list.firstVisibleItemIndex to pane.list.firstVisibleItemScrollOffset }
            .distinctUntilChanged().debounce(400).collect { (index, offset) ->
                if (!restored) return@collect
                val file = pane.currentFile()
                val view = views.getOrNull(file) ?: return@collect
                val header = pane.indexOf(file)
                DiffResume.put(key, if (index <= 1) null else DiffResume.Spot(view.path, (index - header).coerceAtLeast(0), offset))
            }
    }
    AnimatedVisibility(
        resumedAt != null, Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp),
        enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 6.dp) {
            Row(Modifier.padding(start = 18.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.pulls_resumed_at, resumedAt.orEmpty()), style = MaterialTheme.typography.labelLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                TextButton(onClick = {
                    resumedAt = null
                    scope.launch { pane.list.animateScrollToItem(0) }
                }) { Text(stringResource(R.string.pulls_resumed_top), color = MaterialTheme.colorScheme.inversePrimary) }
            }
        }
    }
}
