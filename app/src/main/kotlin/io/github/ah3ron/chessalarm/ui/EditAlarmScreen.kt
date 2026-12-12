package io.github.ah3ron.chessalarm.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.ah3ron.chessalarm.R
import io.github.ah3ron.chessalarm.alarm.TestAlarm
import io.github.ah3ron.chessalarm.chess.PuzzleTier
import io.github.ah3ron.chessalarm.data.RingtoneCatalog

private val DAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditAlarmScreen(
    alarmId: Long,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel: EditAlarmViewModel =
        viewModel(
            key = "edit_$alarmId",
            factory = EditAlarmViewModel.factory(context.applicationContext as Application, alarmId),
        )
    val draft by viewModel.draft.collectAsStateWithLifecycle()

    val timeState =
        rememberTimePickerState(
            initialHour = draft?.hour ?: 7,
            initialMinute = draft?.minute ?: 30,
            is24Hour = true,
        )
    var timeInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(draft) {
        val current = draft
        if (!timeInitialized && current != null) {
            timeState.hour = current.hour
            timeState.minute = current.minute
            timeInitialized = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (viewModel.isNewAlarm) "New alarm" else "Edit alarm") },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.stopPreview()
                        onDone()
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
        ) {
            TimePicker(state = timeState, modifier = Modifier.align(Alignment.CenterHorizontally))

            SectionTitle("Repeat")
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DAY_NAMES.forEachIndexed { index, name ->
                    val selected = (draft?.repeatDays ?: 0) and (1 shl index) != 0
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.toggleRepeatDay(index) },
                        label = { Text(name) },
                    )
                }
            }

            SectionTitle("Difficulty")
            val difficulty = draft?.difficulty ?: 0
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                PuzzleTier.entries.forEachIndexed { index, tier ->
                    SegmentedButton(
                        selected = difficulty == tier.ordinal,
                        onClick = { viewModel.update { it.copy(difficulty = tier.ordinal) } },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = PuzzleTier.entries.size),
                    ) {
                        Text(tier.label)
                    }
                }
            }

            SectionTitle("Puzzles to solve")
            val puzzleCount = (draft?.puzzleCount ?: 1).coerceIn(1, 5)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                (1..5).forEachIndexed { index, count ->
                    SegmentedButton(
                        selected = puzzleCount == count,
                        onClick = { viewModel.update { it.copy(puzzleCount = count) } },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 5),
                    ) {
                        Text(count.toString())
                    }
                }
            }

            SectionTitle("Ringtone")
            val selectedRingtone = draft?.ringtoneId ?: RingtoneCatalog.default.id
            RingtoneCatalog.entries.forEach { ringtone ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = selectedRingtone == ringtone.id,
                        onClick = { viewModel.update { it.copy(ringtoneId = ringtone.id) } },
                    )
                    Text(
                        text = ringtone.title,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { viewModel.preview(ringtone.id) }) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = "Preview ${ringtone.title}")
                    }
                }
            }

            SectionTitle("Vibrate")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Vibrate while ringing",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = draft?.vibrate ?: true,
                    onCheckedChange = { checked -> viewModel.update { it.copy(vibrate = checked) } },
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            OutlinedButton(
                onClick = {
                    val current = draft ?: return@OutlinedButton
                    TestAlarm.start(
                        context = context,
                        title = context.getString(R.string.test_alarm_title),
                        text =
                            context.resources.getQuantityString(
                                R.plurals.ringing_text,
                                current.puzzleCount,
                                current.puzzleCount,
                            ),
                        ringtoneId = current.ringtoneId,
                        vibrate = current.vibrate,
                        difficulty = current.difficulty,
                        puzzleCount = current.puzzleCount,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test alarm")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!viewModel.isNewAlarm) {
                    OutlinedButton(
                        onClick = {
                            viewModel.delete {
                                viewModel.stopPreview()
                                onDone()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Delete")
                    }
                }
                Button(
                    onClick = {
                        viewModel.save(timeState.hour, timeState.minute) {
                            viewModel.stopPreview()
                            onDone()
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Save")
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(modifier = Modifier.height(16.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(modifier = Modifier.height(8.dp))
}
