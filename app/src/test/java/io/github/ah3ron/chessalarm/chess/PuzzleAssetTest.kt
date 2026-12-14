package io.github.ah3ron.chessalarm.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Validates the bundled puzzle database: every entry must be a real, solvable mate.
 */
class PuzzleAssetTest {
    private fun loadLines(): List<String> {
        val file = File("src/main/assets/puzzles.dat")
        assertTrue("Puzzle asset must exist at ${file.absolutePath}", file.exists())
        return file.readLines().filter { it.isNotBlank() }
    }

    @Test
    fun `asset contains a meaningful number of puzzles`() {
        val lines = loadLines()
        assertTrue("Expected at least 6000 puzzles, got ${lines.size}", lines.size >= 6000)
    }

    @Test
    fun `every Elo band has puzzles`() {
        val ratings = loadLines().map { it.split('|')[3].toInt() }
        PuzzleDifficulty.entries.forEach { band ->
            val count = ratings.count(band::contains)
            assertTrue("Elo band ${band.label} has no puzzles", count > 0)
        }
    }

    @Test
    fun `promotion moves keep their piece`() {
        val line = loadLines().first { it.split('|')[2].split(' ').any { uci -> uci.length == 5 } }
        val expected = line.split('|')[2]
        val puzzle = parsePuzzleLine(line)
        assertNotNull("Promotion puzzle must parse: $line", puzzle)
        assertEquals(expected, puzzle!!.solution.joinToString(" ") { it.uci() })
    }

    @Test
    fun `every puzzle is a valid mate-in-n line`() {
        val lines = loadLines()
        for (line in lines) {
            val fields = line.split('|')
            assertEquals("Line must have 5 fields: $line", 5, fields.size)
            val id = fields[0]
            val fenField = fields[1]
            val movesField = fields[2]
            val ratingField = fields[3]
            val mateField = fields[4]
            assertTrue("Puzzle id must not be blank", id.isNotBlank())

            val mateIn = mateField.toInt()
            assertTrue("mateIn must be 1..3: $line", mateIn in 1..3)

            val rating = ratingField.toInt()
            assertTrue("Rating $rating must be positive", rating > 0)

            // Lichess semantics: first move is the opponent's blunder, then the
            // solver's alternating line ending in mate. Length is always 2 * mateIn.
            val uciMoves = movesField.split(' ').filter { it.isNotBlank() }
            assertEquals("Solution length must equal 2*mateIn: $line", 2 * mateIn, uciMoves.size)

            val board = Board.fromFen(fenField.replace('_', ' '))
            val blunder = board.findUciMove(uciMoves[0])
            assertNotNull("Blunder move ${uciMoves[0]} must be legal in $line", blunder)
            board.makeMove(blunder!!)

            for (i in 1 until uciMoves.size) {
                val move = board.findUciMove(uciMoves[i])
                assertNotNull("Move ${uciMoves[i]} must be legal: $line", move)
                board.makeMove(move!!)
            }
            assertTrue("Final position must be checkmate: $line", board.isCheckmate())
        }
    }
}
