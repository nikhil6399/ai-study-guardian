package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.AIStudyGuardianTheme
import com.google.firebase.FirebaseApp
import com.studyguardian.ai.ai.configureAppCheck
import com.studyguardian.ai.navigation.StudyGuardianAppShell
import com.studyguardian.ai.studytube.StudyTubeShortcutHelper
import com.studyguardian.ai.ui.screens.AuthScreen
import com.studyguardian.ai.ui.screens.EmailVerificationScreen
import com.studyguardian.ai.ui.screens.GeminiApiSetupScreen
import com.studyguardian.ai.ui.screens.OnboardingScreen
import com.studyguardian.ai.ui.screens.SplashScreen
import com.studyguardian.ai.ui.screens.SuspendedAccountScreen
import com.studyguardian.ai.ui.screens.WelcomeScreen
import com.studyguardian.ai.viewmodel.AiSettingsViewModel
import com.studyguardian.ai.viewmodel.AuthSessionViewModel
import com.studyguardian.ai.viewmodel.GuardianViewModelFactory
import com.studyguardian.ai.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    private var pendingDestination by mutableStateOf<String?>(null)
    private var launchNonce by mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(StudyTubeShortcutHelper.EXTRA_OPEN_DEST)?.let { dest ->
            pendingDestination = dest
            launchNonce += 1
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)
        com.studyguardian.ai.ads.UnityAdsHelper.initialize(this)
        pendingDestination = intent?.getStringExtra(StudyTubeShortcutHelper.EXTRA_OPEN_DEST)

        enableEdgeToEdge()

        setContent {
            val factory = GuardianViewModelFactory(application)
            val mainViewModel: MainViewModel = viewModel(factory = factory)
            val authViewModel: AuthSessionViewModel = viewModel(factory = factory)
            val aiSettingsViewModel: AiSettingsViewModel = viewModel(factory = factory)

            val settingsState by mainViewModel.settingsState.collectAsStateWithLifecycle()
            val gateState by authViewModel.gateState.collectAsStateWithLifecycle()

            var apiStepDismissed by remember(gateState.firebaseUid, gateState.isGuestMode) { mutableStateOf(false) }
            val firebaseAiAvailable = remember {
                runCatching { FirebaseApp.getApps(applicationContext).isNotEmpty() }.getOrDefault(false)
            }

            AIStudyGuardianTheme(themeMode = settingsState.themeMode) {
                when {
                    gateState.showSplash -> {
                        SplashScreen()
                    }
                    gateState.firebaseUid == null && !gateState.isGuestMode -> {
                        if (!gateState.welcomeCompleted) {
                            WelcomeScreen(
                                onGetStarted = { authViewModel.proceedFromWelcome() },
                                onContinueAsGuest = { authViewModel.continueAsGuest() }
                            )
                        } else {
                            AuthScreen(
                                isBusy = gateState.isAuthBusy,
                                errorMessage = gateState.authErrorMessage,
                                feedbackMessage = gateState.authFeedbackMessage,
                                diagnostics = gateState.diagnostics,
                                onGoogleSignIn = { authViewModel.signInWithGoogle(this@MainActivity) },
                                onTrySilentSignIn = { authViewModel.trySilentGoogleSignIn(this@MainActivity) },
                                onContinueAsGuest = { authViewModel.continueAsGuest() },
                                onSignInLocally = { name -> authViewModel.signInLocally(name) },
                                onEmailSignIn = { email, pass -> authViewModel.signInWithEmail(email, pass) },
                                onEmailSignUp = { name, email, pass -> authViewModel.createAccountWithEmail(name, email, pass) },
                                onPasswordReset = { email -> authViewModel.sendPasswordReset(email) }
                            )
                        }
                    }
                    !gateState.isGuestMode && !gateState.isEmailVerified -> {
                        EmailVerificationScreen(
                            email = gateState.firebaseEmail,
                            isBusy = gateState.isAuthBusy,
                            feedbackMessage = gateState.authFeedbackMessage,
                            errorMessage = gateState.authErrorMessage,
                            onSendVerification = { authViewModel.sendEmailVerification() },
                            onRefreshStatus = { authViewModel.refreshUserAndAccountStatus() },
                            onSignOut = { authViewModel.signOut(this@MainActivity) }
                        )
                    }
                    !gateState.isGuestMode && gateState.cloudAccount?.isSuspended == true -> {
                        SuspendedAccountScreen(
                            email = gateState.firebaseEmail,
                            isBusy = gateState.isAuthBusy,
                            onRefreshStatus = { authViewModel.refreshUserAndAccountStatus() },
                            onSignOut = { authViewModel.signOut(this@MainActivity) }
                        )
                    }
                    !gateState.isGuestMode && !firebaseAiAvailable && !gateState.aiKeyState.hasKey && !gateState.aiKeyState.setupSkipped && !apiStepDismissed -> {
                        GeminiApiSetupScreen(
                            viewModel = aiSettingsViewModel,
                            isFirstLaunchFlow = true,
                            onContinueOrSkip = { apiStepDismissed = true }
                        )
                    }
                    gateState.localProfile == null || gateState.localProfile?.onboardingCompleted != true -> {
                        OnboardingScreen(
                            initialName = if (gateState.isGuestMode) "Guest Scholar" else gateState.firebaseDisplayName,
                            onComplete = { profile, selected, weak ->
                                authViewModel.completeStudentOnboarding(profile, selected, weak)
                            }
                        )
                    }
                    else -> {
                        StudyGuardianAppShell(
                            sessionState = gateState,
                            launchDestination = pendingDestination,
                            launchNonce = launchNonce,
                            onLaunchDestinationHandled = { pendingDestination = null },
                            onRefreshSession = { authViewModel.refreshUserAndAccountStatus() },
                            onSignOut = { authViewModel.signOut(this@MainActivity) },
                            onSignInRequested = { authViewModel.signInWithGoogle(this@MainActivity) }
                        )
                    }
                }
            }
        }
    }
}
