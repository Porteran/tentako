package io.github.professorengineergit.tentako.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.Demo
import io.github.professorengineergit.tentako.data.Session

/** Pull requests that wait for the user's review: how many, and the top three. */
class ReviewsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(
            DpSize(110.dp, 50.dp), DpSize(110.dp, 110.dp), DpSize(140.dp, 150.dp), DpSize(140.dp, 200.dp),
            DpSize(200.dp, 110.dp), DpSize(200.dp, 150.dp), DpSize(250.dp, 110.dp), DpSize(250.dp, 180.dp),
        ),
    )
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(180.dp, 180.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        WidgetStore.load(context)
        provideContent {
            val snapshot by WidgetStore.snapshot.collectAsState()
            val kind by AppGraph.session.state.collectAsState()
            WidgetTheme { ReviewsContent(reviewsFor(kind, snapshot), kind, interactive = true) }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { WidgetTheme { ReviewsContent(demoReviews(), Session.Kind.DEMO, interactive = false) } }
    }
}

class ReviewsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ReviewsWidget()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        Widgets.onWidgetsChanged(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        Widgets.onWidgetRemoved(context)
    }
}

private fun demoReviews(): ReviewsEntry {
    val items = Demo.work(WidgetSync.REVIEWS_QUERY)
    return ReviewsEntry(items.size, items.take(3).map(ReviewItem::of), System.currentTimeMillis(), stale = false)
}

private fun reviewsFor(kind: Session.Kind, snapshot: Snapshot): ReviewsEntry? = when (kind) {
    Session.Kind.DEMO -> demoReviews()
    Session.Kind.ACCOUNT -> snapshot.reviews.takeIf { snapshot.kind == kind }
    Session.Kind.SIGNED_OUT -> null
}

@Composable
private fun ReviewsContent(reviews: ReviewsEntry?, kind: Session.Kind, interactive: Boolean) {
    val context = LocalContext.current
    val open = if (interactive) openApp(context) else null
    WidgetSurface(open, padding = 14) {
        if (kind == Session.Kind.SIGNED_OUT) {
            SignedOut()
            return@WidgetSurface
        }
        val size = LocalSize.current
        if (size.height < 100.dp) {
            // One row: icon, number, label.
            Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Image(ImageProvider(R.drawable.widget_ic_review), null, GlanceModifier.size(22.dp), colorFilter = ColorFilter.tint(GlanceTheme.colors.primary))
                Spacer(GlanceModifier.width(10.dp))
                Text(reviews?.count?.toString() ?: "–", style = TextStyle(GlanceTheme.colors.onSurface, 26.sp, FontWeight.Medium), maxLines = 1)
                Spacer(GlanceModifier.width(8.dp))
                Text(label(context, reviews), GlanceModifier.defaultWeight(), WidgetText.meta(), maxLines = 2)
            }
            return@WidgetSurface
        }
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                reviews?.count?.toString() ?: "–", GlanceModifier.defaultWeight(),
                TextStyle(GlanceTheme.colors.onSurface, 34.sp, FontWeight.Medium), maxLines = 1,
            )
            Image(ImageProvider(R.drawable.widget_ic_review), null, GlanceModifier.size(24.dp), colorFilter = ColorFilter.tint(GlanceTheme.colors.primary))
        }
        Text(label(context, reviews), style = WidgetText.meta(), maxLines = 1)
        Spacer(GlanceModifier.height(10.dp))
        Column(GlanceModifier.defaultWeight().fillMaxWidth()) {
            val rows = ((size.height.value - 100) / 24).toInt().coerceIn(0, 3)
            reviews?.items?.take(rows)?.forEach { item ->
                var modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp)
                if (interactive) modifier = modifier.clickable(openApp(context, item.url))
                Row(modifier, verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        ImageProvider(R.drawable.widget_ic_pull), null, GlanceModifier.size(14.dp),
                        colorFilter = ColorFilter.tint(if (item.draft) GlanceTheme.colors.onSurfaceVariant else GlanceTheme.colors.primary),
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    Text(item.title, GlanceModifier.defaultWeight(), WidgetText.body().copy(fontSize = 13.sp), maxLines = 1)
                }
            }
        }
        UpdatedLine(reviews?.fetchedAt, reviews?.stale == true)
    }
}

private fun label(context: Context, reviews: ReviewsEntry?): String = when {
    reviews == null -> context.getString(R.string.widget_loading)
    reviews.count == 0 -> context.getString(R.string.widget_reviews_none)
    else -> context.resources.getQuantityString(R.plurals.widget_reviews_count, reviews.count)
}
