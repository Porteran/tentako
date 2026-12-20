package io.github.professorengineergit.tentako.background

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.core.Job
import io.github.professorengineergit.tentako.core.RunState
import io.github.professorengineergit.tentako.core.WorkflowRun
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.features.actions.ActionsData
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Follows one Actions run as a live notification until it finishes. On Android 16 it's a promoted Live Update:
 * one segment per job in the job's colour, the running step as text and a short "3/5" chip in the status bar.
 * Older versions get an ongoing notification with a progress bar. When the run ends it turns into a normal
 * notification that says how it went.
 */
class RunFollower(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repo = inputData.getString(REPO) ?: return Result.failure()
        val runId = inputData.getLong(RUN, 0L).takeIf { it != 0L } ?: return Result.failure()
        val account = inputData.getString(ACCOUNT)
        val id = notificationId(runId)
        ensureChannel(applicationContext)
        val started = System.currentTimeMillis()
        var failures = 0
        var last: Pair<WorkflowRun, List<Job>>? = null
        while (System.currentTimeMillis() - started < MAX_MILLIS) {
            // switched account meanwhile: this token can't see the run any more
            if (account != null && AppGraph.session.active.value != account) break
            val now = runCatching {
                val run = ActionsData.run(repo, runId, null, refresh = true).value
                run to ActionsData.jobs(repo, run, null, refresh = true).value
            }.getOrNull()
            if (now == null) {
                if (++failures >= 5) break
            } else {
                failures = 0
                last = now
                val (run, jobs) = now
                if (!run.state.isActive) {
                    finished(run, jobs, id)
                    return Result.success()
                }
                setForeground(ForegroundInfo(id, live(run, jobs), foregroundType()))
            }
            delay(if (failures > 0) 20_000L else 8_000L)
        }
        // gave up following, the run itself may still be going
        last?.let { (run, jobs) -> stale(run, jobs, id) }
        return Result.success()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val runId = inputData.getLong(RUN, 0L)
        val n = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tentako)
            .setContentTitle(applicationContext.getString(R.string.live_run_starting))
            .setOngoing(true)
            .build()
        return ForegroundInfo(notificationId(runId), n, foregroundType())
    }

    private fun foregroundType() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0

    private fun live(run: WorkflowRun, jobs: List<Job>): Notification {
        val context = applicationContext
        val done = jobs.count { !it.state.isActive }
        val total = jobs.size.coerceAtLeast(1)
        val running = jobs.firstOrNull { it.state == RunState.IN_PROGRESS }
        val step = running?.steps?.firstOrNull { it.state == RunState.IN_PROGRESS }?.name
        val failed = jobs.count { it.state.isFailure }
        val title = context.getString(R.string.live_run_title, run.name, run.number)
        val text = when {
            step != null && running != null -> context.getString(R.string.live_run_step, running.name, step)
            running != null -> running.name
            else -> context.getString(R.string.live_run_queued)
        }
        val stop = PendingIntent.getBroadcast(
            context, notificationId(run.id),
            Intent(context, NotificationActions::class.java).setAction(ACTION_STOP).putExtra(RUN, run.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (Build.VERSION.SDK_INT >= 36) {
            val style = Notification.ProgressStyle()
                .setStyledByProgress(false)
                .setProgress(done)
                .setProgressSegments(jobs.ifEmpty { null }?.map { Notification.ProgressStyle.Segment(1).setColor(jobColor(it.state)) }
                    ?: listOf(Notification.ProgressStyle.Segment(1).setColor(QUEUED_COLOR)))
            if (failed > 0) style.setProgressIndeterminate(false)
            val builder = Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_tentako)
                .setContentTitle(title)
                .setContentText(text)
                .setSubText(run.repository)
                .setStyle(style)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open(run))
                .addAction(Notification.Action.Builder(null, context.getString(R.string.live_run_stop), stop).build())
                .setShortCriticalText("$done/$total")
            builder.extras.putBoolean(Notification.EXTRA_REQUEST_PROMOTED_ONGOING, true)
            return builder.build()
        }
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tentako)
            .setContentTitle(title)
            .setContentText(text)
            .setSubText(run.repository)
            .setProgress(total, done, jobs.isEmpty())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(open(run))
            .addAction(0, context.getString(R.string.live_run_stop), stop)
            .build()
    }

    private fun finished(run: WorkflowRun, jobs: List<Job>, id: Int) {
        val context = applicationContext
        val ok = run.state == RunState.SUCCESS
        val text = when {
            ok -> context.getString(R.string.live_run_success, jobs.size)
            run.state == RunState.CANCELLED -> context.getString(R.string.live_run_cancelled)
            else -> context.getString(R.string.live_run_failed, jobs.count { it.state.isFailure }.coerceAtLeast(1))
        }
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tentako)
            .setColor(if (ok) SUCCESS_COLOR else FAILURE_COLOR)
            .setContentTitle(context.getString(R.string.live_run_title, run.name, run.number))
            .setContentText(text)
            .setSubText(run.repository)
            .setContentIntent(open(run))
            .setAutoCancel(true)
            .build()
        post(id + 1, n)
    }

    private fun stale(run: WorkflowRun, jobs: List<Job>, id: Int) {
        val context = applicationContext
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tentako)
            .setContentTitle(context.getString(R.string.live_run_title, run.name, run.number))
            .setContentText(context.getString(R.string.live_run_stopped_following, jobs.count { !it.state.isActive }, jobs.size))
            .setContentIntent(open(run))
            .setAutoCancel(true)
            .setSilent(true)
            .build()
        post(id + 1, n)
    }

    @android.annotation.SuppressLint("MissingPermission") // checked by canPost
    private fun post(id: Int, n: Notification) {
        if (Notifier(applicationContext).canPost()) NotificationManagerCompat.from(applicationContext).notify(id, n)
    }

    private fun open(run: WorkflowRun): PendingIntent {
        val context = applicationContext
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(run.webUrl)).setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply { inputData.getString(ACCOUNT)?.let { putExtra(EXTRA_ACCOUNT, it) } }
        return PendingIntent.getActivity(context, notificationId(run.id), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun jobColor(state: RunState): Int = when {
        state == RunState.SUCCESS -> SUCCESS_COLOR
        state.isFailure -> FAILURE_COLOR
        state == RunState.IN_PROGRESS -> RUNNING_COLOR
        state == RunState.CANCELLED || state == RunState.SKIPPED -> Color.GRAY
        else -> QUEUED_COLOR
    }

    companion object {
        private const val REPO = "repo"
        private const val RUN = "run"
        private const val ACCOUNT = "account"
        private const val CHANNEL = "live_runs"
        const val ACTION_STOP = "io.github.professorengineergit.tentako.action.STOP_FOLLOWING"
        private const val MAX_MILLIS = 2 * 60 * 60 * 1000L
        private val SUCCESS_COLOR = Color.rgb(0x2D, 0xA4, 0x4E)
        private val FAILURE_COLOR = Color.rgb(0xCF, 0x22, 0x2E)
        private val RUNNING_COLOR = Color.rgb(0xD2, 0x99, 0x22)
        private val QUEUED_COLOR = Color.rgb(0x6E, 0x76, 0x81)

        private fun notificationId(runId: Long) = 0x4C000000 + (runId % 0xFFFFF).toInt() * 2
        private fun workName(runId: Long) = "follow-run-$runId"

        fun follow(context: Context, repository: String, runId: Long) {
            val request = OneTimeWorkRequestBuilder<RunFollower>()
                .setInputData(workDataOf(REPO to repository, RUN to runId, ACCOUNT to AppGraph.session.active.value))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(workName(runId), ExistingWorkPolicy.KEEP, request)
        }

        fun stop(context: Context, runId: Long) = WorkManager.getInstance(context).cancelUniqueWork(workName(runId))

        fun following(context: Context, runId: Long): Flow<Boolean> =
            WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(workName(runId)).map { infos -> infos.any { !it.state.isFinished } }

        internal fun onStop(context: Context, intent: Intent) {
            val runId = intent.getLongExtra(RUN, 0L)
            if (runId != 0L) stop(context, runId)
        }

        private fun ensureChannel(context: Context) {
            NotificationManagerCompat.from(context).createNotificationChannel(
                NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                    .setName(context.getString(R.string.live_run_channel))
                    .setSound(null, null)
                    .setVibrationEnabled(false)
                    .build(),
            )
        }
    }
}
