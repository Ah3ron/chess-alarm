package io.github.ah3ron.chessalarm.chess

/** Difficulty tiers of the bundled puzzle set, derived from Lichess ratings. */
enum class PuzzleTier(
    val label: String,
) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard"),
    ;

    companion object {
        fun fromOrdinal(ordinal: Int): PuzzleTier = entries.getOrElse(ordinal) { EASY }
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
    val tier: PuzzleTier,
    val mateIn: Int,
) {
    /** Number of moves the solver has to find. */
    val solverMoves: Int get() = mateIn
}
