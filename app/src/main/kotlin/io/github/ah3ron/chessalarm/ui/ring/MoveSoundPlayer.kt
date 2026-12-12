package io.github.ah3ron.chessalarm.ui.ring

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import io.github.ah3ron.chessalarm.R

/**
 * Piece sounds copied from lichess (https://github.com/lichess-org/lila,
 * AGPL-3.0): a subtle pick-up tick, the wooden move "thock" and the capture
 * variant. Sounds are decoded once by a [SoundPool] and replayed instantly,
 * which suits the rapid tap-move-capture sequences of a puzzle.
 */
class MoveSoundPlayer(
    context: Context,
) {
    private val soundPool: SoundPool =
        SoundPool
            .Builder()
            .setMaxStreams(
                MAX_STREAMS,
            ).setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            ).build()

    private val selectSound = soundPool.load(context, R.raw.piece_select, 1)
    private val moveSound = soundPool.load(context, R.raw.piece_move, 1)
    private val captureSound = soundPool.load(context, R.raw.piece_capture, 1)

    /** Piece picked up. */
    fun playSelect() = play(selectSound)

    /** Piece moved to an empty square. */
    fun playMove() = play(moveSound)

    /** Piece captured on the destination square. */
    fun playCapture() = play(captureSound)

    private fun play(soundId: Int) {
        runCatching { soundPool.play(soundId, 1f, 1f, 1, 0, 1f) }
    }

    fun release() {
        runCatching { soundPool.release() }
    }

    private companion object {
        const val MAX_STREAMS = 3
    }
}
