package io.github.professorengineergit.tentako.features.people

/** Made-up people, gists and discussions for demo mode. Nothing here talks to GitHub. */
object PeopleDemo {
    private const val HOUR = 3_600_000L
    private fun ago(hours: Int) = System.currentTimeMillis() - hours * HOUR

    const val ME = "you"

    private val RETRY = """
        suspend fun <T> retry(times: Int = 3, first: Long = 500, block: suspend () -> T): T {
            var wait = first
            repeat(times - 1) {
                try {
                    return block()
                } catch (e: java.io.IOException) {
                    kotlinx.coroutines.delay(wait)
                    wait *= 2
                }
            }
            return block()
        }
    """.trimIndent()

    private val repos = listOf(
        RepoSummary("you/tidepool", "A calm task list that syncs through plain text files.", "Kotlin", "#A97BFF", 128, 9, updatedAt = ago(5)),
        RepoSummary("you/dotfiles", "Shell, editor and terminal settings.", "Shell", "#89e051", 14, 2, updatedAt = ago(40)),
        RepoSummary("you/kelp-notes", "Notes from the kelp project, with diagrams.", null, null, 3, 0, isPrivate = true, updatedAt = ago(70)),
        RepoSummary("example/ink", "Markdown rendering for Compose.", "Kotlin", "#A97BFF", 2140, 188, updatedAt = ago(2)),
        RepoSummary("you/old-blog", "My blog before 2020.", "HTML", "#e34c26", 1, 0, isArchived = true, updatedAt = ago(9000)),
        RepoSummary("you/coil", "Image loading for Android.", "Kotlin", "#A97BFF", 0, 0, isFork = true, updatedAt = ago(300)),
    )

    fun repos(owner: String?): List<RepoSummary> = if (owner == null || owner == ME) repos
    else repos.filter { !it.isPrivate }.map { it.copy(fullName = "$owner/" + it.fullName.substringAfter('/')) }

    val starred = listOf(
        RepoSummary("example/reef", "Coral reef simulation in the browser.", "TypeScript", "#3178c6", 5320, 410, updatedAt = ago(12)),
        RepoSummary("example/kelp", "A tiny build tool.", "Rust", "#dea584", 980, 31, updatedAt = ago(30)),
        RepoSummary("example/ink", "Markdown rendering for Compose.", "Kotlin", "#A97BFF", 2140, 188, updatedAt = ago(2)),
    )

    val people = listOf(
        AccountRef("coral", null, "Coral Reyes"), AccountRef("drift", null, "Drift"), AccountRef("anemone", null, "Ana Nemo"),
        AccountRef("urchin", null), AccountRef("starfish", null, "Star Fish"),
    )

    val orgs = listOf(
        AccountRef("example", null, "Example Org", "We build calm tools for the sea."),
        AccountRef("reef-labs", null, "Reef Labs", "Research on coral and code."),
    )

    fun me() = Profile(
        login = ME,
        name = "Sam Tide",
        avatarUrl = null,
        bio = "Android developer. Likes calm software, tide pools and good documentation.",
        pronouns = "they/them",
        company = "@example",
        location = "Kiel, Germany",
        websiteUrl = "https://example.com",
        twitter = "samtide",
        hireable = true,
        followers = 214,
        following = 51,
        status = UserStatus("🌊", "Reviewing pull requests this week", busy = false, expiresAt = null),
        isViewer = true,
        organizations = orgs,
        pinned = listOf(
            PinnedItem("you/tidepool", "A calm task list that syncs through plain text files.", "https://github.com/you/tidepool", "Kotlin", "#A97BFF", 128, false),
            PinnedItem("example/ink", "Markdown rendering for Compose.", "https://github.com/example/ink", "Kotlin", "#A97BFF", 2140, false),
            PinnedItem("retry.kt", "Retry with backoff in 20 lines", "https://gist.github.com/you/aa11bb22cc33dd44ee55", "Kotlin", "#A97BFF", 12, true),
        ),
        popular = repos.take(3),
        repositoryCount = 23,
        createdAt = ago(24 * 365 * 7),
    )

    fun profile(login: String): Profile = when {
        login == ME -> me()
        orgs.any { it.login == login } -> {
            val org = orgs.first { it.login == login }
            Profile(
                login = login, name = org.name, avatarUrl = null, bio = org.description, location = "The ocean",
                websiteUrl = "https://example.org", isOrganization = true,
                pinned = listOf(PinnedItem("$login/ink", "Markdown rendering for Compose.", "https://github.com/$login/ink", "Kotlin", "#A97BFF", 2140, false)),
                popular = repos.filter { !it.isPrivate }.take(4).map { it.copy(fullName = "$login/" + it.fullName.substringAfter('/')) },
                repositoryCount = 42,
            )
        }
        else -> Profile(
            login = login,
            name = people.firstOrNull { it.login == login }?.name ?: login.replaceFirstChar { it.uppercase() },
            avatarUrl = null,
            bio = "Maintainer of example/reef. Writes about reefs and rendering.",
            pronouns = "she/her",
            company = "Reef Labs",
            location = "Lisbon",
            followers = 1820,
            following = 12,
            status = UserStatus("🏝️", "On holiday until Monday", busy = true, expiresAt = ago(-72)),
            viewerCanFollow = true,
            viewerIsFollowing = login == "drift",
            organizations = orgs.take(1),
            popular = starred,
            repositoryCount = 64,
        )
    }

