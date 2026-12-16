package io.github.professorengineergit.tentako.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.coil3.Coil3ImageTransformerImpl
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.ImageTransformer
import io.github.professorengineergit.tentako.AppViewModel
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(model: AppViewModel, screen: Screen.Detail) {
    val thread = model.thread
    val web = thread?.webUrl?.takeIf { it != "https://github.com" }
        ?: "https://github.com/${screen.repository}/issues/${screen.number}"
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${screen.repository} #${screen.number}", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { TextButton(onClick = model::back) { Text("← " + stringResource(R.string.back)) } },
                actions = { TextButton(onClick = { model.webLink = web }) { Text(stringResource(R.string.open_in_web)) } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (model.loadingThread) LinearProgressIndicator(Modifier.fillMaxWidth())
            model.threadError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                Button(onClick = model::loadDetail, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(stringResource(R.string.retry))
                }
            }
            if (thread == null) return@Column
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text(thread.title, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${thread.state} · ${thread.author} · ${formatTime(thread.createdAt, model.exactDates)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (thread.body.isNotBlank()) item { Body(thread.body) }
                items(thread.comments) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "${it.author} · ${formatTime(it.createdAt, model.exactDates)}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Body(it.body)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Body(markdown: String) {
    SelectionContainer {
        val type = MaterialTheme.typography
        Markdown(
            content = markdown,
            imageTransformer = CssPixelImages,
            typography = markdownTypography(h1 = type.titleLarge, h2 = type.titleMedium, h3 = type.titleSmall),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Image sizes on the web are CSS pixels. Read them as dp, or badges shrink to unreadable specks. */
private object CssPixelImages : ImageTransformer by Coil3ImageTransformerImpl {
    @Composable
    override fun intrinsicSize(painter: Painter): Size =
        Coil3ImageTransformerImpl.intrinsicSize(painter) * LocalDensity.current.density
}
