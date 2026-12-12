package io.github.ah3ron.chessalarm.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.ah3ron.chessalarm.chess.Move
import io.github.ah3ron.chessalarm.chess.Piece
import io.github.ah3ron.chessalarm.chess.Squares
import io.github.ah3ron.chessalarm.data.BoardTheme
import io.github.ah3ron.chessalarm.data.PieceSet
import kotlin.math.abs
import kotlin.math.roundToInt

/** Resolved palette of the board; produced from a [BoardTheme] by [BoardTheme.colors]. */
data class BoardColors(
    val lightSquare: Color,
    val darkSquare: Color,
    val accent: Color,
    val coordinate: Color,
    val error: Color,
)

/** Resolves a board theme against the current Material color scheme. */
@Composable
fun BoardTheme.colors(): BoardColors {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        BoardTheme.MATERIAL_YOU -> {
            // secondaryContainer sits right next to primaryContainer in most
            // dynamic palettes, so pair the strong `secondary` tone with its
            // container variant, picking the order by theme brightness.
            val dark = scheme.surface.luminance() < 0.5f
            BoardColors(
                lightSquare = if (dark) scheme.secondary else scheme.secondaryContainer,
                darkSquare = if (dark) scheme.secondaryContainer else scheme.secondary,
                accent = scheme.tertiary,
                coordinate = scheme.onSurface.copy(alpha = 0.75f),
                error = scheme.error,
            )
        }

        BoardTheme.BROWN, BoardTheme.GREEN, BoardTheme.BLUE -> {
            // Image boards paint their own squares; these colors only drive
            // highlights, move dots and coordinate labels on top of the picture.
            BoardColors(
                lightSquare = Color.Transparent,
                darkSquare = Color.Transparent,
                accent = Color(0xFFFFD54F),
                coordinate = Color.White.copy(alpha = 0.9f),
                error = Color(0xFFCC3311),
            )
        }

        BoardTheme.CLASSIC -> {
            BoardColors(
                lightSquare = Color(0xFFF0D9B5),
                darkSquare = Color(0xFFB58863),
                accent = Color(0xFF628150),
                coordinate = Color(0xFF5D4E42).copy(alpha = 0.95f),
                error = Color(0xFFCC3311),
            )
        }

        BoardTheme.DARK -> {
            BoardColors(
                lightSquare = Color(0xFF6B7280),
                darkSquare = Color(0xFF374151),
                accent = Color(0xFF93C5FD),
                coordinate = Color(0xFFE5E7EB).copy(alpha = 0.85f),
                error = Color(0xFFEF4444),
            )
        }
    }
}

/** A piece that disappears from the board during the next animation (it was captured). */
data class CapturedPiece(
    val square: Int,
    val piece: Piece,
)

/**
 * Animation payload for the most recent move. [seq] changes on every move so
 * repeated identical moves still re-trigger the animation.
 */
data class BoardAnim(
    val seq: Long,
    val move: Move,
    val captured: CapturedPiece? = null,
    val rook: Move? = null,
)

private val FILES = charArrayOf('a', 'b', 'c', 'd', 'e', 'f', 'g', 'h')

private fun squareToView(
    sq: Int,
    flipped: Boolean,
): Pair<Int, Int> {
    val file = Squares.file(sq)
    val rank = Squares.rank(sq)
    val col = if (flipped) 7 - file else file
    val row = if (flipped) rank else 7 - rank
    return col to row
}

private fun squareOffset(
    sq: Int,
    flipped: Boolean,
    squarePx: Float,
): Offset {
    val (col, row) = squareToView(sq, flipped)
    return Offset(col * squarePx, row * squarePx)
}

private fun positionToSquare(
    pos: Offset,
    flipped: Boolean,
    boardPx: Float,
): Int {
    val squarePx = boardPx / 8f
    val col = (pos.x / squarePx).toInt().coerceIn(0, 7)
    val row = (pos.y / squarePx).toInt().coerceIn(0, 7)
    val file = if (flipped) 7 - col else col
    val rank = if (flipped) row else 7 - row
    return rank * 8 + file
}

private fun lerpSquareOffset(
    from: Int,
    to: Int,
    progress: Float,
    flipped: Boolean,
    squarePx: Float,
): Offset {
    val a = squareOffset(from, flipped, squarePx)
    val b = squareOffset(to, flipped, squarePx)
    return Offset(a.x + (b.x - a.x) * progress, a.y + (b.y - a.y) * progress)
}

/**
 * Interactive chessboard rendered on a Canvas (squares, highlights, dots,
 * coordinates) with a layer of vector piece images on top. Supports both
 * tap-to-move and drag & drop, and animates moves, captures and errors.
 *
 * [pieces] is indexed 0..63 (a1 = 0); [flipped] displays black's perspective.
 */
