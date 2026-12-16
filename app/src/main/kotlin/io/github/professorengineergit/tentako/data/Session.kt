package io.github.professorengineergit.tentako.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Who is signed in. The demo has no account and never talks to GitHub. */
class Session(context: Context) {
    enum class Kind { SIGNED_OUT, DEMO, ACCOUNT }

    private val tokens = TokenStore(context)
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    @Volatile var token: String? = tokens.load()
        private set
    private val current = MutableStateFlow(
        when {
            token != null -> Kind.ACCOUNT
            prefs.getBoolean("demo", false) -> Kind.DEMO
            else -> Kind.SIGNED_OUT
        },
    )
    val state: StateFlow<Kind> = current.asStateFlow()
    val demo: Boolean get() = current.value == Kind.DEMO

    /** Used while a sign-in is checked, before it is saved. */
    fun tryToken(value: String?) {
        token = value
    }

    fun signIn(value: String) {
        tokens.save(value)
        token = value
        prefs.edit { putBoolean("demo", false) }
        current.value = Kind.ACCOUNT
    }

    fun startDemo() {
        prefs.edit { putBoolean("demo", true) }
        current.value = Kind.DEMO
    }

    fun signOut() {
        tokens.clear()
        token = null
        prefs.edit { putBoolean("demo", false) }
        current.value = Kind.SIGNED_OUT
    }
}
