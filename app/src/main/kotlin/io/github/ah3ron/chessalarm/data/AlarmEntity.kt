package io.github.ah3ron.chessalarm.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.github.ah3ron.chessalarm.chess.PuzzleDifficulty

/**
 * A single alarm.
 *
 * [repeatDays] is a bitmask: bit 0 = Monday ... bit 6 = Sunday; 0 means one-shot.
 */
@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
    val repeatDays: Int = 0,
    /** Ordinal of the [PuzzleDifficulty] band, defaulting to Under 1200. */
    val difficulty: Int = PuzzleDifficulty.UNDER_1200.ordinal,
    val puzzleCount: Int = 1,
    val ringtoneId: String = RingtoneCatalog.default.id,
    val vibrate: Boolean = true,
)
