package com.studyguardian.ai.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.repository.GuardianRepository
import com.studyguardian.ai.repository.StudentAccountRepository
import com.studyguardian.ai.repository.StudentCloudAccount
import com.studyguardian.ai.security.PersonalAiKeyState
import com.studyguardian.ai.security.SecureAiKeyStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch

/** Account-free local session. Firebase Auth/cloud sync have intentionally been removed. */
data class SignInDiagnostics(
    val packageName: String = "",
    val firebaseProjectId: String = "Removed",
    val webClientId: String = "Not used",
    val runtimeSha1: String = "Not used"
)

data class SessionGateState(
    val showSplash: Boolean = true,
    val firebaseUid: String? = null,
    val firebaseEmail: String = "",
    val firebaseDisplayName: String = "",
    val isEmailVerified: Boolean = false,
    val isAdmin: Boolean = false,
    val isGuestMode: Boolean = true,
    val cloudAccount: StudentCloudAccount? = null,
    val cloudSyncError: String? = null,
    val localProfile: StudentProfileEntity? = null,
    val aiKeyState: PersonalAiKeyState = PersonalAiKeyState(),
    val isAuthBusy: Boolean = false,
    val authFeedbackMessage: String? = null,
    val authErrorMessage: String? = null,
    val welcomeCompleted: Boolean = true,
    val diagnostics: SignInDiagnostics = SignInDiagnostics()
)

class AuthSessionViewModel(
    private val application: Application,
    private val guardianRepo: GuardianRepository,
    @Suppress("UNUSED_PARAMETER") private val accountRepo: StudentAccountRepository,
    private val keyStore: SecureAiKeyStore
) : ViewModel() {
    private val splashElapsed = MutableStateFlow(false)
    private val feedback = MutableStateFlow<String?>(null)
    private val error = MutableStateFlow<String?>(null)
    private val busy = MutableStateFlow(false)

    private val baseGate = combine(
        splashElapsed,
        guardianRepo.profileFlow,
        keyStore.state,
        feedback,
        error
    ) { splash, profile, keyState, message, err ->
        SessionGateState(
            showSplash = !splash,
            isGuestMode = true,
            localProfile = profile,
            aiKeyState = keyState,
            authFeedbackMessage = message,
            authErrorMessage = err,
            welcomeCompleted = true
        )
    }

    val gateState = combine(baseGate, busy) { state, isBusy ->
        state.copy(isAuthBusy = isBusy)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SessionGateState())

    init {
        viewModelScope.launch {
            guardianRepo.setGuestMode(true)
            delay(700)
            splashElapsed.value = true
        }
    }

    fun proceedFromWelcome() = continueAsGuest()

    fun continueAsGuest() {
        clearMessages()
        viewModelScope.launch { guardianRepo.setGuestMode(true) }
    }

    fun clearMessages() {
        feedback.value = null
        error.value = null
    }

    fun signInLocally(name: String) {
        viewModelScope.launch {
            busy.value = true
            clearMessages()
            guardianRepo.setGuestMode(true)
            guardianRepo.saveProfileAndSeedSubjects(
                StudentProfileEntity(name = name.ifBlank { "Scholar" }, onboardingCompleted = true),
                listOf("Physics", "Chemistry", "Mathematics"),
                emptyList()
            )
            feedback.value = "Local student profile saved on this device."
            busy.value = false
        }
    }

    // Compatibility callbacks for older account UI. They never contact a server.
    fun signInWithGoogle(@Suppress("UNUSED_PARAMETER") activityContext: Context) {
        error.value = "Online sign-in has been removed. Your local profile is active."
    }
    fun trySilentGoogleSignIn(@Suppress("UNUSED_PARAMETER") activityContext: Context) = Unit
    fun signInWithEmail(@Suppress("UNUSED_PARAMETER") email: String, @Suppress("UNUSED_PARAMETER") password: String) {
        error.value = "Email accounts are disabled. Use the local profile on this device."
    }
    fun createAccountWithEmail(@Suppress("UNUSED_PARAMETER") name: String, @Suppress("UNUSED_PARAMETER") email: String, @Suppress("UNUSED_PARAMETER") password: String) {
        error.value = "Account creation is disabled. No Firebase account is required."
    }
    fun sendPasswordReset(@Suppress("UNUSED_PARAMETER") email: String) {
        error.value = "Password reset is unavailable because account sign-in was removed."
    }
    fun sendEmailVerification() = Unit
    fun refreshUserAndAccountStatus() = continueAsGuest()

    fun completeStudentOnboarding(profile: StudentProfileEntity, selectedSubjects: List<String>, weakSubjects: List<String>) {
        viewModelScope.launch {
            busy.value = true
            guardianRepo.setGuestMode(true)
            guardianRepo.saveProfileAndSeedSubjects(profile.copy(onboardingCompleted = true), selectedSubjects, weakSubjects)
            busy.value = false
        }
    }

    fun signOut(@Suppress("UNUSED_PARAMETER") activityContext: Context) {
        // Local-only mode has no remote identity to sign out of.
        continueAsGuest()
    }
}
