package com.studyguardian.ai.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.VioletAI
import com.studyguardian.ai.domain.MockTestClassOption
import com.studyguardian.ai.domain.MockTestPattern
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.viewmodel.MockTestUiState
import com.studyguardian.ai.viewmodel.MockTestViewModel

private val MOCK_SUBJECTS = listOf(
    "Physics",
    "Chemistry",
    "Mathematics",
    "Biology",
    "Science",
    "Coding & DSA",
    "Tech & AI",
    "English"
)

private val MOCK_COUNTS = listOf(10, 25, 50)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiMockTestScreen(
    viewModel: MockTestViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPaletteDialog by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }

    BackHandler {
        if (state.activeTest != null && state.scoreSummary == null) {
            showSubmitConfirm = true
        } else if (state.activeTest != null) {
            viewModel.resetToSetup()
        } else {
            onBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "AI Mock Test Generator",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Class-wise 50-Question Exam Simulator",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.activeTest != null) viewModel.resetToSetup() else onBack()
                        },
                        modifier = Modifier.testTag("mock_test_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.activeTest != null && state.scoreSummary == null) {
                        IconButton(
                            onClick = { showPaletteDialog = true },
                            modifier = Modifier.testTag("mock_test_palette_button")
                        ) {
                            Icon(Icons.Filled.GridView, contentDescription = "Question Navigator", tint = ElectricCyan)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyVoid)
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(NavyVoid),
            contentAlignment = Alignment.TopCenter
        ) {
            val activeTest = state.activeTest
            val summary = state.scoreSummary

            when {
                activeTest == null -> {
                    MockTestSetupView(
                        state = state,
                        onSelectClass = viewModel::selectClass,
                        onSelectSubject = viewModel::selectSubject,
                        onSelectPattern = viewModel::selectPattern,
                        onTopicChange = viewModel::updateTopicFocus,
                        onSelectCount = viewModel::selectQuestionCount,
                        onGenerate = viewModel::generateMockTest
                    )
                }

                summary != null -> {
                    MockTestResultView(
                        state = state,
                        onReset = viewModel::resetToSetup,
                        onRetakeNew = viewModel::generateMockTest
                    )
                }

                else -> {
                    MockTestRunnerView(
                        state = state,
                        onSelectOption = viewModel::selectOption,
                        onClearOption = viewModel::clearOption,
                        onToggleReview = viewModel::toggleMarkForReview,
                        onGoToQuestion = viewModel::goToQuestion,
                        onOpenPalette = { showPaletteDialog = true },
                        onRequestSubmit = { showSubmitConfirm = true }
                    )
                }
            }
        }
    }

    if (showPaletteDialog && state.activeTest != null) {
        val total = state.activeTest!!.questions.size
        AlertDialog(
            onDismissRequest = { showPaletteDialog = false },
            title = { Text("Question Navigator (1–$total)") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(total) { idx ->
                            val answered = state.selectedAnswers.containsKey(idx)
                            val marked = idx in state.markedForReview
                            val isCurrent = idx == state.currentQuestionIndex
                            val bg = when {
                                isCurrent -> ElectricCyan
                                marked -> AmberPulse.copy(alpha = 0.35f)
                                answered -> CyberMint.copy(alpha = 0.32f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            Surface(
                                onClick = {
                                    viewModel.goToQuestion(idx)
                                    showPaletteDialog = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = bg,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) NavyVoid else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPaletteDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showSubmitConfirm) {
        val total = state.activeTest?.questions?.size ?: 0
        val attempted = state.selectedAnswers.size
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("Submit Mock Test?") },
            text = {
                Text("You have answered $attempted out of $total questions. Submit now to see your scorecard and AI solutions?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        viewModel.submitTest()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid)
                ) {
                    Text("Submit Test", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) {
                    Text("Continue Test")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MockTestSetupView(
    state: MockTestUiState,
    onSelectClass: (MockTestClassOption) -> Unit,
    onSelectSubject: (String) -> Unit,
    onSelectPattern: (MockTestPattern) -> Unit,
    onTopicChange: (String) -> Unit,
    onSelectCount: (Int) -> Unit,
    onGenerate: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GuardianCard(glowAccent = VioletAI) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.Quiz, contentDescription = null, tint = VioletAI, modifier = Modifier.size(28.dp))
                Column {
                    Text("Class-Wise 50-Question AI Mock Test", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Pick your Class, Subject & Pattern. Gemini generates 50 unique MCQs with solutions in 2 batches.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        GuardianCard(glowAccent = ElectricCyan) {
            Text("1. Select Class / Level", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MockTestClassOption.entries.forEach { option ->
                    FilterChip(
                        selected = state.selectedClass == option,
                        onClick = { onSelectClass(option) },
                        label = { Text(option.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("mock_class_${option.name.lowercase()}")
                    )
                }
            }
        }

        GuardianCard(glowAccent = CyberMint) {
            Text("2. Select Subject", style = MaterialTheme.typography.titleSmall, color = CyberMint)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MOCK_SUBJECTS.forEach { subject ->
                    FilterChip(
                        selected = state.subject == subject,
                        onClick = { onSelectSubject(subject) },
                        label = { Text(subject) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberMint.copy(alpha = 0.22f),
                            selectedLabelColor = CyberMint
                        )
                    )
                }
            }
        }

        GuardianCard(glowAccent = AmberPulse) {
            Text("3. Exam Pattern & Question Count", style = MaterialTheme.typography.titleSmall, color = AmberPulse)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MockTestPattern.entries.forEach { pat ->
                    FilterChip(
                        selected = state.pattern == pat,
                        onClick = { onSelectPattern(pat) },
                        label = { Text(pat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberPulse.copy(alpha = 0.22f),
                            selectedLabelColor = AmberPulse
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Questions:", style = MaterialTheme.typography.labelLarge)
                MOCK_COUNTS.forEach { count ->
                    FilterChip(
                        selected = state.questionCount == count,
                        onClick = { onSelectCount(count) },
                        label = { Text("$count Qs") },
                        modifier = Modifier.testTag("mock_count_$count")
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = state.topicFocus,
                onValueChange = onTopicChange,
                label = { Text("Chapter / Topic Focus (Optional, e.g. Electrostatics / Loops)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mock_topic_input")
            )
        }

        if (state.isGenerating) {
            GuardianCard(glowAccent = ElectricCyan) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp), color = ElectricCyan, strokeWidth = 3.dp)
                    Column {
                        Text("Generating AI Mock Test...", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                        Text(
                            text = state.progressLabel.ifBlank { "Contacting Gemini AI..." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Button(
            onClick = onGenerate,
            enabled = !state.isGenerating,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("mock_generate_button"),
            colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid)
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = "Generate ${state.questionCount}-Question Mock Test",
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MockTestRunnerView(
    state: MockTestUiState,
    onSelectOption: (Int, Int) -> Unit,
    onClearOption: (Int) -> Unit,
    onToggleReview: (Int) -> Unit,
    onGoToQuestion: (Int) -> Unit,
    onOpenPalette: () -> Unit,
    onRequestSubmit: () -> Unit
) {
    val test = state.activeTest ?: return
    val idx = state.currentQuestionIndex.coerceIn(0, test.questions.lastIndex)
    val q = test.questions[idx]
    val selectedOption = state.selectedAnswers[idx]
    val isMarked = idx in state.markedForReview
    val mins = state.remainingSeconds / 60
    val secs = state.remainingSeconds % 60

    Column(
        modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GuardianCard(glowAccent = ElectricCyan) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = test.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Question ${idx + 1} of ${test.questions.size} • ${q.topic.ifBlank { test.subject }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = AmberPulse, modifier = Modifier.size(18.dp))
                    Text(
                        text = String.format(java.util.Locale.US, "%02d:%02d", mins, secs),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AmberPulse
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (idx + 1).toFloat() / test.questions.size.coerceAtLeast(1).toFloat() },
                color = CyberMint,
                modifier = Modifier.fillMaxWidth().height(6.dp)
            )
        }

        if (test.isFromFallback && !test.fallbackReason.isNullOrBlank()) {
            Surface(
                color = AmberPulse.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Offline Practice Mode (${test.fallbackReason})",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberPulse,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GuardianCard {
                Text(
                    text = "Q${q.number}. ${q.question}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            q.options.forEachIndexed { optIdx, optionText ->
                val picked = selectedOption == optIdx
                val prefix = listOf("A", "B", "C", "D").getOrElse(optIdx) { "${optIdx + 1}" }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (picked) CyberMint.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        width = if (picked) 2.dp else 1.dp,
                        color = if (picked) CyberMint else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectOption(idx, optIdx) }
                        .testTag("mock_option_$optIdx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (picked) CyberMint else MaterialTheme.colorScheme.surface
                        ) {
                            Text(
                                text = prefix,
                                fontWeight = FontWeight.Bold,
                                color = if (picked) NavyVoid else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = optionText,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onToggleReview(idx) },
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(
                    Icons.Filled.Bookmark,
                    contentDescription = null,
                    tint = if (isMarked) AmberPulse else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(4.dp))
                Text(if (isMarked) "Marked" else "Review", maxLines = 1)
            }
            OutlinedButton(
                onClick = { onClearOption(idx) },
                enabled = selectedOption != null,
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Text("Clear", maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenPalette,
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Text("${state.selectedAnswers.size}/${test.questions.size}", maxLines = 1)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { onGoToQuestion(idx - 1) },
                enabled = idx > 0,
                modifier = Modifier.weight(1f).height(50.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(modifier = Modifier.size(4.dp))
                Text("Previous")
            }

            if (idx < test.questions.lastIndex) {
                Button(
                    onClick = { onGoToQuestion(idx + 1) },
                    modifier = Modifier.weight(1f).height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
                ) {
                    Text("Next", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.size(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            } else {
                Button(
                    onClick = onRequestSubmit,
                    modifier = Modifier.weight(1f).height(50.dp).testTag("mock_submit_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid)
                ) {
                    Text("Submit Test", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MockTestResultView(
    state: MockTestUiState,
    onReset: () -> Unit,
    onRetakeNew: () -> Unit
) {
    val test = state.activeTest ?: return
    val summary = state.scoreSummary ?: return

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GuardianCard(glowAccent = CyberMint) {
                Text("Mock Test Scorecard", style = MaterialTheme.typography.headlineSmall, color = CyberMint)
                Text(test.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("${summary.marksObtained} / ${summary.maxMarks}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("Score (${test.pattern.label})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${summary.accuracyPercent}%", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ElectricCyan)
                        Text("Accuracy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Correct: ${summary.correct}", color = CyberMint, fontWeight = FontWeight.SemiBold)
                    Text("Wrong: ${summary.wrong}", color = AlertCoral, fontWeight = FontWeight.SemiBold)
                    Text("Skipped: ${summary.totalQuestions - summary.attempted}", color = AmberPulse, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Change Class / Topic")
                }
                Button(
                    onClick = onRetakeNew,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = NavyVoid)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("New 50-Q Set", fontWeight = FontWeight.Bold)
                }
            }
        }

        itemsIndexed(test.questions) { idx, q ->
            val picked = state.selectedAnswers[idx]
            val isCorrect = picked == q.correctIndex
            val accent = when {
                picked == null -> AmberPulse
                isCorrect -> CyberMint
                else -> AlertCoral
            }
            GuardianCard(glowAccent = accent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Question ${q.number}", style = MaterialTheme.typography.labelLarge, color = accent)
                    Icon(
                        imageVector = if (isCorrect) Icons.Filled.CheckCircle else Icons.Filled.Close,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(q.question, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Your Answer: ${picked?.let { q.options.getOrNull(it) } ?: "Not attempted"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = accent
                )
                Text(
                    text = "Correct Answer: ${q.options.getOrNull(q.correctIndex).orEmpty()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = CyberMint,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Explanation: ${q.explanation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
