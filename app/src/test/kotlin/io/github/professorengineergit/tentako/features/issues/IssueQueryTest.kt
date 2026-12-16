package io.github.professorengineergit.tentako.features.issues

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IssueQueryTest {
    @Test
    fun defaultFilterQuery() {
        assertEquals("repo:octo/app is:issue is:open", IssueFilter().query("octo/app"))
    }

    @Test
    fun fullFilterQuery() {
        val filter = IssueFilter(
            state = StateFilter.CLOSED, assignedToMe = true, createdByMe = true, mentionsMe = true,
            labels = listOf("bug", "good first issue"), milestone = "v2.0", noAssignee = true,
            sort = IssueSort.UPDATED, text = "crash",
        )
        assertEquals(
            "repo:octo/app is:issue is:closed assignee:@me author:@me mentions:@me label:bug label:\"good first issue\" milestone:v2.0 no:assignee crash",
            filter.query("octo/app"),
        )
        assertEquals("updated", filter.sort.field)
        assertEquals(7, filter.activeCount)
    }

    @Test
    fun severalRepositories() {
        assertEquals(
            "repo:a/b repo:c/d is:issue is:open no:label",
            IssueFilter(noLabel = true, sort = IssueSort.OLDEST).queryIn(listOf("repo:a/b", "repo:c/d")),
        )
        assertEquals("org:github is:issue is:open", IssueFilter().queryIn(listOf("org:github")))
    }

    @Test
    fun parsesWebsiteQuery() {
        val filter = IssueFilter.parse("is:issue+state:open+label:\"good first issue\" assignee:@me sort:updated-desc repo:x/y flaky test")
        assertEquals(StateFilter.OPEN, filter.state)
        assertEquals(listOf("good first issue"), filter.labels)
        assertEquals(true, filter.assignedToMe)
        assertEquals(IssueSort.UPDATED, filter.sort)
        assertEquals("flaky test", filter.text)
    }

    @Test
    fun withoutStateMeansAll() {
        assertEquals(StateFilter.ALL, IssueFilter.parse("author:@me").state)
    }

    @Test
    fun roundTrip() {
        val filter = IssueFilter(labels = listOf("needs triage"), milestone = "Q1 2027", noLabel = false, sort = IssueSort.COMMENTS, text = "type:bug")
        assertEquals(filter, IssueFilter.parse(filter.visibleQuery()))
    }

    @Test
    fun triageQueue() {
        assertEquals("repo:o/r is:issue is:open no:label no:assignee", IssueFilter.triage(true, true, null).query("o/r"))
        assertEquals("repo:o/r is:issue is:open label:\"needs triage\"", IssueFilter.triage(true, false, "needs triage").query("o/r"))
        assertEquals(IssueSort.OLDEST, IssueFilter.triage(true, true, null).sort)
    }

    @Test
    fun links() {
        assertEquals(listOf("o/r", "issues"), IssueLinks.route(listOf("o", "r", "issues"), emptyMap()))
        assertEquals(
            listOf("o/r", "issues", "is:open label:bug"),
            IssueLinks.route(listOf("o", "r", "issues"), mapOf("q" to "is:open+label:bug")),
        )
        assertEquals(listOf("o/r", "new"), IssueLinks.route(listOf("o", "r", "issues", "new", "choose"), emptyMap()))
        val path = IssueLinks.route(listOf("o", "r", "issues", "new"), mapOf("template" to "bug.yml", "title" to "Hello+world"))!!
        assertEquals(listOf("o/r", "new", "template=bug.yml", "title=Hello world"), path)
        assertEquals(mapOf("template" to "bug.yml", "title" to "Hello world"), IssueLinks.newIssueParams(path))
        assertNull(IssueLinks.route(listOf("o", "r", "issues", "12"), emptyMap()))
        assertNull(IssueLinks.route(listOf("o", "r", "pulls"), emptyMap()))
        assertNull(IssueLinks.route(listOf("o", "..", "issues"), emptyMap()))
    }
}
