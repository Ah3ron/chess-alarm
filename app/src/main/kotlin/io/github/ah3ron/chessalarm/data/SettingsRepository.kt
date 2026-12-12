package io.github.ah3ron.chessalarm.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ThemeMode(
    val id: String,
    val label: String,
) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    ;

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

/** Snapshot of every app-level preference shown in the settings screen. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val alarmVolume: Float = 1f,
    val volumeRamp: Boolean = false,
    val boardTheme: BoardTheme = BoardTheme.MATERIAL_YOU,
    val pieceSet: PieceSet = PieceSet.CLASSIC,
    val showCoordinates: Boolean = true,
    val animationsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
)

/** Small preference store: theme, sound and chessboard behavior. */
class SettingsRepository(
    private val context: Context,
) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val alarmVolumeKey = floatPreferencesKey("alarm_volume")
    private val volumeRampKey = booleanPreferencesKey("volume_ramp")
    private val boardThemeKey = stringPreferencesKey("board_theme")
    private val pieceSetKey = stringPreferencesKey("piece_set")
    private val showCoordinatesKey = booleanPreferencesKey("show_coordinates")
    private val animationsKey = booleanPreferencesKey("animations_enabled")
    private val hapticsKey = booleanPreferencesKey("haptics_enabled")

    val themeMode: Flow<ThemeMode> =
        context.dataStore.data.map { prefs ->
            ThemeMode.fromId(prefs[themeKey])
        }

    val settings: Flow<AppSettings> =
        context.dataStore.data.map { prefs ->
            AppSettings(
                themeMode = ThemeMode.fromId(prefs[themeKey]),
                alarmVolume = prefs[alarmVolumeKey] ?: DEFAULT_ALARM_VOLUME,
                volumeRamp = prefs[volumeRampKey] ?: false,
                boardTheme = BoardTheme.fromId(prefs[boardThemeKey]),
                pieceSet = PieceSet.fromId(prefs[pieceSetKey]),
                showCoordinates = prefs[showCoordinatesKey] ?: true,
                animationsEnabled = prefs[animationsKey] ?: true,
                hapticsEnabled = prefs[hapticsKey] ?: true,
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.id }
    }

    suspend fun setAlarmVolume(volume: Float) {
        context.dataStore.edit { it[alarmVolumeKey] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setVolumeRamp(enabled: Boolean) {
        context.dataStore.edit { it[volumeRampKey] = enabled }
    }

    suspend fun setBoardTheme(theme: BoardTheme) {
        context.dataStore.edit { it[boardThemeKey] = theme.id }
    }

    suspend fun setPieceSet(set: PieceSet) {
        context.dataStore.edit { it[pieceSetKey] = set.id }
    }

    suspend fun setShowCoordinates(enabled: Boolean) {
        context.dataStore.edit { it[showCoordinatesKey] = enabled }
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[animationsKey] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[hapticsKey] = enabled }
    }

    companion object {
        const val DEFAULT_ALARM_VOLUME = 1f
    }
}
