package io.github.professorengineergit.tentako.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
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
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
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
import io.github.professorengineergit.tentako.core.Reason
import io.github.professorengineergit.tentako.core.SubjectKind
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.Demo
import io.github.professorengineergit.tentako.data.Session

/** Unread notifications: how many, and the newest, "Needs you" first. */
class InboxWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(110.dp, 60.dp), DpSize(180.dp, 110.dp), DpSize(250.dp, 110.dp), DpSize(250.dp, 200.dp), DpSize(320.dp, 280.dp)),
    )
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(250.dp, 200.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        WidgetStore.load(context)
        provideContent {
            val snapshot by WidgetStore.snapshot.collectAsState()
            val kind by AppGraph.session.state.collectAsState()
            WidgetTheme { InboxContent(inboxFor(kind, snapshot), kind, interactive = true) }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { WidgetTheme { InboxContent(demoInbox(), Session.Kind.DEMO, interactive = false) } }
    }
}

class InboxWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = InboxWidget()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        Widgets.onWidgetsChanged(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        Widgets.onWidgetRemoved(context)
    }
}

private fun demoInbox(): InboxEntry = WidgetSync.inboxOf(Demo.notifications(), System.currentTimeMillis(), stale = false)

private fun inboxFor(kind: Session.Kind, snapshot: Snapshot): InboxEntry? = when (kind) {
    Session.Kind.DEMO -> demoInbox()
    Session.Kind.ACCOUNT -> snapshot.inbox.takeIf { snapshot.kind == kind }
    Session.Kind.SIGNED_OUT -> null
}

@Composable
private fun InboxContent(inbox: InboxEntry?, kind: Session.Kind, interactive: Boolean) {
    val context = LocalContext.current
    val openInbox = if (interactive) openApp(context) else null
    WidgetSurface(null, padding = 12) {
        if (kind == Session.Kind.SIGNED_OUT) {
            Box(if (openInbox != null) GlanceModifier.fillMaxSize().clickable(openInbox) else GlanceModifier.fillMaxSize()) { SignedOut() }
            return@WidgetSurface
        }
        val compact = LocalSize.current.height < 100.dp
        Header(
            icon = R.drawable.widget_ic_inbox,
            title = context.getString(R.string.widget_inbox_title),
            count = inbox?.let { if (it.more) "${it.unread}+" else it.unread.toString() },
            onClick = openInbox,
        )
        if (compact) {
            UpdatedLine(inbox?.fetchedAt, inbox?.stale == true, GlanceModifier.padding(start = 4.dp, top = 4.dp))
            return@WidgetSurface
        }
        Spacer(GlanceModifier.height(8.dp))
        when {
            inbox == null -> Message(context.getString(R.string.widget_loading), null, null, GlanceModifier.defaultWeight())
            inbox.items.isEmpty() -> Message(
                context.getString(R.string.widget_inbox_empty), context.getString(R.string.widget_inbox_empty_text),
                R.drawable.widget_ic_done, GlanceModifier.defaultWeight(),
            )
            else -> LazyColumn(GlanceModifier.defaultWeight().fillMaxWidth()) {
                items(inbox.items, itemId = { "${it.url}|${it.title}".hashCode().toLong() }) { item ->
                    Column(GlanceModifier.fillMaxWidth().padding(bottom = 4.dp)) { InboxRow(item, interactive) }
                }
            }
        }
        UpdatedLine(inbox?.fetchedAt, inbox?.stale == true, GlanceModifier.padding(start = 4.dp, top = 6.dp))
    }
}

/** Icon, title and a count in a pill. Opens the app. */
@Composable
internal fun Header(icon: Int, title: String, count: String?, onClick: androidx.glance.action.Action?) {
    var modifier = GlanceModifier.fillMaxWidth().padding(start = 4.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
    if (onClick != null) modifier = modifier.clickable(onClick)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(ImageProvider(icon), null, GlanceModifier.size(20.dp), colorFilter = ColorFilter.tint(GlanceTheme.colors.primary))
        Spacer(GlanceModifier.width(8.dp))
        Text(title, GlanceModifier.defaultWeight(), WidgetText.title(), maxLines = 1)
        if (count != null) {
            var pill = GlanceModifier.background(GlanceTheme.colors.primary).padding(horizontal = 9.dp, vertical = 2.dp)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) pill = pill.cornerRadius(12.dp)
            Box(pill, contentAlignment = Alignment.Center) {
                Text(count, style = TextStyle(GlanceTheme.colors.onPrimary, 13.sp, FontWeight.Medium), maxLines = 1)
            }
        }
    }
}

@Composable
private fun InboxRow(item: InboxItem, interactive: Boolean) {
    val context = LocalContext.current
    var modifier = GlanceModifier.fillMaxWidth().background(GlanceTheme.colors.surface).padding(horizontal = 10.dp, vertical = 8.dp)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) modifier = modifier.cornerRadius(14.dp)
    if (interactive) modifier = modifier.clickable(openApp(context, item.url))
    val needsYou = item.reason.needsYou
    Row(modifier, verticalAlignment = Alignment.Top) {
        Image(
            ImageProvider(kindIcon(item.kind)), null, GlanceModifier.size(18.dp).padding(top = 1.dp),
            colorFilter = ColorFilter.tint(if (needsYou) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant),
        )
        Spacer(GlanceModifier.width(10.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(item.title, style = WidgetText.body(), maxLines = 2)
            val place = item.number?.let { "${item.repository} #$it" } ?: item.repository
            val why = reasonText(context, item.reason)
            Row {
                Text(place, GlanceModifier.defaultWeight(), WidgetText.meta(), maxLines = 1)
                if (needsYou && why != null) {
                    Text(" · $why", style = TextStyle(GlanceTheme.colors.primary, 12.sp, FontWeight.Medium), maxLines = 1)
                }
            }
        }
    }
}

private fun reasonText(context: Context, reason: Reason): String? = when (reason) {
    Reason.REVIEW_REQUESTED -> context.getString(R.string.widget_reason_review)
    Reason.MENTION -> context.getString(R.string.widget_reason_mention)
    Reason.ASSIGN -> context.getString(R.string.widget_reason_assign)
    else -> null
}

internal fun kindIcon(kind: SubjectKind): Int = when (kind) {
    SubjectKind.ISSUE -> R.drawable.widget_ic_issue
    SubjectKind.PULL_REQUEST -> R.drawable.widget_ic_pull
    SubjectKind.DISCUSSION -> R.drawable.widget_ic_discussion
    SubjectKind.RELEASE -> R.drawable.widget_ic_release
    SubjectKind.COMMIT -> R.drawable.widget_ic_commit
    SubjectKind.CHECK_SUITE -> R.drawable.widget_ic_checks
    SubjectKind.OTHER -> R.drawable.widget_ic_inbox
}
