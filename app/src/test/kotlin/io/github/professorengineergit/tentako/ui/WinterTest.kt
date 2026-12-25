package io.github.professorengineergit.tentako.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WinterTest {
    @Test fun decemberToFebruary() {
        val winter = (1..12).filter { isWinter(LocalDate.of(2027, it, 15)) }
        assertEquals(listOf(1, 2, 12), winter)
    }
}
