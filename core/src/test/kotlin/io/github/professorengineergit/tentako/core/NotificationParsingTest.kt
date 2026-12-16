package io.github.professorengineergit.tentako.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationParsingTest {
    private fun payload(type: String, url: String) = """
        [{"id":"1","unread":true,"reason":"review_requested","updated_at":"2026-01-02T03:04:05Z",
          "subject":{"title":"Fix it","type":"$type","url":$url},
          "repository":{"full_name":"octo/repo","private":false}}]
    """

    @Test fun pullRequestGetsNumberAndWebLink() {
        val n = GitHubApi.parseNotifications(payload("PullRequest", "\"https://api.github.com/repos/octo/repo/pulls/12\"")).single()
        assertEquals(12, n.number)
        assertEquals("https://github.com/octo/repo/pull/12", n.webUrl)
        assertEquals(Reason.REVIEW_REQUESTED, n.reason)
    }

    @Test fun checkSuiteWithoutUrlLinksToActions() {
        val n = GitHubApi.parseNotifications(payload("CheckSuite", "null")).single()
        assertNull(n.number)
        assertEquals("https://github.com/octo/repo/actions", n.webUrl)
    }

    @Test fun ciNotificationsOpenTheRunsOfTheirBranch() {
        assertEquals(
            "https://github.com/o/r/actions?query=branch%3Afeature%2Fx",
            GitHubApi.actionsUrl("https://github.com/o/r", "CI workflow run failed for feature/x branch"),
        )
        assertEquals("https://github.com/o/r/actions", GitHubApi.actionsUrl("https://github.com/o/r", "Something else"))
    }
}
