package com.studyguardian.ai.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.studyguardian.ai.domain.TimerPresetMode
import com.studyguardian.ai.ui.components.AnimatedNatureSceneBackdrop
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.NatureFocusScene
import com.studyguardian.ai.ui.components.SectionHeader
import com.studyguardian.ai.utils.TimeUtils
import com.studyguardian.ai.viewmodel.FocusViewModel

private tailrec fun Context.findFocusActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findFocusActivity()
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTimerScreen(viewModel: FocusViewModel) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFocusActivity() }
    val rootView = LocalView.current

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val timer = state.timer
    var showLogWorkDialog by remember { mutableStateOf(false) }
    var showCustomSlider by remember { mutableStateOf(false) }
    var customMinutes by remember(timer.customMinutes) {
        mutableIntStateOf(timer.customMinutes.coerceIn(5, 720))
    }

    var selectedScene by remember { mutableStateOf(NatureFocusScene.POLAR_AURORA) }
    var customVideoUri by remember { mutableStateOf<Uri?>(null) }
    var isFullScreenNature by remember { mutableStateOf(false) }
    var isLandscapeNature by remember { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            customVideoUri = uri
        }
    }

    fun applyFocusOrientation(landscape: Boolean) {
        isLandscapeNature = landscape
        activity?.requestedOrientation = if (landscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    fun closeFullScreen() {
        isFullScreenNature = false
        applyFocusOrientation(false)
        val window = activity?.window
        if (window != null) {
            WindowCompat.getInsetsController(window, rootView).show(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isLandscapeNature) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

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
            // 1. TOP NATURE VIDEO / ANIMATED SCENE STAGE WITH OVERLAID TIMER
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (timer.isRunning) CyberMint.copy(alpha = 0.7f) else ElectricCyan.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(395.dp)
                        .testTag("focus_nature_stage")
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedNatureSceneBackdrop(
                            scene = selectedScene,
                            customVideoUri = customVideoUri,
                            modifier = Modifier.fillMaxSize()
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlowingStatusPill(
                                    text = if (timer.isRunning) "FOCUS LIVE • ${timer.selectedSubject}" else selectedScene.title,
                                    color = if (timer.isRunning) CyberMint else ElectricCyan
                                )
                                Surface(
                                    onClick = { isFullScreenNature = true },
                                    shape = RoundedCornerShape(50.dp),
                                    color = NavyVoid.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                                    modifier = Modifier.testTag("focus_fullscreen_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Fullscreen,
                                            contentDescription = "Open Full Screen Focus",
                                            tint = CyberMint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Full Screen",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            FocusCountdownRing(
                                remainingSeconds = timer.remainingSeconds,
                                subject = timer.selectedSubject,
                                progress = progress,
                                ringSize = 204.dp
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (timer.isRunning) viewModel.pause() else viewModel.startOrResume()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("timer_start_pause_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (timer.isRunning) ElectricBlue else CyberMint,
                                        contentColor = if (timer.isRunning) Color.White else NavyVoid
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (timer.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(
                                        text = if (timer.isRunning) "Pause" else if (timer.remainingSeconds < timer.totalSeconds) "Resume" else "Start Focus",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = NavyVoid.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                                ) {
                                    IconButton(
                                        onClick = { viewModel.reset() },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("timer_reset_button")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = "Reset Timer", tint = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. 4-SCENE NATURE & ANIMAL THUMBNAIL STRIP + CUSTOM VIDEO PICKER
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Landscape, contentDescription = null, tint = CyberMint, modifier = Modifier.size(18.dp))
                            Text("Nature Focus Scenes", style = MaterialTheme.typography.titleSmall)
                        }
                        TextButton(
                            onClick = {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                            modifier = Modifier.testTag("focus_pick_nature_video_button")
                        ) {
                            Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(if (customVideoUri != null) "Change Video" else "My Nature Video")
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NatureFocusScene.entries.forEach { scene ->
                            val isSelected = customVideoUri == null && selectedScene == scene
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) CyberMint else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                ),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .width(134.dp)
                                    .clickable {
                                        customVideoUri = null
                                        selectedScene = scene
                                    }
                                    .testTag("nature_scene_${scene.name.lowercase()}")
                            ) {
                                Column {
                                    Image(
                                        painter = painterResource(id = scene.drawableRes),
                                        contentDescription = scene.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(68.dp)
                                            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                                    )
                                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                        Text(
                                            text = scene.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) CyberMint else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = scene.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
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

            // 3. Preset chips + up to 12 Hours Marathon Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TimerPresetMode.entries.forEach { preset ->
                            FilterChip(
                                selected = timer.mode == preset,
                                onClick = {
                                    showCustomSlider = preset == TimerPresetMode.CUSTOM
                                    viewModel.selectPreset(preset, customMinutes)
                                },
                                label = {
                                    Text(if (preset == TimerPresetMode.CUSTOM) "Custom (up to 12h)" else preset.displayName)
                                },
                                modifier = Modifier.testTag("timer_preset_${preset.name.lowercase()}")
                            )
                        }
                    }

                    // Quick 1h .. 12h Study Marathon Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(60 to "1h", 120 to "2h", 180 to "3h", 240 to "4h", 360 to "6h", 480 to "8h", 600 to "10h", 720 to "12h").forEach { (mins, label) ->
                            val active = timer.mode == TimerPresetMode.CUSTOM && timer.totalSeconds == mins * 60
                            FilterChip(
                                selected = active,
                                onClick = {
                                    customMinutes = mins
                                    showCustomSlider = true
                                    viewModel.selectPreset(TimerPresetMode.CUSTOM, mins)
                                },
                                label = { Text("$label Focus") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyberMint.copy(alpha = 0.22f),
                                    selectedLabelColor = CyberMint
                                ),
                                modifier = Modifier.testTag("timer_quick_${label.lowercase()}")
                            )
                        }
                    }

                    if (showCustomSlider || timer.mode == TimerPresetMode.CUSTOM) {
                        GuardianCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Timer Duration: ${TimeUtils.formatDurationMinutes(customMinutes)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CyberMint
                                )
                                Text(
                                    text = "$customMinutes min (Max 12h)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Slider(
                                value = customMinutes.toFloat(),
                                onValueChange = { customMinutes = it.toInt().coerceIn(5, 720) },
                                onValueChangeFinished = {
                                    viewModel.selectPreset(TimerPresetMode.CUSTOM, customMinutes)
                                },
                                valueRange = 5f..720f,
                                modifier = Modifier.testTag("timer_custom_12h_slider")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(-30 to "-30m", 30 to "+30m", 60 to "+1h").forEach { (delta, lbl) ->
                                    OutlinedButton(
                                        onClick = {
                                            val updated = (customMinutes + delta).coerceIn(5, 720)
                                            customMinutes = updated
                                            viewModel.selectPreset(TimerPresetMode.CUSTOM, updated)
                                        },
                                        modifier = Modifier.weight(1f).height(40.dp)
                                    ) {
                                        Text(lbl, maxLines = 1)
                                    }
                                }
                                Button(
                                    onClick = {
                                        customMinutes = 720
                                        viewModel.selectPreset(TimerPresetMode.CUSTOM, 720)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text("12h", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // 4. Subject selector + Log Completed Work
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
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showLogWorkDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("log_completed_work_button")
                ) {
                    Icon(Icons.Filled.AddTask, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Record Completed Questions, Chapters & Mock Tests")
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

    // TRUE EDGE-TO-EDGE FULL-SCREEN NATURE FOCUS DIALOG
    if (isFullScreenNature) {
        Dialog(
            onDismissRequest = { closeFullScreen() },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val dialogView = LocalView.current
            DisposableEffect(dialogView) {
                val window = activity?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, dialogView)
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                }
                onDispose {
                    if (window != null) {
                        WindowCompat.getInsetsController(window, dialogView).show(WindowInsetsCompat.Type.systemBars())
                    }
                }
            }

            BackHandler {
                closeFullScreen()
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("focus_fullscreen_overlay")
            ) {
                AnimatedNatureSceneBackdrop(
                    scene = selectedScene,
                    customVideoUri = customVideoUri,
                    modifier = Modifier.fillMaxSize()
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Bar: Status pill + Rotate + Exit Fullscreen
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlowingStatusPill(
                            text = if (timer.isRunning) "FOCUS LIVE • ${timer.selectedSubject}" else selectedScene.title,
                            color = if (timer.isRunning) CyberMint else ElectricCyan
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = NavyVoid.copy(alpha = 0.65f)
                            ) {
                                IconButton(
                                    onClick = { applyFocusOrientation(!isLandscapeNature) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Filled.ScreenRotation, contentDescription = "Rotate Screen", tint = ElectricCyan)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = NavyVoid.copy(alpha = 0.65f)
                            ) {
                                IconButton(
                                    onClick = { closeFullScreen() },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("focus_exit_fullscreen_button")
                                ) {
                                    Icon(Icons.Filled.FullscreenExit, contentDescription = "Exit Full Screen", tint = Color.White)
                                }
                            }
                        }
                    }

                    // Center/Upper Timer Ring
                    FocusCountdownRing(
                        remainingSeconds = timer.remainingSeconds,
                        subject = timer.selectedSubject,
                        progress = progress,
                        ringSize = 228.dp
                    )

                    // Bottom Scene Switcher + Play/Pause/Reset
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.widthIn(max = 560.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NatureFocusScene.entries.forEach { scene ->
                                val active = customVideoUri == null && selectedScene == scene
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        customVideoUri = null
                                        selectedScene = scene
                                    },
                                    label = { Text(scene.title) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyberMint.copy(alpha = 0.3f),
                                        selectedLabelColor = CyberMint
                                    )
                                )
                            }
                            FilterChip(
                                selected = customVideoUri != null,
                                onClick = {
                                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                },
                                label = { Text("My Video") }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (timer.isRunning) viewModel.pause() else viewModel.startOrResume()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (timer.isRunning) ElectricBlue else CyberMint,
                                    contentColor = if (timer.isRunning) Color.White else NavyVoid
                                )
                            ) {
                                Icon(
                                    imageVector = if (timer.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = if (timer.isRunning) "Pause Focus" else if (timer.remainingSeconds < timer.totalSeconds) "Resume Focus" else "Start Focus",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = NavyVoid.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                            ) {
                                IconButton(
                                    onClick = { viewModel.reset() },
                                    modifier = Modifier.size(50.dp)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Reset Timer", tint = Color.White)
                                }
                            }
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

@Composable
private fun FocusCountdownRing(
    remainingSeconds: Int,
    subject: String,
    progress: Float,
    ringSize: androidx.compose.ui.unit.Dp
) {
    val formattedTime = TimeUtils.formatSecondsTimer(remainingSeconds)
    val hasHours = remainingSeconds >= 3600
    Box(
        modifier = Modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        val track = Color.White.copy(alpha = 0.25f)
        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            val stroke = 12.dp.toPx()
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
                text = formattedTime,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (hasHours) 34.sp else 44.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                color = Color.White
            )
            Text(
                text = subject,
                style = MaterialTheme.typography.labelLarge,
                color = ElectricCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
