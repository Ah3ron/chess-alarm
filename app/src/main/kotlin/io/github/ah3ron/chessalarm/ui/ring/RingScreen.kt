package io.github.ah3ron.chessalarm.ui.ring

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ah3ron.chessalarm.ui.components.ChessBoard
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full-screen ringing UI shown over the lock screen: a giant pulsing clock on
 * top, the current puzzle board in the middle and snooze/dismiss at the
 * bottom. Everything fits one screen, system bars are hidden by the activity.
 */
@Composable
fun RingScreen(
    viewModel: RingViewModel,
    onDismiss: () -> Unit,
    onSnooze: (minutes: Int) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    // When every puzzle is done the screen closes itself after a short pause,
    // so the "finished" state is still visible before the alarm dismisses.
    LaunchedEffect(state.finished) {
        if (state.finished) {
            delay(AUTO_DISMISS_DELAY_MS)
            onDismiss()
        }
    }

    // Entrance: fade in with a gentle zoom.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }

    // Pulsing glow in the background, echoing the ringtone.
    val pulse = rememberInfiniteTransition(label = "pulse")
    val glow by pulse.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Reverse),
        label = "glow",
    )

    val scheme = MaterialTheme.colorScheme
    // Short screens lose the app label and a smaller clock so the board keeps room.
    val compact = LocalConfiguration.current.screenHeightDp < 700
    val solvedCount = state.results.count { it }
    val progress = if (state.finished) 1f else solvedCount / state.totalPuzzles.toFloat()
    // Surface (not a plain Box) so LocalContentColor resolves to onSurface;
    // otherwise uncolored texts fall back to black and vanish on the dark
    // ringing background.
    Surface(modifier = Modifier.fillMaxSize(), color = scheme.background) {
        PulsingGlow(glowAlpha = glow)
        if (state.finished) {
            ConfettiOverlay(modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = entrance.value
                        val scale = 0.96f + 0.04f * entrance.value
                        scaleX = scale
                        scaleY = scale
                    }.statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(if (compact) 12.dp else 36.dp))
            AlarmClock(compact = compact)
            Spacer(Modifier.height(12.dp))
            Text(
                text = progressLabel(state),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurface.copy(alpha = 0.9f),
            )
            LinearProgressIndicator(
                progress = { progress },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .semantics {
                            progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                        },
            )
            PuzzleHistoryRow(results = state.results, total = state.totalPuzzles)

            // Middle: the puzzle (or its states), as large as space allows.
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    !state.loaded -> {
                        CircularProgressIndicator()
                    }

                    state.finished -> {
                        FinishedContent(results = state.results)
                    }

                    else -> {
                        // Texts stay on top; the board gets all remaining space
                        // and shrinks to min(width, height) so it never
                        // overflows on short screens.
                        Column(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(state.heading, style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    state.subheading,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurface.copy(alpha = 0.9f),
                                )
                                Text(
                                    text = hintLabel(state),
                                    style = MaterialTheme.typography.bodySmall,
                                    color =
                                        if (state.errorSquares.isNotEmpty()) {
                                            scheme.error
                                        } else {
                                            scheme.onSurface.copy(alpha = 0.9f)
                                        },
                                )
                            }
                            BoxWithConstraints(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(top = 12.dp),
                                // Hug the text block: the spare vertical space
                                // goes below the board, not between text and board.
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                val boardSide = minOf(maxWidth, maxHeight)
                                ChessBoard(
                                    pieces = state.pieces,
                                    flipped = state.flipped,
                                    selected = state.selected,
                                    lastMove = state.lastMove,
                                    legalTargets = state.legalTargets,
                                    errorSquares = state.errorSquares,
                                    anim = state.anim,
                                    boardTheme = settings.boardTheme,
                                    pieceSet = settings.pieceSet,
                                    showCoordinates = settings.showCoordinates,
                                    animationsEnabled = settings.animationsEnabled,
                                    hapticsEnabled = settings.hapticsEnabled,
                                    onSquareTap = viewModel::onSquareTap,
                                    onPieceDrop = viewModel::onPieceDrop,
                                    modifier = Modifier.size(boardSide),
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { onSnooze(SNOOZE_MINUTES) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Snooze $SNOOZE_MINUTES min")
                }
                Button(
                    onClick = onDismiss,
                    enabled = state.finished,
                    modifier = Modifier.weight(1f),
                ) {
                    val remaining = (state.totalPuzzles - solvedCount).coerceAtLeast(0)
                    Text(
                        when {
                            state.finished -> "Dismiss"
                            remaining <= 1 -> "Solve 1 more"
                            else -> "Solve $remaining more"
                        },
                    )
                }
            }
        }
    }
}

/** Big clock with its own minute-aligned ticker, so only this block recomposes. */
@Composable
private fun AlarmClock(compact: Boolean) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            nowMs = now
            delay(MINUTE_MS - now % MINUTE_MS)
        }
    }
    val timeText =
        remember(nowMs) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs))
        }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clearAndSetSemantics { contentDescription = "Alarm at $timeText" },
    ) {
        Text(
            text = timeText,
            style =
                MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (compact) 56.sp else 72.sp,
                    lineHeight = if (compact) 62.sp else 80.sp,
                    fontWeight = FontWeight.Bold,
                ),
        )
        if (!compact) {
            Text(
                text = "Chess Alarm",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            )
        }
    }
}