    fun readme(login: String): String? = if (login == ME || login == "coral") """
        ### Hi there :wave:

        > [!TIP]
        > I answer issues on Tuesdays and Fridays.

        - :seedling: Working on **tidepool**, see #12 and @drift's fork
        - :speech_balloon: Ask me about Compose and Markdown

        ```mermaid
        graph LR
          A[Idea] --> B{Worth it?}
          B -->|yes| C[Build]
          B -->|no| D[Note it]
          C --> E((Ship))
        ```

        The area of a circle is ${'$'}A = \pi r^2${'$'}.

        ${'$'}${'$'}
        \sum_{k=1}^{n} k = \frac{n(n+1)}{2}
        ${'$'}${'$'}

        <details>
        <summary>Tools I use</summary>

        Android Studio, a terminal and a lot of tea.
        </details>
    """.trimIndent() else null

    private val gists = listOf(
        Gist(
            "aa11bb22cc33dd44ee55", "Retry with backoff in 20 lines", true, ME,
            listOf(GistFile("retry.kt", "Kotlin", 512, RETRY)), ago(400), ago(20), comments = 3,
        ),
        Gist(
            "ff00ee11dd22cc33bb44", "Build log from the failing release", false, ME,
            listOf(GistFile("build.log", "Text", 2048, "> Task :app:lintFdroidDebug FAILED\nLint found 1 error.\n")), ago(30), ago(30),
        ),
        Gist(
            "0a1b2c3d4e5f6a7b8c9d", "Notes on Mermaid", true, "coral",
            listOf(
                GistFile("notes.md", "Markdown", 300, "# Notes\n\n```mermaid\nsequenceDiagram\n  App->>GitHub: GET /user\n  GitHub-->>App: 200 OK\n```\n"),
                GistFile("example.mmd", null, 40, "graph TD\n  A --> B\n"),
            ),
            ago(900), ago(100),
        ),
    )

    val starredGists = setOf("0a1b2c3d4e5f6a7b8c9d")

    fun gists(owner: String?, starred: Boolean): List<Gist> = when {
        starred -> gists.filter { it.id in starredGists }
        owner == null || owner == ME -> gists.filter { it.owner == ME }
        else -> gists.filter { it.owner == owner }.ifEmpty { gists.filter { it.public }.map { it.copy(owner = owner) } }
    }

    fun gist(id: String): Gist? = gists.firstOrNull { it.id == id }

    fun revisions(id: String) = listOf(
        GistRevision("3c1d0e9a2b7f", ago(20), 4, 1, ME),
        GistRevision("9a8b7c6d5e4f", ago(400), 20, 0, ME),
    )

    val categories = listOf(
        DiscussionCategory("C1", "Announcements", ":mega:", false),
        DiscussionCategory("C2", "Q&A", ":pray:", true),
        DiscussionCategory("C3", "Ideas", ":bulb:", false),
        DiscussionCategory("C4", "Polls", ":bar_chart:", false),
    )

    fun discussions(repository: String, categoryId: String?): List<DiscussionSummary> {
        val all = listOf(
            DiscussionSummary(repository, 101, "How do I render Mermaid diagrams offline?", "coral", ago(2), 4, 12, true, "Q&A", ":pray:"),
            DiscussionSummary(repository, 98, "Version 2.0 is out", "drift", ago(30), 9, 40, false, "Announcements", ":mega:"),
            DiscussionSummary(repository, 95, "Idea: dark theme for code blocks", "anemone", ago(60), 2, 7, false, "Ideas", ":bulb:"),
            DiscussionSummary(repository, 90, "Which platform do you use most?", "urchin", ago(200), 15, 3, false, "Polls", ":bar_chart:"),
            DiscussionSummary(repository, 87, "Build fails with Gradle 9", "starfish", ago(300), 1, 0, false, "Q&A", ":pray:"),
        )
        val name = categories.firstOrNull { it.id == categoryId }?.name ?: return all
        return all.filter { it.category == name }
    }

    fun discussion(repository: String, number: Int): Discussion {
        val summary = discussions(repository, null).firstOrNull { it.number == number } ?: discussions(repository, null).first()
        val answer = DiscussionComment(
            "DC2", "drift", "Use a fenced block with `mermaid`; Tentako draws flowcharts natively:\n\n```mermaid\ngraph TD\n  A[Markdown] --> B[Diagram]\n```",
            ago(3), isAnswer = summary.answered, upvotes = 8, viewerCanUpvote = true, viewerCanMarkAsAnswer = !summary.answered,
            viewerCanUnmarkAsAnswer = summary.answered, reactions = listOf(Reaction("🎉", 3), Reaction("❤️", 1)),
            replies = listOf(DiscussionComment("DC3", "coral", "Thanks, that works :tada:", ago(2), viewerCanUpvote = true)),
        )
        return Discussion(
            id = "D_demo_$number",
            repository = repository,
            number = summary.number,
            title = summary.title,
            body = "I would like to show diagrams in my README without a network connection.\n\n> [!NOTE]\n> This is on Android 15.",
            author = summary.author,
            createdAt = ago(50),
            upvotes = summary.upvotes,
            viewerHasUpvoted = false,
            viewerCanUpvote = true,
            category = summary.category,
            categoryEmoji = summary.categoryEmoji,
            answerable = summary.category == "Q&A",
            answered = summary.answered,
            locked = false,
            reactions = listOf(Reaction("👍", 5), Reaction("👀", 2)),
            comments = listOf(
                DiscussionComment("DC1", "anemone", "Same question here. Did you find a way?", ago(10), upvotes = 1, viewerCanUpvote = true, viewerCanMarkAsAnswer = summary.category == "Q&A"),
                answer,
            ),
            poll = if (summary.category == "Polls") Poll("Which platform do you use most?", listOf("Android" to 12, "iOS" to 5, "Web" to 9), 26) else null,
        )
    }

}
