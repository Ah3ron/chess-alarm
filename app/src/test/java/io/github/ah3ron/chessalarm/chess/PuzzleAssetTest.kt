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
        assertTrue("Expected at least 900 puzzles, got ${lines.size}", lines.size >= 900)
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
        var easy = 0
        var medium = 0
        var hard = 0
        for (line in lines) {
            val fields = line.split('|')
            assertEquals("Line must have 6 fields: $line", 6, fields.size)
            val id = fields[0]
            val fenField = fields[1]
            val movesField = fields[2]
            val ratingField = fields[3]
            val tierField = fields[4]
            val mateField = fields[5]
            assertTrue("Puzzle id must not be blank", id.isNotBlank())

            val mateIn = mateField.toInt()
            assertTrue("mateIn must be 1..3: $line", mateIn in 1..3)

            val rating = ratingField.toInt()
            val tier = tierField.toInt()
            when (tier) {
                0 -> {
                    assertTrue("Easy rating $rating must be < 1200", rating < 1200)
                    easy++
                }

                1 -> {
                    assertTrue("Medium rating $rating must be 1200..1799", rating in 1200..1799)
                    medium++
                }

                2 -> {
                    assertTrue("Hard rating $rating must be >= 1800", rating >= 1800)
                    hard++
                }

                else -> {
                    throw AssertionError("Unknown tier $tier in $line")
                }
            }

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
        assertTrue("Every tier must be present", easy > 0 && medium > 0 && hard > 0)
    }
}
