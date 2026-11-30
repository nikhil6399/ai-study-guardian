package com.studyguardian.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyberMint
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.GuardianSubScreenTopBar
import com.studyguardian.ai.viewmodel.SessionGateState

@Composable
fun LocalStudentProfileScreen(
    sessionState: SessionGateState,
    onRefreshStatus: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            GuardianSubScreenTopBar(
                title = "Local Student Profile",
                subtitle = "No sign-in or cloud account",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GuardianCard(glowAccent = CyberMint) {
                Text(
                    sessionState.localProfile?.name?.ifBlank { "Guest Scholar" } ?: "Guest Scholar",
                    style = MaterialTheme.typography.titleLarge,
                    color = CyberMint
                )
                Text("Your study profile, progress, preferences and settings are stored locally on this device.")
                Text("No account is created and no account data is sent to a developer cloud database.")
            }
            Button(onClick = onRefreshStatus, modifier = Modifier.fillMaxWidth()) {
                Text("Refresh local profile")
            }
            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                Text("Continue in Local Mode")
            }
        }
    }
}
