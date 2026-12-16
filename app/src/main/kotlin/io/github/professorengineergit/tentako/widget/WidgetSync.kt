package io.github.professorengineergit.tentako.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.professorengineergit.tentako.core.GitHubException
import io.github.professorengineergit.tentako.core.Notification
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.Demo
import io.github.professorengineergit.tentako.data.Session
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Loads what the widgets show. Every login is asked for once per refresh, however many widgets
 * show it, and contribution graphs at most once an hour. The inbox and review requests go
 * through the HTTP cache, so an unchanged answer (HTTP 304) costs nothing against the limit.
 */
object WidgetSync {
    private val lock = Mutex()

    /** Contributions change slowly and GraphQL has no ETags, so they are asked for at most hourly. */
    private const val CALENDAR_MAX_AGE = 55 * 60_000L
    /** A login that does not exist, or a failed attempt, is tried again only after this. */
    private const val RETRY_AFTER = 6 * 60 * 60_000L
    private const val FAILED_RETRY_AFTER = 15 * 60_000L

    const val REVIEWS_QUERY = "is:open is:pr archived:false review-requested:@me"

    private val widgets: List<Class<out GlanceAppWidget>> =
        listOf(ContributionWidget::class.java, InboxWidget::class.java, ReviewsWidget::class.java)

    suspend fun refresh(context: Context) = lock.withLock {
        WidgetStore.load(context)
        val manager = GlanceAppWidgetManager(context)
        val graphIds = manager.getGlanceIds(ContributionWidget::class.java).map(manager::getAppWidgetId)
        val hasInbox = manager.getGlanceIds(InboxWidget::class.java).isNotEmpty()
        val hasReviews = manager.getGlanceIds(ReviewsWidget::class.java).isNotEmpty()
        if (graphIds.isEmpty() && !hasInbox && !hasReviews) {
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
            return@withLock
        }
        schedule(context)
        val kind = AppGraph.session.state.value
        if (kind != Session.Kind.ACCOUNT) {
            // Signed out and demo need nothing from GitHub; demo data is made while drawing.
            WidgetStore.updateSnapshot { Snapshot(kind = kind) }
        } else {
            val logins = graphIds.flatMap { (WidgetStore.config(it) ?: GraphConfig()).logins }.toSet()
            val start = WidgetStore.snapshot.value.takeIf { it.kind == kind } ?: Snapshot(kind = kind)
            val calendars = logins.associateWith { login -> loadCalendar(login, start.calendars[login]) }
            val inbox = if (hasInbox) loadInbox(start.inbox) else null
            val reviews = if (hasReviews) loadReviews(start.reviews) else null
            WidgetStore.updateSnapshot { Snapshot(kind, calendars, inbox, reviews) }
        }
        updateWidgets(context)
    }

    /**
     * One login's calendar for the configuration screen. Uses the saved copy when it is fresh
     * enough, and saves what it loads, so the widget then needs no request of its own.
     */
    suspend fun calendar(context: Context, login: String): CalendarEntry = lock.withLock {
        WidgetStore.load(context)
        val kind = AppGraph.session.state.value
        when (kind) {
            Session.Kind.SIGNED_OUT -> CalendarEntry(problem = GraphProblem.SIGN_IN)
            Session.Kind.DEMO -> demoCalendar(login)
            Session.Kind.ACCOUNT -> {
                val saved = WidgetStore.snapshot.value.takeIf { it.kind == kind }?.calendars?.get(login)
                val entry = loadCalendar(login, saved)
                if (entry != saved) {
                    WidgetStore.updateSnapshot { s ->
                        val base = if (s.kind == kind) s else Snapshot(kind = kind)
                        base.copy(calendars = base.calendars + (login to entry))
                    }
                }
                entry
            }
        }
    }

    fun demoCalendar(login: String): CalendarEntry =
        CalendarEntry.of(Demo.contributions(login.ifEmpty { null }), System.currentTimeMillis(), false, System.currentTimeMillis())

    private suspend fun loadCalendar(login: String, saved: CalendarEntry?): CalendarEntry {
        val now = System.currentTimeMillis()
        if (saved != null) {
            val wait = when {
                saved.problem == GraphProblem.NOT_FOUND -> RETRY_AFTER
                saved.problem != null || saved.stale -> FAILED_RETRY_AFTER
                else -> CALENDAR_MAX_AGE
            }
            if (now - saved.attemptedAt < wait) return saved
        }
        return try {
            val loaded = AppGraph.api.contributions(login.ifEmpty { null })
            CalendarEntry.of(loaded.value, loaded.fetchedAt, loaded.stale != null, now)
        } catch (e: GitHubException) {
            when (e.code) {
                404 -> CalendarEntry(problem = GraphProblem.NOT_FOUND, attemptedAt = now)
                401 -> CalendarEntry(problem = GraphProblem.SIGN_IN, attemptedAt = now)
                else -> keep(saved, now)
            }
        } catch (_: IOException) {
            keep(saved, now)
        }
    }

    /** A failed request keeps what was there, marked as old, instead of showing an error. */
    private fun keep(saved: CalendarEntry?, now: Long) =
        if (saved != null && saved.hasData) saved.copy(stale = true, attemptedAt = now)
        else CalendarEntry(problem = GraphProblem.UNAVAILABLE, attemptedAt = now)

    private suspend fun loadInbox(saved: InboxEntry?): InboxEntry? = try {
        val loaded = AppGraph.api.notifications(includeRead = false, maxPages = 1)
        inboxOf(loaded.value, loaded.fetchedAt, loaded.stale != null)
    } catch (_: IOException) {
        saved?.copy(stale = true)
    }

    fun inboxOf(all: List<Notification>, fetchedAt: Long, stale: Boolean): InboxEntry {
        val unread = all.filter { it.unread }
        return InboxEntry.of(unread, more = all.size >= PAGE, fetchedAt = fetchedAt, stale = stale)
    }

    private suspend fun loadReviews(saved: ReviewsEntry?): ReviewsEntry? = try {
        val loaded = AppGraph.api.search(REVIEWS_QUERY)
        ReviewsEntry(loaded.value.size, loaded.value.take(3).map(ReviewItem::of), loaded.fetchedAt, loaded.stale != null)
    } catch (_: IOException) {
        saved?.copy(stale = true)
    }

    suspend fun updateWidgets(context: Context) {
        ContributionWidget().updateAll(context)
        InboxWidget().updateAll(context)
        ReviewsWidget().updateAll(context)
    }

    suspend fun anyWidgets(context: Context): Boolean {
        val manager = GlanceAppWidgetManager(context)
        return widgets.any { manager.getGlanceIds(it).isNotEmpty() }
    }

    /** Hourly while there is at least one widget. Keeps an existing schedule. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** A refresh soon, e.g. after a widget was added or changed. Requests that come together run once. */
    fun refreshSoon(context: Context) {
        val request = OneTimeWorkRequestBuilder<RefreshWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(ONCE, ExistingWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
    }

    private const val PAGE = 50
    private const val PERIODIC = "widgets"
    private const val ONCE = "widgets-now"

    class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            Widgets.refreshAll(applicationContext)
            return Result.success()
        }
    }
}
