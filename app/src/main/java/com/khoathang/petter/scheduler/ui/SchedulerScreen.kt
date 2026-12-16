package com.khoathang.petter.scheduler.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.khoathang.petter.R
import com.khoathang.petter.scheduler.model.TaskItem
import com.khoathang.petter.scheduler.model.TimeBlock
import com.khoathang.petter.scheduler.notification.DailyReminderScheduler
import com.khoathang.petter.shared.AppEventBus
import com.khoathang.petter.shared.CheckInType
import com.khoathang.petter.shared.FakeEventSource
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchedulerScreen(
    viewModel: SchedulerViewModel,
    eventBus: AppEventBus,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    // Lưu công việc đang được chọn để sửa; null = đóng hộp thoại
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var showCheckInDialog by remember { mutableStateOf(false) }

    val permissionDeniedMsg = stringResource(R.string.notification_permission_denied)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            DailyReminderScheduler.triggerTestNotificationNow(context)
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(permissionDeniedMsg)
            }
        }
    }

    LaunchedEffect(eventBus) {
        FakeEventSource(eventBus).startFakePetListener(
            scope = this,
            onTaskReceived = { event ->
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        context.getString(
                            R.string.fake_pet_event_received,
                            event.taskId,
                            event.durationMinutes
                        )
                    )
                }
            },
            onCheckInReceived = { event ->
                val typeLabel = if (event.type == CheckInType.MORNING) {
                    context.getString(R.string.checkin_morning_label)
                } else {
                    context.getString(R.string.checkin_evening_label)
                }
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.fake_pet_checkin_received, typeLabel)
                    )
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.scheduler_title)) },
                actions = {
                    TextButton(onClick = { showCheckInDialog = true }) {
                        Text(stringResource(R.string.checkin_button))
                    }
                    TextButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    DailyReminderScheduler.triggerTestNotificationNow(context)
                                } else {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }
                            } else {
                                DailyReminderScheduler.triggerTestNotificationNow(context)
                            }
                        }
                    ) {
                        Text(stringResource(R.string.test_notification_button))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AddTaskForm(
                    onAddTask = { title, duration, priority ->
                        viewModel.addTask(title, duration, priority)
                    },
                    onValidationError = { errorMsg ->
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(errorMsg)
                        }
                    }
                )
            }

            item {
                Text(
                    text = stringResource(R.string.timeline_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            val blocks = uiState.scheduleResult.blocks
            if (blocks.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.timeline_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(blocks, key = { it.task.id }) { block ->
                    TimeBlockCard(
                        block = block,
                        onComplete = { viewModel.completeTask(block.task) },
                        onEdit = { editingTask = block.task },
                        onDelete = { viewModel.deleteTask(block.task.id) }
                    )
                }
            }

            val unscheduled = uiState.scheduleResult.unscheduledTasks
            if (unscheduled.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.unscheduled_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (uiState.scheduleResult.shouldShowSleepReminder) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.sleep_reminder_note),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                items(unscheduled, key = { "unscheduled_${it.id}" }) { task ->
                    UnscheduledTaskCard(
                        task = task,
                        onEdit = { editingTask = task },
                        onDelete = { viewModel.deleteTask(task.id) }
                    )
                }
            }

            val postponed = uiState.scheduleResult.postponedTasks
            if (postponed.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.postponed_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(postponed, key = { "postponed_${it.id}" }) { task ->
                    PostponedTaskCard(
                        task = task,
                        onMoveToToday = { viewModel.moveTaskToToday(task) },
                        onDelete = { viewModel.deleteTask(task.id) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    editingTask?.let { taskToEdit ->
        EditTaskDialog(
            task = taskToEdit,
            onDismiss = { editingTask = null },
            onSave = { updated ->
                viewModel.updateTask(updated)
                editingTask = null
            },
            onValidationError = { errorMsg ->
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(errorMsg)
                }
            }
        )
    }

    if (showCheckInDialog) {
        CheckInDialog(
            onDismiss = { showCheckInDialog = false },
            onSubmit = { type, moodText ->
                viewModel.submitDailyCheckIn(type, moodText)
                showCheckInDialog = false
            }
        )
    }
}

@Composable
private fun CheckInDialog(
    onDismiss: () -> Unit,
    onSubmit: (CheckInType, String) -> Unit
) {
    var selectedType by remember { mutableStateOf(CheckInType.MORNING) }
    var moodText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.checkin_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedType == CheckInType.MORNING,
                        onClick = { selectedType = CheckInType.MORNING },
                        label = { Text(stringResource(R.string.checkin_morning_label)) }
                    )
                    FilterChip(
                        selected = selectedType == CheckInType.EVENING,
                        onClick = { selectedType = CheckInType.EVENING },
                        label = { Text(stringResource(R.string.checkin_evening_label)) }
                    )
                }
                OutlinedTextField(
                    value = moodText,
                    onValueChange = { moodText = it },
                    label = { Text(stringResource(R.string.checkin_mood_label)) },
                    placeholder = { Text(stringResource(R.string.checkin_mood_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(selectedType, moodText) }) {
                Text(stringResource(R.string.checkin_submit_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_button))
            }
        }
    )
}

@Composable
private fun AddTaskForm(
    onAddTask: (String, Int, Int) -> Unit,
    onValidationError: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var durationText by remember { mutableStateOf("30") }
    var selectedPriority by remember { mutableIntStateOf(2) }

    val emptyTitleMsg = stringResource(R.string.validation_empty_title)
    val invalidDurationMsg = stringResource(R.string.validation_invalid_duration)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.task_title_label)) },
                placeholder = { Text(stringResource(R.string.task_title_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = durationText,
                onValueChange = { durationText = it.filter { ch -> ch.isDigit() } },
                label = { Text(stringResource(R.string.task_duration_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = stringResource(R.string.task_priority_label),
                style = MaterialTheme.typography.labelMedium
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                for (priority in 1..5) {
                    FilterChip(
                        selected = selectedPriority == priority,
                        onClick = { selectedPriority = priority },
                        label = { Text("$priority") }
                    )
                }
            }

            Button(
                onClick = {
                    val parsedDuration = durationText.toIntOrNull() ?: 0
                    when {
                        title.isBlank() -> onValidationError(emptyTitleMsg)
                        parsedDuration <= 0 -> onValidationError(invalidDurationMsg)
                        else -> {
                            onAddTask(title, parsedDuration, selectedPriority)
                            title = ""
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.add_task_button))
            }
        }
    }
}

@Composable
private fun TimeBlockCard(
    block: TimeBlock,
    onComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val timeRange = "${block.startTime.format(TIME_FORMATTER)} - ${block.endTime.format(TIME_FORMATTER)}"

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = timeRange,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                if (block.task.pinnedStartTime != null) {
                    Text(
                        text = stringResource(R.string.task_pinned_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            Text(
                text = block.task.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(
                    R.string.task_meta_format,
                    block.task.priority,
                    block.task.durationMinutes
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onComplete) {
                    Text(stringResource(R.string.complete_task_button))
                }
                TextButton(onClick = onEdit) {
                    Text(stringResource(R.string.edit_task_button))
                }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.delete_task_button))
                }
            }
        }
    }
}

@Composable
private fun UnscheduledTaskCard(
    task: TaskItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(
                        R.string.task_meta_format,
                        task.priority,
                        task.durationMinutes
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row {
                TextButton(onClick = onEdit) {
                    Text(stringResource(R.string.edit_task_button))
                }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.delete_task_button))
                }
            }
        }
    }
}

