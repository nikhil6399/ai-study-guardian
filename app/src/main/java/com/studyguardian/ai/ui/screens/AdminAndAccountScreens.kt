package com.studyguardian.ai.ui.screens

import android.app.Application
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
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.VioletAI
import com.google.firebase.firestore.FirebaseFirestore
import com.studyguardian.ai.domain.UiState
import com.studyguardian.ai.repository.StudentAccountRepository
import com.studyguardian.ai.repository.StudentCloudAccount
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.GuardianSubScreenTopBar
import com.studyguardian.ai.ui.components.MetricBadge
import com.studyguardian.ai.viewmodel.AdminDashboardViewModel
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
    val context = LocalContext.current
    val cloud = sessionState.cloudAccount
    val uid = sessionState.firebaseUid.orEmpty()
    val regDateFormatted = remember(cloud?.registrationDate) {
        cloud?.registrationDate?.toDate()?.let {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(it)
        } ?: "Synced on creation"
    }

    Scaffold(
        topBar = {
            GuardianSubScreenTopBar(
                title = if (sessionState.isGuestMode) "Student Profile • Guest Mode" else "Firebase Account",
                subtitle = if (sessionState.isGuestMode) "Offline student profile (bina login chal raha hai)" else "Verified student cloud identity & security",
                onBack = onBack
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (sessionState.isGuestMode) {
                    item {
                        GuardianCard(glowAccent = CyberMint) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Guest Mode (गेस्ट मोड)",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = CyberMint
                                        )
                                        Text(
                                            text = "Local offline student profile active",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    GlowingStatusPill(
                                        text = "OFFLINE OK",
                                        color = CyberMint
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Aap bina login ke Focus Timer, App Blocker, Study Music, AI Teacher, aur Study Planner use kar rahe hain. Data is device par safe hai.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Cloud backup, multi-device sync, aur Admin privileges ke liye aap kabhi bhi Google account se sign in kar sakte hain.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = onSignInRequested,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("guest_connect_google_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
                                ) {
                                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("Connect Google Account (Sign In)", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("account_logout_button"),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCoral)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("Exit Guest Mode (गेस्ट मोड बंद करें)", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    item {
                        GuardianCard(glowAccent = ElectricCyan) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cloud?.name?.ifBlank { sessionState.firebaseDisplayName }
                                            ?: sessionState.firebaseDisplayName.ifBlank { "Student" },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = ElectricCyan
                                    )
                                    Text(
                                        text = sessionState.firebaseEmail.ifBlank { cloud?.email ?: "No email" },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                GlowingStatusPill(
                                    text = cloud?.accountStatus ?: StudentCloudAccount.STATUS_ACTIVE,
                                    color = if (cloud?.isSuspended == true) AlertCoral else CyberMint
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Firebase UID", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(uid, style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Firebase UID", uid))
                                    Toast.makeText(context, "Firebase UID copied", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy UID", tint = ElectricCyan)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Email Verified: ${if (sessionState.isEmailVerified) "Yes" else "Pending"} • Registered: $regDateFormatted",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!sessionState.cloudSyncError.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(sessionState.cloudSyncError, style = MaterialTheme.typography.bodySmall, color = AmberPulse)
                            }
                        }
                    }

                    item {
                        GuardianCard(glowAccent = VioletAI, onClick = onOpenAdminDashboard, modifier = Modifier.testTag("account_admin_entry")) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = VioletAI)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (sessionState.isAdmin) "Owner Admin Dashboard" else "Admin Access & Setup",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (sessionState.isAdmin) "Manage registered students & account status"
                                        else "Owner-only access verified server-side by Firestore rules",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onRefreshStatus,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Sync Status")
                            }
                            Button(
                                onClick = onSignOut,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("account_logout_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = AlertCoral)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Logout", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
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
    val uid = sessionState.firebaseUid
    if (uid != null && sessionState.isAdmin) {
        val adminViewModel: AdminDashboardViewModel = viewModel(
            key = "admin_$uid",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) as Application
                    val accountRepo = com.studyguardian.ai.repository.StudyGuardianContainer.getStudentAccountRepository(app)
                    AdminDashboardViewModel(accountRepo, uid)
                }
            }
        )
        AdminDashboardScreen(viewModel = adminViewModel, onBack = onBack)
    } else {
        AdminAuthorizationGateScreen(
            uid = uid.orEmpty(),
            email = sessionState.firebaseEmail,
            onRefreshStatus = onRefreshStatus,
            onBack = onBack
        )
    }
}

@Composable
private fun AdminAuthorizationGateScreen(
    uid: String,
    email: String,
    onRefreshStatus: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    Scaffold(
        topBar = {
            GuardianSubScreenTopBar(
                title = "Admin Authorization",
                subtitle = "Owner-only access protected by Firestore Rules",
                onBack = onBack
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GuardianCard(glowAccent = AmberPulse) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = AmberPulse)
                            Text("Restricted to Verified Application Owner", style = MaterialTheme.typography.titleMedium, color = AmberPulse)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "The signed-in account ($email) is not listed in the server-protected /admins allowlist. Students can never promote themselves from the Android client.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                item {
                    GuardianCard(glowAccent = ElectricCyan) {
                        Text("Owner Initial Bootstrap Setup", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "1. Copy your verified Firebase UID below.\n" +
                                "2. Open Firebase Console → Firestore Database (named database) or run a trusted server-side Firebase Admin SDK script.\n" +
                                "3. Create document /admins/$uid with fields: { \"uid\": \"$uid\", \"role\": \"owner\" }.\n" +
                                "4. Tap Re-check Authorization below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(uid, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                            OutlinedButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Owner Firebase UID", uid))
                                Toast.makeText(context, "UID copied", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Copy UID")
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onRefreshStatus,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Re-check Admin Authorization", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminDashboardScreen(
    viewModel: AdminDashboardViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<StudentCloudAccount?>(null) }

    Scaffold(
        topBar = {
            GuardianSubScreenTopBar(
                title = "Admin Dashboard",
                subtitle = "Owner-verified student account management",
                onBack = onBack
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricBadge("Total Users", "${state.totalUsers}", ElectricCyan, Modifier.weight(1f))
                        MetricBadge("Active", "${state.activeUsers}", CyberMint, Modifier.weight(1f))
                        MetricBadge("Suspended", "${state.suspendedUsers}", AlertCoral, Modifier.weight(1f))
                    }
                }

                if (!state.actionMessage.isNullOrBlank()) {
                    item {
                        GuardianCard(glowAccent = ElectricBlue) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(state.actionMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = { viewModel.clearMessage() }) { Text("Dismiss") }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = { viewModel.updateSearchQuery(it) },
                        label = { Text("Search students by name or email") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_search_input")
                    )
                }

                when (val s = state.studentsState) {
                    is UiState.Loading -> {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = ElectricCyan)
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            GuardianCard(glowAccent = AlertCoral) {
                                Text(s.message, color = AlertCoral, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    is UiState.Success -> {
                        if (state.filteredStudents.isEmpty()) {
                            item {
                                GuardianCard {
                                    Text(
                                        text = if (state.searchQuery.isBlank()) "No registered students yet."
                                        else "No students matched \"${state.searchQuery}\".",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(state.filteredStudents, key = { it.uid }) { student ->
                                val regDate = remember(student.registrationDate) {
                                    student.registrationDate?.toDate()?.let {
                                        DateFormat.getDateInstance(DateFormat.MEDIUM).format(it)
                                    } ?: "Pending"
                                }
                                GuardianCard(glowAccent = if (student.isSuspended) AlertCoral else CyberMint) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(student.name.ifBlank { "Unnamed Student" }, style = MaterialTheme.typography.titleMedium)
                                            Text(student.email, style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                                            Text(
                                                text = "Registered: $regDate • ${student.classLevel} • ${student.examTarget}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "UID: ${student.uid}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        GlowingStatusPill(
                                            text = student.accountStatus,
                                            color = if (student.isSuspended) AlertCoral else CyberMint,
                                            icon = if (student.isSuspended) Icons.Filled.Block else Icons.Filled.CheckCircle
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { viewModel.toggleStudentStatus(student) },
                                            enabled = !state.isActionBusy,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("admin_toggle_status_${student.uid}")
                                        ) {
                                            Text(
                                                text = if (student.isSuspended) "Activate" else "Suspend",
                                                color = if (student.isSuspended) CyberMint else AmberPulse
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { pendingDelete = student },
                                            enabled = !state.isActionBusy,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("admin_delete_student_${student.uid}")
                                        ) {
                                            Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = AlertCoral, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.size(4.dp))
                                            Text("Delete", color = AlertCoral)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Student Account?") },
            text = {
                Text("This permanently deletes ${target.name} (${target.email}) from Firestore. Note: Firebase Auth user deletion requires Admin SDK on a trusted server.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteStudent(target)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCoral)
                ) {
                    Text("Delete Record")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}
