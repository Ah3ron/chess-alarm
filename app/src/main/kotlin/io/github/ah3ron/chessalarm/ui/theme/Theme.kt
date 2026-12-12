package io.github.ah3ron.chessalarm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import io.github.ah3ron.chessalarm.data.ThemeMode

/**
 * Material You theme. Dynamic color is always available (minSdk 31) and is
 * derived from the user's wallpaper; [forceDark] keeps the ringing screen
 * dark regardless of system settings.
 */
@Composable
fun ChessAlarmTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    forceDark: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme =
        when {
            forceDark -> true
            themeMode == ThemeMode.DARK -> true
            themeMode == ThemeMode.LIGHT -> false
            else -> isSystemInDarkTheme()
        }
    val context = LocalContext.current
    val colorScheme = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    MaterialTheme(colorScheme = colorScheme, content = content)
}
