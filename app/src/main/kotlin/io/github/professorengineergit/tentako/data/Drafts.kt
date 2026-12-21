package io.github.professorengineergit.tentako.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** unsent text survives closing the app */
class Drafts(context: Context) {
    private val prefs = context.getSharedPreferences("drafts", Context.MODE_PRIVATE)

    fun get(key: String): String = prefs.getString(key, "").orEmpty()

    private val bumps = MutableStateFlow(0)
    /** bumps on every change, so screens can show "continue draft" right away */
    val changes: StateFlow<Int> = bumps

    fun put(key: String, text: String) {
        prefs.edit { if (text.isBlank()) remove(key) else putString(key, text) }
        bumps.value++
    }

    fun clearAll() {
        prefs.edit { clear() }
        bumps.value++
    }

    companion object {
        fun comment(repository: String, number: Int) = "comment:$repository#$number"
    }
}
