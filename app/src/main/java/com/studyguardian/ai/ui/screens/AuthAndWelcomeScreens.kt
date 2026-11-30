package com.studyguardian.ai.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studyguardian.ai.viewmodel.SignInDiagnostics
import com.example.R
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.VioletAI
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianCard

@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit,
    onContinueAsGuest: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyVoid)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_dashboard),
                    contentDescription = "AI Study Guardian Welcome",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.65f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(NavyVoid.copy(alpha = 0.25f), NavyVoid.copy(alpha = 0.9f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    GlowingStatusPill("JEE • NEET • BOARDS • DROPPER", ElectricCyan, Icons.Filled.Shield)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "AI Study Guardian",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            GuardianCard(glowAccent = ElectricCyan) {
                Text(
                    text = "Distraction-Free Study Protection",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricCyan
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Block Shorts, Reels & non-study apps during focus sessions while keeping educational apps accessible.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            GuardianCard(glowAccent = VioletAI) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = VioletAI)
                    Text("Your Own AI, Your Control", style = MaterialTheme.typography.titleMedium, color = VioletAI)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Connect your own personal Google Gemini API key encrypted locally with Android Keystore, or use offline local mode anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            GuardianCard(glowAccent = CyberMint) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = CyberMint)
                    Text("Verified Student Account", style = MaterialTheme.typography.titleMedium, color = CyberMint)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Sign in with Firebase Authentication to sync your academic profile safely. Personal API keys stay strictly on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onContinueAsGuest,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("welcome_guest_button")
                ) {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Guest Mode", fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = onGetStarted,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("welcome_get_started_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
                ) {
                    Text("Get Started", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.size(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun AuthScreen(
    isBusy: Boolean,
    errorMessage: String?,
    feedbackMessage: String?,
    diagnostics: SignInDiagnostics = SignInDiagnostics(),
    onGoogleSignIn: () -> Unit,
    onTrySilentSignIn: () -> Unit,
    onContinueAsGuest: () -> Unit = {},
    onSignInLocally: (String) -> Unit = {},
    onEmailSignIn: (String, String) -> Unit = { _, _ -> },
    onEmailSignUp: (String, String, String) -> Unit = { _, _, _ -> },
    onPasswordReset: (String) -> Unit = {}
) {
    LaunchedEffect(Unit) {
        onTrySilentSignIn()
    }

    val context = LocalContext.current
    var localName by remember { mutableStateOf("") }
    var gmailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var accountNameInput by remember { mutableStateOf("") }
    var isCreateAccountMode by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var copiedShaHint by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyVoid)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(ElectricBlue.copy(alpha = 0.2f))
                    .border(2.dp, ElectricCyan, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = "Sign In Emblem",
                    tint = ElectricCyan,
                    modifier = Modifier.size(40.dp)
                )
            }

            Text(
                text = "Student & Admin Sign In",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Sign in with Google, or log in locally without Firebase, or continue in Guest Mode.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (!errorMessage.isNullOrBlank()) {
                GuardianCard(glowAccent = AlertCoral) {
                    Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = AlertCoral)
                }
            }

            if (!feedbackMessage.isNullOrBlank()) {
                GuardianCard(glowAccent = CyberMint) {
                    Text(feedbackMessage, style = MaterialTheme.typography.bodySmall, color = CyberMint)
                }
            }

            GuardianCard(glowAccent = CyberMint) {
                Text(
                    text = "Offline Local Login (No Firebase Required)",
                    style = MaterialTheme.typography.titleMedium,
                    color = CyberMint
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Enter your name to log in locally and use all study protection features offline without Firebase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = localName,
                    onValueChange = { localName = it },
                    label = { Text("Your Name (नाम)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("local_name_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onSignInLocally(localName) },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("local_sign_in_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid)
                ) {
                    Icon(Icons.Filled.Person, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Start Locally (बिना Login/Firebase)", fontWeight = FontWeight.Bold)
                }
            }

            GuardianCard(glowAccent = ElectricCyan) {
                Text(
                    text = "Google Sign-In / Cloud Sync",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricCyan
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Optional Google Sign-In via Android Credential Manager.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onGoogleSignIn,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_sign_in_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NavyVoid, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.size(10.dp))
                        Text("Signing in...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Continue with Google", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onContinueAsGuest,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("continue_as_guest_button")
                ) {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Continue as Guest (गेस्ट मोड)", fontWeight = FontWeight.SemiBold)
                }
            }

            // Gmail / Email + Password Sign-In / Sign-Up Card (works even if One-Tap SHA-1 isn't matched)
            GuardianCard(glowAccent = VioletAI) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCreateAccountMode) "Create Gmail Account" else "Gmail / Email Sign-In",
                        style = MaterialTheme.typography.titleMedium,
                        color = VioletAI
                    )
                    TextButton(
                        onClick = { isCreateAccountMode = !isCreateAccountMode },
                        modifier = Modifier.testTag("toggle_email_auth_mode")
                    ) {
                        Text(
                            text = if (isCreateAccountMode) "Existing User? Sign In" else "New User? Sign Up",
                            color = ElectricCyan
                        )
                    }
                }
                Text(
                    text = "Sign in directly with your Gmail & password (does not fail on SHA-1 keystore mismatch).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (isCreateAccountMode) {
                    OutlinedTextField(
                        value = accountNameInput,
                        onValueChange = { accountNameInput = it },
                        label = { Text("Student Name") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gmail_name_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                OutlinedTextField(
                    value = gmailInput,
                    onValueChange = { gmailInput = it },
                    label = { Text("Gmail / Email Address") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gmail_email_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    label = { Text("Password (min 6 chars)") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gmail_password_input")
                )

                if (!isCreateAccountMode) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = { onPasswordReset(gmailInput) },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("gmail_forgot_password_button")
                        ) {
                            Text("Forgot Password?", color = AmberPulse)
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Button(
                    onClick = {
                        if (isCreateAccountMode) {
                            onEmailSignUp(accountNameInput, gmailInput, passwordInput)
                        } else {
                            onEmailSignIn(gmailInput, passwordInput)
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("gmail_submit_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = VioletAI, contentColor = NavyVoid)
                ) {
                    Icon(Icons.Filled.Email, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = if (isCreateAccountMode) "Create Account with Gmail" else "Sign In with Gmail",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Runtime Firebase Project & SHA-1 Diagnostics Card
            GuardianCard(glowAccent = AmberPulse) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDiagnostics = !showDiagnostics },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Firebase Project & SHA-1 Check",
                        style = MaterialTheme.typography.titleSmall,
                        color = AmberPulse
                    )
                    Icon(
                        imageVector = if (showDiagnostics) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Toggle Diagnostics",
                        tint = AmberPulse
                    )
                }
                if (showDiagnostics) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Project ID: ${diagnostics.firebaseProjectId}\n" +
                            "Package: ${diagnostics.packageName}\n" +
                            "Web Client ID: ${diagnostics.webClientId.take(36)}...\n" +
                            "APK Signing SHA-1:\n${diagnostics.runtimeSha1}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("APK SHA-1", diagnostics.runtimeSha1))
                            copiedShaHint = true
                        },
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(if (copiedShaHint) "SHA-1 Copied!" else "Copy APK SHA-1 Fingerprint")
                    }
                }
            }

            GuardianCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = AmberPulse)
                    Text("Account & Security Transparency", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• Stored in Firestore: UID, name, email, registration date, status, class & exam target.\n" +
                        "• Never stored in Firestore: passwords or personal Gemini API keys.\n" +
                        "• Admin access is verified strictly via server-managed Firebase UID allowlist rules.\n" +
                        "• If Google One-Tap shows cancelled, check that your APK SHA-1 above matches Firebase Console → Project Settings → Your Apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun EmailVerificationScreen(
    email: String,
    isBusy: Boolean,
    feedbackMessage: String?,
    errorMessage: String?,
    onSendVerification: () -> Unit,
    onRefreshStatus: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyVoid)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.MarkEmailRead,
                contentDescription = "Email Verification",
                tint = ElectricCyan,
                modifier = Modifier.size(56.dp)
            )
            Text("Verify Your Email", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(
                text = "Your account ($email) must verify its email address before accessing AI Study Guardian.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (!feedbackMessage.isNullOrBlank()) {
                GuardianCard(glowAccent = CyberMint) {
                    Text(feedbackMessage, style = MaterialTheme.typography.bodySmall, color = CyberMint)
                }
            }
            if (!errorMessage.isNullOrBlank()) {
                GuardianCard(glowAccent = AlertCoral) {
                    Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = AlertCoral)
                }
            }

            Button(
                onClick = onSendVerification,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("send_verification_email_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
            ) {
                Text("Send Verification Email", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onRefreshStatus,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("refresh_verification_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("I've Verified — Refresh Status")
            }

            OutlinedButton(
                onClick = onSignOut,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("verification_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Sign Out")
            }
        }
    }
}

@Composable
fun SuspendedAccountScreen(
    email: String,
    isBusy: Boolean,
    onRefreshStatus: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyVoid)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Block,
                contentDescription = "Account Suspended",
                tint = AlertCoral,
                modifier = Modifier.size(64.dp)
            )
            Text("Account Suspended", style = MaterialTheme.typography.headlineMedium, color = AlertCoral)
            GuardianCard(glowAccent = AlertCoral) {
                Text(
                    text = "Access for $email is currently suspended by the application administrator.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "If your account has been reactivated, tap Refresh Account Status below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onRefreshStatus,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NavyVoid)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Refresh Account Status", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onSignOut,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Sign Out")
            }
        }
    }
}
