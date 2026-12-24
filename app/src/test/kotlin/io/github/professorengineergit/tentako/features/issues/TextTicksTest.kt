package io.github.professorengineergit.tentako.features.issues

import io.github.professorengineergit.tentako.features.people.PeopleBodies
import io.github.professorengineergit.tentako.features.pulls.PullsQueries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TextTicksTest {
    @Test
    fun findsOurEditOfOneText() {
        assertEquals("new", TextTicks.editOf(PullsQueries.editReview("R", "new"), "R")?.get("body"))
        assertEquals("new", TextTicks.editOf(PullsQueries.editReviewComment("C", "new"), "C")?.get("body"))
        assertEquals("new", TextTicks.editOf(PeopleBodies.editComment("DC", "new"), "DC")?.get("body"))
        assertNotNull(TextTicks.editOf(PeopleBodies.editDiscussion("D", null, "new"), "D"))
        assertNull(TextTicks.editOf(PullsQueries.editReview("R", "new"), "other"))
        // a new comment names the discussion too
        assertNull(TextTicks.editOf(PeopleBodies.discussionComment("D", "hello", null), "D"))
        assertNull(TextTicks.editOf(null, "D"))
    }

    @Test
    fun aTickLeavesTheTitleAlone() {
        assertNull(TextTicks.editOf(PeopleBodies.editDiscussion("D", null, "new"), "D")!!["title"])
        assertEquals("kept", TextTicks.editOf(PeopleBodies.editDiscussion("D", "kept", "new"), "D")!!["title"])
    }

    @Test
    fun onlyTextsWeMayChange() {
        assertEquals("- [ ] a", TextTicks.parse("""{"data":{"node":{"body":"- [ ] a","viewerCanUpdate":true}}}"""))
        assertNull(TextTicks.parse("""{"data":{"node":{"body":"- [ ] a","viewerCanUpdate":false}}}"""))
        assertNull(TextTicks.parse("""{"data":{"node":null}}"""))
    }

    @Test
    fun ourTickShowsUntilGitHubHasSomethingNewer() {
        val edit = TextTicks.Edit(setOf("- [ ] a", "- [x] a"), "- [ ] a!")
        assertEquals("- [ ] a!", edit.over("- [x] a"))
        assertEquals("written by a bot", edit.over("written by a bot"))
    }
}
