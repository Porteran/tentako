package io.github.professorengineergit.tentako.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.data.AppGraph
import java.text.DateFormat
import java.util.Date

/** top of the app while browsing without an account: how much of GitHub's hourly allowance is left, and a way in */
@Composable
fun GuestBar(main: MainViewModel) {
    val limits by AppGraph.limits.state.collectAsStateWithLifecycle()
    val core = limits["core"]
    val left = core?.remaining ?: 60
    val total = core?.limit ?: 60
    val share by animateFloatAsState(left.toFloat() / total.coerceAtLeast(1), label = "left")
    val colors = MaterialTheme.colorScheme
    val low = left < 10
    Surface(color = colors.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val ring = if (low) colors.error else colors.primary
            val track = colors.outlineVariant
            Canvas(Modifier.size(28.dp)) {
                val stroke = 3.5.dp.toPx()
                drawArc(track, 0f, 360f, false, style = Stroke(stroke))
                drawArc(ring, -90f, 360f * share, false, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(stringResource(R.string.guest_title), style = MaterialTheme.typography.titleSmall)
                val reset = core?.resetAt?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)) }
                Text(
                    if (reset != null) stringResource(R.string.guest_left_until, left, total, reset) else stringResource(R.string.guest_left, left, total),
                    style = MaterialTheme.typography.labelMedium, color = if (low) colors.error else colors.onSurfaceVariant,
                )
            }
            FilledTonalButton(onClick = main::leaveGuest) { Text(stringResource(R.string.guest_sign_in)) }
        }
    }
}
