package io.github.ah3ron.chessalarm.ui

/** Weekday names in bitmask order (bit 0 = Monday). */
internal val DAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** Human-readable repeat summary for a [repeatDays] bitmask. */
internal fun repeatLabel(repeatDays: Int): String {
    if (repeatDays == 0) return "Once"
    val days = DAY_NAMES.filterIndexed { index, _ -> repeatDays and (1 shl index) != 0 }
    return if (days.size == DAY_NAMES.size) "Every day" else days.joinToString(" ")
}
