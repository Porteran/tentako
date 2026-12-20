package io.github.professorengineergit.tentako.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import io.github.professorengineergit.tentako.screenshots.TestApplication
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// issue #5: scrolling over a README image opened its link menu
@RunWith(RobolectricTestRunner::class)
@Config(application = TestApplication::class)
class LongPressOnlyTest {
    @get:Rule val compose = createComposeRule()

    private fun setUp(): () -> Int {
        var count = 0
        compose.setContent {
            Column(Modifier.height(300.dp).verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().height(200.dp).testTag("image").longPressOnly { count++ })
                Box(Modifier.fillMaxWidth().height(800.dp))
            }
        }
        return { count }
    }

    @Test fun scrollIsNotALongPress() {
        val count = setUp()
        compose.onNodeWithTag("image").performTouchInput { swipeUp(durationMillis = 800) }
        compose.waitForIdle()
        assertEquals(0, count())
    }

    @Test fun holdingStillIsALongPress() {
        val count = setUp()
        compose.onNodeWithTag("image").performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(1, count())
    }
}
