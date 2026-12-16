package io.github.professorengineergit.tentako.background

import io.github.professorengineergit.tentako.core.Notification
import io.github.professorengineergit.tentako.core.Reason
import io.github.professorengineergit.tentako.core.SubjectKind

/** The kinds of system notifications. Each has its own channel, so people can tune them in system settings. */
enum class ReasonGroup { REVIEWS, MENTIONS, ASSIGNED, CHECKS, YOURS, WATCHING }

/** What to notify about and how. No Android in here, so it can be tested on its own. */
object NotificationRules {
    /** More than this in one check would only bury the phone; the rest is in the inbox. */
    const val MAX_PER_CHECK = 20

    /** The result of one check. */
    data class Decision(
        /** Threads to post, newest first. */
        val post: List<Notification>,
        /** Thread id to the updatedAt that has been notified, to be saved for the next check. */
        val notified: Map<String, Long>,
        /** Threads that are no longer unread; their notifications can go. */
        val gone: Set<String>,
    )

    /**
     * Only unread threads with something new since the last notification, of the chosen reasons,
     * not snoozed and not already being handled. On the first check everything is only recorded,
     * so turning background checks on does not bring a flood of old threads.
     */
    fun decide(
        items: List<Notification>,
        notified: Map<String, Long>,
        reasons: Set<Reason>,
        firstCheck: Boolean,
        skip: (Notification) -> Boolean = { false },
    ): Decision {
        val unread = items.filter { it.unread }
        val ids = unread.mapTo(HashSet()) { it.id }
        val fresh = unread.filter { item -> notified[item.id].let { it == null || item.updatedAt > it } }
        val post = if (firstCheck) {
            emptyList()
        } else {
            fresh.filter { it.reason in reasons && !skip(it) }.sortedByDescending { it.updatedAt }.take(MAX_PER_CHECK)
        }
        // Everything seen counts as handled, also what was filtered out: changing the reasons
        // later should not bring up old threads, only new activity.
        val next = notified.filterKeys { it in ids } + fresh.associate { it.id to it.updatedAt }
        return Decision(post, next, notified.keys - ids)
    }

    /** Hours 0 to 23. The range may wrap midnight (22 to 7). Equal values mean no quiet hours. */
    fun isQuiet(hour: Int, from: Int, until: Int): Boolean = when {
        from == until -> false
        from < until -> hour in from until until
        else -> hour >= from || hour < until
    }

    fun group(reason: Reason): ReasonGroup = when (reason) {
        Reason.REVIEW_REQUESTED -> ReasonGroup.REVIEWS
        Reason.MENTION -> ReasonGroup.MENTIONS
        Reason.ASSIGN -> ReasonGroup.ASSIGNED
        Reason.CI -> ReasonGroup.CHECKS
        Reason.AUTHOR -> ReasonGroup.YOURS
        Reason.SUBSCRIBED, Reason.OTHER -> ReasonGroup.WATCHING
    }

    /** The link the app opens on tap. Issues and pull requests open natively in the app. */
    fun link(item: Notification): String = when {
        item.number != null && item.kind == SubjectKind.PULL_REQUEST -> "https://github.com/${item.repository}/pull/${item.number}"
        item.number != null && item.kind == SubjectKind.ISSUE -> "https://github.com/${item.repository}/issues/${item.number}"
        else -> item.webUrl
    }

    /** True when GitHub asked to wait longer than has passed since the last check. */
    fun tooSoon(now: Long, lastCheck: Long, pollIntervalSeconds: Int): Boolean =
        lastCheck > 0 && now - lastCheck in 0 until pollIntervalSeconds * 1000L
}
