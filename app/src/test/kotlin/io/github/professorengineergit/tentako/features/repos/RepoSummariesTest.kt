package io.github.professorengineergit.tentako.features.repos

import org.junit.Assert.assertEquals
import org.junit.Test

class RepoSummariesTest {
    @Test
    fun batchedAnswerKeepsEveryRepoAndSkipsMissingOnes() {
        val body = """{"data":{
            "r0":{"nameWithOwner":"a/one","description":"First","stargazerCount":1234,"forkCount":5,"isPrivate":false,"isFork":false,"isArchived":true,
                  "pushedAt":"2026-12-01T10:00:00Z","primaryLanguage":{"name":"Kotlin"},"owner":{"avatarUrl":"https://x/a.png"}},
            "r1":null,
            "r2":{"nameWithOwner":"b/two","description":null,"stargazerCount":0,"forkCount":0,"isPrivate":true,"isFork":false,"isArchived":false,
                  "pushedAt":null,"primaryLanguage":null,"owner":{"avatarUrl":null}}
        }}"""
        val repos = ReposJson.summaries(body)
        assertEquals(listOf("a/one", "b/two"), repos.map { it.fullName })
        assertEquals(1234, repos[0].stars)
        assertEquals("Kotlin", repos[0].language)
        assertEquals(true, repos[0].archived)
        assertEquals(0, repos[1].stars)
        assertEquals(true, repos[1].isPrivate)
    }

    @Test
    fun brokenAnswerGivesNothingInsteadOfZeros() {
        assertEquals(emptyList<RepoSummary>(), ReposJson.summaries("""{"errors":[{"message":"x"}]}"""))
    }
}
