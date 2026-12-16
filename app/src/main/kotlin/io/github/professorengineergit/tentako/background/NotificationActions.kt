package io.github.professorengineergit.tentako.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.Outbox

/**
 * "Done" and "Mark read" on a notification. They go through the outbox, which sends them when
 * there is a connection and retries if needed.
 */
class NotificationActions : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val threadId = intent.getStringExtra(EXTRA_THREAD)?.takeIf { id -> id.isNotEmpty() && id.all(Char::isDigit) } ?: return
        val kind = when (intent.action) {
            DONE -> Outbox.Kind.DONE
            READ -> Outbox.Kind.READ
            else -> return
        }
        AppGraph.outbox.add(kind, 0, threadId = threadId)
        val notifier = Notifier(context)
        notifier.cancel(threadId)
        notifier.updateSummary(silent = true, removed = listOf(threadId))
    }

    companion object {
        const val DONE = "io.github.professorengineergit.tentako.action.DONE"
        const val READ = "io.github.professorengineergit.tentako.action.READ"
        const val EXTRA_THREAD = "thread"
    }
}
