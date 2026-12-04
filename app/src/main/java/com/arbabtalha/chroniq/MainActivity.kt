package com.arbabtalha.chroniq

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arbabtalha.chroniq.data.TaskRepository
import com.arbabtalha.chroniq.model.ScheduledTask
import com.arbabtalha.chroniq.model.TaskType
import com.arbabtalha.chroniq.scheduler.TaskScheduler
import com.arbabtalha.chroniq.ui.ChroniqTheme
import com.arbabtalha.chroniq.ui.ChroniqTokens
import com.arbabtalha.chroniq.ui.PermissionsDialog
import java.util.Calendar
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChroniqTheme {
                ChroniqHomeScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChroniqHomeScreen() {
    val context = LocalContext.current
    val repo = remember { TaskRepository(context) }
    var tasks by remember { mutableStateOf(repo.getAll()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<ScheduledTask?>(null) }
    var showPermissions by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ChroniqTokens.Background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ChroniqTokens.Background,
                    titleContentColor = ChroniqTokens.TextPrimary
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_chroniq_logo),
                            contentDescription = "Chroniq",
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "Chroniq",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showPermissions = true }) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_shield),
                            contentDescription = "Permissions",
                            colorFilter = ColorFilter.tint(ChroniqTokens.TextPrimary),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = ChroniqTokens.Accent,
                contentColor = ChroniqTokens.Background
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_plus),
                    contentDescription = "Add schedule",
                    colorFilter = ColorFilter.tint(ChroniqTokens.Background),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    ) { padding ->
        if (tasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_clock),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(ChroniqTokens.TextSecondary),
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "No scheduled tasks",
                        color = ChroniqTokens.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ChroniqTokens.Accent)
                    ) {
                        Text("New Schedule", color = ChroniqTokens.Background)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(tasks, key = { it.id }) { task ->
                    TaskCard(
                        task = task,
                        onClick = { editingTask = task },
                        onToggle = { enabled ->
                            val updated = task.copy(enabled = enabled)
                            repo.upsert(updated)
                            if (enabled) TaskScheduler.schedule(context, updated)
                            else TaskScheduler.cancel(context, updated.id)
                            tasks = repo.getAll()
                        },
                        onDelete = {
                            TaskScheduler.cancel(context, task.id)
                            repo.delete(task.id)
                            tasks = repo.getAll()
                        }
                    )
                }
            }
        }
    }

    if (showAddDialog || editingTask != null) {
        AddTaskDialog(
            existingTask = editingTask,
            onDismiss = {
                showAddDialog = false
                editingTask = null
            },
            onSave = { savedTask ->
                repo.upsert(savedTask)
                TaskScheduler.schedule(context, savedTask)
                tasks = repo.getAll()
                showAddDialog = false
                editingTask = null
            }
        )
    }

    if (showPermissions) {
        PermissionsDialog(onDismiss = { showPermissions = false })
    }
}

private fun formatTime12h(hour24: Int, minute: Int): String {
    val amPm = if (hour24 < 12) "AM" else "PM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%d:%02d %s", hour12, minute, amPm)
}

