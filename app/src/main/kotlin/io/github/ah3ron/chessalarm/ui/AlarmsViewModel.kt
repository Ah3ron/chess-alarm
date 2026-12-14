package io.github.ah3ron.chessalarm.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.ah3ron.chessalarm.ChessAlarmApp
import io.github.ah3ron.chessalarm.data.AlarmEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Holds the list of alarms and the exact-alarm permission state for the main screen.
 */
class AlarmsViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val container = ChessAlarmApp.container(application)

    val alarms: StateFlow<List<AlarmEntity>> =
        container.alarmDao
            .observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _exactGranted = MutableStateFlow(true)
    val exactGranted: StateFlow<Boolean> = _exactGranted.asStateFlow()

    /** Fires after a delete so the screen can offer "Undo". */
    private val _undoRequests = Channel<Unit>(Channel.BUFFERED)
    val undoRequests: Flow<Unit> = _undoRequests.receiveAsFlow()

    /** Deleted alarms kept for undo, newest last. */
    private val undoStack = ArrayDeque<AlarmEntity>()

    /** Re-checks the exact alarm permission; call when the screen resumes. */
    fun refreshExactPermission() {
        _exactGranted.value = container.alarmScheduler.canScheduleExactAlarms()
    }

    /** Enables/disables an alarm and reschedules (or cancels) its system alarm. */
    fun toggle(
        alarm: AlarmEntity,
        enabled: Boolean,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = alarm.copy(enabled = enabled)
            container.alarmDao.update(updated)
            if (enabled) {
                container.alarmScheduler.scheduleNext(updated)
            } else {
                container.alarmScheduler.cancel(alarm.id)
            }
        }
    }

    /** Deletes [alarmId] and keeps a copy so [undoDelete] can restore it. */
    fun delete(alarmId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val alarm = alarms.value.firstOrNull { it.id == alarmId } ?: return@launch
            container.alarmDao.delete(alarm)
            container.alarmScheduler.cancel(alarmId)
            undoStack.addLast(alarm)
            while (undoStack.size > MAX_UNDO) undoStack.removeFirst()
            _undoRequests.send(Unit)
        }
    }

    /** Restores the most recently deleted alarm, with its original id. */
    fun undoDelete() {
        val alarm = undoStack.removeLastOrNull() ?: return
        viewModelScope.launch(Dispatchers.IO) {
            container.alarmDao.insert(alarm)
            if (alarm.enabled) container.alarmScheduler.scheduleNext(alarm)
        }
    }

    companion object {
        private const val MAX_UNDO = 5

        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = AlarmsViewModel(application) as T
            }
    }
}
