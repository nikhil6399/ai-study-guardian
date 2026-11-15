package com.studyguardian.ai.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.studyguardian.ai.domain.TimerPresetMode
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.SectionHeader
import com.studyguardian.ai.utils.TimeUtils
import com.studyguardian.ai.viewmodel.FocusViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTimerScreen(viewModel: FocusViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val timer = state.timer
    var showLogWorkDialog by remember { mutableStateOf(false) }
    var showCustomSlider by remember { mutableStateOf(false) }
    var customMinutes by remember(timer.customMinutes) { mutableIntStateOf(timer.customMinutes) }

    val progress = if (timer.totalSeconds > 0) {
        timer.remainingSeconds.toFloat() / timer.totalSeconds.toFloat()
    } else 1f

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Focus Timer & Study Logger",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Timer persists in the background. Note: a running timer tracks duration and does not prove active studying without your honest check-ins.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            state.completionBanner?.let { msg ->
                item {
                    GuardianCard(glowAccent = CyberMint) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(msg, style = MaterialTheme.typography.bodyMedium, color = CyberMint, modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.dismissBanner() }) { Text("OK") }
                        }
                    }
                }
            }

            // Preset chips
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimerPresetMode.entries.forEach { preset ->
                        FilterChip(
                            selected = timer.mode == preset,
                            onClick = {
                                if (preset == TimerPresetMode.CUSTOM) {
                                    showCustomSlider = true
                                } else {
                                    showCustomSlider = false
                                }
                                viewModel.selectPreset(preset, customMinutes)
                            },
                            label = { Text(preset.displayName) },
                            modifier = Modifier.testTag("timer_preset_${preset.name.lowercase()}")
                        )
                    }
                }
                if (showCustomSlider || timer.mode == TimerPresetMode.CUSTOM) {
                    Spacer(modifier = Modifier.height(8.dp))
                    GuardianCard {
                        Text("Custom Duration: $customMinutes min", style = MaterialTheme.typography.titleMedium)
                        Slider(
                            value = customMinutes.toFloat(),
                            onValueChange = { customMinutes = it.toInt() },
                            onValueChangeFinished = {
                                viewModel.selectPreset(TimerPresetMode.CUSTOM, customMinutes)
                            },
                            valueRange = 5f..180f
                        )
                    }
                }
            }

            // Subject selector
            item {
                val subjectNames = state.subjects.map { it.name }.ifEmpty {
                    listOf("Physics", "Chemistry", "Mathematics", "Biology")
                }
                Text("Studying Subject", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    subjectNames.forEach { sub ->
                        FilterChip(
                            selected = timer.selectedSubject == sub,
                            onClick = { viewModel.selectSubject(sub) },
                            label = { Text(sub) }
                        )
                    }
                }
            }

            // Main Timer Ring Card
            item {
                GuardianCard(glowAccent = if (timer.isRunning) CyberMint else ElectricCyan) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        GlowingStatusPill(
                            text = if (timer.isRunning) "SESSION RUNNING" else "READY",
                            color = if (timer.isRunning) CyberMint else ElectricCyan
                        )

                        Box(
                            modifier = Modifier.size(210.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                                val stroke = 14.dp.toPx()
                                drawArc(
                                    color = track,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    brush = Brush.sweepGradient(listOf(ElectricBlue, ElectricCyan, CyberMint, ElectricBlue)),
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = TimeUtils.formatSecondsTimer(timer.remainingSeconds),
                                    style = MaterialTheme.typography.displayLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = timer.selectedSubject,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricCyan
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (timer.isRunning) viewModel.pause() else viewModel.startOrResume()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("timer_start_pause_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (timer.isRunning) ElectricBlue else ElectricCyan,
                                    contentColor = if (timer.isRunning) MaterialTheme.colorScheme.onPrimaryContainer else NavyVoid
                                )
                            ) {
                                Icon(
                                    imageVector = if (timer.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = if (timer.isRunning) "Pause" else if (timer.remainingSeconds < timer.totalSeconds) "Resume" else "Start",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = { viewModel.reset() },
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("timer_reset_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Reset Timer")
                            }
                        }

                        OutlinedButton(
                            onClick = { showLogWorkDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("log_completed_work_button")
                        ) {
                            Icon(Icons.Filled.AddTask, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Record Completed Questions, Chapters & Mock Tests")
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Session History")
            }

            if (state.recentLogs.isEmpty()) {
                item {
                    GuardianCard {
                        Text(
                            text = "No study sessions recorded yet. Complete a timer or record your solved questions above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(state.recentLogs, key = { it.id }) { log ->
                    GuardianCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${log.subjectName} • ${log.sessionType}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                val details = buildList {
                                    add("${log.durationMinutes}m")
                                    if (log.questionsSolved > 0) add("${log.questionsSolved} Qs")
                                    if (log.chaptersCompleted > 0) add("${log.chaptersCompleted} Ch")
                                    if (log.mockTestScore.isNotBlank()) add("Mock: ${log.mockTestScore}")
                                }.joinToString(" • ")
                                Text(
                                    text = details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricCyan
                                )
                                if (log.notes.isNotBlank()) {
                                    Text(
                                        text = log.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = TimeUtils.formatTimestampTime(log.timestampMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLogWorkDialog) {
        LogStudyWorkDialog(
            initialSubject = timer.selectedSubject,
            subjects = state.subjects.map { it.name }.ifEmpty { listOf("Physics", "Chemistry", "Mathematics", "Biology") },
            onDismiss = { showLogWorkDialog = false },
            onSave = { sub, mins, qs, chaps, mock, notes ->
                viewModel.logCompletedStudyWork(sub, mins, qs, chaps, mock, notes)
                showLogWorkDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogStudyWorkDialog(
    initialSubject: String,
    subjects: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, Int, Int, Int, String, String) -> Unit
) {
    var subject by remember { mutableStateOf(initialSubject) }
    var minutes by remember { mutableStateOf("45") }
    var questions by remember { mutableStateOf("20") }
    var chapters by remember { mutableStateOf("0") }
    var mockScore by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Study Output") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    subjects.forEach { s ->
                        FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit) },
                    label = { Text("Minutes Studied") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = questions,
                        onValueChange = { questions = it.filter(Char::isDigit) },
                        label = { Text("Questions") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = chapters,
                        onValueChange = { chapters = it.filter(Char::isDigit) },
                        label = { Text("Chapters") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = mockScore,
                    onValueChange = { mockScore = it },
                    label = { Text("Mock Test Score (optional)") },
                    placeholder = { Text("e.g. 210/300") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Topics Covered") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    subject,
                    minutes.toIntOrNull() ?: 30,
                    questions.toIntOrNull() ?: 0,
                    chapters.toIntOrNull() ?: 0,
                    mockScore.trim(),
                    notes.trim()
                )
            }) {
                Text("Save Record")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
