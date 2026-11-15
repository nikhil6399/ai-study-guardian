package com.studyguardian.ai.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.VioletAI
import com.studyguardian.ai.accessibility.StudyGuardianAccessibilityService
import com.studyguardian.ai.data.ExamCountdownEntity
import com.studyguardian.ai.data.SubjectEntity
import com.studyguardian.ai.notifications.GuardianNotificationManager
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.GuardianSubScreenTopBar
import com.studyguardian.ai.utils.TimeUtils
import com.studyguardian.ai.viewmodel.ExamViewModel
import com.studyguardian.ai.viewmodel.ProfileSettingsViewModel
import java.time.LocalDate

// 1. Subject Manager
@Composable
fun SubjectManagerScreen(
    viewModel: ProfileSettingsViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectEntity?>(null) }

    Scaffold(
        topBar = { GuardianSubScreenTopBar("Subject Manager", "Customize subjects, weak tags & syllabus progress", onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingSubject = null
                    showDialog = true
                },
                containerColor = ElectricCyan,
                contentColor = NavyVoid,
                modifier = Modifier.testTag("add_subject_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Subject")
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 780.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.subjects, key = { it.id }) { sub ->
                    GuardianCard(glowAccent = if (sub.isWeak) AmberPulse else ElectricCyan) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(sub.name, style = MaterialTheme.typography.titleMedium)
                                    if (sub.isWeak) GlowingStatusPill("WEAK", AmberPulse)
                                }
                                Text(
                                    "Target: ${sub.targetHoursPerWeek}h/wk • Chapters: ${sub.chaptersCompleted}/${sub.chaptersTotal} • Qs: ${sub.questionsSolved}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = sub.isSelected,
                                    onCheckedChange = { viewModel.upsertSubject(sub.copy(isSelected = it)) }
                                )
                                IconButton(onClick = {
                                    editingSubject = sub
                                    showDialog = true
                                }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit Subject")
                                }
                                IconButton(onClick = { viewModel.deleteSubject(sub) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete Subject", tint = AlertCoral)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var name by remember { mutableStateOf(editingSubject?.name ?: "") }
        var isWeak by remember { mutableStateOf(editingSubject?.isWeak ?: false) }
        var targetHrs by remember { mutableStateOf((editingSubject?.targetHoursPerWeek ?: 8f).toString()) }
        var chDone by remember { mutableStateOf((editingSubject?.chaptersCompleted ?: 0).toString()) }
        var chTotal by remember { mutableStateOf((editingSubject?.chaptersTotal ?: 20).toString()) }
        var qs by remember { mutableStateOf((editingSubject?.questionsSolved ?: 0).toString()) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editingSubject == null) "Add Subject" else "Edit Subject") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Subject Name") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isWeak, onCheckedChange = { isWeak = it })
                        Text("Mark as Weak Subject (AI prioritizes this)")
                    }
                    OutlinedTextField(
                        value = targetHrs,
                        onValueChange = { targetHrs = it },
                        label = { Text("Weekly Target Hours") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = chDone,
                            onValueChange = { chDone = it.filter(Char::isDigit) },
                            label = { Text("Ch Done") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = chTotal,
                            onValueChange = { chTotal = it.filter(Char::isDigit) },
                            label = { Text("Total Ch") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = qs,
                        onValueChange = { qs = it.filter(Char::isDigit) },
                        label = { Text("Questions Solved") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val clean = name.trim()
                    if (clean.isNotBlank()) {
                        viewModel.upsertSubject(
                            SubjectEntity(
                                id = editingSubject?.id ?: 0L,
                                name = clean,
                                isSelected = true,
                                isWeak = isWeak,
                                targetHoursPerWeek = targetHrs.toFloatOrNull() ?: 8f,
                                chaptersTotal = (chTotal.toIntOrNull() ?: 20).coerceAtLeast(1),
                                chaptersCompleted = chDone.toIntOrNull() ?: 0,
                                questionsSolved = qs.toIntOrNull() ?: 0,
                                mockTestsCompleted = editingSubject?.mockTestsCompleted ?: 0,
                                colorHex = editingSubject?.colorHex ?: 0xFF00E5FF
                            )
                        )
                    }
                    showDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Cancel") } }
        )
    }
}

// 2. Exam Countdown Screen
@Composable
fun ExamCountdownScreen(
    viewModel: ExamViewModel,
    onBack: () -> Unit
) {
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }
    var editingExam by remember { mutableStateOf<ExamCountdownEntity?>(null) }

    Scaffold(
        topBar = { GuardianSubScreenTopBar("Exam Countdown", "Set your own exam dates & targets", onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingExam = null
                    showDialog = true
                },
                containerColor = ElectricCyan,
                contentColor = NavyVoid,
                modifier = Modifier.testTag("add_exam_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Exam")
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 780.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (exams.isEmpty()) {
                    item {
                        GuardianCard(glowAccent = VioletAI) {
                            Text("No Custom Exam Countdowns Yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Exam dates are never hardcoded. Tap + to add JEE, NEET, Board, or Mock exam dates and track days remaining.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(exams, key = { it.id }) { exam ->
                        val daysLeft = TimeUtils.daysRemainingUntil(exam.examDateEpochDay)
                        GuardianCard(glowAccent = VioletAI) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exam.examName, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "${TimeUtils.formatEpochDay(exam.examDateEpochDay)} • Target: ${exam.targetScore}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ElectricCyan
                                    )
                                }
                                GlowingStatusPill(
                                    text = if (daysLeft >= 0) "$daysLeft days left" else "Passed",
                                    color = if (daysLeft in 0..30) AmberPulse else VioletAI
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Status: ${exam.preparationStatus} • Weekly Goal: ${exam.weeklyGoalHours}h", style = MaterialTheme.typography.bodySmall)
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { (exam.revisionProgressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50.dp)),
                                color = ElectricCyan
                            )
                            Text("Revision Progress: ${exam.revisionProgressPercent}%", style = MaterialTheme.typography.labelSmall)
                            if (exam.upcomingTargets.isNotBlank()) {
                                Text("Upcoming: ${exam.upcomingTargets}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = {
                                    editingExam = exam
                                    showDialog = true
                                }) { Text("Edit") }
                                TextButton(onClick = { viewModel.deleteExam(exam.id) }) {
                                    Text("Delete", color = AlertCoral)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        val context = LocalContext.current
        var name by remember { mutableStateOf(editingExam?.examName ?: "") }
        var dateEpoch by remember { mutableLongStateOf(editingExam?.examDateEpochDay ?: LocalDate.now().plusMonths(3).toEpochDay()) }
        var targetScore by remember { mutableStateOf(editingExam?.targetScore ?: "") }
        var status by remember { mutableStateOf(editingExam?.preparationStatus ?: "On Track") }
        var weeklyHours by remember { mutableStateOf((editingExam?.weeklyGoalHours ?: 35f).toString()) }
        var revPercent by remember { mutableStateOf((editingExam?.revisionProgressPercent ?: 25).toString()) }
        var upcoming by remember { mutableStateOf(editingExam?.upcomingTargets ?: "") }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editingExam == null) "Add Exam Countdown" else "Edit Exam Countdown") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Exam Name") }, placeholder = { Text("e.g. JEE Main Session 1") }, singleLine = true)
                    OutlinedButton(onClick = {
                        val d = LocalDate.ofEpochDay(dateEpoch)
                        DatePickerDialog(context, { _, y, m, day ->
                            dateEpoch = LocalDate.of(y, m + 1, day).toEpochDay()
                        }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Date: ${TimeUtils.formatEpochDay(dateEpoch)}")
                    }
                    OutlinedTextField(value = targetScore, onValueChange = { targetScore = it }, label = { Text("Target Score / Rank") }, placeholder = { Text("e.g. 240/300") }, singleLine = true)
                    OutlinedTextField(value = status, onValueChange = { status = it }, label = { Text("Preparation Status") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = weeklyHours, onValueChange = { weeklyHours = it }, label = { Text("Weekly Hrs") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = revPercent, onValueChange = { revPercent = it.filter(Char::isDigit) }, label = { Text("Revision %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(value = upcoming, onValueChange = { upcoming = it }, label = { Text("Upcoming Targets") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val clean = name.trim()
                    if (clean.isNotBlank()) {
                        viewModel.saveExam(
                            ExamCountdownEntity(
                                id = editingExam?.id ?: 0L,
                                examName = clean,
                                examDateEpochDay = dateEpoch,
                                targetScore = targetScore.ifBlank { "Personal Best" },
                                preparationStatus = status.ifBlank { "In Progress" },
                                weeklyGoalHours = weeklyHours.toFloatOrNull() ?: 30f,
                                revisionProgressPercent = (revPercent.toIntOrNull() ?: 0).coerceIn(0, 100),
                                upcomingTargets = upcoming.trim()
                            )
                        )
                    }
                    showDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Cancel") } }
        )
    }
}

// 3. Settings Screen
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: ProfileSettingsViewModel,
    onOpenPermissions: () -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = state.settings

    Scaffold(
        topBar = { GuardianSubScreenTopBar("App Settings", "Appearance, Timer Alerts & Reminders", onBack) }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 780.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GuardianCard {
                        Text("Theme Mode", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }
                    }
                }
                item {
                    GuardianCard {
                        Text("Timer & Schedule Alerts", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        SettingSwitchRow("Timer Completion Sound", settings.soundEnabled) {
                            viewModel.setAudioVisual(sound = it)
                        }
                        SettingSwitchRow("Haptic / Vibration Alert", settings.vibrationEnabled) {
                            viewModel.setAudioVisual(vibration = it)
                        }
                        SettingSwitchRow("Study & Break Notifications", settings.notificationsEnabled) {
                            viewModel.setAudioVisual(notifications = it)
                        }
                    }
                }
                item {
                    GuardianCard(onClick = onOpenPermissions) {
                        Text("Battery Optimization & Permissions", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Text(
                            "Ensure background schedule reminders & timer alerts aren't delayed by OEM battery savers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// 4. Privacy & Security Screen
@Composable
fun PrivacyScreen(
    viewModel: ProfileSettingsViewModel,
    onDataDeleted: () -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showConfirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { GuardianSubScreenTopBar("Privacy & Security", "Local-first storage • Transparent AI controls", onBack) }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 780.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GuardianCard(glowAccent = CyberMint) {
                        Text("Local-First Architecture", style = MaterialTheme.typography.titleMedium, color = CyberMint)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "• Your schedules, study logs, exam countdowns, and AI chat history are stored locally on your device using Room & DataStore.\n" +
                                "• Your Firebase student profile stores only account & academic metadata (never passwords or API keys).\n" +
                                "• Your personal Gemini API key is encrypted on-device with Android Keystore (AES-256-GCM) and never uploaded to Firestore.\n" +
                                "• No automatic screen recording or screenshot uploads.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                item {
                    GuardianCard {
                        SettingSwitchRow(
                            label = "Allow minimal-metadata Gemini check for unknown apps during study",
                            checked = state.settings.aiContentClassificationOptIn
                        ) { viewModel.setAiClassifyOptIn(it) }
                        Text(
                            "When OFF (default), content classification runs 100% on-device. When ON, only non-personal app labels and short generic titles may be checked for uncertain apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    GuardianCard(glowAccent = AlertCoral) {
                        Text("Erase Locally Stored Data", style = MaterialTheme.typography.titleMedium, color = AlertCoral)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Permanently delete your local profile, schedules, focus logs, exam dates, and settings from this device.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { showConfirmDelete = true },
                            colors = ButtonDefaults.buttonColors(containerColor = AlertCoral),
                            modifier = Modifier.fillMaxWidth().testTag("delete_all_data_button")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null)
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Delete All Local Data")
                        }
                    }
                }
            }
        }
    }

    if (showConfirmDelete) {
        AlertDialog(
            onDismissRequest = { showConfirmDelete = false },
            title = { Text("Delete All Local Data?") },
            text = { Text("This clears your student profile, schedules, study history, and preferences. This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDelete = false
                        viewModel.deleteAllLocalData(onDataDeleted)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCoral)
                ) { Text("Delete Everything") }
            },
            dismissButton = { TextButton(onClick = { showConfirmDelete = false }) { Text("Cancel") } }
        )
    }
}

// 5. Permissions Guide Screen
@Composable
fun PermissionsGuideScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var notifGranted by remember { mutableStateOf(GuardianNotificationManager.hasNotificationPermission(context)) }
    val a11yGranted = remember { mutableStateOf(StudyGuardianAccessibilityService.isServiceEnabled(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    val powerManager = context.getSystemService(PowerManager::class.java)
    val ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false

    Scaffold(
        topBar = { GuardianSubScreenTopBar("Permissions Guide", "Every permission explained clearly before requesting", onBack) }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 780.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GuardianCard(glowAccent = if (notifGranted) CyberMint else ElectricCyan) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = ElectricCyan)
                            Text("1. Study & Timer Notifications", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Required on Android 13+ to display active Focus Timer countdowns, upcoming study session alerts, and break reminders.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (notifGranted) {
                            GlowingStatusPill("Granted", CyberMint, Icons.Filled.CheckCircle)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text("Allow Notifications")
                            }
                        }
                    }
                }

                item {
                    GuardianCard(glowAccent = if (a11yGranted.value) CyberMint else AmberPulse) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = ElectricCyan)
                            Text("2. Accessibility Service (Optional Shield)", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Enables detection of distracting apps & short-video feeds (YouTube Shorts, Instagram Reels, Facebook Reels) strictly during scheduled study sessions or Focus Timers. You must explicitly enable 'AI Study Guardian Focus Shield' in Android Accessibility Settings.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (a11yGranted.value) {
                            GlowingStatusPill("Enabled", CyberMint, Icons.Filled.CheckCircle)
                        } else {
                            OutlinedButton(onClick = {
                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            }) {
                                Text("Open Accessibility Settings")
                            }
                        }
                    }
                }

                item {
                    GuardianCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = ElectricCyan)
                            Text("3. Battery Optimization Awareness", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            if (ignoringBattery) "Unrestricted battery mode is active for reliable background study reminders."
                            else "Some devices delay WorkManager/timers under aggressive battery optimization. If reminders lag, set AI Study Guardian to 'Unrestricted' in App Battery Settings.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        }) {
                            Text("Open App Info & Battery Settings")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
