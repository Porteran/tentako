package io.github.professorengineergit.tentako.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    @Test
    fun comparesVersionsByNumberNotText() {
        assertTrue(Updates.newer("v1.10.0", "1.9.3"))
        assertTrue(Updates.newer("1.4", "1.3.9"))
        assertFalse(Updates.newer("v1.3.0", "1.3.0"))
        assertFalse(Updates.newer("1.3", "1.3.0"))
        assertFalse(Updates.newer("1.2.9", "1.3.0"))
        assertTrue(Updates.newer("2.0.0-beta", "1.9.0"))
    }
}
