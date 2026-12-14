package io.github.ah3ron.chessalarm.ui.ring

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.ah3ron.chessalarm.ChessAlarmApp
import io.github.ah3ron.chessalarm.chess.Board
import io.github.ah3ron.chessalarm.chess.Move
import io.github.ah3ron.chessalarm.chess.Piece
import io.github.ah3ron.chessalarm.chess.PieceType
import io.github.ah3ron.chessalarm.chess.Puzzle
import io.github.ah3ron.chessalarm.chess.PuzzleDifficulty
import io.github.ah3ron.chessalarm.chess.Side
import io.github.ah3ron.chessalarm.chess.Squares
import io.github.ah3ron.chessalarm.data.AppSettings
import io.github.ah3ron.chessalarm.ui.components.BoardAnim
import io.github.ah3ron.chessalarm.ui.components.CapturedPiece
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the ringing session: draws puzzles from the bundled set, validates
 * the user's moves against the stored solution and tracks progress towards
 * the "dismiss" unlock.
 */
class RingViewModel(
    application: Application,
    difficultyOrdinal: Int,
    puzzleCount: Int,
) : AndroidViewModel(application) {
    data class UiState(
        val loaded: Boolean = false,
        val pieces: List<Piece?> = List(64) { null },
        val flipped: Boolean = false,
        val selected: Int? = null,
        val lastMove: Move? = null,
        val legalTargets: Set<Int> = emptySet(),
        val errorSquares: List<Int> = emptyList(),
        val anim: BoardAnim? = null,
        val heading: String = "",
        val subheading: String = "",
        val replyPending: Boolean = false,
        val totalPuzzles: Int = 1,
        /** One entry per attempt: true = solved, false = failed. */
        val results: List<Boolean> = emptyList(),
        val finished: Boolean = false,
    )

    private val puzzleRepository = ChessAlarmApp.container(application).puzzleRepository
    private val settingsRepository = ChessAlarmApp.container(application).settingsRepository
    private val moveSound = MoveSoundPlayer(application)
    private val difficulty = PuzzleDifficulty.fromOrdinal(difficultyOrdinal)
    private val totalPuzzles = puzzleCount.coerceIn(1, MAX_PUZZLES)

    private val usedIds = mutableSetOf<String>()
    private var board: Board? = null
    private var expectedMoves: List<String> = emptyList()
    private var expectedIndex = 0
    private var moveSeq = 0L
    private var transitionJob: Job? = null

    private val _state = MutableStateFlow(UiState(totalPuzzles = totalPuzzles))
    val state: StateFlow<UiState> = _state.asStateFlow()

    val settings: StateFlow<AppSettings> =
        settingsRepository.settings
            .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    init {
        viewModelScope.launch(Dispatchers.Default) {
            val first = runCatching { drawPuzzle() }.getOrNull()
            if (first == null || !startPuzzle(first)) {
                // Asset missing, empty or broken: never trap the user in the
                // alarm with a screen that can never be dismissed.
                _state.update { it.copy(loaded = true, finished = true, heading = "Ready") }
            }
        }
    }

    /** Draws a random puzzle not used in this session yet; resets the pool if it runs dry. */
    private fun drawPuzzle(): Puzzle? {
        var next = puzzleRepository.randomPuzzle(difficulty, usedIds)
        if (next == null) {
            usedIds.clear()
            next = puzzleRepository.randomPuzzle(difficulty, usedIds)
        }
        next?.let { usedIds.add(it.id) }
        return next
    }

    /** Tap on a square: selects a piece or attempts a move from the current selection. */
    fun onSquareTap(square: Int) = handleInput(square, forcedFrom = null)

    /** Drag & drop release: [from] is the picked piece, [to] the drop square. */
    fun onPieceDrop(
        from: Int,
        to: Int,
    ) = handleInput(to, forcedFrom = from)

    private fun handleInput(
        square: Int,
        forcedFrom: Int?,
    ) {
        val currentBoard = board ?: return
        val state = _state.value
        if (!state.loaded || state.finished || state.replyPending) return
        if (expectedIndex % 2 != 0) return // engine is about to reply

        if (forcedFrom != null) {
            val dragged = currentBoard.pieceAt(forcedFrom)
            if (dragged == null || dragged.side != currentBoard.sideToMove) return
            if (square == forcedFrom) {
                selectSquare(currentBoard, forcedFrom)
                return
            }
            attemptMove(currentBoard, forcedFrom, square, deselectOnFail = false)
            return
        }

        val selected = state.selected
        if (selected == null || selected == square) {
            val piece = currentBoard.pieceAt(square)
            if (piece != null && piece.side == currentBoard.sideToMove && square != selected) {
                selectSquare(currentBoard, square)
            } else if (selected == square) {
                _state.update { it.copy(selected = null, legalTargets = emptySet()) }
            }
            return
        }
        // Tapping another own piece re-selects it instead of failing.
        val target = currentBoard.pieceAt(square)
        if (target != null && target.side == currentBoard.sideToMove) {
            selectSquare(currentBoard, square)
            return
        }
        attemptMove(currentBoard, selected, square, deselectOnFail = true)
    }

    private fun selectSquare(
        currentBoard: Board,
        square: Int,
    ) {
        moveSound.playSelect()
        val targets =
            currentBoard
                .legalMoves()
                .filter { it.from == square }
                .map { it.to }
                .toSet()
        _state.update {
            it.copy(
                selected = square,
                legalTargets = targets,
                errorSquares = emptyList(),
            )
        }
    }

    private fun attemptMove(
        currentBoard: Board,
        from: Int,
        to: Int,
        deselectOnFail: Boolean,
    ) {
        val candidates = currentBoard.legalMoves().filter { it.from == from && it.to == to }
        if (candidates.isEmpty()) {
            // Invalid move: stay silent — no flash, no message, no penalty.
            _state.update {
                it.copy(
                    selected = if (deselectOnFail) null else it.selected,
                    legalTargets = emptySet(),
                )
            }
            return
        }

        val expectedUci = expectedMoves.getOrNull(expectedIndex) ?: return
        val expectedPromotion = if (expectedUci.length == 5) PieceType.fromLetter(expectedUci[4]) else null
        val chosen =
            if (expectedPromotion != null) {
                candidates.firstOrNull { it.promotion == expectedPromotion }
            } else {
                candidates.firstOrNull { it.promotion == null }
            }
        if (chosen == null || chosen.uci() != expectedUci) {
            // Legal but not the expected move: flash the squares, the puzzle
            // is failed and the session moves on to the next one.
            _state.update {
                it.copy(
                    selected = if (deselectOnFail) null else it.selected,
                    legalTargets = emptySet(),
                    errorSquares = listOf(from, to),
                )
            }
            advance(afterSolved = false)
            return
        }

        applyMove(chosen)
        _state.update { it.copy(selected = null, legalTargets = emptySet(), errorSquares = emptyList()) }
        expectedIndex++
        if (expectedIndex >= expectedMoves.size) {
            advance(afterSolved = true)
        } else {
            scheduleEngineReply()
        }
    }

    private fun applyMove(move: Move) {
        val currentBoard = board ?: return
        val undo = currentBoard.makeMove(move)
        if (undo.captured != null) {
            moveSound.playCapture()
        } else {
            moveSound.playMove()
        }
        val anim =
            BoardAnim(
                seq = ++moveSeq,
                move = move,
                captured = undo.captured?.let { CapturedPiece(undo.capturedSquare, it) },
                rook = castleRookMove(move),
            )
        _state.update {
            it.copy(
                pieces = List(64) { sq -> currentBoard.pieceAt(sq) },
                lastMove = move,
                anim = anim,
            )
        }
    }

    /** Rook relocation of a castling move, so the board can animate it too. */
    private fun castleRookMove(move: Move): Move? {
        if (!move.isCastle) return null
        val rank = Squares.rank(move.from)
        val kingToG = Squares.file(move.to) == 6
        val rookFrom = Squares.of(if (kingToG) 7 else 0, rank)
        val rookTo = Squares.of(if (kingToG) 5 else 3, rank)
        return Move(from = rookFrom, to = rookTo)
    }

    private fun scheduleEngineReply() {
        _state.update { it.copy(replyPending = true) }
        transitionJob =
            viewModelScope.launch(Dispatchers.Default) {
                delay(REPLY_DELAY_MS)
                val currentBoard = board ?: return@launch
                val replyUci = expectedMoves.getOrNull(expectedIndex)
                val reply = replyUci?.let(currentBoard::findUciMove)
                if (reply == null) {
                    // Broken puzzle data: fail it instead of stranding the
                    // solver on "Hold on…" with no way to finish the alarm.
                    advance(afterSolved = false)
                    return@launch
                }
                expectedIndex++
                applyMove(reply)
                _state.update { it.copy(replyPending = false) }
            }
    }

    private fun advance(afterSolved: Boolean) {
        _state.update {
            it.copy(replyPending = true, results = it.results + afterSolved)
        }
        transitionJob =
            viewModelScope.launch(Dispatchers.Default) {
                delay(if (afterSolved) SOLVED_DELAY_MS else FAILED_DELAY_MS)
                // The alarm ends once the required number of puzzles has been
                // solved CORRECTLY; failed attempts simply bring a new puzzle.
                val solvedCount = _state.value.results.count { it }
                val next = if (solvedCount < totalPuzzles) runCatching { drawPuzzle() }.getOrNull() else null
                if (next == null || !startPuzzle(next)) {
                    _state.update { it.copy(replyPending = false, finished = true) }
                }
            }
    }

    /** Sets up [puzzle]; returns false when the puzzle data cannot be played. */
    private fun startPuzzle(puzzle: Puzzle): Boolean {
        val freshBoard = runCatching { Board.fromFen(puzzle.fen) }.getOrNull()
        // Lichess solutions start with the opponent's blunder; apply it so the
        // user faces the position with the winning side to move.
        val blunder = puzzle.solution.firstOrNull()
        val blunderMove = if (freshBoard != null && blunder != null) freshBoard.findUciMove(blunder.uci()) else null
        if (freshBoard == null || blunderMove == null) return false
        freshBoard.makeMove(blunderMove)

        val solverMoves = puzzle.solution.drop(1).map { it.uci() }
        if (solverMoves.isEmpty() || freshBoard.findUciMove(solverMoves.first()) == null) return false

        board = freshBoard
        expectedMoves = solverMoves
        expectedIndex = 0
        moveSeq++

        val sideName = if (freshBoard.sideToMove == Side.WHITE) "White" else "Black"
        _state.update {
            it.copy(
                loaded = true,
                pieces = List(64) { sq -> freshBoard.pieceAt(sq) },
                flipped = freshBoard.sideToMove == Side.BLACK,
                selected = null,
                lastMove = null,
                legalTargets = emptySet(),
                errorSquares = emptyList(),
                anim = null,
                replyPending = false,
                heading = "$sideName to move",
                subheading = "Mate in ${puzzle.mateIn} · rating ${puzzle.rating}",
            )
        }
        return true
    }

    override fun onCleared() {
        transitionJob?.cancel()
        moveSound.release()
        super.onCleared()
    }

    companion object {
        const val MAX_PUZZLES = 5
        private const val REPLY_DELAY_MS = 600L
        private const val SOLVED_DELAY_MS = 900L
        private const val FAILED_DELAY_MS = 1_000L

        fun factory(
            application: Application,
            difficultyOrdinal: Int,
            puzzleCount: Int,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    RingViewModel(application, difficultyOrdinal, puzzleCount) as T
            }
    }
}
