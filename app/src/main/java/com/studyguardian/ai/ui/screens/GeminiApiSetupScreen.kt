package com.studyguardian.ai.ui.screens

import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.VioletAI
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.GuardianSubScreenTopBar
import com.studyguardian.ai.viewmodel.AiSettingsViewModel
import com.studyguardian.ai.viewmodel.ApiKeyTestStatus

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiApiSetupScreen(
    viewModel: AiSettingsViewModel,
    isFirstLaunchFlow: Boolean,
    onContinueOrSkip: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val keyState by viewModel.keyState.collectAsStateWithLifecycle()
    val testStatus by viewModel.testStatus.collectAsStateWithLifecycle()

    var apiKeyInput by remember { mutableStateOf("") }
    var showKeyPlain by remember { mutableStateOf(false) }
    var isChangingKey by remember(keyState.hasKey) { mutableStateOf(!keyState.hasKey) }
    var showRemoveConfirm by remember { mutableStateOf(false) }

    val provider = viewModel.providers.first()

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        }
    }

    val content: @Composable (PaddingValues) -> Unit = { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        GlowingStatusPill("Personal BYOK AI", ElectricCyan, Icons.Filled.Key)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Connect Your Own AI",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Use your own API key. Your key, your control.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = ElectricCyan
                        )
                    }
                }

                // Provider Selector (Expandable Architecture)
                item {
                    GuardianCard(glowAccent = VioletAI) {
                        Text("AI Provider", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            viewModel.providers.forEach { p ->
                                FilterChip(
                                    selected = p.id == keyState.activeProviderId,
                                    onClick = { },
                                    label = { Text(p.displayName) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Provider: Google Gemini AI (official Gemini Developer API). More providers can be added to this registry without changing your study tools.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { openExternalUrl(provider.getApiKeyUrl) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("get_free_gemini_key_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Get Free Gemini API Key")
                            }
                            OutlinedButton(
                                onClick = { openExternalUrl(provider.pricingDocsUrl) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("check_api_pricing_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Check API Pricing")
                            }
                        }
                    }
                }

                // Stored Key Status (when saved)
                if (keyState.hasKey) {
                    item {
                        GuardianCard(glowAccent = if (keyState.quotaPaused) AmberPulse else CyberMint) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Personal Gemini Key Saved",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (keyState.quotaPaused) AmberPulse else CyberMint
                                    )
                                    Text(
                                        text = "Key: ${keyState.maskedKey}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (keyState.activeModel.isNotBlank()) {
                                        Text(
                                            text = "Active Model: ${keyState.activeModel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ElectricCyan
                                        )
                                    }
                                    keyState.lastTestedStatus?.let {
                                        Text(
                                            text = "Status: $it",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                GlowingStatusPill(
                                    text = if (keyState.quotaPaused) "Quota Paused" else "Active",
                                    color = if (keyState.quotaPaused) AmberPulse else CyberMint,
                                    icon = if (keyState.quotaPaused) Icons.Filled.Warning else Icons.Filled.CheckCircle
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { isChangingKey = !isChangingKey },
                                    modifier = Modifier.testTag("change_api_key_button")
                                ) {
                                    Text(if (isChangingKey) "Hide Editor" else "Change API Key")
                                }
                                if (keyState.quotaPaused) {
                                    OutlinedButton(onClick = { viewModel.resetQuotaPause() }) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("Resume Online AI")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { showRemoveConfirm = true },
                                    modifier = Modifier.testTag("remove_api_key_button")
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = null, tint = AlertCoral, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Remove API Key", color = AlertCoral)
                                }
                            }

                            if (!isFirstLaunchFlow && !isChangingKey) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = onContinueOrSkip,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
                                ) {
                                    Text("Done", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Input & Test / Save Controls
                if (isChangingKey || !keyState.hasKey) {
                    item {
                        GuardianCard(glowAccent = ElectricCyan) {
                            Text(
                                text = if (keyState.hasKey) "Update Personal API Key" else "Enter Your Gemini API Key",
                                style = MaterialTheme.typography.titleMedium,
                                color = ElectricCyan
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = {
                                    apiKeyInput = it
                                    viewModel.clearTestStatus()
                                },
                                label = { Text("Google Gemini API Key") },
                                placeholder = { Text("Paste your key from Google AI Studio") },
                                singleLine = true,
                                visualTransformation = if (showKeyPlain) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showKeyPlain = !showKeyPlain },
                                        modifier = Modifier.testTag("toggle_api_key_visibility")
                                    ) {
                                        Icon(
                                            imageVector = if (showKeyPlain) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showKeyPlain) "Hide API Key" else "Show API Key"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gemini_api_key_input")
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            when (val st = testStatus) {
                                is ApiKeyTestStatus.Testing -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ElectricCyan)
                                        Text("Testing connection & checking free-tier model availability...", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                is ApiKeyTestStatus.Success -> {
                                    Text(st.message, style = MaterialTheme.typography.bodySmall, color = CyberMint)
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                is ApiKeyTestStatus.Failure -> {
                                    Text(st.message, style = MaterialTheme.typography.bodySmall, color = AlertCoral)
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                ApiKeyTestStatus.Idle -> Unit
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.testConnection(apiKeyInput) },
                                    enabled = testStatus !is ApiKeyTestStatus.Testing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("test_api_key_button")
                                ) {
                                    Text("Test Connection")
                                }
                                Button(
                                    onClick = {
                                        viewModel.saveApiKey(apiKeyInput) {
                                            apiKeyInput = ""
                                            isChangingKey = false
                                            if (isFirstLaunchFlow) {
                                                onContinueOrSkip()
                                            }
                                        }
                                    },
                                    enabled = apiKeyInput.isNotBlank() && testStatus !is ApiKeyTestStatus.Testing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("save_api_key_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
                                ) {
                                    Text("Save API Key", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Continue or Skip button on first-launch setup
                if (isFirstLaunchFlow) {
                    item {
                        if (keyState.hasKey) {
                            Button(
                                onClick = onContinueOrSkip,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("continue_after_api_key_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid)
                            ) {
                                Text("Continue to Profile Setup", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    viewModel.skipForNow()
                                    onContinueOrSkip()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("skip_api_key_button")
                            ) {
                                Text("Skip for Now (Use Offline Study Mode)")
                            }
                        }
                    }
                }

                // Security & Storage Disclaimer
                item {
                    GuardianCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = CyberMint)
                            Text("On-Device Key Security & Isolation", style = MaterialTheme.typography.titleSmall, color = CyberMint)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "• Encrypted on-device using Android Keystore (AES-256-GCM).\n" +
                                "• Never uploaded to Firebase/Firestore or any developer server.\n" +
                                "• Never shared across students and never printed in logs or analytics.\n" +
                                "• Note: No client-side device storage can guarantee 100% immunity against extraction on rooted or compromised devices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (onBack != null && !isFirstLaunchFlow) {
        Scaffold(
            topBar = {
                GuardianSubScreenTopBar(
                    title = "AI Settings",
                    subtitle = "Manage your personal Gemini API key",
                    onBack = onBack
                )
            },
            content = content
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NavyVoid)
                .safeDrawingPadding()
        ) {
            content(PaddingValues(0.dp))
        }
    }

    if (showRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            title = { Text("Remove Personal API Key?") },
            text = {
                Text("This deletes your encrypted Gemini API key from this device. Offline study tools will continue working, and you can add a new key anytime.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeApiKey()
                        showRemoveConfirm = false
                        isChangingKey = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCoral)
                ) {
                    Text("Remove Key")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
