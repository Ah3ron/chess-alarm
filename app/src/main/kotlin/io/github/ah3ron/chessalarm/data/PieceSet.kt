package io.github.ah3ron.chessalarm.data

import io.github.ah3ron.chessalarm.R
import io.github.ah3ron.chessalarm.chess.Piece
import io.github.ah3ron.chessalarm.chess.PieceType
import io.github.ah3ron.chessalarm.chess.Side

private fun res(
    pawn: Int,
    knight: Int,
    bishop: Int,
    rook: Int,
    queen: Int,
    king: Int,
): Map<PieceType, Int> =
    mapOf(
        PieceType.PAWN to pawn,
        PieceType.KNIGHT to knight,
        PieceType.BISHOP to bishop,
        PieceType.ROOK to rook,
        PieceType.QUEEN to queen,
        PieceType.KING to king,
    )

private val CLASSIC_WHITE =
    res(
        R.drawable.piece_wp,
        R.drawable.piece_wn,
        R.drawable.piece_wb,
        R.drawable.piece_wr,
        R.drawable.piece_wq,
        R.drawable.piece_wk,
    )
private val CLASSIC_BLACK =
    res(
        R.drawable.piece_bp,
        R.drawable.piece_bn,
        R.drawable.piece_bb,
        R.drawable.piece_br,
        R.drawable.piece_bq,
        R.drawable.piece_bk,
    )
private val OUTLINE_WHITE =
    res(
        R.drawable.piece_outline_wp,
        R.drawable.piece_outline_wn,
        R.drawable.piece_outline_wb,
        R.drawable.piece_outline_wr,
        R.drawable.piece_outline_wq,
        R.drawable.piece_outline_wk,
    )
private val OUTLINE_BLACK =
    res(
        R.drawable.piece_outline_bp,
        R.drawable.piece_outline_bn,
        R.drawable.piece_outline_bb,
        R.drawable.piece_outline_br,
        R.drawable.piece_outline_bq,
        R.drawable.piece_outline_bk,
    )
private val WOOD_WHITE =
    res(
        R.drawable.piece_wood_wp,
        R.drawable.piece_wood_wn,
        R.drawable.piece_wood_wb,
        R.drawable.piece_wood_wr,
        R.drawable.piece_wood_wq,
        R.drawable.piece_wood_wk,
    )
private val WOOD_BLACK =
    res(
        R.drawable.piece_wood_bp,
        R.drawable.piece_wood_bn,
        R.drawable.piece_wood_bb,
        R.drawable.piece_wood_br,
        R.drawable.piece_wood_bq,
        R.drawable.piece_wood_bk,
    )
private val WOOD_OUTLINE_WHITE =
    res(
        R.drawable.piece_wood_outline_wp,
        R.drawable.piece_wood_outline_wn,
        R.drawable.piece_wood_outline_wb,
        R.drawable.piece_wood_outline_wr,
        R.drawable.piece_wood_outline_wq,
        R.drawable.piece_wood_outline_wk,
    )
private val WOOD_OUTLINE_BLACK =
    res(
        R.drawable.piece_wood_outline_bp,
        R.drawable.piece_wood_outline_bn,
        R.drawable.piece_wood_outline_bb,
        R.drawable.piece_wood_outline_br,
        R.drawable.piece_wood_outline_bq,
        R.drawable.piece_wood_outline_bk,
    )
private val FLAT_WHITE =
    res(
        R.drawable.piece_flat_wp,
        R.drawable.piece_flat_wn,
        R.drawable.piece_flat_wb,
        R.drawable.piece_flat_wr,
        R.drawable.piece_flat_wq,
        R.drawable.piece_flat_wk,
    )
private val FLAT_BLACK =
    res(
        R.drawable.piece_flat_bp,
        R.drawable.piece_flat_bn,
        R.drawable.piece_flat_bb,
        R.drawable.piece_flat_br,
        R.drawable.piece_flat_bq,
        R.drawable.piece_flat_bk,
    )

/** Selectable piece art; every set comes from the RhosGFX vector pack (CC0). */
enum class PieceSet(
    val id: String,
    val label: String,
    private val white: Map<PieceType, Int>,
    private val black: Map<PieceType, Int>,
) {
    CLASSIC("classic", "Classic", CLASSIC_WHITE, CLASSIC_BLACK),
    CLASSIC_OUTLINE("classic_outline", "Classic outline", OUTLINE_WHITE, OUTLINE_BLACK),
    WOOD("wood", "Wood", WOOD_WHITE, WOOD_BLACK),
    WOOD_OUTLINE("wood_outline", "Wood outline", WOOD_OUTLINE_WHITE, WOOD_OUTLINE_BLACK),
    FLAT("flat", "Flat", FLAT_WHITE, FLAT_BLACK),
    ;

    fun resFor(piece: Piece): Int {
        val map = if (piece.side == Side.WHITE) white else black
        return map.getValue(piece.type)
    }

    companion object {
        fun fromId(id: String?): PieceSet = entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}
