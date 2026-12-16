package io.github.professorengineergit.tentako.features.repos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.professorengineergit.tentako.core.Loaded
import io.github.professorengineergit.tentako.core.Staleness
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.ui.Problem
import io.github.professorengineergit.tentako.ui.problem
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One thing to load, e.g. a repository or a file. Keeps the last answer while asking again. */
class LoadModel<T>(private val loader: suspend (refresh: Boolean) -> Loaded<T>) : ViewModel() {
    data class State<T>(val loaded: Loaded<T>? = null, val loading: Boolean = false, val problem: Problem? = null)

    private val current = MutableStateFlow(State<T>())
    val state: StateFlow<State<T>> = current.asStateFlow()
    private var job: Job? = null

    init {
        load(false)
    }

    fun load(refresh: Boolean) {
        job?.cancel()
        current.update { it.copy(loading = true, problem = null) }
        job = viewModelScope.launch {
            try {
                val loaded = loader(refresh)
                current.update { it.copy(loaded = loaded, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                current.update { it.copy(loading = false, problem = e.problem(AppGraph.context)) }
            }
        }
    }

    /** Changes the shown value locally, e.g. after a change in demo mode. */
    fun edit(change: (T) -> T) = current.update { s -> s.copy(loaded = s.loaded?.let { it.copy(value = change(it.value)) }) }
}

/** A page of a list; [total] is known for searches. */
class Chunk<T>(val items: List<T>, val total: Int? = null, val more: Boolean = items.size >= ReposSource.PAGE)

/** A list GitHub hands out in pages. The next page is asked for only when the list nears its end. */
class PagedModel<T>(private val loader: suspend (page: Int, refresh: Boolean) -> Loaded<Chunk<T>>) : ViewModel() {
    data class State<T>(
        val items: List<T> = emptyList(),
        val total: Int? = null,
        val loadedOnce: Boolean = false,
        val loading: Boolean = false,
        val end: Boolean = false,
        val problem: Problem? = null,
        val fetchedAt: Long? = null,
        val stale: Staleness? = null,
    )

    private val current = MutableStateFlow(State<T>())
    val state: StateFlow<State<T>> = current.asStateFlow()
    private var page = 0
    private var job: Job? = null

    init {
        refresh(false)
    }

    fun refresh(force: Boolean = true) {
        job?.cancel()
        page = 0
        current.update { it.copy(loading = true, problem = null, end = false) }
        next(force, replace = true)
    }

    fun more() {
        val s = current.value
        if (s.loading || s.end || s.problem != null) return
        current.update { it.copy(loading = true) }
        next(false, replace = false)
    }

    /** After a failed page, try that page again. */
    fun retry() {
        current.update { it.copy(problem = null) }
        if (current.value.loadedOnce) more() else refresh(true)
    }

    private fun next(refresh: Boolean, replace: Boolean) {
        job = viewModelScope.launch {
            try {
                val loaded = loader(page + 1, refresh)
                page++
                current.update {
                    val items = if (replace) loaded.value.items else it.items + loaded.value.items
                    it.copy(
                        items = items, total = loaded.value.total ?: it.total, loadedOnce = true, loading = false,
                        end = !loaded.value.more, fetchedAt = if (replace) loaded.fetchedAt else it.fetchedAt,
                        stale = if (replace) loaded.stale else it.stale ?: loaded.stale,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                current.update { it.copy(loading = false, problem = e.problem(AppGraph.context)) }
            }
        }
    }

    fun edit(change: (List<T>) -> List<T>) = current.update { it.copy(items = change(it.items)) }
}

/** Adapts a plain list page to a [Chunk]. */
fun <T> Loaded<List<T>>.chunk(): Loaded<Chunk<T>> = Loaded(Chunk(value), fetchedAt, stale)
