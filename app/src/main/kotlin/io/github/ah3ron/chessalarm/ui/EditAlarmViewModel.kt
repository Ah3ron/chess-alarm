package io.github.ah3ron.chessalarm.ui

import android.app.Application
import android.media.MediaPlayer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.ah3ron.chessalarm.ChessAlarmApp
import io.github.ah3ron.chessalarm.data.AlarmEntity
import io.github.ah3ron.chessalarm.data.RingtoneCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    /** Removes the alarm and cancels its system alarm, then calls [onDone]. */
    fun delete(onDone: () -> Unit) {
        if (alarmId == -1L) {
            onDone()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            container.alarmDao.deleteById(alarmId)
            container.alarmScheduler.cancel(alarmId)
            withContext(Dispatchers.Main) { onDone() }
        }
    }

    /** Starts a short preview of the ringtone with [ringtoneId]. */
    fun preview(ringtoneId: String) {
        stopPreview()
        val resId = RingtoneCatalog.byIdOrDefault(ringtoneId).resId
        previewPlayer = MediaPlayer.create(getApplication(), resId)
        previewPlayer?.start()
    }

    /** Stops and releases the preview player, if any. */
    fun stopPreview() {
        previewPlayer?.let { player ->
            runCatching { player.stop() }
            player.release()
        }
        previewPlayer = null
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
