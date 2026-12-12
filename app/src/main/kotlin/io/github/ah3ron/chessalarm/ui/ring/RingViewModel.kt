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
import io.github.ah3ron.chessalarm.chess.PuzzleTier
import io.github.ah3ron.chessalarm.chess.Side
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        val errorSquares: List<Int> = emptyList(),
        val puzzleIndex: Int = 0,
        val totalPuzzles: Int = 1,
        val heading: String = "",
        val subheading: String = "",
        val replyPending: Boolean = false,
        val solvedAll: Boolean = false,
    )

    private val puzzleRepository = ChessAlarmApp.container(application).puzzleRepository
    private val tier = PuzzleTier.fromOrdinal(difficultyOrdinal)
    private val totalPuzzles = puzzleCount.coerceIn(1, MAX_PUZZLES)

    private var puzzles: List<Puzzle> = emptyList()
    private var puzzleIndex = 0
    private var board: Board? = null
    private var expectedMoves: List<String> = emptyList()
    private var expectedIndex = 0
    private var transitionJob: Job? = null

    private val _state = MutableStateFlow(UiState(totalPuzzles = totalPuzzles))
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.Default) {
            val used = mutableSetOf<String>()
            puzzles = (0 until totalPuzzles)
                .mapNotNull { puzzleRepository.randomPuzzle(tier, used).also { it?.let { p -> used.add(p.id) } } }
            if (puzzles.isEmpty()) {
                // Asset missing or empty: never trap the user in the alarm.
                _state.update { it.copy(loaded = true, solvedAll = true, heading = "Ready") }
                return@launch
            }
            withContext(Dispatchers.Main) { startPuzzle(0) }
        }
    }

    fun onSquareTap(square: Int) {
        val currentBoard = board ?: return
        val state = _state.value
        if (!state.loaded || state.solvedAll || state.replyPending) return
        if (expectedIndex % 2 != 0) return // engine is about to reply

        val selected = state.selected
        if (selected == null) {
            val piece = currentBoard.pieceAt(square)
            if (piece != null && piece.side == currentBoard.sideToMove) {
                _state.update { it.copy(selected = square, errorSquares = emptyList()) }
            }
            return
        }
        if (square == selected) {
            _state.update { it.copy(selected = null) }
            return
        }

        val candidates = currentBoard.legalMoves().filter { it.from == selected && it.to == square }
        if (candidates.isEmpty()) {
            _state.update { it.copy(selected = null, errorSquares = listOf(selected, square)) }
            return
        }

        val expectedUci = expectedMoves[expectedIndex]
        val expectedPromotion = if (expectedUci.length == 5) PieceType.fromLetter(expectedUci[4]) else null
        val chosen = if (expectedPromotion != null) {
            candidates.firstOrNull { it.promotion == expectedPromotion }
        } else {
            candidates.firstOrNull { it.promotion == null }
        }
        if (chosen == null || chosen.uci() != expectedUci) {
            _state.update { it.copy(selected = null, errorSquares = listOf(selected, square)) }
            return
        }

        applyMove(chosen)
        expectedIndex++
        if (expectedIndex >= expectedMoves.size) {
            _state.update { it.copy(selected = null, errorSquares = emptyList()) }
            advanceAfterSolved()
        } else {
            scheduleEngineReply()
        }
    }

    private fun applyMove(move: Move) {
        val currentBoard = board ?: return
        currentBoard.makeMove(move)
        _state.update {
            it.copy(
                pieces = List(64) { sq -> currentBoard.pieceAt(sq) },
                lastMove = move,
                selected = null,
            )
        }
    }

    private fun scheduleEngineReply() {
        _state.update { it.copy(replyPending = true) }
        transitionJob = viewModelScope.launch(Dispatchers.Default) {
            delay(REPLY_DELAY_MS)
            val currentBoard = board ?: return@launch
            val replyUci = expectedMoves.getOrNull(expectedIndex) ?: return@launch
            val reply = currentBoard.findUciMove(replyUci) ?: return@launch
            expectedIndex++
            applyMove(reply)
            _state.update { it.copy(replyPending = false) }
        }
    }

    private fun advanceAfterSolved() {
        _state.update { it.copy(replyPending = true) }
        transitionJob = viewModelScope.launch(Dispatchers.Default) {
            delay(SOLVED_DELAY_MS)
            if (puzzleIndex + 1 >= puzzles.size) {
                _state.update { it.copy(replyPending = false, solvedAll = true) }
            } else {
                startPuzzle(puzzleIndex + 1)
            }
        }
    }

    private fun startPuzzle(index: Int) {
        puzzleIndex = index
        val puzzle = puzzles[index]
        val freshBoard = Board.fromFen(puzzle.fen)
        // Lichess solutions start with the opponent's blunder; apply it so the
        // user faces the position with the winning side to move.
        puzzle.solution.firstOrNull()?.let { blunder ->
            freshBoard.findUciMove(blunder.uci())?.let { freshBoard.makeMove(it) }
        }
        board = freshBoard
        expectedMoves = puzzle.solution.drop(1).map { it.uci() }
        expectedIndex = 0

        val sideName = if (freshBoard.sideToMove == Side.WHITE) "White" else "Black"
        _state.update {
            it.copy(
                loaded = true,
                pieces = List(64) { sq -> freshBoard.pieceAt(sq) },
                flipped = freshBoard.sideToMove == Side.BLACK,
                selected = null,
                lastMove = null,
                errorSquares = emptyList(),
                puzzleIndex = index,
                replyPending = false,
                heading = "$sideName to move",
                subheading = "Mate in ${puzzle.mateIn} · rating ${puzzle.rating}",
            )
        }
    }

    override fun onCleared() {
        transitionJob?.cancel()
        super.onCleared()
    }

    companion object {
        const val MAX_PUZZLES = 5
        private const val REPLY_DELAY_MS = 600L
        private const val SOLVED_DELAY_MS = 900L

        fun factory(
            application: Application,
            difficultyOrdinal: Int,
            puzzleCount: Int,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                RingViewModel(application, difficultyOrdinal, puzzleCount) as T
        }
    }
}
