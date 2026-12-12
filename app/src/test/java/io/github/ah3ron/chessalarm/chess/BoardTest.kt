package io.github.ah3ron.chessalarm.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class BoardTest {
    private val startFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
    private val kiwipeteFen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"

    @Test
    fun `start position has 20 legal moves`() {
        val board = Board.fromFen(startFen)
        assertEquals(20, board.legalMoves().size)
    }

    @Test
    fun `kiwipete has 48 legal moves`() {
        val board = Board.fromFen(kiwipeteFen)
        assertEquals(48, board.legalMoves().size)
    }

    @Test
    fun `kiwipete allows castling for both sides`() {
        val board = Board.fromFen(kiwipeteFen)
        val castleMoves = board.legalMoves().filter { it.isCastle }
        assertEquals(listOf("e1c1", "e1g1"), castleMoves.map { it.uci() }.sorted())
    }

    @Test
    fun `castling rights are lost after king moves`() {
        val board = Board.fromFen(kiwipeteFen)
        board.makeMove(board.findUciMove("e1f1")!!)
        // Only the rights field changes; white loses both, black keeps both.
        assertEquals("kq", board.toFen().split(" ")[2])
    }

    @Test
    fun `fen round trip preserves state`() {
        val fens =
            listOf(
                startFen,
                kiwipeteFen,
                "rnbqkbnr/ppp1p1pp/8/3pPp2/8/8/PPPP1PPP/RNBQKBNR w KQkq f6 0 3",
                "4k3/8/8/8/8/8/8/4K3 b - - 12 34",
            )
        for (fen in fens) {
            assertEquals(fen, Board.fromFen(fen).toFen())
        }
    }

    @Test
    fun `make and unmake restore the exact position`() {
        val board = Board.fromFen(kiwipeteFen)
        val original = board.toFen()
        val random = Random(42)
        val played = ArrayList<Pair<Move, Undo>>()

        repeat(12) {
            val moves = board.legalMoves()
            assertTrue(moves.isNotEmpty())
            val move = moves[random.nextInt(moves.size)]
            played.add(move to board.makeMove(move))
        }
        for (i in played.indices.reversed()) {
            board.unmakeMove(played[i].first, played[i].second)
        }
        assertEquals(original, board.toFen())
    }

    @Test
    fun `fools mate is checkmate`() {
        val board = Board.fromFen(startFen)
        for (uci in listOf("f2f3", "e7e5", "g2g4", "d8h4")) {
            val move = board.findUciMove(uci)
            assertNotNull("Move $uci must be legal", move)
            board.makeMove(move!!)
        }
        assertTrue(board.isCheckmate())
    }

    @Test
    fun `stalemate position is detected`() {
        val board = Board.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertTrue(board.isStalemate())
        assertFalse(board.isCheckmate())
        assertTrue(board.legalMoves().isEmpty())
    }

    @Test
    fun `en passant capture is generated`() {
        val board = Board.fromFen("rnbqkbnr/ppp1p1pp/8/3pPp2/8/8/PPPP1PPP/RNBQKBNR w KQkq f6 0 3")
        val ep = board.legalMoves().firstOrNull { it.isEnPassant }
        assertNotNull(ep)
        assertEquals("e5f6", ep!!.uci())
        board.makeMove(ep)
        // The captured pawn is removed from f5.
        assertEquals(null, board.pieceAt(Squares.fromName("f5")))
    }

    @Test
    fun `illegal move is not found`() {
        val board = Board.fromFen(startFen)
        assertEquals(null, board.findUciMove("e1g1"))
    }
}
