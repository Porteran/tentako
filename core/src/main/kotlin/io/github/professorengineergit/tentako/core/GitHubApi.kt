package io.github.professorengineergit.tentako.core

import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class GitHubException(val code: Int, message: String) : IOException(message)

/** The few REST calls the app needs so far. */
class GitHubApi(
    private val token: () -> String?,
    private val client: OkHttpClient = OkHttpClient(),
    private val api: String = "https://api.github.com",
) {
    suspend fun notifications(): List<Notification> =
        parseNotifications(call(request("$api/notifications?all=true&per_page=50")))

    suspend fun markRead(id: String) {
        call(request("$api/notifications/threads/$id").patch(ByteArray(0).toRequestBody()))
    }

    /** "Done" removes the thread from the inbox. */
    suspend fun markDone(id: String) {
        call(request("$api/notifications/threads/$id").delete())
    }

    suspend fun thread(repository: String, number: Int): Thread {
        require(GitHubLinks.isRepository(repository)) { "Not a repository: $repository" }
        val issue = json.decodeFromString<IssueDto>(call(request("$api/repos/$repository/issues/$number")))
        val comments = json.decodeFromString<List<CommentDto>>(
            call(request("$api/repos/$repository/issues/$number/comments?per_page=100")),
        )
        return Thread(
            repository = repository,
            number = number,
            title = issue.title,
            state = issue.state,
            author = issue.user?.login ?: "ghost",
            body = issue.body.orEmpty(),
            createdAt = millis(issue.createdAt),
            comments = comments.map { Comment(it.user?.login ?: "ghost", it.body.orEmpty(), millis(it.createdAt)) },
            webUrl = issue.htmlUrl,
        )
    }

    private fun request(url: String): Request.Builder {
        val builder = Request.Builder().url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Tentako")
        token()?.takeIf { it.isNotBlank() }?.let { builder.header("Authorization", "Bearer $it") }
        return builder
    }

    private suspend fun call(builder: Request.Builder): String = withContext(Dispatchers.IO) {
        client.newCall(builder.build()).execute().use { response ->
            val body = response.body.string()
            if (!response.isSuccessful) {
                val limited = response.code in setOf(403, 429) && response.header("X-RateLimit-Remaining") == "0"
                val message = if (limited) "GitHub rate limit reached. Try again later." else "GitHub answered ${response.code}"
                throw GitHubException(response.code, message)
            }
            body
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        private fun millis(iso: String) = Instant.parse(iso).toEpochMilli()

        fun parseNotifications(body: String): List<Notification> =
            json.decodeFromString<List<NotificationDto>>(body).map { dto ->
                val repository = dto.repository.fullName
                val kind = when (dto.subject.type) {
                    "Issue" -> SubjectKind.ISSUE
                    "PullRequest" -> SubjectKind.PULL_REQUEST
                    "Discussion" -> SubjectKind.DISCUSSION
                    "Release" -> SubjectKind.RELEASE
                    "Commit" -> SubjectKind.COMMIT
                    "CheckSuite" -> SubjectKind.CHECK_SUITE
                    else -> SubjectKind.OTHER
                }
                val number = dto.subject.url?.substringAfterLast('/')?.toIntOrNull()
                    ?.takeIf { kind == SubjectKind.ISSUE || kind == SubjectKind.PULL_REQUEST }
                val base = "https://github.com/$repository"
                Notification(
                    id = dto.id,
                    repository = repository,
                    title = dto.subject.title,
                    kind = kind,
                    reason = when (dto.reason) {
                        "review_requested" -> Reason.REVIEW_REQUESTED
                        "mention", "team_mention" -> Reason.MENTION
                        "assign" -> Reason.ASSIGN
                        "author" -> Reason.AUTHOR
                        "ci_activity" -> Reason.CI
                        "subscribed" -> Reason.SUBSCRIBED
                        else -> Reason.OTHER
                    },
                    unread = dto.unread,
                    updatedAt = millis(dto.updatedAt),
                    number = number,
                    webUrl = when {
                        kind == SubjectKind.PULL_REQUEST && number != null -> "$base/pull/$number"
                        kind == SubjectKind.ISSUE && number != null -> "$base/issues/$number"
                        kind == SubjectKind.RELEASE -> "$base/releases"
                        kind == SubjectKind.DISCUSSION -> "$base/discussions"
                        kind == SubjectKind.CHECK_SUITE -> "$base/actions"
                        else -> base
                    },
                )
            }
    }

    @Serializable private data class NotificationDto(
        val id: String,
        val unread: Boolean,
        val reason: String,
        @SerialName("updated_at") val updatedAt: String,
        val subject: SubjectDto,
        val repository: RepositoryDto,
    )

    @Serializable private data class SubjectDto(val title: String, val type: String, val url: String? = null)
    @Serializable private data class RepositoryDto(@SerialName("full_name") val fullName: String)
    @Serializable private data class UserDto(val login: String)

    @Serializable private data class IssueDto(
        val title: String,
        val state: String,
        val body: String? = null,
        val user: UserDto? = null,
        @SerialName("created_at") val createdAt: String,
        @SerialName("html_url") val htmlUrl: String,
    )

    @Serializable private data class CommentDto(
        val body: String? = null,
        val user: UserDto? = null,
        @SerialName("created_at") val createdAt: String,
    )
}
