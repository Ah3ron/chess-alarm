package io.github.ah3ron.chessalarm.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import io.github.ah3ron.chessalarm.chess.Move
import io.github.ah3ron.chessalarm.chess.Piece
import io.github.ah3ron.chessalarm.chess.PieceType
import io.github.ah3ron.chessalarm.chess.Squares

/** Solid Unicode chess glyphs; both colors are painted from these. */
private val GLYPHS = mapOf(
    PieceType.KING to '♚',
    PieceType.QUEEN to '♛',
    PieceType.ROOK to '♜',
    PieceType.BISHOP to '♝',
    PieceType.KNIGHT to '♞',
    PieceType.PAWN to '♟',
)

private val FILES = charArrayOf('a', 'b', 'c', 'd', 'e', 'f', 'g', 'h')

/**
 * Tap-to-move chess board rendered on a single Canvas (no chessboard library,
 * no bitmaps) with Material You derived square colors.
 *
 * [pieces] is indexed 0..63 (a1 = 0); [flipped] displays black's perspective.
 */
@Composable
fun ChessBoard(
    pieces: List<Piece?>,
    flipped: Boolean,
    selected: Int?,
    lastMove: Move?,
    errorSquares: List<Int>,
    onSquareTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val lightSquare = scheme.secondaryContainer
    val darkSquare = scheme.primaryContainer
    val highlight = scheme.tertiary
    val lastMoveTint = scheme.primary
    val errorTint = scheme.error
    val whiteFill = Color.White
    val blackFill = Color(0xFF1E2128)
    val outline = scheme.scrim
    val coordinateColor = scheme.onSurface.copy(alpha = 0.45f)
    val textMeasurer = rememberTextMeasurer(cacheSize = 32)

    Canvas(
        modifier = modifier
            .aspectRatio(1f)
            .pointerInput(flipped) {
                detectTapGestures { position ->
                    val squareSize = size.width / 8f
                    val viewFile = (position.x / squareSize).toInt().coerceIn(0, 7)
                    val viewRank = (position.y / squareSize).toInt().coerceIn(0, 7)
                    val file = if (flipped) 7 - viewFile else viewFile
                    val rank = if (flipped) viewRank else 7 - viewRank
                    onSquareTap(rank * 8 + file)
                }
            },
    ) {
        val square = size.width / 8f

        // Squares and highlights.
        for (rank in 0..7) {
            for (file in 0..7) {
                val squareIndex = rank * 8 + file
                val x = (if (flipped) 7 - file else file) * square
                val y = (if (flipped) rank else 7 - rank) * square
                drawRect(
                    color = if ((rank + file) % 2 == 0) lightSquare else darkSquare,
                    topLeft = Offset(x, y),
                    size = Size(square, square),
                )
                when (squareIndex) {
                    in errorSquares -> drawRect(
                        color = errorTint.copy(alpha = 0.45f),
                        topLeft = Offset(x, y),
                        size = Size(square, square),
                    )
                    selected -> drawRect(
                        color = highlight.copy(alpha = 0.55f),
                        topLeft = Offset(x, y),
                        size = Size(square, square),
                    )
                    lastMove?.from, lastMove?.to -> drawRect(
                        color = lastMoveTint.copy(alpha = 0.30f),
                        topLeft = Offset(x, y),
                        size = Size(square, square),
                    )
                }
            }
        }

        // Coordinates.
        val coordinateStyle = TextStyle(fontSize = (square * 0.17f).toSp(), color = coordinateColor)
        for (i in 0..7) {
            val fileLetter = if (flipped) FILES[7 - i] else FILES[i]
            val rankNumber = if (flipped) i + 1 else 8 - i
            val bottomX = i * square + square * 0.06f
            drawText(
                textMeasurer = textMeasurer,
                text = fileLetter.toString(),
                topLeft = Offset(bottomX, 7 * square + square * 0.015f),
                style = coordinateStyle,
            )
            drawText(
                textMeasurer = textMeasurer,
                text = rankNumber.toString(),
                topLeft = Offset(7 * square + square * 0.06f, i * square + square * 0.015f),
                style = coordinateStyle,
            )
        }

        // Pieces: outline pass for contrast, then fill.
        val glyphSize = (square * 0.76f).toSp()
        val strokeWidth = square * 0.025f
        for (rank in 0..7) {
            for (file in 0..7) {
                val piece = pieces[rank * 8 + file] ?: continue
                val glyph = GLYPHS.getValue(piece.type)
                val x = (if (flipped) 7 - file else file) * square
                val y = (if (flipped) rank else 7 - rank) * square
                val layout = textMeasurer.measure(
                    glyph.toString(),
                    TextStyle(fontSize = glyphSize),
                )
                val topLeft = Offset(
                    x + (square - layout.size.width) / 2f,
                    y + (square - layout.size.height) / 2f,
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = glyph.toString(),
                    topLeft = topLeft,
                    style = TextStyle(
                        fontSize = glyphSize,
                        color = outline,
                        drawStyle = Stroke(width = strokeWidth, join = StrokeJoin.Round),
                    ),
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = glyph.toString(),
                    topLeft = topLeft,
                    style = TextStyle(
                        fontSize = glyphSize,
                        color = if (piece.side == io.github.ah3ron.chessalarm.chess.Side.WHITE) whiteFill else blackFill,
                        fontWeight = FontWeight.Black,
                    ),
                )
            }
        }
    }
}
