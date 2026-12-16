package io.github.professorengineergit.tentako.features.pulls

import android.content.Context
import androidx.core.content.edit
import io.github.professorengineergit.tentako.data.AppGraph
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A line comment that waits in the pending review until the review is submitted. */
@Serializable
data class DraftComment(
    val id: String = UUID.randomUUID().toString(),
    val path: String,
    val line: Int,
    val side: Side,
    val startLine: Int? = null,
    val startSide: Side? = null,
    val body: String,
) {
    val anchor: CommentAnchor get() = CommentAnchor(line, side, startLine, startSide)
}

/** A review that is not submitted yet. It lives on this device until it is sent. */
@Serializable
data class ReviewDraft(
    val repository: String,
    val number: Int,
    /** The head the comments were written against; GitHub places them on this commit. */
    val commitId: String,
    val comments: List<DraftComment> = emptyList(),
    val summary: String = "",
)

/**
 * What this feature keeps on the device: pending reviews, files marked as viewed and branches to
 * delete once a merge has gone through. Everything survives closing the app.
 */
object PullsStore {
    private val prefs by lazy { AppGraph.context.getSharedPreferences("pulls_store", Context.MODE_PRIVATE) }
    private val json = Json { ignoreUnknownKeys = true }

    private val reviewFlow by lazy { MutableStateFlow(readAll()) }
    val reviews: StateFlow<Map<String, ReviewDraft>> get() = reviewFlow.asStateFlow()

    fun key(repository: String, number: Int) = "$repository#$number"

    private fun readAll(): Map<String, ReviewDraft> = prefs.all.keys.filter { it.startsWith(REVIEW) }.mapNotNull { k ->
        prefs.getString(k, null)?.let { runCatching { json.decodeFromString<ReviewDraft>(it) }.getOrNull() }?.let { k.removePrefix(REVIEW) to it }
    }.toMap()

    fun review(repository: String, number: Int): ReviewDraft? = reviewFlow.value[key(repository, number)]

    fun saveReview(draft: ReviewDraft?, repository: String, number: Int) {
        val k = key(repository, number)
        val empty = draft == null || (draft.comments.isEmpty() && draft.summary.isBlank())
        reviewFlow.value = if (empty) reviewFlow.value - k else reviewFlow.value + (k to draft!!)
        prefs.edit { if (empty) remove(REVIEW + k) else putString(REVIEW + k, json.encodeToString(draft!!)) }
    }

    fun editReview(repository: String, number: Int, headSha: String, change: (ReviewDraft) -> ReviewDraft) {
        val before = review(repository, number) ?: ReviewDraft(repository, number, headSha)
        saveReview(change(before), repository, number)
    }

    fun encode(draft: ReviewDraft): String = json.encodeToString(draft)
    fun decode(text: String?): ReviewDraft? = text?.let { runCatching { json.decodeFromString<ReviewDraft>(it) }.getOrNull() }

    // Viewed files: path to the blob SHA it had when marked, so a later change un-marks it, like on GitHub.

    private val viewedFlow = MutableStateFlow<Map<String, Map<String, String>>>(emptyMap())
    val viewed: StateFlow<Map<String, Map<String, String>>> get() = viewedFlow.asStateFlow()

    fun viewedFiles(repository: String, number: Int): Map<String, String> {
        val k = key(repository, number)
        viewedFlow.value[k]?.let { return it }
        val stored = prefs.getString(VIEWED + k, null)?.let { runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull() }.orEmpty()
        viewedFlow.value = viewedFlow.value + (k to stored)
        return stored
    }

    /** Marked here: the blob SHA when viewed, [UNVIEWED] when un-marked (which beats GitHub's mark). */
    fun setViewed(repository: String, number: Int, path: String, sha: String?, viewed: Boolean) {
        val k = key(repository, number)
        val next = viewedFiles(repository, number) + (path to if (viewed) sha.orEmpty() else UNVIEWED)
        viewedFlow.value = viewedFlow.value + (k to next)
        prefs.edit { if (next.isEmpty()) remove(VIEWED + k) else putString(VIEWED + k, json.encodeToString(next)) }
    }

    // Branches to delete after a merge, by pull request: "owner/repo:branch".

    fun deleteAfterMerge(repository: String, number: Int): String? = prefs.getString(DELETE + key(repository, number), null)

    fun setDeleteAfterMerge(repository: String, number: Int, target: String?) =
        prefs.edit { if (target == null) remove(DELETE + key(repository, number)) else putString(DELETE + key(repository, number), target) }

    /** For signing out: nothing of the previous account stays. */
    fun clear() {
        prefs.edit { clear() }
        reviewFlow.value = emptyMap()
        viewedFlow.value = emptyMap()
    }

    const val UNVIEWED = "-"
    private const val REVIEW = "review:"
    private const val VIEWED = "viewed:"
    private const val DELETE = "delete:"
}
