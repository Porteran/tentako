package io.github.professorengineergit.tentako.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikepenz.markdown.coil3.Coil3ImageTransformerImpl
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.ImageTransformer
import io.github.professorengineergit.tentako.core.Images
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.ImageMode

/** GitHub-flavoured Markdown with SVG, tables and task lists, following the image setting. */
@Composable
fun MarkdownText(markdown: String, modifier: Modifier = Modifier) {
    val settings = LocalSettings.current
    val network by AppGraph.connectivity.state.collectAsStateWithLifecycle()
    val loadImages = when (settings.images) {
        ImageMode.ALWAYS -> true
        ImageMode.UNMETERED -> network.unmetered
        ImageMode.NEVER -> false
    }
    val content = remember(markdown, loadImages) { if (loadImages) markdown else Images.asLinks(markdown) }
    val type = MaterialTheme.typography
    SelectionContainer {
        Markdown(
            content = content,
            imageTransformer = CssPixelImages,
            typography = markdownTypography(h1 = type.titleLarge, h2 = type.titleMedium, h3 = type.titleSmall),
            modifier = modifier.fillMaxWidth(),
        )
    }
}

/** Image sizes on the web are CSS pixels. Read them as dp, or badges shrink to unreadable specks. */
private object CssPixelImages : ImageTransformer by Coil3ImageTransformerImpl {
    @Composable
    override fun intrinsicSize(painter: Painter): Size =
        Coil3ImageTransformerImpl.intrinsicSize(painter) * LocalDensity.current.density
}
