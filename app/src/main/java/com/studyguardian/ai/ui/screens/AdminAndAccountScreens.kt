package com.studyguardian.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.GuardianSubScreenTopBar
import com.studyguardian.ai.viewmodel.SessionGateState

@Composable
fun FirebaseAccountScreen(
    sessionState: SessionGateState,
    onRefreshStatus: () -> Unit,
    onSignOut: () -> Unit,
    onSignInRequested: () -> Unit = {},
    onOpenAdminDashboard: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            GuardianSubScreenTopBar(
                title = "Local Student Profile",
                subtitle = "No login, Firebase or cloud account",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GuardianCard(glowAccent = CyberMint) {
                Text("Guest / Local Mode", style = MaterialTheme.typography.titleLarge, color = CyberMint)
                Text("Your student profile, study progress and settings are stored on this device.")
                Text("No account is created and no account data is sent to a cloud database.")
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

@Composable
fun AdminRouteScreen(
    sessionState: SessionGateState,
    onRefreshStatus: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            GuardianSubScreenTopBar(
                title = "Admin tools removed",
                subtitle = "This app now works without remote accounts",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GuardianCard(glowAccent = AmberPulse) {
                Text("Local-only app", style = MaterialTheme.typography.titleLarge)
                Text("Remote user management and server admin controls are not available without a cloud service.")
            }
            OutlinedButton(onClick = onRefreshStatus) { Text("Refresh local session") }
        }
    }
}