@Composable
fun ChessBoard(
    pieces: List<Piece?>,
    flipped: Boolean,
    selected: Int?,
    lastMove: Move?,
    legalTargets: Set<Int>,
    errorSquares: List<Int>,
    anim: BoardAnim?,
    boardTheme: BoardTheme,
    pieceSet: PieceSet = PieceSet.CLASSIC,
    showCoordinates: Boolean,
    animationsEnabled: Boolean,
    hapticsEnabled: Boolean,
    onSquareTap: (Int) -> Unit,
    onPieceDrop: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = boardTheme.colors()
    val boardImage = boardTheme.imageRes?.let { ImageBitmap.imageResource(it) }
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer(cacheSize = 32)

    // ---- Error shake ----
    val shake = remember { Animatable(0f) }
    LaunchedEffect(errorSquares, animationsEnabled) {
        if (errorSquares.isEmpty() || !animationsEnabled) return@LaunchedEffect
        shake.snapTo(0f)
        shake.animateTo(
            1f,
            keyframes {
                0f at 0
                -1f at 55
                1f at 110
                (-0.6f) at 165
                0.6f at 220
                0f at 280
            },
        )
    }

    // ---- Move animation ----
    val moveProgress = remember { Animatable(1f) }
    var activeAnim by remember { mutableStateOf<BoardAnim?>(null) }
    LaunchedEffect(anim?.seq) {
        val next = anim
        if (next == null) {
            moveProgress.snapTo(1f)
            return@LaunchedEffect
        }
        activeAnim = next
        if (animationsEnabled) {
            moveProgress.snapTo(0f)
            moveProgress.animateTo(1f, tween(ANIM_MOVE_MS, easing = FastOutSlowInEasing))
        } else {
            moveProgress.snapTo(1f)
        }
        activeAnim = null
    }

    // ---- Drag state ----
    var dragFrom by remember { mutableStateOf<Int?>(null) }
    var dragPos by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(
        modifier =
            modifier
                .aspectRatio(1f)
                .pointerInput(flipped) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val boardPx = size.width.toFloat()
                        val startSquare = positionToSquare(down.position, flipped, boardPx)
                        val slop = viewConfiguration.touchSlop
                        var dragging = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) {
                                val dropSquare = positionToSquare(change.position, flipped, boardPx)
                                if (hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                if (dragging && dropSquare != startSquare) {
                                    onPieceDrop(startSquare, dropSquare)
                                } else {
                                    onSquareTap(startSquare)
                                }
                                break
                            }
                            val dx = abs(change.position.x - down.position.x)
                            val dy = abs(change.position.y - down.position.y)
                            if (!dragging && (dx >= slop || dy >= slop)) {
                                dragging = true
                                dragFrom = startSquare
                                dragPos = change.position
                                if (hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            }
                            if (dragging) {
                                dragPos = change.position
                                change.consume()
                            }
                        }
                        dragFrom = null
                    }
                },
    ) {
        val squarePx = constraints.maxWidth / 8f
        val squareDp = with(density) { squarePx.toDp() }

        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    translationX = shake.value * 8.dp.toPx()
                },
        ) {
            // ---- Squares, highlights, dots, coordinates ----
            Canvas(modifier = Modifier.matchParentSize()) {
                val square = size.width / 8f
                if (boardImage != null) {
                    drawImage(
                        image = boardImage,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    )
                }
                for (rank in 0..7) {
                    for (file in 0..7) {
                        val squareIndex = rank * 8 + file
                        val col = if (flipped) 7 - file else file
                        val row = if (flipped) rank else 7 - rank
                        val topLeft = Offset(col * square, row * square)
                        if (boardImage == null) {
                            drawRect(
                                // a1 (rank 0, file 0) is a dark square, so an
                                // even rank+file sum paints the dark color.
                                color = if ((rank + file) % 2 == 0) colors.darkSquare else colors.lightSquare,
                                topLeft = topLeft,
                                size = Size(square, square),
                            )
                        }
                        when (squareIndex) {
                            in errorSquares -> {
                                drawRect(
                                    color = colors.error.copy(alpha = 0.45f),
                                    topLeft = topLeft,
                                    size = Size(square, square),
                                )
                            }

                            selected -> {
                                drawRect(
                                    color = colors.accent.copy(alpha = 0.55f),
                                    topLeft = topLeft,
                                    size = Size(square, square),
                                )
                            }

                            lastMove?.from, lastMove?.to -> {
                                drawRect(
                                    color = colors.accent.copy(alpha = 0.30f),
                                    topLeft = topLeft,
                                    size = Size(square, square),
                                )
                            }
                        }
                    }
                }

                // Dots for quiet legal moves, rings for captures.
                legalTargets.forEach { target ->
                    val topLeft = squareOffset(target, flipped, square)
                    val center = Offset(topLeft.x + square / 2f, topLeft.y + square / 2f)
                    if (pieces[target] == null) {
                        drawCircle(
                            color = colors.accent.copy(alpha = 0.55f),
                            radius = square * 0.13f,
                            center = center,
                        )
                    } else {
                        drawCircle(
                            color = colors.accent.copy(alpha = 0.65f),
                            radius = square * 0.42f,
                            center = center,
                            style = Stroke(width = square * 0.07f),
                        )
                    }
                }

                if (showCoordinates) {
                    val style =
                        TextStyle(
                            fontSize = (square * 0.17f).toSp(),
                            color = colors.coordinate,
                            // Soft shadow keeps labels readable on any part of
                            // an image board.
                            shadow =
                                if (boardImage != null) {
                                    Shadow(color = Color.Black.copy(alpha = 0.6f), blurRadius = 6f)
                                } else {
                                    null
                                },
                        )
                    for (i in 0..7) {
                        val fileLetter = if (flipped) FILES[7 - i] else FILES[i]
                        val rankNumber = if (flipped) i + 1 else 8 - i
                        drawText(
                            textMeasurer = textMeasurer,
                            text = fileLetter.toString(),
                            topLeft = Offset(i * square + square * 0.06f, 7 * square + square * 0.015f),
                            style = style,
                        )
                        drawText(
                            textMeasurer = textMeasurer,
                            text = rankNumber.toString(),
                            topLeft = Offset(7 * square + square * 0.06f, i * square + square * 0.015f),
                            style = style,
                        )
                    }
                }
            }

            // ---- Pieces ----
            val animMove = activeAnim?.move
            val animRook = activeAnim?.rook
            val animCaptured = activeAnim?.captured
            val dragPiece = dragFrom?.let { pieces[it] }

            pieces.forEachIndexed { sq, piece ->
                if (piece == null) return@forEachIndexed
                if (animMove != null && sq == animMove.to) return@forEachIndexed
                if (animRook != null && sq == animRook.to) return@forEachIndexed
                if (dragPiece != null && sq == dragFrom) return@forEachIndexed
                if (animCaptured != null && sq == animCaptured.square) return@forEachIndexed
                PieceImage(
                    piece = piece,
                    pieceSet = pieceSet,
                    offsetPx = squareOffset(sq, flipped, squarePx),
                    sizeDp = squareDp,
                    scale = if (sq == selected) SELECTED_SCALE else 1f,
                )
            }

            // Fading captured piece under the arriving one.
            if (animCaptured != null) {
                PieceImage(
                    piece = animCaptured.piece,
                    pieceSet = pieceSet,
                    offsetPx = squareOffset(animCaptured.square, flipped, squarePx),
                    sizeDp = squareDp,
                    alpha = (1f - moveProgress.value).coerceIn(0f, 1f),
                )
            }

            // Sliding pieces (the mover and possibly the castling rook).
            if (animMove != null && pieces[animMove.to] != null) {
                PieceImage(
                    piece = pieces[animMove.to]!!,
                    pieceSet = pieceSet,
                    offsetPx =
                        lerpSquareOffset(
                            animMove.from,
                            animMove.to,
                            moveProgress.value,
                            flipped,
                            squarePx,
                        ),
                    sizeDp = squareDp,
                )
            }
            if (animRook != null && pieces[animRook.to] != null) {
                PieceImage(
                    piece = pieces[animRook.to]!!,
                    pieceSet = pieceSet,
                    offsetPx =
                        lerpSquareOffset(
                            animRook.from,
                            animRook.to,
                            moveProgress.value,
                            flipped,
                            squarePx,
                        ),
                    sizeDp = squareDp,
                )
            }

            // Piece following the finger while dragging.
            if (dragPiece != null) {
                PieceImage(
                    piece = dragPiece,
                    pieceSet = pieceSet,
                    offsetPx = dragPos - Offset(squarePx / 2f, squarePx / 2f),
                    sizeDp = squareDp,
                    scale = DRAG_SCALE,
                )
            }
        }
    }
}

/** Draws one piece image at a pixel offset; animation frames go through here. */
@Composable
private fun PieceImage(
    piece: Piece,
    pieceSet: PieceSet,
    offsetPx: Offset,
    sizeDp: Dp,
    scale: Float = 1f,
    alpha: Float = 1f,
) {
    Image(
        painter = painterResource(pieceSet.resFor(piece)),
        contentDescription = null,
        modifier =
            Modifier
                .offset { IntOffset(offsetPx.x.roundToInt(), offsetPx.y.roundToInt()) }
                .size(sizeDp)
                .graphicsLayer {
                    this.alpha = alpha
                    scaleX = scale
                    scaleY = scale
                },
    )
}

private const val ANIM_MOVE_MS = 260
private const val SELECTED_SCALE = 1.06f
private const val DRAG_SCALE = 1.08f
