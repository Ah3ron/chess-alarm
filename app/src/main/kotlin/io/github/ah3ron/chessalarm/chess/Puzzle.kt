package io.github.ah3ron.chessalarm.chess

/** Puzzle rating bands offered when creating an alarm (Lichess Elo). */
@Suppress("MagicNumber")
enum class PuzzleDifficulty(
    val label: String,
    val minRating: Int,
    val maxRating: Int,
) {
    UNDER_1200("Under 1200", 0, 1200),
    RATING_1200_1600("1200–1600", 1200, 1600),
    RATING_1600_2000("1600–2000", 1600, 2000),
    RATING_2000_PLUS("2000+", 2000, Int.MAX_VALUE),
    ;

    /** Whether a puzzle with [rating] belongs to this band. */
    fun contains(rating: Int): Boolean = rating >= minRating && rating < maxRating

    companion object {
        fun fromOrdinal(ordinal: Int): PuzzleDifficulty = entries.getOrElse(ordinal) { UNDER_1200 }
    }
}

/**
 * A mate puzzle.
 *
 * [solution] follows Lichess semantics: the first move is the opponent's
 * blunder, the remaining moves are the solver's line ending in mate.
 */
data class Puzzle(
    val id: String,
    val fen: String,
    val solution: List<Move>,
    val rating: Int,
    val mateIn: Int,
) {
    /** Number of moves the solver has to find. */
    val solverMoves: Int get() = mateIn
}
