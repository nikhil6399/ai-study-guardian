package com.studyguardian.ai.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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
import com.google.firebase.auth.userProfileChangeRequest
import java.security.MessageDigest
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

data class SignInDiagnostics(
    val packageName: String = "",
    val firebaseProjectId: String = "Not configured",
    val webClientId: String = "Missing",
    val runtimeSha1: String = "Unavailable"
)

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
    val welcomeCompleted: Boolean = false,
    val diagnostics: SignInDiagnostics = SignInDiagnostics()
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
    private val diagnosticsSnapshot = resolveSignInDiagnostics(application)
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
            welcomeCompleted = welcomeDone || user != null || isGuest,
            diagnostics = diagnosticsSnapshot
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SessionGateState(diagnostics = diagnosticsSnapshot))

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
                val response = try {
                    val googleSignInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
                    val request = GetCredentialRequest.Builder()
                        .addCredentialOption(googleSignInOption)
                        .build()
                    credentialManager.getCredential(
                        context = activityContext,
                        request = request
                    )
                } catch (primaryErr: NoCredentialException) {
                    Log.w(AUTH_TAG, "Primary SignInWithGoogleOption returned NoCredentialException; retrying with filterByAuthorizedAccounts=false", primaryErr)
                    val googleIdOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(webClientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(googleIdOption)
                        .build()
                    credentialManager.getCredential(
                        context = activityContext,
                        request = fallbackRequest
                    )
                }
                handleCredentialResponse(firebaseAuth, response.credential)
            } catch (e: GetCredentialCancellationException) {
                Log.e(AUTH_TAG, "Google Sign-In cancelled/config error. Error type: ${e.type}, Message: ${e.errorMessage}", e)
                val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                authError.value = if (detail != null && !detail.contains("cancel", ignoreCase = true)) {
                    "Google Sign-In stopped (${e.type}: $detail). Check SHA-1/Web Client ID or use Start Locally."
                } else {
                    "Sign-in was cancelled. Select a Google account or use 'Start Locally' without Firebase."
                }
            } catch (e: NoCredentialException) {
                Log.e(AUTH_TAG, "No Google credentials. Error type: ${e.type}, Message: ${e.errorMessage}", e)
                authError.value = "No Google account found on this device. Add one in Settings or use 'Start Locally'."
            } catch (e: GetCredentialException) {
                Log.e(AUTH_TAG, "Credential Manager error. Error type: ${e.type}, Message: ${e.errorMessage}", e)
                authError.value = e.errorMessage?.toString()
                    ?: e.localizedMessage
                    ?: "Google Sign-In failed. Please try again or use 'Start Locally'."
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

    fun signInWithEmail(email: String, password: String) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            authError.value = "Please enter a valid Gmail or email address."
            return
        }
        if (password.length < 6) {
            authError.value = "Password must be at least 6 characters."
            return
        }
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            authError.value = "Firebase is not configured in this APK. Use 'Start Locally' or add google-services.json."
            return
        }
        if (authBusy.value) return

        viewModelScope.launch {
            authBusy.value = true
            clearMessages()
            try {
                val res = firebaseAuth.signInWithEmailAndPassword(cleanEmail, password).await()
                val user = res.user
                if (user != null) {
                    guardianRepo.setGuestMode(false)
                    emailVerifiedOverride.value = user.isEmailVerified
                    syncedUid = user.uid
                    syncAccountAndAdminOnAuth(user)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AUTH_TAG, "Email sign-in failed", e)
                authError.value = mapEmailAuthError(e)
            } finally {
                authBusy.value = false
            }
        }
    }

    fun createAccountWithEmail(name: String, email: String, password: String) {
        val cleanEmail = email.trim()
        val cleanName = name.trim().ifBlank { "Student" }
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            authError.value = "Please enter a valid Gmail or email address."
            return
        }
        if (password.length < 6) {
            authError.value = "Password must be at least 6 characters."
            return
        }
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            authError.value = "Firebase is not configured in this APK. Use 'Start Locally' or add google-services.json."
            return
        }
        if (authBusy.value) return

        viewModelScope.launch {
            authBusy.value = true
            clearMessages()
            try {
                val res = firebaseAuth.createUserWithEmailAndPassword(cleanEmail, password).await()
                val user = res.user
                if (user != null) {
                    runCatching {
                        user.updateProfile(userProfileChangeRequest { displayName = cleanName }).await()
                    }
                    runCatching { user.sendEmailVerification().await() }
                    guardianRepo.setGuestMode(false)
                    emailVerifiedOverride.value = user.isEmailVerified
                    syncedUid = user.uid
                    syncAccountAndAdminOnAuth(user)
                    authFeedback.value = "Account created for $cleanEmail! Check your Gmail inbox for verification link."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AUTH_TAG, "Email account creation failed", e)
                authError.value = mapEmailAuthError(e)
            } finally {
                authBusy.value = false
            }
        }
    }

    fun sendPasswordReset(email: String) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            authError.value = "Enter your Gmail / email address first to receive a password reset link."
            return
        }
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            authError.value = "Firebase is not configured in this APK."
            return
        }
        if (authBusy.value) return

        viewModelScope.launch {
            authBusy.value = true
            clearMessages()
            try {
                firebaseAuth.sendPasswordResetEmail(cleanEmail).await()
                authFeedback.value = "Password reset link sent to $cleanEmail."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AUTH_TAG, "Password reset failed", e)
                authError.value = mapEmailAuthError(e)
            } finally {
                authBusy.value = false
            }
        }
    }

    private fun mapEmailAuthError(e: Exception): String {
        val msg = e.localizedMessage.orEmpty()
        return when {
            msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
                msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                "Enable Email/Password provider in Firebase Console → Authentication → Sign-in method (for project: ${diagnosticsSnapshot.firebaseProjectId})."
            msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
                msg.contains("wrong-password", ignoreCase = true) ->
                "Incorrect email or password. Use Forgot Password or check your Gmail address."
            msg.contains("EMAIL_EXISTS", ignoreCase = true) ||
                msg.contains("already in use", ignoreCase = true) ->
                "This Gmail address already has an account. Switch to Sign In instead."
            else -> msg.ifBlank { "Email authentication failed. Please try again." }
        }
    }

    @SuppressLint("DiscouragedApi")
    @Suppress("DEPRECATION")
    private fun resolveSignInDiagnostics(context: Context): SignInDiagnostics {
        val pkg = context.packageName
        val projectId = runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) FirebaseApp.initializeApp(context)
            FirebaseApp.getApps(context).firstOrNull()?.options?.projectId
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Not configured"

        val webClient = resolveWebClientId(context) ?: "Missing"

        val sha1 = runCatching {
            val pm = context.packageManager
            val rawSigBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                val certs = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo?.signingCertificateHistory
                }
                certs?.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            }
            if (rawSigBytes != null) {
                val digest = MessageDigest.getInstance("SHA-1").digest(rawSigBytes)
                digest.joinToString(":") { String.format(java.util.Locale.US, "%02X", it) }
            } else {
                "Unavailable"
            }
        }.getOrDefault("Unavailable")

        return SignInDiagnostics(
            packageName = pkg,
            firebaseProjectId = projectId,
            webClientId = webClient,
            runtimeSha1 = sha1
        )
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
