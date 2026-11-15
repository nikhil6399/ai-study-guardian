package com.studyguardian.ai.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.repository.GuardianRepository
import com.studyguardian.ai.repository.StudentAccountRepository
import com.studyguardian.ai.repository.StudentCloudAccount
import com.studyguardian.ai.repository.StudyGuardianContainer
import com.studyguardian.ai.repository.friendlyFirestoreMessage
import com.studyguardian.ai.security.PersonalAiKeyState
import com.studyguardian.ai.security.SecureAiKeyStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val AUTH_TAG = "Auth"

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

data class SessionGateState(
    val showSplash: Boolean = true,
    val firebaseUid: String? = null,
    val firebaseEmail: String = "",
    val firebaseDisplayName: String = "",
    val isEmailVerified: Boolean = false,
    val isAdmin: Boolean = false,
    val isGuestMode: Boolean = false,
    val cloudAccount: StudentCloudAccount? = null,
    val cloudSyncError: String? = null,
    val localProfile: StudentProfileEntity? = null,
    val aiKeyState: PersonalAiKeyState = PersonalAiKeyState(),
    val isAuthBusy: Boolean = false,
    val authFeedbackMessage: String? = null,
    val authErrorMessage: String? = null,
    val welcomeCompleted: Boolean = false
)

private fun resolveFirebaseAuthOrNull(context: Context): FirebaseAuth? {
    return runCatching {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            FirebaseApp.initializeApp(appCtx)
        }
        if (FirebaseApp.getApps(appCtx).isEmpty()) null else Firebase.auth
    }.getOrNull()
}

