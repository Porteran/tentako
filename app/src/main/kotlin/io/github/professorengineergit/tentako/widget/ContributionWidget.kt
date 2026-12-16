package io.github.professorengineergit.tentako.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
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
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.text.Text
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.Session
import java.text.NumberFormat
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.launch

/** GitHub's contribution graph of one or several people, stacked. */
class ContributionWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(
            DpSize(120.dp, 60.dp), DpSize(200.dp, 60.dp), DpSize(280.dp, 60.dp), DpSize(360.dp, 60.dp),
            DpSize(120.dp, 130.dp), DpSize(200.dp, 130.dp), DpSize(280.dp, 130.dp), DpSize(360.dp, 130.dp),
            DpSize(200.dp, 220.dp), DpSize(280.dp, 220.dp), DpSize(360.dp, 220.dp), DpSize(360.dp, 320.dp),
        ),
    )
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(300.dp, 120.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        WidgetStore.load(context)
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            val configs by WidgetStore.configs.collectAsState()
            val snapshot by WidgetStore.snapshot.collectAsState()
            val kind by AppGraph.session.state.collectAsState()
            WidgetTheme { GraphWidgetContent(configs[appWidgetId] ?: GraphConfig(), snapshot, kind, interactive = true) }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent {
            WidgetTheme {
                GraphWidgetContent(GraphConfig(weeks = 52, showLogin = false), Snapshot(), Session.Kind.DEMO, interactive = false)
            }
        }
    }
}

class ContributionWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ContributionWidget()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        Widgets.onWidgetsChanged(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        AppGraph.scope.launch {
            WidgetStore.load(context)
            WidgetStore.removeConfigs(appWidgetIds)
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        Widgets.onWidgetRemoved(context)
    }
}

/** The whole widget. Also drawn by the configuration screen as its live preview. */
@Composable
internal fun GraphWidgetContent(config: GraphConfig, snapshot: Snapshot, kind: Session.Kind, interactive: Boolean) {
    val context = LocalContext.current
    val entries: Map<String, CalendarEntry> = when (kind) {
        Session.Kind.DEMO -> config.logins.associateWith { WidgetSync.demoCalendar(it) }
        Session.Kind.ACCOUNT -> if (snapshot.kind == kind) snapshot.calendars else emptyMap()
        Session.Kind.SIGNED_OUT -> emptyMap()
    }
    val logins = config.logins.ifEmpty { listOf(GraphConfig.ME) }
    val first = entries[logins.first()]
    val onClick = if (!interactive) null else openApp(context, profileUrl(first, kind))
    WidgetSurface(onClick, padding = PADDING) {
        if (kind == Session.Kind.SIGNED_OUT) {
            SignedOut()
            return@WidgetSurface
        }
        val size = LocalSize.current
        val width = size.width.value - 2 * PADDING
        val stale = logins.mapNotNull { entries[it] }.filter { it.hasData }
        val oldest = stale.minOfOrNull { it.fetchedAt }
        val footer = updatedText(context, oldest, stale.any { it.stale })
        val header = config.showLogin || config.showTotal
        val headerHeight = if (header) HEADER else 0f
        val available = size.height.value - 2 * PADDING - (if (footer != null) FOOTER else 0f)
        // As many people as fit with squares of at least 4 dp; the rest waits for a larger widget.
        val fits = ((available + BETWEEN) / (headerHeight + 7 * 4f + BETWEEN)).toInt()
        val shown = logins.take(max(1, min(logins.size, fits)))
        val blockHeight = (available - BETWEEN * (shown.size - 1)) / shown.size
        Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            shown.forEachIndexed { index, login ->
                if (index > 0) Spacer(GlanceModifier.height(BETWEEN.dp))
                GraphBlock(login, entries[login], config, kind, width, blockHeight - headerHeight, header, interactive)
            }
            if (footer != null) {
                Spacer(GlanceModifier.height(6.dp))
                Text(footer, style = WidgetText.small(), maxLines = 1)
            }
        }
    }
}

