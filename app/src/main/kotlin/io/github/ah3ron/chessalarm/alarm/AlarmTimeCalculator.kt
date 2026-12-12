package io.github.ah3ron.chessalarm.alarm

import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Pure trigger-time calculation.
 *
 * [repeatDays] bit 0 = Monday ... bit 6 = Sunday; 0 = one-shot.
 */
object AlarmTimeCalculator {
    fun nextTrigger(
        hour: Int,
        minute: Int,
        repeatDays: Int,
        now: Calendar = Calendar.getInstance(),
    ): Long {
        require(hour in 0..23 && minute in 0..59) { "Invalid time $hour:$minute" }
        val base =
            (now.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        for (dayOffset in 0 until 8) {
            val candidate =
                (base.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, dayOffset)
                }
            if ((repeatDays == 0 || isRepeatingDay(candidate, repeatDays)) &&
                candidate.timeInMillis > now.timeInMillis
            ) {
                return candidate.timeInMillis
            }
        }
        // Should not happen: a valid mask always hits a day within a week.
        return base.timeInMillis + TimeUnit.DAYS.toMillis(7)
    }

    /** Calendar.DAY_OF_WEEK: SUNDAY=1 ... SATURDAY=7 mapped to bit 0=Monday ... 6=Sunday. */
    fun isRepeatingDay(
        calendar: Calendar,
        repeatDays: Int,
    ): Boolean {
        val bit = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
        return repeatDays and (1 shl bit) != 0
    }
}
