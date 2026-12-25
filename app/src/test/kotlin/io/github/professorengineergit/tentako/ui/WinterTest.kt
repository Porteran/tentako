package io.github.professorengineergit.tentako.ui

import io.github.professorengineergit.tentako.data.Winter
import io.github.professorengineergit.tentako.data.WinterEffect
import io.github.professorengineergit.tentako.data.WinterMode
import io.github.professorengineergit.tentako.data.WinterSeason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WinterTest {
    private val eve = LocalDate.of(2026, 12, 31)
    private fun months(season: WinterSeason) = (1..12).filter { season.covers(LocalDate.of(2027, it, 15)) }

    @Test fun seasons() {
        assertEquals(listOf(1, 2, 12), months(WinterSeason.NORTH))
        assertEquals(listOf(6, 7, 8), months(WinterSeason.SOUTH))
        assertEquals((1..12).toList(), months(WinterSeason.ALWAYS))
    }

    @Test fun aLevelIsOnlyASetOfSwitches() {
        WinterMode.entries.forEach { assertEquals(it, Winter().with(it).mode) }
        val own = Winter().with(WinterMode.ULTRA).with(WinterEffect.WIDGETS, false)
        assertNull(own.mode)
        assertEquals(WinterMode.ULTRA, own.with(WinterEffect.WIDGETS, true).mode)
    }

    @Test fun nothingOutOfSeason() = assertEquals(WinterMode.OFF, Winter().with(WinterMode.ULTRA).on(LocalDate.of(2027, 7, 1)).mode)

    @Test fun newYearBeatsTheLevel() {
        val off = Winter().with(WinterMode.OFF)
        assertEquals(WinterMode.ULTRA, off.on(eve).mode)
        assertEquals(WinterMode.ULTRA, off.on(eve.plusDays(1)).mode)
        assertEquals(WinterMode.OFF, off.on(eve.plusDays(2)).mode)
        assertEquals(WinterMode.OFF, off.copy(newYear = false).on(eve).mode)
        assertEquals(2027, newYearOf(eve))
        assertEquals(2027, newYearOf(eve.plusDays(1)))
    }

    @Test fun countdownShowsSecondsInTheLastMinute() {
        assertEquals("07:12", countdown(7 * 3600 + 12 * 60 + 5))
        assertEquals("00:01", countdown(61))
        assertEquals("60", countdown(60))
        assertEquals("1", countdown(1))
    }
}
