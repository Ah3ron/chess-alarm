package io.github.ah3ron.chessalarm.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.ah3ron.chessalarm.R
import io.github.ah3ron.chessalarm.alarm.AlarmNotification
import io.github.ah3ron.chessalarm.chess.Board
import io.github.ah3ron.chessalarm.data.BoardTheme
import io.github.ah3ron.chessalarm.data.PieceSet
import io.github.ah3ron.chessalarm.data.ThemeMode
import io.github.ah3ron.chessalarm.ui.components.ChessBoard
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel: SettingsViewModel =
        viewModel(
            factory = SettingsViewModel.factory(context.applicationContext as android.app.Application),
        )
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    // Refresh the battery-optimization and full-screen states on resume.
    var ignoringBatteryOptimizations by remember { mutableStateOf(true) }
    var canUseFullScreenIntent by remember { mutableStateOf(true) }

    fun refreshSystemState() {
        val powerManager = context.getSystemService(android.content.Context.POWER_SERVICE) as PowerManager
        ignoringBatteryOptimizations = powerManager.isIgnoringBatteryOptimizations(context.packageName)
        canUseFullScreenIntent = AlarmNotification.canUseFullScreenIntent(context)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) refreshSystemState()
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ---- Theme ----
            Text("Theme", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = ThemeMode.entries.size),
                    ) {
                        Text(mode.label)
                    }
                }
            }

            // ---- Sound ----
            Text("Sound", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Alarm volume", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Affects the alarm ringtone only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    var volume by remember(settings.alarmVolume) {
                        mutableFloatStateOf(settings.alarmVolume)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Slider(
                            value = volume,
                            onValueChange = { volume = it },
                            onValueChangeFinished = { viewModel.setAlarmVolume(volume) },
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                        )
                        Text("${(volume * 100).roundToInt()}%")
                    }
                    SettingSwitchRow(
                        title = "Gradual volume",
                        subtitle = "Fade the ringtone in over 30 seconds.",
                        checked = settings.volumeRamp,
                        onCheckedChange = viewModel::setVolumeRamp,
                    )
                }
            }

            // ---- Chess board ----
            Text(
                "Chess board",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            val previewPieces =
                remember {
                    val board = Board.fromFen("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 0 1")
                    List(64) { sq -> board.pieceAt(sq) }
                }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Live preview: reflects the theme and coordinate settings.
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val previewSide = minOf(maxWidth, 220.dp)
                        ChessBoard(
                            pieces = previewPieces,
                            flipped = false,
                            selected = null,
                            lastMove = null,
                            legalTargets = emptySet(),
                            errorSquares = emptyList(),
                            anim = null,
                            boardTheme = settings.boardTheme,
                            pieceSet = settings.pieceSet,
                            showCoordinates = settings.showCoordinates,
                            animationsEnabled = false,
                            hapticsEnabled = false,
                            onSquareTap = {},
                            onPieceDrop = { _, _ -> },
                            modifier = Modifier.size(previewSide),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Board theme", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BoardTheme.entries.forEach { theme ->
                            FilterChip(
                                selected = settings.boardTheme == theme,
                                onClick = { viewModel.setBoardTheme(theme) },
                                label = { Text(theme.label) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Piece set", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PieceSet.entries.forEach { set ->
                            FilterChip(
                                selected = settings.pieceSet == set,
                                onClick = { viewModel.setPieceSet(set) },
                                label = { Text(set.label) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    SettingSwitchRow(
                        title = "Coordinates",
                        subtitle = "Show file letters and rank numbers on the edge.",
                        checked = settings.showCoordinates,
                        onCheckedChange = viewModel::setShowCoordinates,
                    )
                    SettingSwitchRow(
                        title = "Animations",
                        subtitle = "Slide pieces between squares and shake on mistakes.",
                        checked = settings.animationsEnabled,
                        onCheckedChange = viewModel::setAnimationsEnabled,
                    )
                    SettingSwitchRow(
                        title = "Haptic feedback",
                        subtitle = "Vibrate when picking up and dropping pieces.",
                        checked = settings.hapticsEnabled,
                        onCheckedChange = viewModel::setHapticsEnabled,
                    )
                }
            }

            // ---- Reliability ----
            Text("Reliability", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)

            val exactGranted = viewModel.canScheduleExact()
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Exact alarms", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text =
                            if (exactGranted) {
                                "Allowed. Alarms will ring exactly at the set time."
                            } else {
                                "Not allowed. Alarms may be delayed by a few minutes."
                            },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (!exactGranted) {
                        TextButton(onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        }) { Text("Allow exact alarms") }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Full-screen alarm screen", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text =
                            if (canUseFullScreenIntent) {
                                "Allowed. The ringing screen opens by itself, even over the lock screen."
                            } else {
                                "Not allowed. Incoming alarms show only a notification you have to tap."
                            },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (!canUseFullScreenIntent) {
                        TextButton(onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        }) { Text("Allow full-screen") }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Battery optimization", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text =
                            if (ignoringBatteryOptimizations) {
                                "Unrestricted. The app can fire alarms in the background."
                            } else {
                                "Optimized. Some aggressive battery savers may delay alarms."
                            },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (!ignoringBatteryOptimizations) {
                        TextButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }) { Text("Battery settings") }
                    }
                }
            }

            // ---- About ----
            Text("About", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(context.getString(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "An alarm clock you can only dismiss by solving chess puzzles.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)),
                            )
                        }
                    }) { Text("GitHub") }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text =
                            "Credits\n" +
                                "• Chess puzzles: Lichess puzzle database (CC0)\n" +
                                "• Pieces & boards: RhosGFX (CC0)\n" +
                                "• Music: Offenbach, Vivaldi, Grieg, Tchaikovsky, Chopin, " +
                                "Bizet, Verdi and R. Strauss (public domain / CC BY / CC BY-SA)",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private const val GITHUB_URL = "https://github.com/Ah3ron/chess-alarm"