@OptIn(ExperimentalCoroutinesApi::class)
class AuthSessionViewModel(
    private val application: Application,
    private val guardianRepo: GuardianRepository,
    private val accountRepo: StudentAccountRepository,
    private val keyStore: SecureAiKeyStore,
    private val auth: FirebaseAuth? = resolveFirebaseAuthOrNull(application)
) : ViewModel() {

    private val splashElapsed = MutableStateFlow(false)
    private val welcomeCompleted = MutableStateFlow(auth?.currentUser != null)
    private val authBusy = MutableStateFlow(false)
    private val authFeedback = MutableStateFlow<String?>(null)
    private val authError = MutableStateFlow<String?>(null)
    private val emailVerifiedOverride = MutableStateFlow<Boolean?>(null)
    private val adminCheck = MutableStateFlow(false)
    private val cloudError = MutableStateFlow<String?>(null)
    @Volatile
    private var syncedUid: String? = null

    private val authUserFlow: StateFlow<FirebaseUser?> = (auth?.authStateFlow() ?: flowOf(null))
        .stateIn(viewModelScope, SharingStarted.Eagerly, auth?.currentUser)

    private val cloudAccountFlow: StateFlow<StudentCloudAccount?> = authUserFlow
        .flatMapLatest { user ->
            if (user == null) {
                syncedUid = null
                adminCheck.value = false
                cloudError.value = null
                emailVerifiedOverride.value = null
                flowOf(null)
            } else {
                welcomeCompleted.value = true
                emailVerifiedOverride.value = user.isEmailVerified
                if (syncedUid != user.uid) {
                    syncedUid = user.uid
                    viewModelScope.launch {
                        syncAccountAndAdminOnAuth(user)
                    }
                }
                accountRepo.observeUserAccount(user.uid)
                    .catch { err ->
                        cloudError.value = friendlyFirestoreMessage(err)
                        emit(null)
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val gateState: StateFlow<SessionGateState> = combine(
        splashElapsed,
        authUserFlow,
        cloudAccountFlow,
        guardianRepo.profileFlow,
        keyStore.state,
        authBusy,
        authFeedback,
        authError,
        welcomeCompleted,
        emailVerifiedOverride,
        adminCheck,
        cloudError,
        guardianRepo.guestModeFlow
    ) { values ->
        val splashDone = values[0] as Boolean
        val user = values[1] as FirebaseUser?
        val cloud = values[2] as StudentCloudAccount?
        val localProf = values[3] as StudentProfileEntity?
        val keyState = values[4] as PersonalAiKeyState
        val busy = values[5] as Boolean
        val feedback = values[6] as String?
        val error = values[7] as String?
        val welcomeDone = values[8] as Boolean
        val verifiedOverride = values[9] as Boolean?
        val isAdmin = values[10] as Boolean
        val fsError = values[11] as String?
        val isGuest = values[12] as Boolean

        SessionGateState(
            showSplash = !splashDone,
            firebaseUid = user?.uid,
            firebaseEmail = user?.email.orEmpty(),
            firebaseDisplayName = user?.displayName.orEmpty(),
            isEmailVerified = verifiedOverride ?: (user?.isEmailVerified ?: false),
            isAdmin = isAdmin,
            isGuestMode = isGuest && user == null,
            cloudAccount = cloud,
            cloudSyncError = fsError,
            localProfile = localProf,
            aiKeyState = keyState,
            isAuthBusy = busy,
            authFeedbackMessage = feedback,
            authErrorMessage = error,
            welcomeCompleted = welcomeDone || user != null || isGuest
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SessionGateState())

    init {
        viewModelScope.launch {
            delay(1000L)
            splashElapsed.value = true
        }
    }

    private suspend fun syncAccountAndAdminOnAuth(user: FirebaseUser) {
        val local = guardianRepo.profileFlow.firstOrNull()
        val ensured = accountRepo.ensureAccountOnSignIn(
            uid = user.uid,
            displayName = user.displayName.orEmpty(),
            email = user.email.orEmpty(),
            existingLocal = local
        )
        if (ensured.isSuccess) {
            cloudError.value = null
            val cloud = ensured.getOrNull()
            if (cloud != null && cloud.onboardingCompleted && (local == null || !local.onboardingCompleted)) {
                val subjects = guardianRepo.subjectsFlow.firstOrNull().orEmpty()
                val sel = subjects.filter { it.isSelected }.map { it.name }
                    .ifEmpty {
                        runCatching {
                            com.studyguardian.ai.domain.ExamTargetType.valueOf(cloud.examTarget).defaultSubjects
                        }.getOrDefault(listOf("Physics", "Chemistry", "Mathematics"))
                    }
                val weak = subjects.filter { it.isWeak }.map { it.name }
                guardianRepo.saveProfileAndSeedSubjects(cloud.toLocalEntity(), sel, weak)
            }
        } else {
            cloudError.value = ensured.exceptionOrNull()?.let { friendlyFirestoreMessage(it) }
        }
        adminCheck.value = accountRepo.checkIsAdmin(user.uid)
    }

    fun proceedFromWelcome() {
        welcomeCompleted.value = true
        clearMessages()
    }

    fun continueAsGuest() {
        welcomeCompleted.value = true
        clearMessages()
        viewModelScope.launch {
            guardianRepo.setGuestMode(true)
        }
    }

    fun clearMessages() {
        authFeedback.value = null
        authError.value = null
    }

    fun signInLocally(name: String) {
        viewModelScope.launch {
            authBusy.value = true
            clearMessages()
            guardianRepo.setGuestMode(true)
            val profile = StudentProfileEntity(
                name = name.ifBlank { "Scholar" },
                onboardingCompleted = true
            )
            guardianRepo.saveProfileAndSeedSubjects(profile, listOf("Physics", "Chemistry", "Mathematics"), emptyList())
            welcomeCompleted.value = true
            authBusy.value = false
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        if (authBusy.value) return
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            signInLocally("Scholar")
            return
        }
        viewModelScope.launch {
            authBusy.value = true
            clearMessages()
            try {
                val webClientId = resolveWebClientId(activityContext)
                if (webClientId == null) {
                    authError.value = "Firebase Google Sign-In is not configured yet. Add FIREBASE_GOOGLE_SERVICES_JSON_BASE64 in GitHub Secrets (or app/google-services.json) and rebuild."
                    return@launch
                }
                val credentialManager = CredentialManager.create(activityContext)
                val googleSignInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleSignInOption)
                    .build()

                val response = credentialManager.getCredential(
                    context = activityContext,
                    request = request
                )
                handleCredentialResponse(firebaseAuth, response.credential)
            } catch (e: GetCredentialCancellationException) {
                Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
                authError.value = "Sign-in was cancelled. Please select a Google account to continue."
            } catch (e: NoCredentialException) {
                Log.w(AUTH_TAG, "No Google credentials available: ${e.message}", e)
                authError.value = "No Google account found on this device. Add a Google account in device settings."
            } catch (e: GetCredentialException) {
                Log.e(AUTH_TAG, "Credential Manager sign-in failed", e)
                authError.value = e.localizedMessage ?: "Google Sign-In failed. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(AUTH_TAG, "Firebase Google Sign-In failed", t)
                authError.value = t.localizedMessage ?: "Authentication failed. Please try again."
            } finally {
                authBusy.value = false
            }
        }
    }

    fun trySilentGoogleSignIn(activityContext: Context) {
        val firebaseAuth = auth ?: return
        if (firebaseAuth.currentUser != null || authBusy.value) return
        viewModelScope.launch {
            try {
                val webClientId = resolveWebClientId(activityContext) ?: return@launch
                val credentialManager = CredentialManager.create(activityContext)
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(true)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(true)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()
                val response = credentialManager.getCredential(
                    context = activityContext,
                    request = request
                )
                handleCredentialResponse(firebaseAuth, response.credential)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.d(AUTH_TAG, "Silent sign-in skipped: ${t.javaClass.simpleName}")
            }
        }
    }

    @SuppressLint("DiscouragedApi")
    private fun resolveWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId == 0) return null
        return context.getString(resId).takeIf { it.isNotBlank() }
    }

    private suspend fun handleCredentialResponse(
        firebaseAuth: FirebaseAuth,
        credential: androidx.credentials.Credential
    ) {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user
            if (user != null) {
                guardianRepo.setGuestMode(false)
                emailVerifiedOverride.value = user.isEmailVerified
                syncedUid = user.uid
                syncAccountAndAdminOnAuth(user)
            }
        } else {
            authError.value = "Unsupported credential type returned."
        }
    }

    fun sendEmailVerification() {
        val user = auth?.currentUser ?: return
        viewModelScope.launch {
            authBusy.value = true
            clearMessages()
            try {
                user.sendEmailVerification().await()
                authFeedback.value = "Verification link sent to ${user.email}. Check your inbox and tap Refresh."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                authError.value = e.localizedMessage ?: "Unable to send verification email right now."
            } finally {
                authBusy.value = false
            }
        }
    }

    fun refreshUserAndAccountStatus() {
        val user = auth?.currentUser ?: return
        viewModelScope.launch {
            authBusy.value = true
            clearMessages()
            try {
                user.reload().await()
                emailVerifiedOverride.value = user.isEmailVerified
                syncAccountAndAdminOnAuth(user)
                if (!user.isEmailVerified) {
                    authFeedback.value = "Email not verified yet. Please open the link in your inbox."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                authError.value = e.localizedMessage ?: "Unable to refresh account status."
            } finally {
                authBusy.value = false
            }
        }
    }

    fun completeStudentOnboarding(
        profile: StudentProfileEntity,
        selectedSubjects: List<String>,
        weakSubjects: List<String>
    ) {
        viewModelScope.launch {
            authBusy.value = true
            clearMessages()
            val completed = profile.copy(onboardingCompleted = true)
            guardianRepo.saveProfileAndSeedSubjects(completed, selectedSubjects, weakSubjects)
            val user = auth?.currentUser
            if (user != null) {
                val cloudResult = accountRepo.saveStudentProfile(
                    uid = user.uid,
                    email = user.email.orEmpty(),
                    profile = completed
                )
                if (cloudResult.isFailure) {
                    cloudError.value = cloudResult.exceptionOrNull()?.let { friendlyFirestoreMessage(it) }
                } else {
                    cloudError.value = null
                }
            }
            authBusy.value = false
        }
    }

    fun signOut(activityContext: Context) {
        viewModelScope.launch {
            authBusy.value = true
            clearMessages()
            try {
                guardianRepo.setGuestMode(false)
                welcomeCompleted.value = false
                runCatching {
                    CredentialManager.create(activityContext)
                        .clearCredentialState(ClearCredentialStateRequest())
                }
                auth?.signOut()
                adminCheck.value = false
                emailVerifiedOverride.value = null
                cloudError.value = null
            } finally {
                authBusy.value = false
            }
        }
    }
}