@Composable
private fun GraphBlock(
    login: String,
    entry: CalendarEntry?,
    config: GraphConfig,
    kind: Session.Kind,
    width: Float,
    graphHeight: Float,
    header: Boolean,
    interactive: Boolean,
) {
    val context = LocalContext.current
    val modifier = if (interactive) GlanceModifier.fillMaxWidth().clickable(openApp(context, profileUrl(entry, kind)))
    else GlanceModifier.fillMaxWidth()
    val wanted = if (config.weeks >= 52) entry?.weeks?.size ?: 53 else config.weeks
    val columns = ContributionGraph.weeksThatFit(width, wanted)
    val weeks = entry?.weeks?.let { ContributionGraph.lastWeeks(it, columns) }.orEmpty()
    val name = entry?.login ?: login.ifEmpty { null }
    Column(modifier) {
        if (header) {
            Row(GlanceModifier.fillMaxWidth().height((HEADER - 6).dp), verticalAlignment = Alignment.CenterVertically) {
                if (config.showLogin) {
                    Text(name ?: context.getString(R.string.widget_you), GlanceModifier.defaultWeight(), WidgetText.label(), maxLines = 1)
                }
                if (config.showTotal && entry != null && entry.hasData) {
                    val all = weeks.size >= entry.weeks.size && weeks.size >= 52
                    val count = if (all) entry.total else weeks.sumOf { w -> w.sumOf { it.count } }
                    val text = totalText(context, count, weeks.size, all, short = width < 220 && config.showLogin)
                    Text(text, style = WidgetText.meta(), maxLines = 1)
                }
            }
            Spacer(GlanceModifier.height(6.dp))
        }
        val problem = when {
            entry == null -> context.getString(R.string.widget_loading)
            entry.problem == GraphProblem.NOT_FOUND -> context.getString(R.string.widget_user_not_found, login)
            entry.problem == GraphProblem.SIGN_IN -> context.getString(R.string.widget_sign_in)
            !entry.hasData -> context.getString(R.string.widget_waiting)
            else -> null
        }
        if (problem != null) {
            Box(GlanceModifier.fillMaxWidth().height(min(graphHeight, 7 * 12f).dp), contentAlignment = Alignment.CenterStart) {
                Text(problem, style = WidgetText.meta(), maxLines = 2)
            }
        } else {
            Graph(entry!!, weeks, config.colors, width, graphHeight, name, columns)
        }
    }
}

@Composable
private fun Graph(entry: CalendarEntry, weeks: List<List<StoredDay>>, colors: GraphColors, width: Float, height: Float, name: String?, columns: Int) {
    val context = LocalContext.current
    // Squares no larger than 24 dp, so a short period on a wide widget stays a graph and not tiles.
    val gap = ContributionGraph.GAP
    val pitch = min(min((width + gap) / weeks.size.coerceAtLeast(1), height / (7 - gap)), 24f)
    val w = pitch * (weeks.size - gap)
    val h = pitch * (7 - gap)
    val key = "${entry.login}|${weeks.lastOrNull()?.lastOrNull()?.date}|${entry.total}|$columns|$colors|"
    val description = context.getString(R.string.widget_graph_description, name ?: context.getString(R.string.widget_you))
    Box(GlanceModifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(GlanceModifier.size(w.dp, h.dp)) {
            ContributionGraph.layers(colors, GlanceTheme.colors).forEachIndexed { index, layer ->
                Image(
                    ImageProvider(ContributionGraph.mask(key + index, weeks, layer.alphas)),
                    contentDescription = if (index == 0) description else null,
                    modifier = GlanceModifier.size(w.dp, h.dp),
                    contentScale = ContentScale.FillBounds,
                    colorFilter = ColorFilter.tint(layer.color),
                )
            }
        }
    }
}

private fun totalText(context: Context, count: Int, weeks: Int, all: Boolean, short: Boolean): String {
    val number = NumberFormat.getIntegerInstance().format(count)
    return when {
        short -> number
        all -> context.resources.getQuantityString(R.plurals.widget_total_year, count, number)
        else -> context.resources.getQuantityString(R.plurals.widget_total_weeks, count, number, weeks)
    }
}

/** The person's GitHub profile; the demo has none, so it opens the app. */
private fun profileUrl(entry: CalendarEntry?, kind: Session.Kind): String? =
    entry?.login?.takeIf { kind == Session.Kind.ACCOUNT }?.let { "https://github.com/$it" }

private const val PADDING = 14
private const val HEADER = 24f
private const val FOOTER = 20f
private const val BETWEEN = 12f
