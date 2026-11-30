package com.studyguardian.ai.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.VioletAI
import com.studyguardian.ai.domain.UiState
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.GuardianSubScreenTopBar
import com.studyguardian.ai.ui.components.MetricBadge
import com.studyguardian.ai.viewmodel.SessionGateState
import java.text.DateFormat
import java.util.Date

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
                subtitle = "No account, cloud sync, or Firebase connection",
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
                Text(
                    "Your profile, study progress, preferences and app settings stay on this device. No sign-in is required.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Online Gemini AI works only when you add your personal API key in AI Settings and have internet. Other local study tools remain available offline.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Button(onClick = onRefreshStatus, modifier = Modifier.fillMaxWidth()) {
                Text("Refresh local profile")
            }
            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                Text("Continue as Guest")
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
                title = "Admin tools unavailable",
                subtitle = "This Firebase/cloud account feature was removed",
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
                Text("There is no remote student database or server admin account in this build.")
            }
            OutlinedButton(onClick = onRefreshStatus) { Text("Refresh") }
        }
    }
}
