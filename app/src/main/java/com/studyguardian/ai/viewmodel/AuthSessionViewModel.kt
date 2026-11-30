package com.studyguardian.ai.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.repository.GuardianRepository
import com.studyguardian.ai.security.PersonalAiKeyState
import com.studyguardian.ai.security.SecureAiKeyStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch

/** Device-only session: no sign-in, remote identity, or cloud account. */
data class SessionGateState(
    val showSplash: Boolean = true,
    val isGuestMode: Boolean = true,
    val localProfile: StudentProfileEntity? = null,
    val aiKeyState: PersonalAiKeyState = PersonalAiKeyState(),
    val isAuthBusy: Boolean = false,
    val authFeedbackMessage: String? = null,
    val authErrorMessage: String? = null,
    val welcomeCompleted: Boolean = true
)

class AuthSessionViewModel(
    private val guardianRepo: GuardianRepository,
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

    fun refreshUserAndAccountStatus() = continueAsGuest()

    fun completeStudentOnboarding(
        profile: StudentProfileEntity,
        selectedSubjects: List<String>,
        weakSubjects: List<String>
    ) {
        viewModelScope.launch {
            busy.value = true
            guardianRepo.setGuestMode(true)
            guardianRepo.saveProfileAndSeedSubjects(
                profile.copy(onboardingCompleted = true),
                selectedSubjects,
                weakSubjects
            )
            busy.value = false
        }
    }

    fun signOut() = continueAsGuest()
}
