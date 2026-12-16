package io.github.professorengineergit.tentako.data

import android.content.Context
import androidx.core.content.edit

/** Unsent text survives closing the app, so nothing typed is ever lost. */
class Drafts(context: Context) {
    private val prefs = context.getSharedPreferences("drafts", Context.MODE_PRIVATE)

    fun get(key: String): String = prefs.getString(key, "").orEmpty()

    fun put(key: String, text: String) = prefs.edit { if (text.isBlank()) remove(key) else putString(key, text) }

    fun clearAll() = prefs.edit { clear() }

    companion object {
        fun comment(repository: String, number: Int) = "comment:$repository#$number"
    }
}