@Composable
private fun TaskCard(
    task: ScheduledTask,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val iconRes = when (task.type) {
        TaskType.FLASHLIGHT -> R.drawable.ic_flashlight
        TaskType.SMS -> R.drawable.ic_sms
        TaskType.CALL -> R.drawable.ic_call
        TaskType.WHATSAPP -> R.drawable.ic_whatsapp
        TaskType.NOTIFICATION -> R.drawable.ic_bell
    }

    val timeText = buildString {
        append(formatTime12h(task.startHour, task.startMinute))
        if (task.type == TaskType.FLASHLIGHT && task.endHour != null && task.endMinute != null) {
            append(" – ")
            append(formatTime12h(task.endHour, task.endMinute))
        }
    }

    val dateText = if (task.repeatDaily) {
        "Daily"
    } else {
        String.format(Locale.US, "%04d-%02d-%02d", task.year, task.month + 1, task.dayOfMonth)
    }

    Surface(
        color = ChroniqTokens.Surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ChroniqTokens.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(ChroniqTokens.AccentDark, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = iconRes),
                    contentDescription = task.type.label,
                    colorFilter = ColorFilter.tint(ChroniqTokens.Accent),
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title.ifBlank { task.type.label },
                    color = ChroniqTokens.TextPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$dateText  $timeText",
                    color = ChroniqTokens.TextSecondary,
                    fontSize = 13.sp
                )
                if (task.phoneNumber.isNotBlank()) {
                    val simLabel = when (task.simSlot) {
                        1 -> " • SIM 1"
                        2 -> " • SIM 2"
                        else -> ""
                    }
                    Text(
                        text = "${task.phoneNumber}$simLabel",
                        color = ChroniqTokens.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                if (task.lastRunStatus.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = task.lastRunStatus,
                        color = ChroniqTokens.Accent,
                        fontSize = 12.sp
                    )
                }
            }

            Switch(
                checked = task.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ChroniqTokens.Background,
                    checkedTrackColor = ChroniqTokens.Accent
                )
            )

            IconButton(onClick = onDelete) {
                Image(
                    painter = painterResource(id = R.drawable.ic_trash),
                    contentDescription = "Delete",
                    colorFilter = ColorFilter.tint(ChroniqTokens.TextSecondary),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AddTaskDialog(
    existingTask: ScheduledTask? = null,
    onDismiss: () -> Unit,
    onSave: (ScheduledTask) -> Unit
) {
    val context = LocalContext.current
    val now = remember { Calendar.getInstance() }

    var selectedType by remember { mutableStateOf(existingTask?.type ?: TaskType.FLASHLIGHT) }
    var title by remember { mutableStateOf(existingTask?.title ?: "") }
    var year by remember { mutableIntStateOf(existingTask?.year ?: now.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(existingTask?.month ?: now.get(Calendar.MONTH)) }
    var day by remember { mutableIntStateOf(existingTask?.dayOfMonth ?: now.get(Calendar.DAY_OF_MONTH)) }
    var startHour by remember { mutableIntStateOf(existingTask?.startHour ?: now.get(Calendar.HOUR_OF_DAY)) }
    var startMinute by remember { mutableIntStateOf(existingTask?.startMinute ?: ((now.get(Calendar.MINUTE) + 2) % 60)) }
    var endHour by remember { mutableIntStateOf(existingTask?.endHour ?: now.get(Calendar.HOUR_OF_DAY)) }
    var endMinute by remember { mutableIntStateOf(existingTask?.endMinute ?: ((now.get(Calendar.MINUTE) + 12) % 60)) }
    var repeatDaily by remember { mutableStateOf(existingTask?.repeatDaily ?: false) }
    var phoneNumber by remember { mutableStateOf(existingTask?.phoneNumber ?: "") }
    var message by remember { mutableStateOf(existingTask?.message ?: "") }
    var simSlot by remember { mutableIntStateOf(existingTask?.simSlot ?: 0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChroniqTokens.Surface,
        title = {
            Text(
                text = if (existingTask == null) "New Schedule" else "Edit Schedule",
                color = ChroniqTokens.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaskType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChroniqTokens.Accent,
                                selectedLabelColor = ChroniqTokens.Background
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            DatePickerDialog(context, { _, y, m, d ->
                                year = y; month = m; day = d
                            }, year, month, day).show()
                        },
                        enabled = !repeatDaily,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (repeatDaily) "Daily" else String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day),
                            fontSize = 12.sp
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(context, { _, h, m ->
                                startHour = h; startMinute = m
                            }, startHour, startMinute, false).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Start ${formatTime12h(startHour, startMinute)}",
                            fontSize = 12.sp
                        )
                    }
                }

                if (selectedType == TaskType.FLASHLIGHT) {
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(context, { _, h, m ->
                                endHour = h; endMinute = m
                            }, endHour, endMinute, false).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Off ${formatTime12h(endHour, endMinute)}",
                            fontSize = 12.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { repeatDaily = !repeatDaily },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Repeat daily", color = ChroniqTokens.TextPrimary, fontSize = 14.sp)
                    Switch(checked = repeatDaily, onCheckedChange = { repeatDaily = it })
                }

                if (selectedType == TaskType.SMS || selectedType == TaskType.CALL || selectedType == TaskType.WHATSAPP) {
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it },
                        label = { Text("Phone number (with country code)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (selectedType == TaskType.SMS || selectedType == TaskType.CALL) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Default", 1 to "SIM 1", 2 to "SIM 2").forEach { (slot, label) ->
                            FilterChip(
                                selected = simSlot == slot,
                                onClick = { simSlot = slot },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChroniqTokens.Accent,
                                    selectedLabelColor = ChroniqTokens.Background
                                )
                            )
                        }
                    }
                }

                if (selectedType == TaskType.SMS || selectedType == TaskType.WHATSAPP || selectedType == TaskType.NOTIFICATION) {
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Message") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val task = ScheduledTask(
                        id = existingTask?.id ?: java.util.UUID.randomUUID().toString(),
                        type = selectedType,
                        title = title.trim().ifBlank { selectedType.label },
                        year = year,
                        month = month,
                        dayOfMonth = day,
                        startHour = startHour,
                        startMinute = startMinute,
                        endHour = if (selectedType == TaskType.FLASHLIGHT) endHour else null,
                        endMinute = if (selectedType == TaskType.FLASHLIGHT) endMinute else null,
                        repeatDaily = repeatDaily,
                        phoneNumber = phoneNumber.trim(),
                        message = message.trim(),
                        simSlot = if (selectedType == TaskType.SMS || selectedType == TaskType.CALL) simSlot else 0,
                        enabled = existingTask?.enabled ?: true
                    )
                    onSave(task)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChroniqTokens.Accent)
            ) {
                Text(if (existingTask == null) "Schedule" else "Save", color = ChroniqTokens.Background)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ChroniqTokens.TextSecondary)
            }
        }
    )
}