@Composable
private fun PostponedTaskCard(
    task: TaskItem,
    onMoveToToday: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(
                        R.string.task_meta_format,
                        task.priority,
                        task.durationMinutes
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row {
                TextButton(onClick = onMoveToToday) {
                    Text(stringResource(R.string.move_to_today_button))
                }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.delete_task_button))
                }
            }
        }
    }
}

@Composable
private fun EditTaskDialog(
    task: TaskItem,
    onDismiss: () -> Unit,
    onSave: (TaskItem) -> Unit,
    onValidationError: (String) -> Unit
) {
    var title by remember(task) { mutableStateOf(task.title) }
    var durationText by remember(task) { mutableStateOf(task.durationMinutes.toString()) }
    var selectedPriority by remember(task) { mutableIntStateOf(task.priority) }
    var isPinned by remember(task) { mutableStateOf(task.pinnedStartTime != null) }
    var pinHourText by remember(task) {
        mutableStateOf((task.pinnedStartTime?.hour ?: 15).toString())
    }
    var pinMinuteText by remember(task) {
        mutableStateOf((task.pinnedStartTime?.minute ?: 0).toString())
    }
    var isForTomorrow by remember(task) { mutableStateOf(task.isForTomorrow) }

    val emptyTitleMsg = stringResource(R.string.validation_empty_title)
    val invalidDurationMsg = stringResource(R.string.validation_invalid_duration)
    val invalidPinnedTimeMsg = stringResource(R.string.validation_invalid_pinned_time)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.task_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(stringResource(R.string.task_duration_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    for (priority in 1..5) {
                        FilterChip(
                            selected = selectedPriority == priority,
                            onClick = { selectedPriority = priority },
                            label = { Text("$priority") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.pin_time_switch_label))
                    Switch(
                        checked = isPinned,
                        onCheckedChange = { isPinned = it }
                    )
                }

                if (isPinned) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = pinHourText,
                            onValueChange = { pinHourText = it.filter { ch -> ch.isDigit() } },
                            label = { Text(stringResource(R.string.pin_hour_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pinMinuteText,
                            onValueChange = { pinMinuteText = it.filter { ch -> ch.isDigit() } },
                            label = { Text(stringResource(R.string.pin_minute_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.postpone_tomorrow_switch_label))
                    Switch(
                        checked = isForTomorrow,
                        onCheckedChange = { isForTomorrow = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedDuration = durationText.toIntOrNull() ?: 0
                    if (title.isBlank()) {
                        onValidationError(emptyTitleMsg)
                        return@Button
                    }
                    if (parsedDuration <= 0) {
                        onValidationError(invalidDurationMsg)
                        return@Button
                    }

                    val pinnedTime = if (isPinned) {
                        val h = pinHourText.toIntOrNull() ?: -1
                        val m = pinMinuteText.toIntOrNull() ?: -1
                        if (h !in 8..21 || m !in 0..59) {
                            onValidationError(invalidPinnedTimeMsg)
                            return@Button
                        }
                        LocalTime.of(h, m)
                    } else {
                        null
                    }

                    onSave(
                        task.copy(
                            title = title.trim(),
                            durationMinutes = parsedDuration,
                            priority = selectedPriority,
                            pinnedStartTime = pinnedTime,
                            isForTomorrow = isForTomorrow
                        )
                    )
                }
            ) {
                Text(stringResource(R.string.save_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_button))
            }
        }
    )
}
