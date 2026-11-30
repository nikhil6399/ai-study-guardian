package com.studyguardian.ai.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.VioletAI
import com.studyguardian.ai.data.ScheduleSessionEntity
import com.studyguardian.ai.domain.ExamTargetType
import com.studyguardian.ai.domain.GeneratedScheduleProposal
import com.studyguardian.ai.domain.PreferredStudyTime
import com.studyguardian.ai.domain.ProposedScheduleSession
import com.studyguardian.ai.domain.ScheduleMode
import com.studyguardian.ai.domain.UiState
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.GuardianSubScreenTopBar
import com.studyguardian.ai.ui.components.SectionHeader
import com.studyguardian.ai.utils.TimeUtils
import com.studyguardian.ai.viewmodel.ScheduleViewModel
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun ScheduleManagerScreen(
    viewModel: ScheduleViewModel,
    onOpenAiGenerator: () -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showEditor by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<ScheduleSessionEntity?>(null) }
    var showDuplicateDialog by remember { mutableStateOf(false) }
    var weeklyView by remember { mutableStateOf(false) }

    val daySessions = state.sessions.filter {
        it.dayOfWeek == state.selectedDayOfWeek && it.scheduleType == state.selectedScheduleType
    }.sortedBy { it.startMinuteOfDay }
    val dayEnabled = daySessions.isEmpty() || daySessions.any { it.isEnabled }

    Scaffold(
        topBar = {
            GuardianSubScreenTopBar(
                title = "Schedule Manager",
                subtitle = "Full student control • Midnight-crossing supported",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingSession = null
                    showEditor = true
                },
                containerColor = ElectricCyan,
                contentColor = NavyVoid,
                modifier = Modifier.testTag("add_schedule_session_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Study Session")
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
                // Active Schedule & Pause Controls
                item {
                    GuardianCard(glowAccent = if (state.settings.schedulePaused) AmberPulse else CyberMint) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.settings.schedulePaused) "Schedule Paused" else "Schedule Active (${state.settings.activeScheduleMode.displayName})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                val nextTxt = state.runtimeStatus.nextStudySession?.let {
                                    "Next: ${it.subjectName} at ${TimeUtils.formatMinuteOfDay(it.startMinuteOfDay)}"
                                } ?: "Add study blocks below or generate with AI"
                                Text(nextTxt, style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                            }
                            Switch(
                                checked = !state.settings.schedulePaused,
                                onCheckedChange = { active -> viewModel.setSchedulePaused(!active) },
                                modifier = Modifier.testTag("schedule_pause_switch")
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenAiGenerator,
                                modifier = Modifier.weight(1f).testTag("open_ai_schedule_generator"),
                                colors = ButtonDefaults.buttonColors(containerColor = VioletAI)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("AI Auto Schedule")
                            }
                            OutlinedButton(
                                onClick = { weeklyView = !weeklyView },
                                modifier = Modifier.testTag("toggle_weekly_calendar")
                            ) {
                                Text(if (weeklyView) "Daily View" else "Weekly View")
                            }
                        }
                    }
                }

                // Active Schedule Mode Switcher (Regular / Weekday+Weekend / Exam)
                item {
                    Text("Active Schedule Profile", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ScheduleMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.settings.activeScheduleMode == mode,
                                onClick = { viewModel.setActiveScheduleMode(mode) },
                                label = { Text(mode.displayName) }
                            )
                        }
                    }
                }

                // Editing Bucket Selector
                item {
                    val types = listOf("REGULAR" to "Regular", "WEEKEND" to "Weekend", "EXAM" to "Exam", "TEMPORARY" to "Temp Override")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        types.forEach { (key, label) ->
                            FilterChip(
                                selected = state.selectedScheduleType == key,
                                onClick = { viewModel.selectScheduleType(key) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                // Overlap Warning
                state.overlapWarning?.let { warn ->
                    item {
                        GuardianCard(glowAccent = AlertCoral) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(warn, style = MaterialTheme.typography.bodySmall, color = AlertCoral, modifier = Modifier.weight(1f))
                                TextButton(onClick = { viewModel.clearWarning() }) { Text("Dismiss") }
                            }
                        }
                    }
                }

                if (weeklyView) {
                    item { SectionHeader("Weekly Calendar Overview") }
                    itemsIndexed((1..7).toList()) { _, day ->
                        val slots = state.sessions.filter { it.dayOfWeek == day && it.scheduleType == state.selectedScheduleType }
                            .sortedBy { it.startMinuteOfDay }
                        GuardianCard(onClick = {
                            viewModel.selectDay(day)
                            weeklyView = false
                        }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(TimeUtils.dayNameFull(day), style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                                Text("${slots.size} slot(s)", style = MaterialTheme.typography.labelSmall)
                            }
                            if (slots.isEmpty()) {
                                Text("No sessions set", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                slots.forEach { s ->
                                    Text(
                                        text = "${TimeUtils.formatMinuteOfDay(s.startMinuteOfDay)} - ${TimeUtils.formatMinuteOfDay(s.endMinuteOfDay)} • ${s.subjectName}" + if (s.isBreak) " (Break)" else "",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Monday - Sunday Selector
                    item {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (1..7).forEach { day ->
                                FilterChip(
                                    selected = state.selectedDayOfWeek == day,
                                    onClick = { viewModel.selectDay(day) },
                                    label = { Text(TimeUtils.dayNameShort(day)) },
                                    modifier = Modifier.testTag("day_chip_$day")
                                )
                            }
                        }
                    }

                    // Day Controls: Enable/Disable Day + Duplicate
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${TimeUtils.dayNameFull(state.selectedDayOfWeek)} (${state.selectedScheduleType})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showDuplicateDialog = true },
                                    enabled = daySessions.isNotEmpty()
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate Day Schedule", tint = ElectricCyan)
                                }
                                Switch(
                                    checked = dayEnabled,
                                    onCheckedChange = { viewModel.toggleDayEnabled(state.selectedDayOfWeek, it) }
                                )
                            }
                        }
                    }

                    if (daySessions.isEmpty()) {
                        item {
                            GuardianCard {
                                Text(
                                    "No study sessions or breaks on ${TimeUtils.dayNameFull(state.selectedDayOfWeek)}. Tap + to add a session or break.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        itemsIndexed(daySessions, key = { _, item -> item.id }) { _, session ->
                            val mins = TimeUtils.sessionDurationMinutes(session.startMinuteOfDay, session.endMinuteOfDay)
                            val crossesMidnight = session.endMinuteOfDay < session.startMinuteOfDay
                            GuardianCard(glowAccent = if (session.isBreak) AmberPulse else ElectricCyan) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(session.subjectName, style = MaterialTheme.typography.titleMedium)
                                            if (session.isBreak) {
                                                GlowingStatusPill("BREAK", AmberPulse)
                                            }
                                            if (crossesMidnight) {
                                                GlowingStatusPill("+1 DAY", VioletAI)
                                            }
                                        }
                                        Text(
                                            "${TimeUtils.formatMinuteOfDay(session.startMinuteOfDay)} – ${TimeUtils.formatMinuteOfDay(session.endMinuteOfDay)} (${TimeUtils.formatDurationMinutes(mins)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ElectricCyan
                                        )
                                        if (session.notes.isNotBlank()) {
                                            Text(session.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            editingSession = session
                                            showEditor = true
                                        }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit Session")
                                        }
                                        IconButton(onClick = { viewModel.deleteSession(session.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete Session", tint = AlertCoral)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Missed Session Reports
                if (state.missedSessions.isNotEmpty()) {
                    item { SectionHeader("Missed Session Reports") }
                    itemsIndexed(state.missedSessions, key = { _, m -> m.id }) { _, missed ->
                        GuardianCard(glowAccent = AlertCoral) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${missed.subjectName} • ${TimeUtils.formatEpochDayShort(missed.dateEpochDay)}", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${TimeUtils.formatMinuteOfDay(missed.scheduledStartMinute)} - ${TimeUtils.formatMinuteOfDay(missed.scheduledEndMinute)}: ${missed.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { viewModel.acknowledgeMissedSession(missed.id) }) {
                                    Text("Acknowledge")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        val availableSubjects = state.subjects.filter { it.isSelected }.map { it.name }
            .ifEmpty { listOf("Physics", "Chemistry", "Mathematics", "Biology") }
        SessionEditorDialog(
            initial = editingSession,
            dayOfWeek = state.selectedDayOfWeek,
            scheduleType = state.selectedScheduleType,
            subjects = availableSubjects,
            onDismiss = { showEditor = false },
            onSave = { session ->
                viewModel.saveSession(session)
                showEditor = false
            }
        )
    }

    if (showDuplicateDialog) {
        var targetDay by remember { mutableIntStateOf((state.selectedDayOfWeek % 7) + 1) }
        AlertDialog(
            onDismissRequest = { showDuplicateDialog = false },
            title = { Text("Duplicate ${TimeUtils.dayNameFull(state.selectedDayOfWeek)} Schedule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Copy all slots to:")
                    (1..7).filter { it != state.selectedDayOfWeek }.forEach { d ->
                        FilterChip(
                            selected = targetDay == d,
                            onClick = { targetDay = d },
                            label = { Text(TimeUtils.dayNameFull(d)) }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.duplicateDay(state.selectedDayOfWeek, targetDay, state.selectedScheduleType)
                    showDuplicateDialog = false
                }) { Text("Copy") }
            },
            dismissButton = { TextButton(onClick = { showDuplicateDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionEditorDialog(
    initial: ScheduleSessionEntity?,
    dayOfWeek: Int,
    scheduleType: String,
    subjects: List<String>,
    onDismiss: () -> Unit,
    onSave: (ScheduleSessionEntity) -> Unit
) {
    val context = LocalContext.current
    var isBreak by remember { mutableStateOf(initial?.isBreak ?: false) }
    var subject by remember { mutableStateOf(initial?.subjectName ?: subjects.first()) }
    var startMin by remember { mutableIntStateOf(initial?.startMinuteOfDay ?: 9 * 60) }
    var endMin by remember { mutableIntStateOf(initial?.endMinuteOfDay ?: 10 * 60 + 30) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var tempEpoch by remember { mutableLongStateOf(initial?.temporaryDateEpochDay ?: TimeUtils.currentEpochDay()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Schedule Slot" else "Edit Schedule Slot") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isBreak, onCheckedChange = {
                        isBreak = it
                        if (it) subject = "Recharge Break" else if (subject == "Recharge Break") subject = subjects.first()
                    })
                    Text("This is a Break period")
                }
                if (!isBreak) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        subjects.forEach { s ->
                            FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Break Name") },
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(context, { _, h, m -> startMin = h * 60 + m }, startMin / 60, startMin % 60, false).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Start: ${TimeUtils.formatMinuteOfDay(startMin)}")
                    }
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(context, { _, h, m -> endMin = h * 60 + m }, endMin / 60, endMin % 60, false).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("End: ${TimeUtils.formatMinuteOfDay(endMin)}")
                    }
                }
                if (endMin < startMin) {
                    Text(
                        "Crosses midnight (${TimeUtils.formatDurationMinutes(TimeUtils.sessionDurationMinutes(startMin, endMin))})",
                        style = MaterialTheme.typography.bodySmall,
                        color = VioletAI
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Topic Goal") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        ScheduleSessionEntity(
                            id = initial?.id ?: 0L,
                            dayOfWeek = initial?.dayOfWeek ?: dayOfWeek,
                            startMinuteOfDay = startMin,
                            endMinuteOfDay = endMin,
                            subjectName = subject.ifBlank { "Study" },
                            isBreak = isBreak,
                            isEnabled = true,
                            scheduleType = initial?.scheduleType ?: scheduleType,
                            temporaryDateEpochDay = if ((initial?.scheduleType ?: scheduleType) == "TEMPORARY") tempEpoch else null,
                            notes = notes.trim(),
                            createdByAi = initial?.createdByAi ?: false
                        )
                    )
                },
                modifier = Modifier.testTag("save_session_dialog_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiScheduleGeneratorScreen(
    viewModel: ScheduleViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val proposalState by viewModel.aiProposalState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val profile = state.profile
    var examTarget by remember(profile) {
        mutableStateOf(
            runCatching { ExamTargetType.valueOf(profile?.examTarget ?: "") }.getOrNull()?.displayName ?: "JEE Main"
        )
    }
    var examDateEpoch by remember(profile) {
        mutableLongStateOf(profile?.targetExamDateEpochDay?.takeIf { it > 0L } ?: LocalDate.now().plusMonths(4).toEpochDay())
    }
    val allSubs = state.subjects.map { it.name }.ifEmpty { listOf("Physics", "Chemistry", "Mathematics", "Biology") }
    val selectedSubs = remember(state.subjects) {
        mutableStateListOf<String>().apply {
            addAll(state.subjects.filter { it.isSelected }.map { it.name }.ifEmpty { listOf("Physics", "Chemistry", "Mathematics") })
        }
    }
    val weakSubs = remember(state.subjects) {
        mutableStateListOf<String>().apply {
            addAll(state.subjects.filter { it.isSelected && it.isWeak }.map { it.name })
        }
    }
    var dailyHours by remember(profile) { mutableFloatStateOf(profile?.dailyAvailableHours ?: 6f) }
    var preferredTime by remember(profile) {
        mutableStateOf(
            runCatching { PreferredStudyTime.valueOf(profile?.preferredStudyTime ?: "") }.getOrDefault(PreferredStudyTime.MORNING)
        )
    }
    var breakCount by remember { mutableIntStateOf(2) }
    var studyBlockMins by remember { mutableIntStateOf(60) }
    var restBlockMins by remember { mutableIntStateOf(15) }
    var replaceExisting by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            GuardianSubScreenTopBar(
                title = "AI Auto Schedule",
                subtitle = "Review & approve before activation • Never overwrites automatically",
                onBack = onBack
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 820.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (val prop = proposalState) {
                    is UiState.Success<GeneratedScheduleProposal> -> {
                        val proposal = prop.data
                        item {
                            GuardianCard(glowAccent = if (proposal.isFromFallback) AmberPulse else CyberMint) {
                                Text(
                                    text = if (proposal.isFromFallback) "Offline Smart Draft (${proposal.fallbackReason})" else "Gemini AI Timetable Draft",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (proposal.isFromFallback) AmberPulse else CyberMint
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(proposal.summary, style = MaterialTheme.typography.bodyMedium)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = replaceExisting, onCheckedChange = { replaceExisting = it })
                                    Text("Replace existing Regular schedule (unchecked = merge)")
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { viewModel.approveProposal(replaceExisting, onBack) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid),
                                        modifier = Modifier.weight(1f).testTag("approve_ai_schedule_button")
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null)
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("Approve & Activate", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.rejectProposal() },
                                        modifier = Modifier.testTag("reject_ai_schedule_button")
                                    ) {
                                        Text("Reject")
                                    }
                                }
                            }
                        }

                        itemsIndexed(proposal.sessions) { idx, item ->
                            GuardianCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${TimeUtils.dayNameShort(item.dayOfWeek)} • ${item.subjectName}" + if (item.isBreak) " (Break)" else "",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            "${TimeUtils.formatMinuteOfDay(item.startMinuteOfDay)} - ${TimeUtils.formatMinuteOfDay(item.endMinuteOfDay)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ElectricCyan
                                        )
                                        if (item.notes.isNotBlank()) {
                                            Text(item.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            val nextStart = (item.startMinuteOfDay + 30) % 1440
                                            val nextEnd = (item.endMinuteOfDay + 30) % 1440
                                            viewModel.updateProposalSession(idx, item.copy(startMinuteOfDay = nextStart, endMinuteOfDay = nextEnd))
                                        }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Shift +30m")
                                        }
                                        IconButton(onClick = { viewModel.removeProposalSession(idx) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Remove Slot", tint = AlertCoral)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        item {
                            GuardianCard(glowAccent = ElectricCyan) {
                                Text("Tell Gemini About Your Study Routine", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                                Spacer(modifier = Modifier.height(10.dp))

                                Text("1. What is your examination target?", style = MaterialTheme.typography.labelLarge)
                                OutlinedTextField(
                                    value = examTarget,
                                    onValueChange = { examTarget = it },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(10.dp))
                                Text("2. What is your examination date?", style = MaterialTheme.typography.labelLarge)
                                OutlinedButton(
                                    onClick = {
                                        val d = LocalDate.ofEpochDay(examDateEpoch)
                                        DatePickerDialog(context, { _, y, m, day ->
                                            examDateEpoch = LocalDate.of(y, m + 1, day).toEpochDay()
                                        }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(TimeUtils.formatEpochDay(examDateEpoch))
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text("3. Which subjects are selected?", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    allSubs.forEach { s ->
                                        val sel = s in selectedSubs
                                        FilterChip(
                                            selected = sel,
                                            onClick = {
                                                if (sel && selectedSubs.size > 1) {
                                                    selectedSubs.remove(s)
                                                    weakSubs.remove(s)
                                                } else if (!sel) selectedSubs.add(s)
                                            },
                                            label = { Text(s) }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text("4. Which subjects are weak?", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    selectedSubs.forEach { s ->
                                        val w = s in weakSubs
                                        FilterChip(
                                            selected = w,
                                            onClick = { if (w) weakSubs.remove(s) else weakSubs.add(s) },
                                            label = { Text(s) }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text("5. Available daily hours: ${dailyHours}h", style = MaterialTheme.typography.labelLarge)
                                Slider(
                                    value = dailyHours,
                                    onValueChange = { dailyHours = (it * 2f).roundToInt() / 2f },
                                    valueRange = 1f..14f
                                )

                                Text("6. Preferred study window", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PreferredStudyTime.entries.forEach { p ->
                                        FilterChip(
                                            selected = preferredTime == p,
                                            onClick = { preferredTime = p },
                                            label = { Text(p.displayName) }
                                        )
                                    }
                                }

                                 Spacer(modifier = Modifier.height(10.dp))
                                Text("7. Study Block Duration: ${studyBlockMins} minutes", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(30, 45, 60, 90, 120).forEach { mins ->
                                        FilterChip(
                                            selected = studyBlockMins == mins,
                                            onClick = { studyBlockMins = mins },
                                            label = { Text("${mins}m") }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text("8. Rest & Meal Break Duration: ${restBlockMins} minutes", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(10, 15, 20, 30, 45, 60).forEach { mins ->
                                        FilterChip(
                                            selected = restBlockMins == mins,
                                            onClick = { restBlockMins = mins },
                                            label = { Text("${mins}m") }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        viewModel.generateAiSchedule(
                                            examTarget = examTarget,
                                            examDateLabel = TimeUtils.formatEpochDay(examDateEpoch),
                                            selectedSubjects = selectedSubs.toList(),
                                            weakSubjects = weakSubs.toList(),
                                            dailyHours = dailyHours,
                                            preferredTimeLabel = preferredTime.displayName,
                                            preferredStartHour = preferredTime.defaultStartHour,
                                            breakCount = breakCount,
                                            studyBlockMinutes = studyBlockMins,
                                            restBlockMinutes = restBlockMins
                                        )
                                    },
                                    enabled = proposalState !is UiState.Loading,
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_ai_schedule_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
                                ) {
                                    if (proposalState is UiState.Loading) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NavyVoid)
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text("Generating Personalized Timetable...")
                                    } else {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text("Generate Draft for Review", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
