package io.github.professorengineergit.tentako.widget

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import androidx.glance.appwidget.GlanceAppWidgetManager
import io.github.professorengineergit.tentako.data.AppGraph
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** Home screen widgets: contribution graph, inbox and review requests. */
object Widgets {
    private val watching = AtomicBoolean(false)

    /**
     * Loads new data for every widget and redraws them. Each login is asked for once, however
     * many widgets show it, and contribution graphs at most once an hour.
     */
    suspend fun refreshAll(context: Context) {
        watchSession(context)
        WidgetSync.refresh(context.applicationContext)
        publishPreviews(context.applicationContext)
    }

    /** A widget was added or the system asked for an update. */
    internal fun onWidgetsChanged(context: Context) {
        watchSession(context)
        WidgetSync.schedule(context)
        WidgetSync.refreshSoon(context)
    }

    /** The last widget of one kind is gone; stop refreshing once there are none at all. */
    internal fun onWidgetRemoved(context: Context) {
        AppGraph.scope.launch { if (!WidgetSync.anyWidgets(context)) WidgetSync.cancel(context) }
    }

    /** Signing in, out or into the demo changes what every widget shows, right away. */
    private fun watchSession(context: Context) {
        if (!watching.compareAndSet(false, true)) return
        val app = context.applicationContext
        AppGraph.scope.launch {
            AppGraph.session.state.drop(1).collect {
                if (WidgetSync.anyWidgets(app)) WidgetSync.refresh(app)
            }
        }
    }

    /** The widget picker shows real previews from Android 15 on. GitHub data never goes into them. */
    private suspend fun publishPreviews(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val prefs = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)
        val version = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        if (prefs.getLong("previews", 0) == version) return
        val manager = GlanceAppWidgetManager(context)
        val results = listOf(
            ContributionWidgetReceiver::class, InboxWidgetReceiver::class, ReviewsWidgetReceiver::class,
        ).map { runCatching { manager.setWidgetPreviews(it) }.getOrNull() }
        // Android limits how often previews may be set; try again next time if it said no.
        if (results.all { it == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS }) {
            prefs.edit { putLong("previews", version) }
        }
    }
}
