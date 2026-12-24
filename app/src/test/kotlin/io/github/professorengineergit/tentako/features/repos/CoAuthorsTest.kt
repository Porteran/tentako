package io.github.professorengineergit.tentako.features.repos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoAuthorsTest {
    @Test fun readsEverybodyNamedInACommit() {
        val body = """{"data":{"repository":{"defaultBranchRef":{"target":{"history":{"pageInfo":{"hasNextPage":false,"endCursor":"x"},"nodes":[
            {"authors":{"nodes":[{"user":{"login":"coral","avatarUrl":"https://a/1"}},{"user":{"login":"drift","avatarUrl":null}},{"user":null}]}},
            {"authors":{"nodes":[{"user":{"login":"coral","avatarUrl":"https://a/1"}},{"user":{"login":"coral","avatarUrl":"https://a/1"}}]}}
        ]}}}}}}"""
        val (people, next) = ReposJson.commitAuthors(body)
        assertEquals(listOf("coral", "drift", "coral"), people.map { it.login })
        assertNull(next)
    }

    @Test fun anEmptyRepositoryHasNobody() {
        assertEquals(emptyList<Person>() to null, ReposJson.commitAuthors("""{"data":{"repository":{"defaultBranchRef":null}}}"""))
    }

    @Test fun onlyTheMissingOnesAreAdded() {
        val known = listOf(Person("Coral", null, contributions = 9))
        val authors = listOf(Person("coral", null, contributions = 8), Person("drift", null, contributions = 1), Person("mira", null, contributions = 3))
        assertEquals(listOf("Coral" to 9, "mira" to 3, "drift" to 1), ReposSource.withCoAuthors(known, authors).map { it.login to it.contributions })
    }
}
