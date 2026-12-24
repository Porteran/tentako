package io.github.professorengineergit.tentako.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class WrapLinesTest {
    @Test
    fun fillsEachLineBeforeTheNext() {
        assertEquals(listOf(0, 0, 1, 1), lineOf(listOf(40, 50, 60, 30), room = 100, gap = 10))
        assertEquals(emptyList<Int>(), lineOf(emptyList(), 100, 10))
    }

    @Test
    fun whatIsTooWideGetsALineOfItsOwn() = assertEquals(listOf(0, 1, 2), lineOf(listOf(20, 100, 20), room = 100, gap = 10))

    @Test
    fun leavesRoomForTheButton() {
        val widths = List(8) { 45 }
        // six fit on three lines, the button takes the place of the last
        assertEquals(5, shownBefore(widths, button = 45, room = 100, gap = 10, lines = 3))
        // a wide one needs a line for itself
        assertEquals(4, shownBefore(widths, button = 90, room = 100, gap = 10, lines = 3))
        assertEquals(0, shownBefore(widths, button = 90, room = 100, gap = 10, lines = 1))
    }
}
