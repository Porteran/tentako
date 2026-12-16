package io.github.professorengineergit.tentako

import io.github.professorengineergit.tentako.core.Comment
import io.github.professorengineergit.tentako.core.Notification
import io.github.professorengineergit.tentako.core.Reason
import io.github.professorengineergit.tentako.core.SubjectKind
import io.github.professorengineergit.tentako.core.Thread

/** Made-up data so the app can be tried without an account. */
object Demo {
    private const val HOUR = 3_600_000L

    private fun item(id: Int, repo: String, title: String, kind: SubjectKind, reason: Reason, hours: Int, unread: Boolean = true) =
        Notification(
            id.toString(), repo, title, kind, reason, unread, System.currentTimeMillis() - hours * HOUR,
            if (kind == SubjectKind.ISSUE || kind == SubjectKind.PULL_REQUEST) id else null,
            "https://github.com",
        )

    fun notifications() = listOf(
        item(42, "example/ink", "Render SVG images in markdown", SubjectKind.PULL_REQUEST, Reason.REVIEW_REQUESTED, 1),
        item(17, "example/reef", "Swipe gestures feel too sensitive", SubjectKind.ISSUE, Reason.MENTION, 3),
        item(8, "example/ink", "CI: unit tests failed on main", SubjectKind.CHECK_SUITE, Reason.CI, 5),
        item(23, "example/reef", "Add dark theme for code blocks", SubjectKind.ISSUE, Reason.ASSIGN, 26),
        item(5, "example/kelp", "Version 2.1.0", SubjectKind.RELEASE, Reason.SUBSCRIBED, 50, unread = false),
    )

    fun thread(repository: String, number: Int, title: String) = Thread(
        repository, number, title, "open", "coral", BODY, System.currentTimeMillis() - 30 * HOUR,
        listOf(
            Comment("drift", "Looks good. Can you add a test for **wide** images?", System.currentTimeMillis() - 4 * HOUR),
            Comment("coral", "Done:\n\n```kotlin\nassertEquals(320, image.width)\n```", System.currentTimeMillis() - HOUR),
        ),
        "https://github.com",
    )

    private val BODY = """
        ## What changes
        SVG images now show up right inside descriptions and comments.

        ![SVG badge](https://img.shields.io/badge/SVG-renders-brightgreen)

        - [x] badges
        - [x] diagrams exported as SVG
        - [ ] animated SVG

        | Format | Before | After |
        |---|---|---|
        | PNG | yes | yes |
        | SVG | no | yes |
    """.trimIndent()
}
