package com.studyguardian.ai.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.studyguardian.ai.domain.AiTeacherMode
import com.studyguardian.ai.domain.UiState
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.viewmodel.AiTeacherViewModel

@Composable
fun AiTeacherScreen(viewModel: AiTeacherViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var promptText by remember { mutableStateOf("") }
    val coreSubjects = listOf("Physics", "Chemistry", "Mathematics", "Biology")

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_ai_teacher_avatar),
                    contentDescription = "Gemini AI Teacher Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gemini AI Study Teacher",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Personal Gemini API Key • Verified facts separated from uncertain steps",
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricCyan
                    )
                }
            }

            // Subject Chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                coreSubjects.forEach { sub ->
                    FilterChip(
                        selected = state.selectedSubject == sub,
                        onClick = { viewModel.selectSubject(sub) },
                        label = { Text(sub) },
                        modifier = Modifier.testTag("teacher_sub_${sub.lowercase()}")
                    )
                }
            }

            // Mode Chips (11 specialized modes: Hindi, English, Step-by-Step, Hints, Quiz, Formulas, Mistakes, Notes, etc.)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiTeacherMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.selectedMode == mode,
                        onClick = { viewModel.selectMode(mode) },
                        label = { Text(mode.displayName) },
                        modifier = Modifier.testTag("teacher_mode_${mode.name.lowercase()}")
                    )
                }
            }

            // Status / Error Banner if offline or quota unavailable
            if (state.streamState is UiState.Error) {
                val err = state.streamState as UiState.Error
                GuardianCard(glowAccent = AmberPulse) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.WifiOff, contentDescription = null, tint = AmberPulse)
                        Text(
                            text = "${err.message} Offline reference card added below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberPulse
                        )
                    }
                }
            }

            // Chat / Streaming History
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.messages.isEmpty() && state.streamState is UiState.Idle) {
                    item {
                        GuardianCard(glowAccent = ElectricCyan) {
                            Text(
                                text = "Ask a ${state.selectedSubject} doubt or pick a mode above",
                                style = MaterialTheme.typography.titleMedium,
                                color = ElectricCyan
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "• Explain Gauss's Law step by step\n• Explain Organic SN1 vs SN2 in simple Hindi\n• Give me 3 JEE practice questions on Integration\n• List all Thermodynamics formulas & sign conventions",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                items(state.messages, key = { it.id }) { msg ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        GuardianCard(glowAccent = ElectricBlue) {
                            Text(
                                text = "${msg.subject} • ${msg.mode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            Text(
                                text = msg.userPrompt,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        GuardianCard(glowAccent = if (msg.isFromFallback) AmberPulse else ElectricCyan) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlowingStatusPill(
                                    text = if (msg.isFromFallback) "Offline Local Reference" else "Gemini AI Tutor",
                                    color = if (msg.isFromFallback) AmberPulse else ElectricCyan,
                                    icon = if (msg.isFromFallback) Icons.Filled.WifiOff else Icons.Filled.AutoAwesome
                                )
                            }
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = msg.aiResponse,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                // Live Streaming Card
                when (val s = state.streamState) {
                    is UiState.Loading -> {
                        item {
                            GuardianCard(glowAccent = ElectricCyan) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ElectricCyan)
                                    Text("Connecting to Gemini AI Tutor...", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    is UiState.Streaming -> {
                        item {
                            GuardianCard(glowAccent = ElectricCyan) {
                                GlowingStatusPill("Streaming Live...", ElectricCyan, Icons.Filled.AutoAwesome)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(s.partialText, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    else -> Unit
                }
            }

            // Input Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = { Text("Ask ${state.selectedSubject} (${state.selectedMode.displayName})...") },
                    maxLines = 3,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_teacher_input")
                )
                IconButton(
                    onClick = {
                        val q = promptText
                        promptText = ""
                        viewModel.askQuestion(q)
                    },
                    enabled = promptText.isNotBlank() && state.streamState !is UiState.Loading && state.streamState !is UiState.Streaming,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = ElectricCyan,
                        contentColor = NavyVoid
                    ),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("ai_teacher_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send question")
                }
            }
        }
    }
}
