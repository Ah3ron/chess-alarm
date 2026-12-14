package io.github.ah3ron.chessalarm.ui

import android.app.Application
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.ah3ron.chessalarm.ChessAlarmApp
import io.github.ah3ron.chessalarm.data.AlarmEntity
import io.github.ah3ron.chessalarm.data.RingtoneCatalog
import io.github.ah3ron.chessalarm.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Editable snapshot of an alarm being created or modified.
 */
data class EditAlarmDraft(
    val hour: Int = 7,
    val minute: Int = 30,
    val enabled: Boolean = true,
    val repeatDays: Int = 0,
    val difficulty: Int = 0,
    val puzzleCount: Int = 1,
    val ringtoneId: String = RingtoneCatalog.default.id,
    val vibrate: Boolean = true,
)

/**
 * Backing logic for the alarm editor: loads/saves/deletes alarms and previews ringtones.
 */
class EditAlarmViewModel(
    application: Application,
    private val alarmId: Long,
) : AndroidViewModel(application) {
    private val container = ChessAlarmApp.container(application)
    private var previewPlayer: MediaPlayer? = null

    val isNewAlarm: Boolean get() = alarmId == -1L

    private val _draft = MutableStateFlow<EditAlarmDraft?>(null)
    val draft: StateFlow<EditAlarmDraft?> = _draft.asStateFlow()

    private val _previewingId = MutableStateFlow<String?>(null)

    /** Ringtone id currently being previewed, or null when silent. */
    val previewingId: StateFlow<String?> = _previewingId.asStateFlow()

    private val alarmVolume =
        container.settingsRepository.settings
            .map { it.alarmVolume }
            .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsRepository.DEFAULT_ALARM_VOLUME)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _draft.value =
                if (alarmId == -1L) {
                    EditAlarmDraft()
                } else {
                    container.alarmDao.getById(alarmId)?.toDraft() ?: EditAlarmDraft()
                }
        }
    }

    private fun AlarmEntity.toDraft() =
        EditAlarmDraft(
            hour = hour,
            minute = minute,
            enabled = enabled,
            repeatDays = repeatDays,
            difficulty = difficulty,
            puzzleCount = puzzleCount,
            ringtoneId = ringtoneId,
            vibrate = vibrate,
        )

    /** Applies [transform] to the current draft. */
    fun update(transform: (EditAlarmDraft) -> EditAlarmDraft) {
        _draft.value = _draft.value?.let(transform)
    }

    /** Flips a repeat-day bit (bit 0 = Monday ... bit 6 = Sunday). */
    fun toggleRepeatDay(dayIndex: Int) {
        update { it.copy(repeatDays = it.repeatDays xor (1 shl dayIndex)) }
    }

    /** Persists the alarm and (re)schedules the next system alarm, then calls [onDone]. */
    fun save(
        hour: Int,
        minute: Int,
        onDone: () -> Unit,
    ) {
        val current = _draft.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val entity =
                if (alarmId == -1L) {
                    AlarmEntity(
                        hour = hour,
                        minute = minute,
                        enabled = current.enabled,
                        repeatDays = current.repeatDays,
                        difficulty = current.difficulty,
                        puzzleCount = current.puzzleCount,
                        ringtoneId = current.ringtoneId,
                        vibrate = current.vibrate,
                    )
                } else {
                    AlarmEntity(
                        id = alarmId,
                        hour = hour,
                        minute = minute,
                        enabled = current.enabled,
                        repeatDays = current.repeatDays,
                        difficulty = current.difficulty,
                        puzzleCount = current.puzzleCount,
                        ringtoneId = current.ringtoneId,
                        vibrate = current.vibrate,
                    )
                }
            if (alarmId == -1L) {
                val newId = container.alarmDao.insert(entity)
                if (entity.enabled) container.alarmScheduler.scheduleNext(entity.copy(id = newId))
            } else {
                container.alarmDao.update(entity)
                if (entity.enabled) {
                    container.alarmScheduler.scheduleNext(entity)
                } else {
                    container.alarmScheduler.cancel(alarmId)
                }
            }
            withContext(Dispatchers.Main) { onDone() }
        }
    }

    /** Starts a preview of [ringtoneId], or stops it when that ringtone is already playing. */
    fun togglePreview(ringtoneId: String) {
        val wasPlaying = _previewingId.value == ringtoneId
        stopPreview()
        if (wasPlaying) return

        val resId = RingtoneCatalog.byIdOrDefault(ringtoneId).resId
        val player = MediaPlayer()
        val started =
            runCatching {
                player.setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        // Preview through the alarm stream so it sounds like the
                        // real alarm even when media volume is down.
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                getApplication<Application>().resources.openRawResourceFd(resId).use { afd ->
                    player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                }
                player.setVolume(alarmVolume.value, alarmVolume.value)
                player.setOnCompletionListener { stopPreview() }
                player.prepare()
                player.start()
            }.isSuccess
        if (!started) {
            runCatching { player.release() }
            return
        }
        previewPlayer = player
        _previewingId.value = ringtoneId
    }

    /** Stops and releases the preview player, if any. */
    fun stopPreview() {
        previewPlayer?.let { player ->
            runCatching { player.stop() }
            player.release()
        }
        previewPlayer = null
        _previewingId.value = null
    }

    override fun onCleared() {
        stopPreview()
        super.onCleared()
    }

    companion object {
        fun factory(
            application: Application,
            alarmId: Long,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    EditAlarmViewModel(application, alarmId) as T
            }
    }
}
