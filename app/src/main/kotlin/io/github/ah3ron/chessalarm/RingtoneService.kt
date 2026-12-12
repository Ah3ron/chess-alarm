package io.github.ah3ron.chessalarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import io.github.ah3ron.chessalarm.alarm.AlarmNotification
import io.github.ah3ron.chessalarm.data.RingtoneCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit

/**
 * Foreground service that owns a ringing session: plays the ringtone in a
 * loop, vibrates, holds a wake lock and shows the ringing notification.
 * Dismiss and snooze both arrive here as start-service actions.
 */
class RingtoneService : Service() {

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var ringing = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRinging(
                alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L),
                title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.app_name),
                text = intent.getStringExtra(EXTRA_TEXT) ?: "",
                ringtoneId = intent.getStringExtra(EXTRA_RINGTONE_ID).orEmpty(),
                vibrate = intent.getBooleanExtra(EXTRA_VIBRATE, true),
            )
            ACTION_SNOOZE -> snooze(
                intent.getLongExtra(EXTRA_ALARM_ID, -1L),
                intent.getIntExtra(EXTRA_SNOOZE_MINUTES, DEFAULT_SNOOZE_MINUTES),
            )
            ACTION_STOP -> dismiss(intent.getLongExtra(EXTRA_ALARM_ID, -1L))
        }
        return START_NOT_STICKY
    }

    private fun startRinging(alarmId: Long, title: String, text: String, ringtoneId: String, vibrate: Boolean) {
        startForeground(
            AlarmNotification.RINGING_NOTIFICATION_ID,
            AlarmNotification.ringing(this, alarmId, title, text),
        )
        if (ringing) return
        ringing = true

        wakeLock = getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
            ?.apply { acquire(TimeUnit.MINUTES.toMillis(5)) }

        startSound(ringtoneId)
        if (vibrate) startVibration()
    }

    private fun startSound(ringtoneId: String) {
        val resId = RingtoneCatalog.byIdOrDefault(ringtoneId).resId
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                resources.openRawResourceFd(resId).use { afd ->
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                }
                isLooping = true
                prepare()
                start()
            }
        }.getOrNull()
    }

    private fun startVibration() {
        val manager = getSystemService(VibratorManager::class.java)
        val vib = manager?.defaultVibrator ?: getSystemService(Vibrator::class.java)
        if (vib == null || !vib.hasVibrator()) return
        vibrator = vib
        // short off, buzz, pause - repeated until dismissed
        vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0))
    }

    private fun snooze(alarmId: Long, minutes: Int) {
        if (alarmId <= 0L || !ringing) {
            stopRinging()
            return
        }
        // Synchronous: the service must finish the bookkeeping before stopping.
        runBlocking(Dispatchers.IO) {
            val container = ChessAlarmApp.container(this@RingtoneService)
            val alarm = container.alarmDao.getById(alarmId)
            // A one-shot alarm was disabled the moment it fired; snoozing revives it.
            if (alarm != null && !alarm.enabled) {
                container.alarmDao.update(alarm.copy(enabled = true))
            }
            container.alarmScheduler.scheduleAt(
                alarmId,
                System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(minutes.toLong()),
            )
        }
        stopRinging()
    }

    private fun dismiss(alarmId: Long) {
        if (alarmId > 0L) {
            runBlocking(Dispatchers.IO) {
                val container = ChessAlarmApp.container(this@RingtoneService)
                val alarm = container.alarmDao.getById(alarmId)
                // One-shot alarms are finished after they have been handled;
                // repeating alarms keep their already-rescheduled next occurrence.
                if (alarm != null && alarm.repeatDays == 0 && alarm.enabled) {
                    container.alarmDao.update(alarm.copy(enabled = false))
                }
            }
        }
        stopRinging()
    }

    private fun stopRinging() {
        ringing = false
        player?.runCatching { stop() }
        player?.release()
        player = null
        vibrator?.cancel()
        vibrator = null
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (ringing) {
            // Killed by the system mid-ring: release everything cleanly.
            player?.release()
            player = null
            vibrator?.cancel()
            vibrator = null
            wakeLock?.takeIf { it.isHeld }?.release()
            wakeLock = null
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "io.github.ah3ron.chessalarm.action.START_RINGING"
        const val ACTION_SNOOZE = "io.github.ah3ron.chessalarm.action.SNOOZE"
        const val ACTION_STOP = "io.github.ah3ron.chessalarm.action.STOP_RINGING"

        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TEXT = "extra_text"
        const val EXTRA_RINGTONE_ID = "extra_ringtone_id"
        const val EXTRA_VIBRATE = "extra_vibrate"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
        const val EXTRA_DIFFICULTY = "extra_difficulty"
        const val EXTRA_PUZZLE_COUNT = "extra_puzzle_count"

        const val DEFAULT_SNOOZE_MINUTES = 10

        private const val WAKE_LOCK_TAG = "chessalarm:ring"
    }
}

/** Convenience helper so activities can send actions without building intents twice. */
fun Context.sendRingtoneAction(action: String, alarmId: Long, snoozeMinutes: Int = 0) {
    startService(
        Intent(this, RingtoneService::class.java)
            .setAction(action)
            .putExtra(RingtoneService.EXTRA_ALARM_ID, alarmId)
            .putExtra(RingtoneService.EXTRA_SNOOZE_MINUTES, snoozeMinutes),
    )
}
