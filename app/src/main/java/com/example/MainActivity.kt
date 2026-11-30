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
import com.studyguardian.ai.navigation.StudyGuardianAppShell
import com.studyguardian.ai.studytube.StudyTubeShortcutHelper
import com.studyguardian.ai.ui.screens.GeminiApiSetupScreen
import com.studyguardian.ai.ui.screens.OnboardingScreen
import com.studyguardian.ai.ui.screens.SplashScreen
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

            AIStudyGuardianTheme(themeMode = settingsState.themeMode) {
                androidx.compose.runtime.LaunchedEffect(authViewModel) {
                    // App starts in local guest mode. No account or sign-in screen.
                    authViewModel.continueAsGuest()
                }

                when {
                    gateState.showSplash -> {
                        SplashScreen()
                    }
                    !gateState.aiKeyState.hasKey && !gateState.aiKeyState.setupSkipped && !apiStepDismissed -> {
                        GeminiApiSetupScreen(
                            viewModel = aiSettingsViewModel,
                            isFirstLaunchFlow = true,
                            onContinueOrSkip = { apiStepDismissed = true }
                        )
                    }
                    gateState.localProfile == null || gateState.localProfile?.onboardingCompleted != true -> {
                        OnboardingScreen(
                            initialName = "Guest Scholar",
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
