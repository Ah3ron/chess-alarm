package io.github.ah3ron.chessalarm.chess

/**
 * Minimal, dependency-free chess engine used to validate and play mate puzzles.
 *
 * Board representation: array of 64 squares, index = rank * 8 + file,
 * where a1 = 0 and h8 = 63 (file = index and 7, rank = index ushr 3).
 */
enum class Side {
    WHITE,
    BLACK,
    ;

    val opposite: Side get() = if (this == WHITE) BLACK else WHITE
}

enum class PieceType(
    val letter: Char,
) {
    PAWN('P'),
    KNIGHT('N'),
    BISHOP('B'),
    ROOK('R'),
    QUEEN('Q'),
    KING('K'),
    ;

    companion object {
        fun fromLetter(c: Char): PieceType? = entries.firstOrNull { it.letter == c.uppercaseChar() }
    }
}

data class Piece(
    val type: PieceType,
    val side: Side,
) {
    val fenChar: Char
        get() = if (side == Side.WHITE) type.letter else type.letter.lowercaseChar()

    companion object {
        fun fromFenChar(c: Char): Piece? {
            val type = PieceType.fromLetter(c) ?: return null
            return Piece(type, if (c.isUpperCase()) Side.WHITE else Side.BLACK)
        }
    }
}

object Squares {
    const val NONE = -1

    fun of(
        file: Int,
        rank: Int,
    ): Int = rank * 8 + file

    fun file(sq: Int): Int = sq and 7

    fun rank(sq: Int): Int = sq ushr 3

    fun name(sq: Int): String = "${'a' + file(sq)}${rank(sq) + 1}"

    fun fromName(name: String): Int = of(name[0] - 'a', name[1] - '1')
}

/** A move with optional promotion; [isEnPassant] and [isCastle] are set by move generation. */
data class Move(
    val from: Int,
    val to: Int,
    val promotion: PieceType? = null,
    val isEnPassant: Boolean = false,
    val isCastle: Boolean = false,
) {
    fun uci(): String =
        Squares.name(from) + Squares.name(to) +
            (promotion?.letter?.lowercaseChar()?.toString() ?: "")
}

/** Undo record produced by [Board.makeMove]; pass it back to [Board.unmakeMove]. */
class Undo(
    val moved: Piece,
    val captured: Piece?,
    val capturedSquare: Int,
    val prevCastling: Int,
    val prevEp: Int,
    val prevHalfmove: Int,
    val prevFullmove: Int,
)

class Board private constructor() {
    private val pieces = arrayOfNulls<Piece>(64)
    private var kingSquare = intArrayOf(Squares.NONE, Squares.NONE) // [WHITE, BLACK]
    var sideToMove: Side = Side.WHITE
        private set
    private var castling = 0
    private var epSquare = Squares.NONE
    private var halfmoveClock = 0
    private var fullmoveNumber = 1

    fun pieceAt(sq: Int): Piece? = pieces[sq]

    // ---------------------------------------------------------------- FEN

