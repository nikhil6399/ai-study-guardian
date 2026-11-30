package com.studyguardian.ai.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.VioletAI
import com.studyguardian.ai.domain.BreakPermissionMode
import com.studyguardian.ai.domain.UiState
import com.studyguardian.ai.domain.UnknownContentRule
import com.studyguardian.ai.ui.components.AppIconBadge
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.GuardianSubScreenTopBar
import com.studyguardian.ai.ui.components.SectionHeader
import com.studyguardian.ai.ui.components.VisualAppChooserSection
import com.studyguardian.ai.ui.components.VisualAppPickerDialog
import com.studyguardian.ai.utils.TimeUtils
import com.studyguardian.ai.viewmodel.BlockerViewModel
import com.studyguardian.ai.viewmodel.PlannerViewModel
import org.json.JSONArray

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartProtectionScreen(
    viewModel: BlockerViewModel,
    onOpenPermissionsGuide: () -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showConsentDialog by remember { mutableStateOf(false) }
    var showAppPickerDialog by remember { mutableStateOf(false) }
    var pickerRuleType by remember { mutableStateOf("ALLOWLIST") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAccessibilityStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val settings = state.settings
    val now = System.currentTimeMillis()
    val isPausedTemp = now < settings.pauseUntilMillis
    val isEmergencyActive = now < settings.emergencyExitUntilMillis

    Scaffold(
        topBar = {
            GuardianSubScreenTopBar(
                title = "Smart Protection & Blocker",
                subtitle = "Smart Mode • Shorts/Reels Shield • Transparent Limits",
                onBack = onBack
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Master Protection + Accessibility Service Status
                item {
                    GuardianCard(glowAccent = if (settings.protectionEnabled && state.accessibilityEnabled) CyberMint else AmberPulse) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Smart Study Shield", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = if (settings.protectionEnabled) "Protection ON during study slots & Focus Timer" else "Protection OFF",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (settings.protectionEnabled) CyberMint else AmberPulse
                                )
                            }
                            Switch(
                                checked = settings.protectionEnabled,
                                onCheckedChange = { viewModel.setProtectionEnabled(it) },
                                modifier = Modifier.testTag("smart_protection_master_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        val activeSchedLabel = when {
                            isEmergencyActive -> "Emergency Exit active (5 min window)"
                            isPausedTemp -> "Temporarily paused"
                            state.scheduleStatus.isInStudySession -> "Active Study Slot: ${state.scheduleStatus.activeSession?.subjectName}"
                            state.scheduleStatus.isInBreak -> "Break Active: ${state.scheduleStatus.activeSession?.subjectName}"
                            else -> "Outside scheduled study hours (blocking idle unless Focus Timer runs)"
                        }
                        Text(activeSchedLabel, style = MaterialTheme.typography.bodySmall, color = ElectricCyan)

                        Spacer(modifier = Modifier.height(10.dp))
                        if (!state.accessibilityEnabled) {
                            OutlinedButton(
                                onClick = { showConsentDialog = true },
                                modifier = Modifier.fillMaxWidth().testTag("enable_accessibility_button")
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Enable Accessibility Shield Service")
                            }
                        } else {
                            GlowingStatusPill(
                                text = "Accessibility Shield Active",
                                color = CyberMint,
                                icon = Icons.Filled.CheckCircle
                            )
                        }
                        TextButton(onClick = onOpenPermissionsGuide) {
                            Text("Read Permissions & Technical Limitations Guide")
                        }
                    }
                }

                // 2. Quick Pause & Emergency Exit
                item {
                    GuardianCard {
                        Text("Temporary Pause & Emergency Controls", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.pauseTemporarily(5) }) {
                                Icon(Icons.Filled.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Pause 5m")
                            }
                            OutlinedButton(onClick = { viewModel.pauseTemporarily(15) }) {
                                Text("Pause 15m")
                            }
                            if (isPausedTemp) {
                                Button(onClick = { viewModel.pauseTemporarily(0) }) { Text("Resume Shield") }
                            }
                            OutlinedButton(
                                onClick = { viewModel.triggerEmergencyExit() },
                                modifier = Modifier.testTag("smart_protection_emergency_exit")
                            ) {
                                Text("Emergency Exit (5m)")
                            }
                        }
                        Text(
                            "Emergency exits today: ${settings.emergencyExitCountToday}. Android system settings remain respected; blocking is never unbreakable.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 3. Dedicated Shorts & Reels Blocker
                item {
                    GuardianCard(glowAccent = ElectricBlue) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Shorts & Reels Blocker", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                                Text(
                                    "Blocks distracting short feeds while keeping full educational apps (like regular YouTube lectures) usable.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.shortsBlockerEnabled,
                                onCheckedChange = { viewModel.setShortsBlocker(master = it) }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        ToggleRow("YouTube Shorts", settings.blockYoutubeShorts) {
                            viewModel.setShortsBlocker(yt = it)
                        }
                        ToggleRow("Instagram Reels", settings.blockInstagramReels) {
                            viewModel.setShortsBlocker(ig = it)
                        }
                        ToggleRow("Facebook Reels", settings.blockFacebookReels) {
                            viewModel.setShortsBlocker(fb = it)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Technical note: Detection relies strictly on accessible UI labels & view IDs exposed by apps. If an app hides accessibility metadata, AI Study Guardian falls back to your allowlist/blocklist rules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberPulse
                        )
                    }
                }

                // 4. Smart Mode & Rules
                item {
                    GuardianCard {
                        Text("Smart Mode Classification Rules", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        ToggleRow("Smart Mode (Educational vs Distracting)", settings.smartModeEnabled) {
                            viewModel.setSmartMode(it)
                        }
                        ToggleRow("Optional Gemini Metadata Check (Uncertain Only)", settings.aiContentClassificationOptIn) {
                            viewModel.setAiClassifyOptIn(it)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Unknown Content Rule", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            UnknownContentRule.entries.forEach { rule ->
                                FilterChip(
                                    selected = settings.unknownContentRule == rule,
                                    onClick = { viewModel.setUnknownContentRule(rule) },
                                    label = { Text(rule.displayName) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Break Permissions", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BreakPermissionMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.breakPermissionMode == mode,
                                    onClick = { viewModel.setBreakPermissionMode(mode) },
                                    label = { Text(mode.displayName) }
                                )
                            }
                        }
                    }
                }

                // 5. Visual Installed App Chooser (Shows real app icons & names for easy selection)
                item {
                    SectionHeader("Allowlist, Blocklist & Phone Apps")
                }
                item {
                    VisualAppChooserSection(
                        installedApps = state.installedApps,
                        appRules = state.appRules,
                        onSetRule = { pkg, label, type -> viewModel.setAppRule(pkg, label, type) },
                        onRemoveRule = { pkg -> viewModel.removeAppRule(pkg) }
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                pickerRuleType = "ALLOWLIST"
                                showAppPickerDialog = true
                            },
                            modifier = Modifier.weight(1f).testTag("add_allowlist_app_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid)
                        ) {
                            Text("+ Allowlist")
                        }
                        Button(
                            onClick = {
                                pickerRuleType = "BLOCKLIST"
                                showAppPickerDialog = true
                            },
                            modifier = Modifier.weight(1f).testTag("add_blocklist_app_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = AlertCoral)
                        ) {
                            Text("+ Blocklist")
                        }
                    }
                }
                items(state.appRules, key = { it.packageName }) { rule ->
                    GuardianCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconBadge(packageName = rule.packageName, appLabel = rule.appLabel, size = 40.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.appLabel, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (rule.ruleType == "BLOCKLIST") "Blocked App" else "Allowed App",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (rule.ruleType == "BLOCKLIST") AlertCoral else CyberMint
                                )
                            }
                            IconButton(onClick = { viewModel.removeAppRule(rule.packageName) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove Rule")
                            }
                        }
                    }
                }

                // 6. Recent Blocked Events & False-Positive Correction
                item {
                    SectionHeader("Recent Shield Activity & False Positives")
                }
                if (state.blockedEvents.isEmpty()) {
                    item {
                        GuardianCard {
                            Text(
                                "No blocked events recorded yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(state.blockedEvents.take(15), key = { it.id }) { ev ->
                        GuardianCard(glowAccent = if (ev.isFalsePositive) CyberMint else AlertCoral) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconBadge(packageName = ev.packageName, appLabel = ev.appLabel, size = 38.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${ev.appLabel} (${ev.categoryName})", style = MaterialTheme.typography.titleMedium)
                                    Text(ev.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(TimeUtils.formatTimestampTime(ev.timestampMillis), style = MaterialTheme.typography.labelSmall)
                                }
                                if (!ev.isFalsePositive) {
                                    TextButton(onClick = { viewModel.reportFalsePositive(ev) }) {
                                        Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text("Allow")
                                    }
                                } else {
                                    GlowingStatusPill("False Positive Fixed", CyberMint)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            title = { Text("Enable Accessibility Shield?") },
            text = {
                Text(
                    "AI Study Guardian uses Android's AccessibilityService strictly during active study sessions or Focus Timers to check the foreground app and detect short-video feeds (Shorts/Reels).\n\n" +
                        "• Screen data is never recorded.\n" +
                        "• Private messages are never read or uploaded.\n" +
                        "• You can disable this anytime in Android Settings."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showConsentDialog = false
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) {
                    Text("Open Android Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) { Text("Not Now") }
            }
        )
    }

    if (showAppPickerDialog) {
        VisualAppPickerDialog(
            title = if (pickerRuleType == "BLOCKLIST") "Select App to Block" else "Select App to Allow",
            installedApps = state.installedApps,
            onPick = { app ->
                viewModel.setAppRule(app.packageName, app.label, pickerRuleType)
                showAppPickerDialog = false
            },
            onDismiss = { showAppPickerDialog = false }
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun StudyPlannerScreen(
    viewModel: PlannerViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            GuardianSubScreenTopBar(
                title = "AI Study Planner",
                subtitle = "Adapted strictly to your recorded history & weak subjects",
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
                item {
                    GuardianCard(glowAccent = VioletAI) {
                        Text("Generate Personalized Action Plan", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Analyzes your ${TimeUtils.formatDurationMinutes(state.snapshot.weeklyTotalMinutes)} logged this week, ${state.snapshot.revisionProgressPercent}% chapter progress, weak subjects, and upcoming exam dates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { viewModel.generatePlan("DAILY") },
                                enabled = state.generationState !is UiState.Loading,
                                modifier = Modifier.weight(1f).testTag("generate_daily_plan_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Daily Plan", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { viewModel.generatePlan("WEEKLY") },
                                enabled = state.generationState !is UiState.Loading,
                                modifier = Modifier.weight(1f).testTag("generate_weekly_plan_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = VioletAI)
                            ) {
                                Text("Weekly Plan", fontWeight = FontWeight.Bold)
                            }
                        }
                        if (state.generationState is UiState.Loading) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ElectricCyan)
                                Text("Generating plan with Gemini...")
                            }
                        }
                    }
                }

                item { SectionHeader("Saved Study Plans") }

                if (state.plans.isEmpty()) {
                    item {
                        GuardianCard {
                            Text(
                                "No study plans generated yet. Tap Daily Plan or Weekly Plan above.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(state.plans, key = { it.id }) { plan ->
                        val tasks = remember(plan.tasksJson) {
                            runCatching {
                                val arr = JSONArray(plan.tasksJson)
                                (0 until arr.length()).map { arr.getString(it) }
                            }.getOrDefault(emptyList())
                        }
                        GuardianCard(glowAccent = if (plan.isAiGenerated) ElectricCyan else AmberPulse) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(plan.title, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                                    Text(plan.planType, style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { viewModel.deletePlan(plan.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete Plan", tint = AlertCoral)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(plan.summary, style = MaterialTheme.typography.bodySmall)
                            Spacer(modifier = Modifier.height(8.dp))
                            tasks.forEach { t ->
                                Text("• $t", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Break Strategy: ${plan.breakRecommendation}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyberMint
                            )
                        }
                    }
                }
            }
        }
    }
}
