package io.github.professorengineergit.tentako.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubLinksTest {
    @Test fun issuesAndPullRequestsOpenNatively() {
        val expected = Destination.Thread("octo/repo", 7)
        assertEquals(expected, GitHubLinks.route("https://github.com/octo/repo/issues/7"))
        assertEquals(expected, GitHubLinks.route("https://www.github.com/octo/repo/pull/7?tab=files#x"))
    }

    @Test fun everythingElseStaysOnTheWeb() {
        listOf(
            "https://github.com/octo/repo/settings",
            "https://github.com/octo/repo/pull/7/files",
            "https://github.com/octo/repo/issues/new",
            "https://evil.example/octo/repo/issues/7",
            "https://github.com.evil.example/octo/repo/issues/7",
            "http://github.com/octo/repo/issues/7",
            "not a link",
        ).forEach { assertTrue(it, GitHubLinks.route(it) is Destination.Web) }
    }

    @Test fun craftedPathsNeverReachTheApi() {
        listOf(
            "https://github.com/%2e%2e/x/issues/1",
            "https://github.com/octo/%2e%2e/issues/1",
            "https://github.com/../x/issues/1",
            "https://github.com/octo/repo%3Fa=1/issues/1",
            "https://github.com/octo/repo%2Fx/issues/1",
        ).forEach { assertTrue(it, GitHubLinks.route(it) is Destination.Web) }
    }

    @Test fun findsALinkInSharedText() {
        assertEquals("https://github.com/octo/repo/issues/1", GitHubLinks.findIn("Look: https://github.com/octo/repo/issues/1."))
        assertEquals("https://github.com/octo/repo/pull/3", GitHubLinks.findIn("see (https://github.com/octo/repo/pull/3) now"))
        assertNull(GitHubLinks.findIn("nothing here"))
    }

    @Test
    fun keepsCommentAnchor() {
        assertEquals(Destination.Thread("octo/repo", 7, 99), GitHubLinks.route("https://github.com/octo/repo/issues/7#issuecomment-99"))
        assertEquals(Destination.Thread("octo/repo", 7), GitHubLinks.route("https://github.com/octo/repo/pull/7#discussion_r5"))
    }
}
