package io.github.ah3ron.chessalarm.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AlarmOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.ah3ron.chessalarm.R
import io.github.ah3ron.chessalarm.alarm.AlarmTimeCalculator
import io.github.ah3ron.chessalarm.chess.PuzzleDifficulty
import io.github.ah3ron.chessalarm.data.AlarmEntity
import io.github.ah3ron.chessalarm.data.RingtoneCatalog
import io.github.ah3ron.chessalarm.ui.components.RefreshOnResume
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MILLIS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L
private const val HOURS_PER_DAY = 24L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmsListScreen(
    onEditAlarm: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    pendingDeleteId: Long? = null,
    onPendingDeleteHandled: () -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel: AlarmsViewModel =
        viewModel(factory = AlarmsViewModel.factory(context.applicationContext as Application))
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val exactGranted by viewModel.exactGranted.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Re-check the exact-alarm permission every time the screen resumes,
    // so the warning banner disappears right after the user grants it.
    RefreshOnResume { viewModel.refreshExactPermission() }

    LaunchedEffect(pendingDeleteId) {
        val id = pendingDeleteId ?: return@LaunchedEffect
        onPendingDeleteHandled()
        viewModel.delete(id)
    }
    LaunchedEffect(Unit) {
        viewModel.undoRequests.collect {
            val result =
                snackbarHostState.showSnackbar(
                    message = "Alarm deleted",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short,
                )
            if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete()
        }
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            nowMs = now
            delay(60_000L - now % 60_000L)
        }
    }
    val nextAlarm = remember(alarms, nowMs) { nextAlarmLabel(alarms, nowMs) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(context.getString(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onEditAlarm(-1L) },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("Add alarm") },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (!exactGranted) {
                ExactAlarmBanner(
                    onAllow = {
                        val intent =
                            Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:${context.packageName}"),
                            )
                        context.startActivity(intent)
                    },
                )
            }
            if (alarms.isEmpty()) {
                EmptyState(
                    onAdd = { onEditAlarm(-1L) },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                NextAlarmSummary(nextAlarm)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(alarms, key = { it.id }) { alarm ->
                        AlarmCard(
                            alarm = alarm,
                            onToggle = { enabled -> viewModel.toggle(alarm, enabled) },
                            onEdit = { onEditAlarm(alarm.id) },
                        )
                    }
                }
            }
        }
    }
}

/** "Next alarm in 7h 12m · 07:30", or null when no alarm is enabled. */
private fun nextAlarmLabel(
    alarms: List<AlarmEntity>,
    nowMs: Long,
): String {
    val next =
        alarms
            .filter { it.enabled }
            .minOfOrNull { AlarmTimeCalculator.nextTrigger(it.hour, it.minute, it.repeatDays) }
            ?: return "No active alarms"
    val minutes = ((next - nowMs) / MILLIS_PER_MINUTE).coerceAtLeast(0)
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(next))
    return if (minutes == 0L) "Alarm ringing · $time" else "Next alarm in ${humanize(minutes)} · $time"
}

private fun humanize(minutes: Long): String {
    val minutesPerDay = MINUTES_PER_HOUR * HOURS_PER_DAY
    val days = minutes / minutesPerDay
    val hours = (minutes % minutesPerDay) / MINUTES_PER_HOUR
    val mins = minutes % MINUTES_PER_HOUR
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${mins}m"
        else -> "${mins}m"
    }
}

@Composable
private fun NextAlarmSummary(label: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Alarm,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ExactAlarmBanner(onAllow: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Alarms may not fire exactly",
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Allow exact alarms so your alarm always rings at the set time.",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(onClick = onAllow) {
                Text("Allow exact alarms")
            }
        }
    }
}

@Composable
private fun EmptyState(
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.AlarmOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.height(56.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text("No alarms yet", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Create your first chess alarm and wake up solving puzzles.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(20.dp))
        FilledTonalButton(onClick = onAdd) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Create alarm")
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: AlarmEntity,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    Card(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .alpha(if (alarm.enabled) 1f else 0.55f),
            ) {
                Text(
                    text = String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute),
                    style = MaterialTheme.typography.displaySmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = repeatLabel(alarm.repeatDays),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val difficulty = PuzzleDifficulty.fromOrdinal(alarm.difficulty)
                val ringtone = RingtoneCatalog.byIdOrDefault(alarm.ringtoneId)
                val puzzles = if (alarm.puzzleCount == 1) "1 puzzle" else "${alarm.puzzleCount} puzzles"
                Text(
                    text = "${difficulty.label} · $puzzles · ${ringtone.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = alarm.enabled,
                onCheckedChange = onToggle,
                modifier =
                    Modifier.semantics {
                        stateDescription = if (alarm.enabled) "On" else "Off"
                    },
            )
        }
    }
}
