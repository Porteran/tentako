package io.github.professorengineergit.tentako.core

/** What a notification or a link points at. */
enum class SubjectKind { ISSUE, PULL_REQUEST, DISCUSSION, RELEASE, COMMIT, CHECK_SUITE, OTHER }

/** Why GitHub put a thread into the inbox. */
enum class Reason { REVIEW_REQUESTED, MENTION, ASSIGN, AUTHOR, CI, SUBSCRIBED, OTHER }

data class Notification(
    val id: String,
    val repository: String,
    val title: String,
    val kind: SubjectKind,
    val reason: Reason,
    val unread: Boolean,
    /** Epoch milliseconds. */
    val updatedAt: Long,
    val number: Int?,
    val webUrl: String,
)

data class Comment(val author: String, val body: String, val createdAt: Long)

data class Thread(
    val repository: String,
    val number: Int,
    val title: String,
    val state: String,
    val author: String,
    val body: String,
    val createdAt: Long,
    val comments: List<Comment>,
    val webUrl: String,
)
