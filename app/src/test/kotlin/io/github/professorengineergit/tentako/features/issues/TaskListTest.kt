package io.github.professorengineergit.tentako.features.issues

import io.github.professorengineergit.tentako.features.people.markdown.RichMarkdown
import io.github.professorengineergit.tentako.ui.sameBoxes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskListTest {
    private val body = "Intro\r\n- [ ] first **big** one\r\n- [x] see [docs](https://a.b)\r\n```\r\n- [ ] only code\r\n```\r\n  1. [X] third\r\n- [] no\r\n- plain"

    @Test fun findsTasksOutsideOfCode() {
        val tasks = TaskList.of(body)
        assertEquals(listOf("first big one", "see docs", "third"), tasks.map { it.text })
        assertEquals(listOf(false, true, true), tasks.map { it.done })
    }

    @Test fun ticksOnlyChangeTheirMark() {
        val (first, second, third) = TaskList.of(body)
        assertEquals(body, TaskList.ticked(body, setOf(second.at, third.at)))
        assertEquals(body.replace("- [ ] first", "- [x] first").replace("- [x] see", "- [ ] see"), TaskList.ticked(body, setOf(first.at, third.at)))
    }

    // the way Renovate and similar bots write
    private val bot = """
        ## Dashboard
        <!-- a template
         - [ ] not a task
        -->
         - [ ] <!-- approve=one -->`chore` one
        - [ ] <!-- only a remark -->

        <details><summary>More</summary>

        - [x] two
        - [ ] two

        </details>

        > [!NOTE]
        > - [ ] three $

        - [X] ![a](https://a.b/c.png) four
    """.trimIndent()

    @Test fun leavesOutRemarks() {
        assertEquals(listOf("chore one", "two", "two", "three $", "a four"), TaskList.of(bot).map { it.text })
    }

    @Test fun boxesOnTheScreenAreTheOnesInTheText() {
        val tasks = TaskList.of(bot)
        assertTrue(sameBoxes(RichMarkdown.parse(bot), tasks))
        assertFalse(sameBoxes(RichMarkdown.parse(bot), tasks.drop(1)))
    }

    @Test fun findsTheTaskAgain() {
        val tasks = TaskList.of(bot)
        val moved = "- [ ] new\n$bot"
        assertEquals("three $", TaskList.find(moved, tasks[3], 3)?.text)
        assertEquals(moved.replace("- [ ] three", "- [x] three"), TaskList.toggled(moved, TaskList.find(moved, tasks[3], 3)!!))
        // twice the same text and no longer at its place
        assertNull(TaskList.find("- [ ] new\n- [ ] newer\n$bot", tasks[1], 1))
        // ticked by somebody else meanwhile
        assertNull(TaskList.find(bot.replace("- [ ] three", "- [x] three"), tasks[3], 3))
        assertNull(TaskList.find("nothing", tasks[0], 0))
    }

    @Test fun picturesKeepTheirAddress() {
        val written = "![p](https://github.com/private)\n- [ ] a\n- [x] b"
        val shown = written.replace("github.com/private", "camo/longer/address")
        val now = written.replace("[ ]", "[x]")
        assertEquals(shown.replace("[ ]", "[x]"), TaskList.follow(shown, written, now))
        assertEquals("other - [x] a", TaskList.follow(shown, written, "other - [x] a"))
    }
}
