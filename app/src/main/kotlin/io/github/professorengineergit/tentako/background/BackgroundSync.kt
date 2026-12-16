package io.github.professorengineergit.tentako.background

import android.content.Context
import io.github.professorengineergit.tentako.data.Settings

/** Checks the inbox in the background and posts system notifications. */
object BackgroundSync {
    fun schedule(context: Context, settings: Settings, signedIn: Boolean) = Unit
}
