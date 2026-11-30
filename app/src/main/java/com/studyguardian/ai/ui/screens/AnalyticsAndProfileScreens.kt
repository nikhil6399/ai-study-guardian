package com.studyguardian.ai.ui.screens

import android.app.DatePickerDialog
import com.studyguardian.ai.ads.findActivity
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.VioletAI
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.domain.ExamTargetType
import com.studyguardian.ai.domain.PreferredStudyTime
import com.studyguardian.ai.domain.StudentClassLevel
import com.studyguardian.ai.domain.StudyLanguage
import com.studyguardian.ai.domain.UiState
import com.studyguardian.ai.navigation.AppRoute
import com.studyguardian.ai.ui.components.FocusScoreRing
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianBarChart
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.MetricBadge
import com.studyguardian.ai.ui.components.SectionHeader
import com.studyguardian.ai.ui.components.SubjectProgressRow
import com.studyguardian.ai.utils.TimeUtils
import com.studyguardian.ai.viewmodel.AnalyticsViewModel
import com.studyguardian.ai.viewmodel.ProfileSettingsViewModel
import com.studyguardian.ai.viewmodel.SessionGateState
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snap = state.snapshot

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Study Analytics & Reports", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "All metrics reflect your actual locally recorded study sessions and shield logs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Summary Row
            item {
                GuardianCard(glowAccent = ElectricCyan) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        FocusScoreRing(score = snap.focusScore, ringSize = 96.dp)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricBadge(
                                    label = "Today",
                                    value = TimeUtils.formatDurationMinutes(snap.todayMinutes),
                                    accent = ElectricCyan,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricBadge(
                                    label = "Weekly",
                                    value = TimeUtils.formatDurationMinutes(snap.weeklyTotalMinutes),
                                    accent = CyberMint,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricBadge(
                                    label = "30-Day",
                                    value = TimeUtils.formatDurationMinutes(snap.monthlyTotalMinutes),
                                    accent = ElectricBlue,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricBadge(
                                    label = "Revision",
                                    value = "${snap.revisionProgressPercent}%",
                                    accent = VioletAI,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Daily Report Card
            item {
                GuardianCard {
                    Text("Daily Report", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(snap.dailyReportSummary, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    val targetRatio = (snap.todayMinutes.toFloat() / snap.dailyTargetMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)
                    Text(
                        "Daily Target Completion: ${(targetRatio * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberMint
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { targetRatio },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50.dp)),
                        color = CyberMint
                    )
                }
            }

            // Weekly Study Hours Chart
            item {
                GuardianCard {
                    Text("Weekly Study Hours", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    GuardianBarChart(points = snap.weeklySeries)
                }
            }

            // Monthly Study Progress Chart
            item {
                GuardianCard {
                    Text("Monthly Progress (5-Day Buckets)", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    GuardianBarChart(
                        points = snap.monthlySeries,
                        barStartColor = VioletAI,
                        barEndColor = ElectricCyan
                    )
                }
            }

            // Subject-wise Performance
            item {
                GuardianCard {
                    Text("Subject-Wise Performance", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    if (snap.subjectStats.isEmpty()) {
                        Text(
                            "No subjects selected.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        snap.subjectStats.forEach { SubjectProgressRow(it) }
                    }
                }
            }

            // Distraction Trends & Blocked Categories
            item {
                GuardianCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Distraction Attempts (7 Days)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${snap.blockedWeekCount} blocked",
                            style = MaterialTheme.typography.labelLarge,
                            color = AlertCoral
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    GuardianBarChart(
                        points = snap.distractionTrendSeries,
                        barStartColor = AlertCoral,
                        barEndColor = AmberPulse,
                        valueFormatter = { "$it" },
                        emptyMessage = "Zero distraction attempts blocked in the past 7 days."
                    )
                    if (snap.blockedByCategory.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Blocked by Category", style = MaterialTheme.typography.labelLarge)
                        snap.blockedByCategory.forEach { cat ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(cat.categoryName, style = MaterialTheme.typography.bodySmall)
                                Text("${cat.count}", style = MaterialTheme.typography.labelSmall, color = AlertCoral)
                            }
                        }
                    }
                }
            }

            // Weekly AI Report
            item {
                GuardianCard(glowAccent = VioletAI) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Weekly AI Report", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                            Text(
                                "Generated strictly from your recorded study & shield logs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { viewModel.generateWeeklyAiReport() },
                            enabled = state.weeklyAiReportState !is UiState.Loading && state.weeklyAiReportState !is UiState.Streaming,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid),
                            modifier = Modifier.testTag("generate_weekly_ai_report_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Generate")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    when (val r = state.weeklyAiReportState) {
                        is UiState.Idle -> Text(
                            "Tap Generate for a personalized weekly coaching breakdown.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        is UiState.Loading -> Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ElectricCyan)
                            Text("Analyzing recorded study history...")
                        }
                        is UiState.Streaming -> Text(r.partialText, style = MaterialTheme.typography.bodyMedium)
                        is UiState.Success -> Text(r.data, style = MaterialTheme.typography.bodyMedium)
                        is UiState.Error -> Text(r.message, style = MaterialTheme.typography.bodyMedium, color = AmberPulse)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileSettingsViewModel,
    sessionState: SessionGateState,
    onSignOut: () -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val profile = state.profile
    var isEditing by remember { mutableStateOf(false) }

    var editName by remember(profile) { mutableStateOf(profile?.name ?: "") }
    var editClass by remember(profile) {
        mutableStateOf(
            runCatching { StudentClassLevel.valueOf(profile?.classLevel ?: "") }
                .getOrDefault(StudentClassLevel.CLASS_12)
        )
    }
    var editTarget by remember(profile) {
        mutableStateOf(
            runCatching { ExamTargetType.valueOf(profile?.examTarget ?: "") }
                .getOrDefault(ExamTargetType.JEE_MAIN)
        )
    }
    var editHours by remember(profile) { mutableFloatStateOf(profile?.dailyAvailableHours ?: 6f) }
    var editExamEpoch by remember(profile) {
        mutableLongStateOf(
            profile?.targetExamDateEpochDay?.takeIf { it > 0L } ?: LocalDate.now().plusMonths(4).toEpochDay()
        )
    }
    var editLanguage by remember(profile) {
        mutableStateOf(
            runCatching { StudyLanguage.valueOf(profile?.preferredLanguage ?: "") }
                .getOrDefault(StudyLanguage.ENGLISH)
        )
    }
    var editPrefTime by remember(profile) {
        mutableStateOf(
            runCatching { PreferredStudyTime.valueOf(profile?.preferredStudyTime ?: "") }
                .getOrDefault(PreferredStudyTime.MORNING)
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Student Profile", style = MaterialTheme.typography.headlineMedium)
                    TextButton(
                        onClick = { isEditing = !isEditing },
                        modifier = Modifier.testTag("profile_edit_toggle")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(if (isEditing) "Cancel" else "Edit Profile")
                    }
                }
            }

            item {
                GuardianCard(glowAccent = ElectricCyan) {
                    if (!isEditing) {
                        Text(
                            text = profile?.name?.ifBlank { "Scholar" } ?: "Scholar",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ElectricCyan
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("${editClass.displayName} • ${editTarget.displayName}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Daily Goal: ${editHours}h • Preferred: ${editPrefTime.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Language: ${editLanguage.displayName} • Exam Date: ${TimeUtils.formatEpochDay(editExamEpoch)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val selectedNames = state.subjects.filter { it.isSelected }.map { it.name }
                        val weakNames = state.subjects.filter { it.isSelected && it.isWeak }.map { it.name }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            selectedNames.forEach { sub ->
                                GlowingStatusPill(
                                    text = if (sub in weakNames) "$sub (Weak)" else sub,
                                    color = if (sub in weakNames) AmberPulse else ElectricCyan
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editName,
                                onValueChange = { editName = it },
                                label = { Text("Student Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Class Level", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StudentClassLevel.entries.forEach { lvl ->
                                    FilterChip(selected = editClass == lvl, onClick = { editClass = lvl }, label = { Text(lvl.displayName) })
                                }
                            }
                            Text("Exam Target", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ExamTargetType.entries.forEach { t ->
                                    FilterChip(selected = editTarget == t, onClick = { editTarget = t }, label = { Text(t.displayName) })
                                }
                            }
                            Text("Daily Target Hours: ${editHours}h", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = editHours,
                                onValueChange = { editHours = (it * 2f).roundToInt() / 2f },
                                valueRange = 1f..14f
                            )
                            OutlinedButton(
                                onClick = {
                                    val d = LocalDate.ofEpochDay(editExamEpoch)
                                    DatePickerDialog(context, { _, y, m, day ->
                                        editExamEpoch = LocalDate.of(y, m + 1, day).toEpochDay()
                                    }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Exam Date: ${TimeUtils.formatEpochDay(editExamEpoch)}")
                            }
                            Text("Preferred Language", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StudyLanguage.entries.forEach { l ->
                                    FilterChip(selected = editLanguage == l, onClick = { editLanguage = l }, label = { Text(l.displayName) })
                                }
                            }
                            Text("Preferred Study Time", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PreferredStudyTime.entries.forEach { p ->
                                    FilterChip(selected = editPrefTime == p, onClick = { editPrefTime = p }, label = { Text(p.displayName) })
                                }
                            }
                            Button(
                                onClick = {
                                    val currentSel = state.subjects.filter { it.isSelected }.map { it.name }
                                        .ifEmpty { editTarget.defaultSubjects }
                                    val currentWeak = state.subjects.filter { it.isSelected && it.isWeak }.map { it.name }
                                    viewModel.saveProfile(
                                        StudentProfileEntity(
                                            id = 1,
                                            name = editName.trim().ifBlank { "Scholar" },
                                            classLevel = editClass.name,
                                            examTarget = editTarget.name,
                                            dailyAvailableHours = editHours,
                                            targetExamDateEpochDay = editExamEpoch,
                                            preferredLanguage = editLanguage.name,
                                            preferredStudyTime = editPrefTime.name,
                                            onboardingCompleted = true
                                        ),
                                        currentSel,
                                        currentWeak
                                    )
                                    isEditing = false
                                },
                                modifier = Modifier.fillMaxWidth().testTag("save_profile_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
                            ) {
                                Text("Save Profile Changes", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item { SectionHeader("Account & Personal AI") }

            item {
                val aiSubtitle = when {
                    sessionState.aiKeyState.quotaPaused -> "Quota paused (${sessionState.aiKeyState.maskedKey}) • Tap to manage"
                    sessionState.aiKeyState.hasKey -> "Personal Key (${sessionState.aiKeyState.maskedKey}) • ${sessionState.aiKeyState.activeModel.ifBlank { "Gemini" }}"
                    else -> "Built-in Gemini AI active • Optional: add personal key"
                }
                ProfileNavRow(
                    title = "AI Settings • Gemini API Key",
                    subtitle = aiSubtitle,
                    icon = Icons.Filled.Key,
                    tag = "nav_ai_settings"
                ) {
                    onNavigate(AppRoute.AiSettings)
                }
            }
            item {
                val accountTitle = if (sessionState.isGuestMode) "Student Profile • Guest Mode" else "Firebase Account"
                val accountSubtitle = if (sessionState.isGuestMode) {
                    "Offline Local Mode (बिना login) • Tap to view or connect Google"
                } else {
                    "${sessionState.firebaseEmail.ifBlank { "Signed in" }} • Status: ${sessionState.cloudAccount?.accountStatus ?: "ACTIVE"}"
                }
                ProfileNavRow(
                    title = accountTitle,
                    subtitle = accountSubtitle,
                    icon = if (sessionState.isGuestMode) Icons.Filled.Person else Icons.Filled.VerifiedUser,
                    tag = "nav_firebase_account"
                ) {
                    onNavigate(AppRoute.FirebaseAccount)
                }
            }
            item {
                ProfileNavRow(
                    title = if (sessionState.isAdmin) "Admin Dashboard (Owner)" else "Admin Access & Owner Setup",
                    subtitle = if (sessionState.isAdmin) "View students, search, activate/suspend or delete accounts"
                    else "Owner-only dashboard secured by Firestore rules",
                    icon = Icons.Filled.AdminPanelSettings,
                    tag = "nav_admin_dashboard"
                ) {
                    onNavigate(AppRoute.AdminDashboard)
                }
            }

            item { SectionHeader("Academic & Guardian Tools") }

            item {
                ProfileNavRow("Subject Manager", "Customize subjects, weak tags, chapters & mock logs", Icons.Filled.Book, "nav_subject_manager") {
                    onNavigate(AppRoute.SubjectManager)
                }
            }
            item {
                ProfileNavRow("Exam Countdown", "Track multiple exam dates, target scores & prep status", Icons.Filled.Timer, "nav_exam_countdown") {
                    onNavigate(AppRoute.ExamCountdown)
                }
            }
            item {
                ProfileNavRow("Study Alarms", "Exact wake-up & study block alarms • Works offline", Icons.Filled.Alarm, "nav_study_alarms") {
                    onNavigate(AppRoute.StudyAlarms)
                }
            }
            item {
                ProfileNavRow("Smart Protection & Blocker", "Shorts/Reels shield, allowlist, blocklist & pause controls", Icons.Filled.Security, "nav_smart_protection") {
                    onNavigate(AppRoute.SmartProtection)
                }
            }
            item {
                ProfileNavRow("Permissions Guide", "Notifications, Accessibility Service & Battery settings", Icons.Filled.Security, "nav_permissions_guide") {
                    onNavigate(AppRoute.PermissionsGuide)
                }
            }
            item {
                ProfileNavRow("App Settings", "Theme mode, sound, vibration & reminders", Icons.Filled.Settings, "nav_settings") {
                    onNavigate(AppRoute.Settings)
                }
            }
            item {
                ProfileNavRow("Privacy & Security", "Local-first storage, AI metadata opt-in & delete all data", Icons.Filled.Lock, "nav_privacy") {
                    onNavigate(AppRoute.Privacy)
                }
            }
            item {
                GuardianCard(glowAccent = CyberMint) {
                    var adStatusMessage by remember { mutableStateOf<String?>(null) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Unity Ads Reward Center", style = MaterialTheme.typography.titleMedium, color = CyberMint)
                            Text(
                                "Watch an optional rewarded ad. Ad rewards are not yet connected to a local credit wallet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val act = context.findActivity()
                            if (act != null) {
                                com.studyguardian.ai.ads.UnityAdsHelper.showRewardedAd(
                                    activity = act,
                                    onRewardEarned = {
                                        adStatusMessage = "Ad completed. No study credits were added because the credit wallet is not implemented."
                                    },
                                    onFallbackOrSkipped = {
                                        adStatusMessage = "Ad skipped or unavailable right now."
                                    }
                                )
                            } else {
                                adStatusMessage = "Activity context unavailable."
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid)
                    ) {
                        Text("Watch Rewarded Ad", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val act = context.findActivity()
                            if (act != null) {
                                com.studyguardian.ai.ads.UnityAdsHelper.showInterstitialAd(
                                    activity = act,
                                    onFinished = {
                                        adStatusMessage = "Interstitial check completed."
                                    }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Support Study Guardian (Interstitial Ad)")
                    }
                    if (!adStatusMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(adStatusMessage.orEmpty(), style = MaterialTheme.typography.labelSmall, color = CyberMint)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    com.studyguardian.ai.ads.UnityBannerAdSlot()
                }
            }
            item {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = AlertCoral)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(if (sessionState.isGuestMode) "Exit Guest Mode / Sign In" else "Logout", color = AlertCoral, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ProfileNavRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    GuardianCard(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = ElectricCyan)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
