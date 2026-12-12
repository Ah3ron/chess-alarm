package io.github.ah3ron.chessalarm.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.ah3ron.chessalarm.ChessAlarmApp
import io.github.ah3ron.chessalarm.data.AppSettings
import io.github.ah3ron.chessalarm.data.BoardTheme
import io.github.ah3ron.chessalarm.data.PieceSet
import io.github.ah3ron.chessalarm.data.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Exposes app-level settings (theme, sound, chessboard) and system
 * permission helpers.
 */
class SettingsViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val container = ChessAlarmApp.container(application)

    val themeMode: StateFlow<ThemeMode> =
        container.settingsRepository.themeMode
            .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val settings: StateFlow<AppSettings> =
        container.settingsRepository.settings
            .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { container.settingsRepository.setThemeMode(mode) }
    }

    fun setAlarmVolume(volume: Float) {
        viewModelScope.launch { container.settingsRepository.setAlarmVolume(volume) }
    }

    fun setVolumeRamp(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setVolumeRamp(enabled) }
    }

    fun setBoardTheme(theme: BoardTheme) {
        viewModelScope.launch { container.settingsRepository.setBoardTheme(theme) }
    }

    fun setPieceSet(set: PieceSet) {
        viewModelScope.launch { container.settingsRepository.setPieceSet(set) }
    }

    fun setShowCoordinates(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setShowCoordinates(enabled) }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setAnimationsEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setHapticsEnabled(enabled) }
    }

    /** Whether the app is allowed to schedule exact alarms. */
    fun canScheduleExact(): Boolean = container.alarmScheduler.canScheduleExactAlarms()

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(application) as T
            }
    }
}
