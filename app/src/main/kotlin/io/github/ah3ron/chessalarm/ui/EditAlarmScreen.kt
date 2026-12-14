package io.github.ah3ron.chessalarm.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.ah3ron.chessalarm.R
import io.github.ah3ron.chessalarm.alarm.TestAlarm
import io.github.ah3ron.chessalarm.chess.PuzzleDifficulty
import io.github.ah3ron.chessalarm.data.RingtoneCatalog
import io.github.ah3ron.chessalarm.ui.components.SectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAlarmScreen(
    alarmId: Long,
    onDone: () -> Unit,
    onDeleted: (Long) -> Unit,
) {
    val context = LocalContext.current
    val viewModel: EditAlarmViewModel =
        viewModel(
            key = "edit_$alarmId",
            factory = EditAlarmViewModel.factory(context.applicationContext as Application, alarmId),
        )
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val previewingId by viewModel.previewingId.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf(false) }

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
            EditorTopBar(
                isNew = viewModel.isNewAlarm,
                onBack = {
                    viewModel.stopPreview()
                    onDone()
                },
                onDelete = { showDeleteDialog = true },
            )
        },
        bottomBar = {
            // Save stays visible instead of living at the end of a long scroll.
            SaveBar(enabled = draft != null) {
                viewModel.save(timeState.hour, timeState.minute) {
                    viewModel.stopPreview()
                    onDone()
                }
            }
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

            RepeatSection(
                repeatDays = draft?.repeatDays ?: 0,
                onToggle = viewModel::toggleRepeatDay,
                onPreset = { mask -> viewModel.update { it.copy(repeatDays = mask) } },
            )
            DifficultySection(
                selected = PuzzleDifficulty.fromOrdinal(draft?.difficulty ?: 0),
                onSelect = { band -> viewModel.update { it.copy(difficulty = band.ordinal) } },
            )
            PuzzleCountSection(
                count = (draft?.puzzleCount ?: 1).coerceIn(1, 5),
                onSelect = { count -> viewModel.update { it.copy(puzzleCount = count) } },
            )

            RingtoneList(
                selectedId = draft?.ringtoneId ?: RingtoneCatalog.default.id,
                previewingId = previewingId,
                onSelect = { id -> viewModel.update { it.copy(ringtoneId = id) } },
                onTogglePreview = viewModel::togglePreview,
            )

            VibrateSection(
                vibrate = draft?.vibrate ?: true,
                onChange = { checked -> viewModel.update { it.copy(vibrate = checked) } },
            )

            Spacer(modifier = Modifier.height(24.dp))
            OutlinedButton(
                onClick = {
                    val current = draft ?: return@OutlinedButton
                    viewModel.stopPreview()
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
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDeleteDialog) {
        DeleteAlarmDialog(
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                viewModel.stopPreview()
                onDeleted(alarmId)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorTopBar(
    isNew: Boolean,
    onBack: () -> Unit,
    onDelete: () -> Unit,
) {
    TopAppBar(
        title = { Text(if (isNew) "New alarm" else "Edit alarm") },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
        },
        actions = {
            if (!isNew) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete alarm")
                }
            }
        },
    )
}

@Composable
private fun SaveBar(
    enabled: Boolean,
    onSave: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxWidth(), tonalElevation = 3.dp) {
        Button(
            onClick = onSave,
            enabled = enabled,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text("Save alarm")
        }
    }
}

@Composable
private fun DeleteAlarmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete alarm?") },
        text = { Text("This alarm will be removed.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepeatSection(
    repeatDays: Int,
    onToggle: (Int) -> Unit,
    onPreset: (Int) -> Unit,
) {
    SectionTitle("Repeat")
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(
            "Weekdays" to REPEAT_WEEKDAYS,
            "Weekend" to REPEAT_WEEKEND,
            "Every day" to REPEAT_EVERY_DAY,
            "Clear" to REPEAT_NONE,
        ).forEach { (label, mask) ->
            TextButton(
                onClick = { onPreset(mask) },
                enabled = repeatDays != mask,
            ) {
                Text(label)
            }
        }
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DAY_NAMES.forEachIndexed { index, name ->
            FilterChip(
                selected = repeatDays and (1 shl index) != 0,
                onClick = { onToggle(index) },
                label = { Text(name) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DifficultySection(
    selected: PuzzleDifficulty,
    onSelect: (PuzzleDifficulty) -> Unit,
) {
    SectionTitle("Difficulty (puzzle Elo)")
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PuzzleDifficulty.entries.forEach { band ->
            FilterChip(
                selected = selected == band,
                onClick = { onSelect(band) },
                label = { Text(band.label) },
            )
        }
    }
}

@Composable
private fun PuzzleCountSection(
    count: Int,
    onSelect: (Int) -> Unit,
) {
    SectionTitle("Puzzles to solve")
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        (1..5).forEachIndexed { index, value ->
            SegmentedButton(
                selected = count == value,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = 5),
            ) {
                Text(value.toString())
            }
        }
    }
}

@Composable
private fun VibrateSection(
    vibrate: Boolean,
    onChange: (Boolean) -> Unit,
) {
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
        Switch(checked = vibrate, onCheckedChange = onChange)
    }
}

@Composable
private fun RingtoneList(
    selectedId: String,
    previewingId: String?,
    onSelect: (String) -> Unit,
    onTogglePreview: (String) -> Unit,
) {
    SectionTitle("Ringtone")
    RingtoneCatalog.entries.forEach { ringtone ->
        val selected = selectedId == ringtone.id
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            Color.Transparent
                        },
                    ).selectable(
                        selected = selected,
                        onClick = { onSelect(ringtone.id) },
                        role = Role.RadioButton,
                    ).padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null)
            Text(
                text = ringtone.title,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(onClick = { onTogglePreview(ringtone.id) }) {
                val playing = previewingId == ringtone.id
                Icon(
                    imageVector = if (playing) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                    contentDescription = if (playing) "Stop preview" else "Preview ${ringtone.title}",
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(modifier = Modifier.height(16.dp))
    SectionHeader(text)
    Spacer(modifier = Modifier.height(8.dp))
}

/** Repeat-day bitmasks: bit 0 = Monday ... bit 6 = Sunday. */
private const val REPEAT_NONE = 0
private const val REPEAT_WEEKDAYS = 0b001_1111
private const val REPEAT_WEEKEND = 0b110_0000
private const val REPEAT_EVERY_DAY = 0b111_1111
