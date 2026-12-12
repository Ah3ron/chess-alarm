package io.github.ah3ron.chessalarm.ui.ring

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * A short synthesized wooden "thock" used as the piece-move sound. The sample
 * is generated once into a static [AudioTrack] buffer and replayed from the
 * start on every call, so no bundled audio asset is needed.
 */
@Suppress("MagicNumber")
class MoveSoundPlayer {
    private val track: AudioTrack =
        run {
            val sampleRate = 44_100
            val sampleCount = (sampleRate * 0.07).toInt()
            val buffer =
                ShortArray(sampleCount) { i ->
                    val t = i.toDouble() / sampleRate
                    val envelope = exp(-t * 55.0)
                    val knock =
                        sin(2.0 * Math.PI * 190.0 * t) * 0.7 +
                            (Random.nextDouble() * 2.0 - 1.0) * 0.3 * exp(-t * 90.0)
                    (knock * envelope * Short.MAX_VALUE * 0.6).toInt().toShort()
                }
            AudioTrack
                .Builder()
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                ).setAudioFormat(
                    AudioFormat
                        .Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                ).setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(buffer.size * 2)
                .build()
                .also { it.write(buffer, 0, buffer.size) }
        }

    /** Plays the knock from the beginning; safe to call on any thread. */
    fun play() {
        runCatching {
            track.playbackHeadPosition = 0
            track.play()
        }
    }

    fun release() {
        runCatching { track.release() }
    }
}
