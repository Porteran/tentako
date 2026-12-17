package io.github.professorengineergit.tentako.core

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class ResilienceTest {
    private val server = MockWebServer()
    private lateinit var dir: File
    private var now = 1_000_000L
    private lateinit var api: GitHubApi

    private val notification = """[{"id":"1","unread":true,"reason":"mention","updated_at":"2026-01-02T03:04:05Z",
        "subject":{"title":"Hi","type":"Issue","url":"https://api.github.com/repos/o/r/issues/1"},
        "repository":{"full_name":"o/r"}}]"""

    @Before fun setUp() {
        server.start()
        dir = Files.createTempDirectory("tentako").toFile()
        val limits = RateLimits(isApi = { true }, clock = { now })
        val client = Http.client(File(dir, "http"), limits)
        api = GitHubApi({ "token" }, client, ResponseStore(File(dir, "store")), server.url("").toString().trimEnd('/'), clock = { now })
    }

    @After fun tearDown() {
        runCatching { server.close() }
        dir.deleteRecursively()
    }

    private fun ok(body: String) = MockResponse.Builder().code(200).body(body)
        .addHeader("Cache-Control", "private, max-age=0").addHeader("ETag", "\"v1\"").build()

    @Test fun unchangedAnswersAreRevalidatedWithTheETag() = runTest {
        server.enqueue(ok(notification))
        server.enqueue(MockResponse.Builder().code(304).addHeader("ETag", "\"v1\"").build())
        api.notifications(includeRead = true)
        val second = api.notifications(includeRead = true, refresh = true)
        server.takeRequest()
        assertEquals("\"v1\"", server.takeRequest().headers["If-None-Match"])
        assertEquals("Hi", second.value.single().title)
        assertNull(second.stale)
    }

    @Test fun withoutAConnectionTheSavedCopyIsShown() = runTest {
        server.enqueue(ok(notification))
        api.notifications(includeRead = true)
        server.close()
        val offline = api.notifications(includeRead = true, refresh = true)
        assertEquals(Staleness.OFFLINE, offline.stale)
        assertEquals("Hi", offline.value.single().title)
    }

    @Test fun withoutAConnectionAndNothingSavedItSaysOffline() = runTest {
        server.close()
        try {
            api.notifications(includeRead = true)
            fail()
        } catch (_: OfflineException) {
        }
    }

    @Test fun aUsedUpLimitStopsFurtherRequestsAndUsesTheSavedCopy() = runTest {
        server.enqueue(ok(notification))
        server.enqueue(
            MockResponse.Builder().code(403).body("""{"message":"API rate limit exceeded"}""")
                .addHeader("X-RateLimit-Limit", "60").addHeader("X-RateLimit-Remaining", "0")
                .addHeader("X-RateLimit-Reset", "${(now + 600_000) / 1000}").build(),
        )
        api.notifications(includeRead = true)
        val limited = api.notifications(includeRead = true, refresh = true)
        assertEquals(Staleness.RATE_LIMITED, limited.stale)
        val again = api.notifications(includeRead = true, refresh = true)
        assertEquals(Staleness.RATE_LIMITED, again.stale)
        assertEquals("no third request while blocked", 2, server.requestCount)
        try {
            api.thread("o/r", 1)
            fail()
        } catch (e: RateLimitException) {
            assertEquals(now + 600_000, e.resetAt)
        }
        now += 601_000
        server.enqueue(ok(notification))
        assertNull(api.notifications(includeRead = true, refresh = true).stale)
    }

    @Test fun followsPages() = runTest {
        server.enqueue(MockResponse.Builder().code(200).body(notification).addHeader("Link", "<${server.url("/next")}>; rel=\"next\"").build())
        server.enqueue(MockResponse.Builder().code(200).body(notification.replace("\"1\"", "\"2\"")).build())
        assertEquals(listOf("1", "2"), api.notifications(includeRead = true).value.map { it.id })
    }

    @Test fun graphqlFallsBackToTheLastAnswer() = runTest {
        server.enqueue(MockResponse.Builder().code(200).body(
            """{"data":{"viewer":{"login":"me","contributionsCollection":{"contributionCalendar":{"totalContributions":3,
               "weeks":[{"contributionDays":[{"date":"2026-01-01","contributionCount":3,"contributionLevel":"FOURTH_QUARTILE"}]}]}}}}}""",
        ).build())
        assertEquals(4, api.contributions(null).value.weeks.single().single().level)
        server.close()
        val saved = api.contributions(null)
        assertEquals(Staleness.OFFLINE, saved.stale)
        assertEquals(3, saved.value.total)
    }

    @Test fun badThreadIdsNeverReachTheNetwork() = runTest {
        try {
            api.markDone("1/../../user")
            fail()
        } catch (_: IllegalArgumentException) {
        }
        assertTrue(server.requestCount == 0)
    }

    @Test fun generalAccessOnlyAcceptsApiPaths() = runTest {
        for (path in listOf("https://evil.example/x", "//evil.example/x", "/repos/o/r/../../user", "/repos/o/r/%2e%2e/x", "relative")) {
            try {
                api.read(path) { it }
                fail("accepted $path")
            } catch (_: IllegalArgumentException) {
            }
        }
        assertEquals(0, server.requestCount)
        server.enqueue(ok("""{"a":1}"""))
        assertEquals("""{"a":1}""", api.read("/repos/o/r") { it }.value)
    }

    @Test fun failedGraphQlMutationsAreErrorsDespite200() = runTest {
        server.enqueue(ok("""{"data":null,"errors":[{"message":"Could not resolve to a node"}]}"""))
        try {
            api.write("POST", "/graphql", """{"query":"mutation { x }"}""")
            fail("accepted a failed mutation")
        } catch (e: GitHubException) {
            assertEquals(422, e.code)
            assertEquals("Could not resolve to a node", e.message)
        }
    }
}