    companion object {
        private const val WK = 1
        private const val WQ = 2
        private const val BK = 4
        private const val BQ = 8

        private val KNIGHT_OFFSETS = intArrayOf(1, 2, 2, 1, 2, -1, 1, -2, -1, -2, -2, -1, -2, 1, -1, 2)
        private val KING_OFFSETS = intArrayOf(1, 0, 1, 1, 0, 1, -1, 1, -1, 0, -1, -1, 0, -1, 1, -1)
        private val BISHOP_DIRS = intArrayOf(1, 1, -1, 1, 1, -1, -1, -1)
        private val ROOK_DIRS = intArrayOf(1, 0, -1, 0, 0, 1, 0, -1)

        /** Parses a standard FEN string. Halfmove/fullmove fields are optional. */
        fun fromFen(fen: String): Board {
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.size >= 4) { "Invalid FEN: $fen" }
            val board = Board()
            val rows = parts[0].split('/')
            require(rows.size == 8) { "Invalid FEN board: $fen" }
            for ((rowIdx, row) in rows.withIndex()) {
                val rank = 7 - rowIdx
                var file = 0
                for (c in row) {
                    if (c.isDigit()) {
                        file += c - '0'
                    } else {
                        val piece =
                            Piece.fromFenChar(c)
                                ?: throw IllegalArgumentException("Invalid FEN piece '$c' in $fen")
                        board.place(piece, Squares.of(file, rank))
                        file++
                    }
                }
                require(file == 8) { "Invalid FEN rank '$row' in $fen" }
            }
            board.sideToMove =
                when (parts[1]) {
                    "w" -> Side.WHITE
                    "b" -> Side.BLACK
                    else -> throw IllegalArgumentException("Invalid FEN side in $fen")
                }
            if (parts[2] != "-") {
                for (c in parts[2]) {
                    board.castling = board.castling or
                        when (c) {
                            'K' -> WK
                            'Q' -> WQ
                            'k' -> BK
                            'q' -> BQ
                            else -> throw IllegalArgumentException("Invalid FEN castling in $fen")
                        }
                }
            }
            board.epSquare = if (parts[3] == "-") Squares.NONE else Squares.fromName(parts[3])
            if (parts.size >= 5) board.halfmoveClock = parts[4].toInt()
            if (parts.size >= 6) board.fullmoveNumber = parts[5].toInt()
            return board
        }
    }

    private fun place(
        piece: Piece,
        sq: Int,
    ) {
        pieces[sq] = piece
        if (piece.type == PieceType.KING) kingSquare[piece.side.ordinal] = sq
    }

    fun toFen(): String {
        val sb = StringBuilder()
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0..7) {
                val piece = pieces[Squares.of(file, rank)]
                if (piece == null) {
                    empty++
                } else {
                    if (empty > 0) sb.append(empty)
                    empty = 0
                    sb.append(piece.fenChar)
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }
        sb.append(' ').append(if (sideToMove == Side.WHITE) 'w' else 'b').append(' ')
        var rights = ""
        if (castling and WK != 0) rights += 'K'
        if (castling and WQ != 0) rights += 'Q'
        if (castling and BK != 0) rights += 'k'
        if (castling and BQ != 0) rights += 'q'
        sb.append(if (rights.isEmpty()) "-" else rights).append(' ')
        sb.append(if (epSquare == Squares.NONE) "-" else Squares.name(epSquare))
        sb
            .append(' ')
            .append(halfmoveClock)
            .append(' ')
            .append(fullmoveNumber)
        return sb.toString()
    }

    // ------------------------------------------------------------- attacks

    private fun isAttacked(
        sq: Int,
        by: Side,
    ): Boolean {
        val file = Squares.file(sq)
        val rank = Squares.rank(sq)

        // Pawns: a white pawn on (f +/- 1, r - 1) attacks (f, r).
        val pawnRankOffset = if (by == Side.WHITE) -1 else 1
        val pawnType = PieceType.PAWN
        for (df in intArrayOf(-1, 1)) {
            val f = file + df
            val r = rank + pawnRankOffset
            if (f in 0..7 && r in 0..7) {
                val piece = pieces[Squares.of(f, r)]
                if (piece != null && piece.side == by && piece.type == pawnType) return true
            }
        }

        // Knights and king.
        for (i in KNIGHT_OFFSETS.indices step 2) {
            val f = file + KNIGHT_OFFSETS[i]
            val r = rank + KNIGHT_OFFSETS[i + 1]
            if (f in 0..7 && r in 0..7) {
                val piece = pieces[Squares.of(f, r)]
                if (piece != null && piece.side == by && piece.type == PieceType.KNIGHT) return true
            }
        }
        for (i in KING_OFFSETS.indices step 2) {
            val f = file + KING_OFFSETS[i]
            val r = rank + KING_OFFSETS[i + 1]
            if (f in 0..7 && r in 0..7) {
                val piece = pieces[Squares.of(f, r)]
                if (piece != null && piece.side == by && piece.type == PieceType.KING) return true
            }
        }

        // Sliders.
        for (i in BISHOP_DIRS.indices step 2) {
            var f = file + BISHOP_DIRS[i]
            var r = rank + BISHOP_DIRS[i + 1]
            while (f in 0..7 && r in 0..7) {
                val piece = pieces[Squares.of(f, r)]
                if (piece != null) {
                    if (piece.side == by &&
                        (piece.type == PieceType.BISHOP || piece.type == PieceType.QUEEN)
                    ) {
                        return true
                    }
                    break
                }
                f += BISHOP_DIRS[i]
                r += BISHOP_DIRS[i + 1]
            }
        }
        for (i in ROOK_DIRS.indices step 2) {
            var f = file + ROOK_DIRS[i]
            var r = rank + ROOK_DIRS[i + 1]
            while (f in 0..7 && r in 0..7) {
                val piece = pieces[Squares.of(f, r)]
                if (piece != null) {
                    if (piece.side == by && (piece.type == PieceType.ROOK || piece.type == PieceType.QUEEN)) return true
                    break
                }
                f += ROOK_DIRS[i]
                r += ROOK_DIRS[i + 1]
            }
        }
        return false
    }

    fun isKingInCheck(side: Side): Boolean {
        val kingSq = kingSquare[side.ordinal]
        return kingSq != Squares.NONE && isAttacked(kingSq, side.opposite)
    }

    fun isCheckmate(): Boolean = isKingInCheck(sideToMove) && legalMoves().isEmpty()

    fun isStalemate(): Boolean = !isKingInCheck(sideToMove) && legalMoves().isEmpty()

    // ------------------------------------------------------- move generation

    /** All strictly legal moves for the side to move. */
    fun legalMoves(): List<Move> {
        val result = ArrayList<Move>()
        for (pseudo in pseudoMoves()) {
            val undo = makeMove(pseudo)
            val legal = !isKingInCheck(sideToMove.opposite)
            unmakeMove(pseudo, undo)
            if (legal) result.add(pseudo)
        }
        return result
    }

    private fun addPawnMoves(
        result: MutableList<Move>,
        from: Int,
        to: Int,
        capture: Boolean,
    ) {
        val promoRank = if (sideToMove == Side.WHITE) 7 else 0
        if (Squares.rank(to) == promoRank) {
            for (promo in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) {
                result.add(Move(from, to, promotion = promo, isEnPassant = false))
            }
        } else {
            result.add(Move(from, to, isEnPassant = capture && to == epSquare && pieces[to] == null))
        }
    }

    private fun pseudoMoves(): List<Move> {
        val result = ArrayList<Move>()
        val mover = sideToMove
        for (sq in 0 until 64) {
            val piece = pieces[sq] ?: continue
            if (piece.side != mover) continue
            val file = Squares.file(sq)
            val rank = Squares.rank(sq)
            when (piece.type) {
                PieceType.PAWN -> {
                    val dir = if (mover == Side.WHITE) 1 else -1
                    val startRank = if (mover == Side.WHITE) 1 else 6
                    // Pushes.
                    val oneRank = rank + dir
                    if (oneRank in 0..7) {
                        val one = Squares.of(file, oneRank)
                        if (pieces[one] == null) {
                            addPawnMoves(result, sq, one, capture = false)
                            if (rank == startRank) {
                                val two = Squares.of(file, rank + 2 * dir)
                                if (pieces[two] == null) result.add(Move(sq, two))
                            }
                        }
                        // Captures (including en passant).
                        for (df in intArrayOf(-1, 1)) {
                            val f = file + df
                            if (f !in 0..7) continue
                            val target = Squares.of(f, oneRank)
                            val targetPiece = pieces[target]
                            if (targetPiece != null && targetPiece.side != mover) {
                                addPawnMoves(result, sq, target, capture = true)
                            } else if (target == epSquare && targetPiece == null) {
                                addPawnMoves(result, sq, target, capture = true)
                            }
                        }
                    }
                }

                PieceType.KNIGHT, PieceType.KING -> {
                    val offsets = if (piece.type == PieceType.KNIGHT) KNIGHT_OFFSETS else KING_OFFSETS
                    for (i in offsets.indices step 2) {
                        val f = file + offsets[i]
                        val r = rank + offsets[i + 1]
                        if (f !in 0..7 || r !in 0..7) continue
                        val target = Squares.of(f, r)
                        val targetPiece = pieces[target]
                        if (targetPiece == null || targetPiece.side != mover) result.add(Move(sq, target))
                    }
                }

                PieceType.BISHOP, PieceType.ROOK, PieceType.QUEEN -> {
                    val dirs =
                        when (piece.type) {
                            PieceType.BISHOP -> BISHOP_DIRS
                            PieceType.ROOK -> ROOK_DIRS
                            else -> BISHOP_DIRS + ROOK_DIRS
                        }
                    for (i in dirs.indices step 2) {
                        var f = file + dirs[i]
                        var r = rank + dirs[i + 1]
                        while (f in 0..7 && r in 0..7) {
                            val target = Squares.of(f, r)
                            val targetPiece = pieces[target]
                            if (targetPiece == null) {
                                result.add(Move(sq, target))
                            } else {
                                if (targetPiece.side != mover) result.add(Move(sq, target))
                                break
                            }
                            f += dirs[i]
                            r += dirs[i + 1]
                        }
                    }
                }
            }
        }
        addCastlingMoves(result, mover)
        return result
    }

    private fun addCastlingMoves(
        result: MutableList<Move>,
        mover: Side,
    ) {
        if (isKingInCheck(mover)) return
        val rank = if (mover == Side.WHITE) 0 else 7
        val kingSq = Squares.of(4, rank)
        val kingSideMask = if (mover == Side.WHITE) WK else BK
        val queenSideMask = if (mover == Side.WHITE) WQ else BQ
        // King-side.
        if (castling and kingSideMask != 0) {
            val rookSq = Squares.of(7, rank)
            val f1 = Squares.of(5, rank)
            val g1 = Squares.of(6, rank)
            if (pieces[rookSq]?.type == PieceType.ROOK && pieces[rookSq]?.side == mover &&
                pieces[f1] == null && pieces[g1] == null &&
                !isAttacked(f1, mover.opposite) && !isAttacked(g1, mover.opposite)
            ) {
                result.add(Move(kingSq, g1, isCastle = true))
            }
        }
        // Queen-side.
        if (castling and queenSideMask != 0) {
            val rookSq = Squares.of(0, rank)
            val b1 = Squares.of(1, rank)
            val c1 = Squares.of(2, rank)
            val d1 = Squares.of(3, rank)
            if (pieces[rookSq]?.type == PieceType.ROOK && pieces[rookSq]?.side == mover &&
                pieces[b1] == null && pieces[c1] == null && pieces[d1] == null &&
                !isAttacked(c1, mover.opposite) && !isAttacked(d1, mover.opposite)
            ) {
                result.add(Move(kingSq, c1, isCastle = true))
            }
        }
    }

    // ------------------------------------------------------------- make/unmake

    /** Applies [move]; returns an undo record to pass back to [unmakeMove]. */
    fun makeMove(move: Move): Undo {
        val mover = sideToMove
        val moved = pieces[move.from] ?: throw IllegalStateException("Empty source square for $move")
        val capturedSquare: Int
        val captured: Piece?
        if (move.isEnPassant) {
            capturedSquare = move.to - if (mover == Side.WHITE) 8 else -8
            captured = pieces[capturedSquare]
            pieces[capturedSquare] = null
        } else {
            capturedSquare = move.to
            captured = pieces[move.to]
        }
        val undo = Undo(moved, captured, capturedSquare, castling, epSquare, halfmoveClock, fullmoveNumber)

        pieces[move.from] = null
        pieces[move.to] = if (move.promotion != null) Piece(move.promotion, mover) else moved
        if (moved.type == PieceType.KING) {
            kingSquare[mover.ordinal] = move.to
            if (move.isCastle) {
                val rank = if (mover == Side.WHITE) 0 else 7
                val rookFrom = Squares.of(if (Squares.file(move.to) == 6) 7 else 0, rank)
                val rookTo = Squares.of(if (Squares.file(move.to) == 6) 5 else 3, rank)
                pieces[rookTo] = pieces[rookFrom]
                pieces[rookFrom] = null
            }
            castling = castling and if (mover == Side.WHITE) (WK or WQ).inv() else (BK or BQ).inv()
        }
        // Rook moved or captured: drop the corresponding right.
        for ((sq, right) in arrayOf(
            Squares.of(0, 0) to WQ,
            Squares.of(7, 0) to WK,
            Squares.of(0, 7) to BQ,
            Squares.of(7, 7) to BK,
        )) {
            if (move.from == sq || move.to == sq) castling = castling and right.inv()
        }
        epSquare =
            if (moved.type == PieceType.PAWN && kotlin.math.abs(move.to - move.from) == 16) {
                (move.from + move.to) / 2
            } else {
                Squares.NONE
            }
        halfmoveClock = if (moved.type == PieceType.PAWN || captured != null) 0 else halfmoveClock + 1
        if (mover == Side.BLACK) fullmoveNumber++
        sideToMove = mover.opposite
        return undo
    }

    fun unmakeMove(
        move: Move,
        undo: Undo,
    ) {
        sideToMove = sideToMove.opposite
        val mover = sideToMove
        castling = undo.prevCastling
        epSquare = undo.prevEp
        halfmoveClock = undo.prevHalfmove
        fullmoveNumber = undo.prevFullmove
        pieces[move.from] = undo.moved
        pieces[move.to] = null
        if (move.isEnPassant) {
            pieces[undo.capturedSquare] = undo.captured
        } else if (undo.captured != null) {
            pieces[undo.capturedSquare] = undo.captured
        }
        if (undo.moved.type == PieceType.KING) {
            kingSquare[mover.ordinal] = move.from
            if (move.isCastle) {
                val rank = if (mover == Side.WHITE) 0 else 7
                val rookFrom = Squares.of(if (Squares.file(move.to) == 6) 7 else 0, rank)
                val rookTo = Squares.of(if (Squares.file(move.to) == 6) 5 else 3, rank)
                pieces[rookFrom] = pieces[rookTo]
                pieces[rookTo] = null
            }
        }
    }

    // ------------------------------------------------------------- helpers

    /** Finds a legal move matching a UCI string such as "e2e4" or "e7e8q". */
    fun findUciMove(uci: String): Move? {
        val normalized = uci.trim().lowercase()
        return legalMoves().firstOrNull { it.uci() == normalized }
    }
}
