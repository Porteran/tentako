package io.github.professorengineergit.tentako.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.professorengineergit.tentako.features.issues.TaskList
import io.github.professorengineergit.tentako.screenshots.TestApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = TestApplication::class)
class BoxesTest {
    @get:Rule val compose = createComposeRule()

    private val filler = "word ".repeat(1_000)

    /** a long text is read again beside the screen after a tick */
    private fun waitFor(box: String, on: Boolean) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasContentDescription(box) and if (on) isOn() else isOff()).fetchSemanticsNodes().isNotEmpty()
    }

    private fun check(start: String) {
        var text by mutableStateOf(start)
        compose.setContent {
            val tasks = TaskList.of(text)
            MarkdownText(text, repository = "octo/app", ticks = Ticks(tasks, emptySet()) { text = TaskList.toggled(text, tasks[it]) })
        }
        fun tap(box: String, on: Boolean) {
            waitFor(box, on)
            compose.onNodeWithContentDescription(box).performClick()
            waitFor(box, !on)
        }
        tap("two", false)
        tap("one", true)
        compose.onNodeWithText("More").performClick()
        tap("three", false)
        assertEquals(start.replace("[X] one", "[ ] one").replace("[ ] <!-- id -->two", "[x] <!-- id -->two").replace("[ ] three", "[x] three"), text)
    }

    private val list = "# Plan\n- [X] one\n- [ ] <!-- id -->two\n\n<details><summary>More</summary>\n\n- [ ] three\n\n</details>\n"

    @Test fun aTapTicksItsOwnBox() = check(list)

    @Test fun alsoInALongText() = check("$list\n$filler")

    @Test fun nothingToTapWithoutTheRight() {
        compose.setContent { MarkdownText(list, repository = "octo/app") }
        compose.onNodeWithText("one").assertExists()
        compose.onAllNodes(isToggleable()).assertCountEquals(0)
    }
}