/** Label above the progress bar: live progress or the final score. */
private fun progressLabel(state: RingViewModel.UiState): String =
    when {
        state.finished -> {
            "All puzzles solved"
        }

        else -> {
            "Puzzle ${state.results.count { it } + 1} of ${state.totalPuzzles}"
        }
    }

/** Hint under the puzzle heading: what the user is expected to do now. */
private fun hintLabel(state: RingViewModel.UiState): String =
    when {
        state.errorSquares.isNotEmpty() -> "Not that move — next puzzle"
        state.replyPending -> "Hold on…"
        else -> "Tap or drag a piece to move"
    }

/** Full "session over" state: a big check plus a short summary. */
@Composable
private fun FinishedContent(results: List<Boolean>) {
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(96.dp),
        )
        Text(
            text =
                if (results.isEmpty() || results.all { it }) {
                    "Solved! You can dismiss the alarm."
                } else {
                    "Solved ${results.count { it }} of ${results.size}."
                },
            style = MaterialTheme.typography.headlineSmall,
        )
    }
}

/** One animated confetti rectangle. */
@Suppress("MagicNumber", "LongParameterList")
private class ConfettiPiece(
    val startX: Float,
    val startGap: Float,
    val fallSpeed: Float,
    val swayAmplitude: Float,
    val swayFrequency: Float,
    val phase: Float,
    val size: Float,
    val spin: Float,
    val color: Color,
)

/** Falling confetti burst shown when the session ends. */
@Suppress("MagicNumber")
@Composable
private fun ConfettiOverlay(modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val pieces =
        remember(scheme) {
            val palette =
                listOf(
                    scheme.primary,
                    scheme.secondary,
                    scheme.tertiary,
                    SOLVED_TINT,
                    Color(0xFFFFD54F),
                )
            List(70) {
                ConfettiPiece(
                    startX = Random.nextFloat(),
                    startGap = Random.nextFloat(),
                    fallSpeed = 0.5f + Random.nextFloat() * 0.55f,
                    swayAmplitude = 0.008f + Random.nextFloat() * 0.03f,
                    swayFrequency = 4f + Random.nextFloat() * 6f,
                    phase = Random.nextFloat() * (2f * PI.toFloat()),
                    size = 9f + Random.nextFloat() * 12f,
                    spin = (Random.nextFloat() - 0.5f) * 720f,
                    color = palette[Random.nextInt(palette.size)],
                )
            }
        }
    val progress = remember { Animatable(0f) }
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        progress.animateTo(1.15f, tween(3_500, easing = LinearEasing))
        done = true
    }
    if (!done) {
        Canvas(modifier = modifier) {
            val t = progress.value
            pieces.forEach { p ->
                val y = (p.startGap - 0.15f + t * p.fallSpeed) * size.height
                if (y > size.height + p.size) return@forEach
                val x =
                    (p.startX + sin(t * p.swayFrequency + p.phase) * p.swayAmplitude) * size.width
                rotate(degrees = p.spin * t, pivot = Offset(x, y)) {
                    drawRect(
                        color = p.color,
                        topLeft = Offset(x - p.size / 2f, y - p.size / 3f),
                        size = Size(p.size, p.size * 0.62f),
                    )
                }
            }
        }
    }
}

/** Puzzle results row: green check, red cross, grey dot. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PuzzleHistoryRow(
    results: List<Boolean>,
    total: Int,
) {
    val scheme = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // A wrong move adds an attempt, so a frustrated solver can pile up
        // dozens of results. Show the newest ones plus a counter.
        val slots = maxOf(results.size, total)
        val hidden = (slots - MAX_HISTORY).coerceAtLeast(0)
        if (hidden > 0) {
            Text(
                text = "+$hidden",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
        repeat(slots - hidden) { index ->
            when (results.getOrNull(hidden + index)) {
                true -> {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = SOLVED_TINT,
                        modifier = Modifier.size(18.dp),
                    )
                }

                false -> {
                    Icon(
                        imageVector = Icons.Filled.Cancel,
                        contentDescription = null,
                        tint = scheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }

                null -> {
                    Box(
                        modifier =
                            Modifier
                                .padding(horizontal = 4.dp)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(scheme.onSurface.copy(alpha = 0.25f)),
                    )
                }
            }
        }
    }
}

/** Soft radial glow behind the clock, pulsing with the ringtone. */
@Composable
private fun PulsingGlow(glowAlpha: Float) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            modifier =
                Modifier
                    .size(420.dp)
                    .graphicsLayer { alpha = glowAlpha }
                    .background(
                        Brush.radialGradient(
                            colors = listOf(scheme.primary.copy(alpha = 0.55f), Color.Transparent),
                        ),
                    ),
        )
    }
}

private const val SNOOZE_MINUTES = 10
private const val AUTO_DISMISS_DELAY_MS = 2_500L
private const val MAX_HISTORY = 8
private const val MINUTE_MS = 60_000L

/** Green of a solved-puzzle check; not part of the Material scheme. */
private val SOLVED_TINT = Color(0xFF4CAF50)
