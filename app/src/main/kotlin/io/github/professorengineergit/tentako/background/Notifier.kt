package io.github.professorengineergit.tentako.background

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import io.github.professorengineergit.tentako.MainActivity
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.core.Notification
import io.github.professorengineergit.tentako.core.Reason

/**
 * Posts and removes system notifications. Each thread is posted with its id as tag, so a new
 * activity replaces the old notification and actions can remove it again.
 */
internal class Notifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    fun canPost(): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return granted && manager.areNotificationsEnabled()
    }

    fun post(items: List<Notification>, silent: Boolean) {
        if (items.isEmpty()) return
        ensureChannels()
        // Posted oldest first, so the newest ends up on top.
        for (item in items.sortedBy { it.updatedAt }) show(item.id, build(item, silent))
    }

    fun cancel(threadId: String) = manager.cancel(threadId, THREAD_ID)

    fun cancelAll() {
        threadTags().forEach(::cancel)
        manager.cancel(SUMMARY_ID)
    }

    /**
     * A summary keeps several threads together in one group. It is posted from two threads on.
     * Posting and cancelling take effect a moment later, so the caller says what just changed.
     */
    fun updateSummary(silent: Boolean, added: Collection<String> = emptyList(), removed: Collection<String> = emptyList()) {
        val count = (threadTags().toSet() - removed.toSet() + added).size
        // Cancelling a summary can take its children with it, so it only goes once they are gone.
        if (count == 0) manager.cancel(SUMMARY_ID)
        if (count < 2) return
        ensureChannels()
        val text = context.resources.getQuantityString(R.plurals.bg_summary, count, count)
        val summary = NotificationCompat.Builder(context, channelId(ReasonGroup.WATCHING))
            .setSmallIcon(R.drawable.ic_stat_tentako)
            .setColor(BRAND)
            .setContentTitle(text)
            .setStyle(NotificationCompat.InboxStyle().setSummaryText(text))
            .setGroup(GROUP)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setSilent(silent)
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .build()
        show(null, summary, SUMMARY_ID)
    }

    private fun show(tag: String?, notification: android.app.Notification, id: Int = THREAD_ID) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        // The permission can still be taken away in between.
        runCatching { manager.notify(tag, id, notification) }
    }

    private fun build(item: Notification, silent: Boolean): android.app.Notification {
        val group = NotificationRules.group(item.reason)
        val where = if (item.number != null) "${item.repository} #${item.number}" else item.repository
        val text = context.getString(R.string.bg_text, where, context.getString(reasonLabel(item.reason)))
        val open = Intent(Intent.ACTION_VIEW, NotificationRules.link(item).toUri())
            .setClass(context, MainActivity::class.java)
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val tap = PendingIntent.getActivity(context, item.id.hashCode(), open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(context, channelId(group))
            .setSmallIcon(R.drawable.ic_stat_tentako)
            .setColor(BRAND)
            .setContentTitle(item.title)
            .setContentText(text)
            .setWhen(item.updatedAt)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(if (group.important) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setGroup(GROUP)
            .setSilent(silent)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .addAction(0, context.getString(R.string.bg_action_done), action(NotificationActions.DONE, item.id))
            .addAction(0, context.getString(R.string.bg_action_read), action(NotificationActions.READ, item.id))
            .build()
    }

    private fun action(name: String, threadId: String): PendingIntent {
        // The data makes each thread's intent distinct, so their extras do not overwrite each other.
        val intent = Intent(context, NotificationActions::class.java)
            .setAction(name)
            .setData("tentako://thread/$threadId".toUri())
            .putExtra(NotificationActions.EXTRA_THREAD, threadId)
        return PendingIntent.getBroadcast(context, threadId.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun openApp(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** Tags of the thread notifications currently shown. */
    private fun threadTags(): List<String> =
        manager.activeNotifications.filter { it.id == THREAD_ID && it.packageName == context.packageName }.mapNotNull { it.tag }

    /** Creating a channel that exists only updates its name, so this is cheap to repeat. */
    private fun ensureChannels() {
        val channels = ReasonGroup.entries.map { group ->
            val importance = when {
                group.important -> NotificationManagerCompat.IMPORTANCE_HIGH
                group == ReasonGroup.WATCHING -> NotificationManagerCompat.IMPORTANCE_LOW
                else -> NotificationManagerCompat.IMPORTANCE_DEFAULT
            }
            NotificationChannelCompat.Builder(channelId(group), importance)
                .setName(context.getString(group.label))
                .build()
        }
        manager.createNotificationChannelsCompat(channels)
    }

    private val ReasonGroup.important: Boolean get() = this == ReasonGroup.REVIEWS || this == ReasonGroup.MENTIONS

    private val ReasonGroup.label: Int get() = when (this) {
        ReasonGroup.REVIEWS -> R.string.bg_channel_reviews
        ReasonGroup.MENTIONS -> R.string.bg_channel_mentions
        ReasonGroup.ASSIGNED -> R.string.bg_channel_assigned
        ReasonGroup.CHECKS -> R.string.bg_channel_checks
        ReasonGroup.YOURS -> R.string.bg_channel_yours
        ReasonGroup.WATCHING -> R.string.bg_channel_watching
    }

    private fun reasonLabel(reason: Reason): Int = when (reason) {
        Reason.REVIEW_REQUESTED -> R.string.reason_review
        Reason.MENTION -> R.string.reason_mention
        Reason.ASSIGN -> R.string.reason_assign
        Reason.AUTHOR -> R.string.reason_author
        Reason.CI -> R.string.reason_ci
        Reason.SUBSCRIBED -> R.string.reason_subscribed
        Reason.OTHER -> R.string.reason_other
    }

    private fun channelId(group: ReasonGroup) = "threads_" + group.name.lowercase()

    private companion object {
        const val GROUP = "threads"
        const val THREAD_ID = 1
        const val SUMMARY_ID = 2
        /** Tentako's brand colour. */
        const val BRAND = 0xFF4B3FBF.toInt()
    }
}
