package com.studyguardian.ai.ui.screens

import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.VioletAI
import com.studyguardian.ai.alarm.StudyAlarmScheduler
import com.studyguardian.ai.data.StudyAlarmEntity
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.GuardianSubScreenTopBar
import com.studyguardian.ai.viewmodel.AlarmViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyAlarmsScreen(
    viewModel: AlarmViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    var showEditor by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<StudyAlarmEntity?>(null) }
    val canExact = StudyAlarmScheduler.canScheduleExactAlarms(context)

    Scaffold(
        topBar = {
            GuardianSubScreenTopBar(
                title = stringResource(R.string.alarms_title),
                subtitle = stringResource(R.string.alarms_subtitle),
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingAlarm = null
                    showEditor = true
                },
                containerColor = ElectricCyan,
                contentColor = NavyVoid,
                modifier = Modifier.testTag("add_alarm_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Study Alarm")
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!canExact) {
                    item {
                        GuardianCard(glowAccent = AmberPulse) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberPulse)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Exact Alarms Permission Recommended", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "To ensure alarms ring at exact scheduled minutes without battery optimization delays, grant exact alarm permission.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            val pkgUri = Uri.fromParts("package", context.packageName, null)
                                            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkgUri)
                                            } else {
                                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
                                            }
                                            context.startActivity(intent)
                                        }
                                    }
                                ) {
                                    Text("Grant")
                                }
                            }
                        }
                    }
                }

                if (alarms.isEmpty()) {
                    item {
                        GuardianCard {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Alarm, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(48.dp))
                                Text("No Study Alarms Set", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Tap the + button below to create your first exact study alarm or wake-up reminder.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(alarms, key = { it.id }) { alarm ->
                        val nextMillis = StudyAlarmScheduler.computeNextTriggerMillis(alarm)
                        val countdown = StudyAlarmScheduler.formatCountdownUntil(nextMillis)
                        val repeatStr = StudyAlarmScheduler.formatRepeatDays(alarm.repeatDaysMask)
                        val timeFormatted = StudyAlarmScheduler.formatTime12Hour(alarm.hour, alarm.minute)

                        GuardianCard(glowAccent = if (alarm.isEnabled) CyberMint else MaterialTheme.colorScheme.outline) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = timeFormatted,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = if (alarm.isEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Bold
                                        )
                                        GlowingStatusPill(
                                            text = repeatStr,
                                            color = if (alarm.repeatDaysMask != 0) VioletAI else CyberMint
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${alarm.title} • ${alarm.subjectName}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (alarm.isEnabled) "Rings in $countdown" else "Alarm disabled",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (alarm.isEnabled) CyberMint else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        editingAlarm = alarm
                                        showEditor = true
                                    }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit Alarm", tint = ElectricCyan)
                                    }
                                    IconButton(onClick = {
                                        viewModel.deleteAlarm(alarm.id)
                                    }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete Alarm", tint = AlertCoral)
                                    }
                                    Switch(
                                        checked = alarm.isEnabled,
                                        onCheckedChange = { enabled ->
                                            viewModel.setAlarmEnabled(alarm.id, enabled)
                                        },
                                        modifier = Modifier.testTag("alarm_switch_${alarm.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        AlarmEditorDialog(
            alarmToEdit = editingAlarm,
            onDismiss = { showEditor = false },
            onSave = { newAlarm ->
                viewModel.upsertAlarm(newAlarm)
                showEditor = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlarmEditorDialog(
    alarmToEdit: StudyAlarmEntity?,
    onDismiss: () -> Unit,
    onSave: (StudyAlarmEntity) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(alarmToEdit?.title ?: "Study Session") }
    var subjectName by remember { mutableStateOf(alarmToEdit?.subjectName ?: "Physics") }
    var hour by remember { mutableIntStateOf(alarmToEdit?.hour ?: 6) }
    var minute by remember { mutableIntStateOf(alarmToEdit?.minute ?: 0) }
    var snoozeMins by remember { mutableIntStateOf(alarmToEdit?.snoozeMinutes ?: 5) }
    var vibrate by remember { mutableStateOf(alarmToEdit?.vibrate ?: true) }
    var soundEnabled by remember { mutableStateOf(alarmToEdit?.soundEnabled ?: true) }

    // Repeat days mask bits: 0=Mon, 1=Tue, 2=Wed, 3=Thu, 4=Fri, 5=Sat, 6=Sun
    var mask by remember { mutableIntStateOf(alarmToEdit?.repeatDaysMask ?: 0b0011111) } // Default Mon-Fri

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (alarmToEdit == null) "Create Study Alarm" else "Edit Study Alarm") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Alarm Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = subjectName,
                    onValueChange = { subjectName = it },
                    label = { Text("Subject Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, h, m ->
                                hour = h
                                minute = m
                            },
                            hour,
                            minute,
                            false
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Alarm, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Time: ${StudyAlarmScheduler.formatTime12Hour(hour, minute)}")
                }

                Text("Repeat Days", style = MaterialTheme.typography.labelLarge)
                val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayLabels.indices.forEach { idx ->
                        val bit = 1 shl idx
                        val selected = (mask and bit) != 0
                        FilterChip(
                            selected = selected,
                            onClick = {
                                mask = if (selected) mask and bit.inv() else mask or bit
                            },
                            label = { Text(dayLabels[idx]) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { mask = 0 },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Once")
                    }
                    OutlinedButton(
                        onClick = { mask = 0b0011111 },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Mon–Fri")
                    }
                    OutlinedButton(
                        onClick = { mask = 0b1111111 },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Everyday")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sound Enabled", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = soundEnabled, onCheckedChange = { soundEnabled = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Vibration", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = vibrate, onCheckedChange = { vibrate = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val entity = StudyAlarmEntity(
                        id = alarmToEdit?.id ?: 0L,
                        title = title.ifBlank { "Study Session" },
                        subjectName = subjectName.ifBlank { "Physics" },
                        hour = hour,
                        minute = minute,
                        repeatDaysMask = mask,
                        isEnabled = true,
                        vibrate = vibrate,
                        soundEnabled = soundEnabled,
                        snoozeMinutes = snoozeMins
                    )
                    onSave(entity)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
            ) {
                Text("Save Alarm", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
