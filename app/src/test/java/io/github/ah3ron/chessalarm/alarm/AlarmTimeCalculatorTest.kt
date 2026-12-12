package io.github.ah3ron.chessalarm.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AlarmTimeCalculatorTest {
    /** Builds a fixed calendar for a given weekday/time. */
    private fun calendar(
        year: Int,
        // 1-based
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Calendar =
        Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }

    private val mondayNoon = calendar(2026, 12, 7, 12, 0) // 2026-12-07 is a Monday

    @Test
    fun `one-shot later today triggers today`() {
        val trigger = AlarmTimeCalculator.nextTrigger(18, 0, 0, mondayNoon)
        assertEquals(calendar(2026, 12, 7, 18, 0).timeInMillis, trigger)
    }

    @Test
    fun `one-shot earlier today triggers tomorrow`() {
        val trigger = AlarmTimeCalculator.nextTrigger(7, 30, 0, mondayNoon)
        assertEquals(calendar(2026, 12, 8, 7, 30).timeInMillis, trigger)
    }

    @Test
    fun `repeat on another day triggers next week`() {
        // Bit 0 = Monday, bit 1 = Tuesday. Tuesday bit only.
        val tuesdayOnly = 0b10
        val trigger = AlarmTimeCalculator.nextTrigger(7, 30, tuesdayOnly, mondayNoon)
        assertEquals(calendar(2026, 12, 8, 7, 30).timeInMillis, trigger)
    }

    @Test
    fun `repeat later the same day triggers today`() {
        val mondayOnly = 0b1
        val trigger = AlarmTimeCalculator.nextTrigger(18, 0, mondayOnly, mondayNoon)
        assertEquals(calendar(2026, 12, 7, 18, 0).timeInMillis, trigger)
    }

    @Test
    fun `repeat after the same day passes triggers next week`() {
        val mondayOnly = 0b1
        val trigger = AlarmTimeCalculator.nextTrigger(7, 30, mondayOnly, mondayNoon)
        assertEquals(calendar(2026, 12, 14, 7, 30).timeInMillis, trigger)
    }

    @Test
    fun `every-day mask returns the nearest occurrence`() {
        val everyDay = 0b1111111
        val trigger = AlarmTimeCalculator.nextTrigger(18, 0, everyDay, mondayNoon)
        assertEquals(calendar(2026, 12, 7, 18, 0).timeInMillis, trigger)
    }

    @Test
    fun `trigger is always in the future`() {
        val now = calendar(2026, 12, 7, 18, 0)
        val trigger = AlarmTimeCalculator.nextTrigger(18, 0, 0, now)
        assertTrue(trigger > now.timeInMillis)
    }
}
