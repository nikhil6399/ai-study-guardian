package com.studyguardian.ai.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.VioletAI
import com.studyguardian.ai.domain.ExamTargetType
import com.studyguardian.ai.navigation.AppRoute
import com.studyguardian.ai.studytube.StudyTubeShortcutHelper
import com.studyguardian.ai.ui.components.FocusScoreRing
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianBarChart
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.MetricBadge
import com.studyguardian.ai.ui.components.QuickActionTile
import com.studyguardian.ai.ui.components.SectionHeader
import com.studyguardian.ai.ui.components.SubjectProgressRow
import com.studyguardian.ai.utils.TimeUtils
import com.studyguardian.ai.viewmodel.DashboardViewModel

@Composable
fun HomeDashboardScreen(
    viewModel: DashboardViewModel,
    onNavigate: (AppRoute) -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var shortcutFeedback by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAccessibilityStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val profile = state.profile
    val examDisplay = runCatching { ExamTargetType.valueOf(profile?.examTarget ?: "") }
        .getOrNull()?.displayName ?: "Exam Prep"
    val analytics = state.analytics
    val targetProgress = (analytics.todayMinutes.toFloat() / analytics.dailyTargetMinutes.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Futuristic Hero Banner + Welcome + Profile
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_dashboard),
                        contentDescription = "AI Study Guardian Hero",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.45f)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(NavyVoid.copy(alpha = 0.92f), NavyVoid.copy(alpha = 0.45f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Welcome back, ${profile?.name?.ifBlank { "Scholar" } ?: "Scholar"}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "$examDisplay • Daily Target ${profile?.dailyAvailableHours ?: 6f}h",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricCyan
                                )
                            }
                            GlowingStatusPill(
                                text = "${analytics.currentStreakDays}d Streak",
                                color = AmberPulse,
                                icon = Icons.Filled.LocalFireDepartment
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            FocusScoreRing(score = analytics.focusScore, ringSize = 98.dp)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Today: ${TimeUtils.formatDurationMinutes(analytics.todayMinutes)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Left: ${TimeUtils.formatDurationMinutes(analytics.remainingTargetMinutes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { targetProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50.dp)),
                                    color = ElectricCyan,
                                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MetricBadge(
                                        label = "Sessions",
                                        value = "${analytics.completedSessionsToday}",
                                        accent = CyberMint,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricBadge(
                                        label = "Blocked",
                                        value = "${analytics.blockedTodayCount}",
                                        accent = ElectricBlue,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Smart Protection + Next Session & Break Status
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GuardianCard(
                        glowAccent = if (state.settings.protectionEnabled) CyberMint else AmberPulse,
                        onClick = { onNavigate(AppRoute.SmartProtection) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_protection_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = "Smart Protection",
                                tint = if (state.settings.protectionEnabled) CyberMint else AmberPulse
                            )
                            Switch(
                                checked = state.settings.protectionEnabled,
                                onCheckedChange = { viewModel.toggleProtection(it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = NavyVoid, checkedTrackColor = CyberMint),
                                modifier = Modifier.testTag("dashboard_protection_switch")
                            )
                        }
                        Text(
                            text = "Smart Shield",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = when {
                                !state.settings.protectionEnabled -> "Protection Paused"
                                !state.accessibilityEnabled -> "Tap to grant Shield service"
                                state.scheduleStatus.isInStudySession -> "Active: ${state.scheduleStatus.activeSession?.subjectName}"
                                state.scheduleStatus.isInBreak -> "Break Mode Active"
                                else -> "Armed for Study Slots"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    GuardianCard(
                        glowAccent = ElectricCyan,
                        onClick = { onNavigate(AppRoute.ScheduleManager) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_schedule_status_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = "Next Session",
                                tint = ElectricCyan
                            )
                            val nextMins = state.scheduleStatus.minutesUntilNextStudy
                            Text(
                                text = if (nextMins != null) "in ${TimeUtils.formatDurationMinutes(nextMins)}" else "Flexible",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        val nextSession = state.scheduleStatus.nextStudySession
                        Text(
                            text = nextSession?.subjectName ?: "No Upcoming Slot",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        val breakText = state.scheduleStatus.upcomingBreak?.let {
                            "Break at ${TimeUtils.formatMinuteOfDay(it.startMinuteOfDay)}"
                        } ?: "Tap to manage timetable"
                        Text(
                            text = breakText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            // 3. Nearest Exam Countdown Banner (if configured)
            item {
                val exam = state.nearestExam
                val profileExamEpoch = profile?.targetExamDateEpochDay ?: 0L
                val daysLeft = when {
                    exam != null -> TimeUtils.daysRemainingUntil(exam.examDateEpochDay)
                    profileExamEpoch > 0L -> TimeUtils.daysRemainingUntil(profileExamEpoch)
                    else -> null
                }
                GuardianCard(
                    glowAccent = VioletAI,
                    onClick = { onNavigate(AppRoute.ExamCountdown) },
                    modifier = Modifier.testTag("dashboard_exam_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = exam?.examName ?: examDisplay,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = exam?.let { "Target: ${it.targetScore} • ${it.preparationStatus}" }
                                    ?: "Tap to configure exam countdowns & targets",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        GlowingStatusPill(
                            text = if (daysLeft != null) "$daysLeft days" else "Set Date",
                            color = VioletAI,
                            icon = Icons.Filled.CalendarMonth
                        )
                    }
                }
            }

            // 4. Featured StudyTube + Pin to Device Home Screen
            item {
                GuardianCard(
                    glowAccent = CyberMint,
                    modifier = Modifier.testTag("dashboard_studytube_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayCircle,
                                contentDescription = "StudyTube",
                                tint = CyberMint,
                                modifier = Modifier.size(32.dp)
                            )
                            Column {
                                Text(
                                    text = "StudyTube (Real YouTube • Zero Shorts)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CyberMint
                                )
                                Text(
                                    text = "Watch only Study, Coding & Tech videos with Shorts & distractions blocked.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onNavigate(AppRoute.StudyTube) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_open_studytube_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Open StudyTube", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                val ok = StudyTubeShortcutHelper.requestPinStudyTubeShortcut(context)
                                shortcutFeedback = if (ok) {
                                    "StudyTube icon sent to your phone Home Screen!"
                                } else {
                                    "Auto-pinning is unavailable on this launcher."
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_pin_studytube_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Add to Home", maxLines = 1)
                        }
                    }
                    if (!shortcutFeedback.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = shortcutFeedback.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
            }

            // 5. All Quick Action Buttons
            item {
                SectionHeader(title = "Quick Actions")
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickActionTile(
                            title = "StudyTube",
                            subtitle = "Study & Coding YouTube",
                            icon = Icons.Filled.PlayCircle,
                            accent = CyberMint,
                            testTag = "qa_study_tube",
                            onClick = { onNavigate(AppRoute.StudyTube) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            title = "AI 50-Q Mock Test",
                            subtitle = "Class-wise exam generator",
                            icon = Icons.Filled.Quiz,
                            accent = VioletAI,
                            testTag = "qa_ai_mock_test",
                            onClick = { onNavigate(AppRoute.AiMockTest) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickActionTile(
                            title = "Start Studying",
                            subtitle = "Focus timer & logs",
                            icon = Icons.Filled.PlayArrow,
                            accent = CyberMint,
                            testTag = "qa_start_studying",
                            onClick = { onNavigate(AppRoute.Focus) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            title = "AI Teacher",
                            subtitle = "Gemini STEM tutor",
                            icon = Icons.Filled.Psychology,
                            accent = ElectricCyan,
                            testTag = "qa_ai_teacher",
                            onClick = { onNavigate(AppRoute.AiTeacher) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickActionTile(
                            title = "Smart Blocker",
                            subtitle = "Shorts & app shield",
                            icon = Icons.Filled.Shield,
                            accent = ElectricBlue,
                            testTag = "qa_smart_blocker",
                            onClick = { onNavigate(AppRoute.SmartProtection) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            title = "Create Schedule",
                            subtitle = "Manual + AI slots",
                            icon = Icons.Filled.Schedule,
                            accent = AmberPulse,
                            testTag = "qa_create_schedule",
                            onClick = { onNavigate(AppRoute.ScheduleManager) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickActionTile(
                            title = "AI Study Planner",
                            subtitle = "Daily & weekly goals",
                            icon = Icons.Filled.AutoAwesome,
                            accent = VioletAI,
                            testTag = "qa_study_planner",
                            onClick = { onNavigate(AppRoute.StudyPlanner) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            title = "Study Analytics",
                            subtitle = "Charts & AI reports",
                            icon = Icons.Filled.Analytics,
                            accent = ElectricCyan,
                            testTag = "qa_study_analytics",
                            onClick = { onNavigate(AppRoute.Analytics) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickActionTile(
                            title = "Exam Countdown",
                            subtitle = "Targets & dates",
                            icon = Icons.Filled.Timer,
                            accent = AmberPulse,
                            testTag = "qa_exam_countdown",
                            onClick = { onNavigate(AppRoute.ExamCountdown) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            title = "My Profile",
                            subtitle = "Subjects & settings",
                            icon = Icons.Filled.Person,
                            accent = CyberMint,
                            testTag = "qa_my_profile",
                            onClick = { onNavigate(AppRoute.Profile) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 5. Weekly Progress Chart
            item {
                SectionHeader(
                    title = "Weekly Progress",
                    actionLabel = "Full Analytics",
                    onActionClick = { onNavigate(AppRoute.Analytics) }
                )
            }
            item {
                GuardianCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Last 7 Days",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Total: ${TimeUtils.formatDurationMinutes(analytics.weeklyTotalMinutes)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    GuardianBarChart(points = analytics.weeklySeries)
                }
            }

            // 6. Subject-wise Progress
            item {
                SectionHeader(
                    title = "Subject Progress",
                    actionLabel = "Manage",
                    onActionClick = { onNavigate(AppRoute.SubjectManager) }
                )
            }
            item {
                GuardianCard {
                    if (analytics.subjectStats.isEmpty()) {
                        Text(
                            text = "No subjects configured yet. Tap Manage to add subjects.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable { onNavigate(AppRoute.SubjectManager) }
                        )
                    } else {
                        analytics.subjectStats.forEach { stat ->
                            SubjectProgressRow(stat = stat)
                        }
                    }
                }
            }
        }
    }
}
