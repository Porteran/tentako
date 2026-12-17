package io.github.professorengineergit.tentako.core

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class ActionsApiTest {
    private val api = MockWebServer()
    private val storage = MockWebServer()
    private lateinit var actions: ActionsApi

    @Before fun setUp() {
        api.start()
        storage.start()
        val client = Http.client(null, RateLimits(isApi = { it.port == api.port }))
        actions = ActionsApi({ "secret-token" }, client, api.url("").toString().trimEnd('/'))
    }

    @After fun tearDown() {
        runCatching { api.close() }
        runCatching { storage.close() }
    }

    private fun redirectToStorage() = api.enqueue(
        MockResponse.Builder().code(302).addHeader("Location", storage.url("/logs/job.txt?sig=abc").toString()).build(),
    )

    @Test fun theTokenIsNotSentToTheStorageHost() = runTest {
        redirectToStorage()
        storage.enqueue(MockResponse.Builder().code(200).body("2026-01-01T00:00:00.0000000Z hello\n").build())
        val log = actions.jobLog("o/r", 42, maxBytes = 1024)
        assertEquals("Bearer secret-token", api.takeRequest().headers["Authorization"])
        val followed = storage.takeRequest()
        assertNull(followed.headers["Authorization"])
        assertEquals("/logs/job.txt?sig=abc", followed.target)
        assertEquals("2026-01-01T00:00:00.0000000Z hello\n", log.text)
        assertFalse(log.truncated)
    }

    @Test fun largeLogsAreCutAtAWholeLine() = runTest {
        redirectToStorage()
        val body = (1..1000).joinToString("\n") { "line $it with some text" } + "\n"
        storage.enqueue(MockResponse.Builder().code(200).body(body).build())
        val log = actions.jobLog("o/r", 42, maxBytes = 1000)
        assertTrue(log.truncated)
        assertTrue(log.text.length <= 1000)
        assertTrue(log.text.endsWith("with some text"))
        assertTrue(body.startsWith(log.text))
    }

    @Test fun refusalsSayWhy() = runTest {
        api.enqueue(MockResponse.Builder().code(410).body("""{"message":"Gone"}""").build())
        try {
            actions.jobLog("o/r", 42, maxBytes = 1000)
            fail()
        } catch (e: GitHubException) {
            assertEquals(410, e.code)
            assertEquals("Gone", e.message)
        }
    }

    @Test fun parsesRuns() {
        val body = """{"total_count":2,"workflow_runs":[
          {"id":30433642,"name":"Build","display_title":"Update README.md","run_number":562,"run_attempt":2,"event":"push",
           "status":"completed","conclusion":"failure","workflow_id":159038,"head_branch":"main",
           "head_sha":"acb5820ced9479c074f688cc328bf03f341a511d","path":".github/workflows/build.yml",
           "actor":{"login":"octocat"},"triggering_actor":{"login":"hubot"},
           "created_at":"2026-01-02T10:00:00Z","updated_at":"2026-01-02T10:05:30Z","run_started_at":"2026-01-02T10:00:10Z",
           "html_url":"https://github.com/octo-org/hello/actions/runs/30433642",
           "head_commit":{"id":"acb5820","message":"Update README.md\n\nMore text"},
           "pull_requests":[{"number":7,"url":"x"}],
           "head_repository":{"full_name":"someone/hello"},"repository":{"full_name":"octo-org/hello"}},
          {"id":2,"name":"CI","run_number":1,"event":"pull_request","status":"in_progress","conclusion":null,
           "head_sha":"b","created_at":"2026-01-02T11:00:00Z","updated_at":"2026-01-02T11:00:00Z","html_url":"u"}]}"""
        val runs = ActionsJson.runs(body, "octo-org/hello")
        assertEquals(2, ActionsJson.runsTotal(body))
        val first = runs[0]
        assertEquals(RunState.FAILURE, first.state)
        assertEquals("Update README.md", first.title)
        assertEquals(2, first.attempt)
        assertEquals("hubot", first.triggeringActor)
        assertEquals(listOf(7), first.pullRequests)
        assertTrue(first.isFromFork)
        assertEquals(320_000L, first.durationMillis(0))
        assertEquals(RunState.IN_PROGRESS, runs[1].state)
        assertEquals("octo-org/hello", runs[1].repository)
    }

    @Test fun parsesJobsAnnotationsArtifactsAndDeployments() {
        val jobs = ActionsJson.jobs("""{"total_count":1,"jobs":[{"id":399444496,"run_id":29679449,"name":"build",
            "status":"completed","conclusion":"success","started_at":"2026-01-02T10:00:00Z","completed_at":"2026-01-02T10:01:00Z",
            "check_run_url":"https://api.github.com/repos/o/r/check-runs/399444496","html_url":"https://github.com/o/r/runs/399444496",
            "labels":["ubuntu-latest"],"runner_name":"GitHub Actions 2",
            "steps":[{"name":"Set up job","status":"completed","conclusion":"success","number":1,
              "started_at":"2026-01-02T10:00:00Z","completed_at":"2026-01-02T10:00:02Z"},
              {"name":"Upload","status":"completed","conclusion":"skipped","number":2,"started_at":null,"completed_at":null}]}]}""")
        val job = jobs.single()
        assertEquals(399444496L, job.checkRunId)
        assertEquals(60_000L, job.durationMillis(0))
        assertEquals(RunState.SKIPPED, job.steps[1].state)

        val notes = ActionsJson.annotations("""[{"path":"src/a.kt","start_line":4,"end_line":4,"annotation_level":"failure",
            "title":"","message":"boom","blob_href":"https://github.com/o/r/blob/abc/src/a.kt"},
            {"path":".github","start_line":0,"end_line":0,"annotation_level":"warning","message":"Node 16 is deprecated"}]""")
        assertEquals(AnnotationLevel.FAILURE, notes[0].level)
        assertNull(notes[0].title)
        assertEquals(AnnotationLevel.WARNING, notes[1].level)

        val artifacts = ActionsJson.artifacts("""{"total_count":1,"artifacts":[{"id":11,"name":"Rails","size_in_bytes":556,
            "archive_download_url":"x","expired":false,"expires_at":"2026-03-21T17:43:16Z"}]}""")
        assertEquals(556L, artifacts.single().sizeBytes)

        val waiting = ActionsJson.pendingDeployments("""[{"environment":{"id":161088068,"name":"staging","html_url":"h"},
            "wait_timer":30,"current_user_can_approve":true,
            "reviewers":[{"type":"User","reviewer":{"login":"octocat"}},{"type":"Team","reviewer":{"name":"Justice League","slug":"justice-league"}}]}]""")
        assertEquals("staging", waiting.single().environment.name)
        assertEquals(listOf("octocat", "justice-league"), waiting.single().reviewers)
        assertTrue(waiting.single().canApprove)
    }

    @Test fun statesFollowStatusThenConclusion() {
        assertEquals(RunState.QUEUED, RunState.of("queued", null))
        assertEquals(RunState.WAITING, RunState.of("waiting", null))
        assertEquals(RunState.ACTION_REQUIRED, RunState.of("completed", "action_required"))
        assertEquals(RunState.CANCELLED, RunState.of("completed", "cancelled"))
        assertTrue(RunState.of("completed", "timed_out").isFailure)
    }
}
