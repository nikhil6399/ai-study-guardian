package com.studyguardian.ai.repository

import android.content.Context
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.domain.ExamTargetType
import com.studyguardian.ai.domain.PreferredStudyTime
import com.studyguardian.ai.domain.StudentClassLevel
import com.studyguardian.ai.domain.StudyLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@IgnoreExtraProperties
data class StudentCloudAccount(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    @ServerTimestamp val registrationDate: Timestamp? = null,
    val accountStatus: String = STATUS_ACTIVE,
    val classLevel: String = StudentClassLevel.CLASS_12.name,
    val examTarget: String = ExamTargetType.JEE_MAIN.name,
    val dailyAvailableHours: Double = 6.0,
    val targetExamDateEpochDay: Long = 0L,
    val preferredLanguage: String = StudyLanguage.ENGLISH.name,
    val preferredStudyTime: String = PreferredStudyTime.MORNING.name,
    val onboardingCompleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isSuspended: Boolean get() = accountStatus.equals(STATUS_SUSPENDED, ignoreCase = true)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "uid" to uid,
        "name" to name.ifBlank { "Student" },
        "email" to email.ifBlank { "student@unknown.local" },
        "registrationDate" to FieldValue.serverTimestamp(),
        "accountStatus" to STATUS_ACTIVE,
        "classLevel" to classLevel,
        "examTarget" to examTarget,
        "dailyAvailableHours" to dailyAvailableHours,
        "targetExamDateEpochDay" to targetExamDateEpochDay,
        "preferredLanguage" to preferredLanguage,
        "preferredStudyTime" to preferredStudyTime,
        "onboardingCompleted" to onboardingCompleted,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toProfileUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.ifBlank { "Student" },
        "email" to email.ifBlank { "student@unknown.local" },
        "classLevel" to classLevel,
        "examTarget" to examTarget,
        "dailyAvailableHours" to dailyAvailableHours,
        "targetExamDateEpochDay" to targetExamDateEpochDay,
        "preferredLanguage" to preferredLanguage,
        "preferredStudyTime" to preferredStudyTime,
        "onboardingCompleted" to onboardingCompleted,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toLocalEntity(): StudentProfileEntity = StudentProfileEntity(
        id = 1,
        name = name,
        classLevel = classLevel,
        examTarget = examTarget,
        dailyAvailableHours = dailyAvailableHours.toFloat(),
        targetExamDateEpochDay = targetExamDateEpochDay,
        preferredLanguage = preferredLanguage,
        preferredStudyTime = preferredStudyTime,
        onboardingCompleted = onboardingCompleted
    )

    companion object {
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_SUSPENDED = "SUSPENDED"
    }
}

class StudentAccountRepository(private val db: FirebaseFirestore?) {

    constructor(context: Context) : this(resolveFirestoreOrNull(context))

    private fun requireDbOrError(): FirebaseFirestore? = db

    fun observeUserAccount(uid: String): Flow<StudentCloudAccount?> {
        val firestore = requireDbOrError() ?: return flowOf(null)
        val docRef = firestore.collection(COLLECTION_USERS).document(uid)
        return docRef.snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(StudentCloudAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(fsErr ?: error, OperationType.GET, docRef.path)
                throw (fsErr ?: error)
            }
    }

    suspend fun getUserAccount(uid: String): Result<StudentCloudAccount?> {
        val firestore = requireDbOrError()
            ?: return Result.failure(IllegalStateException(FIREBASE_NOT_CONFIGURED_MSG))
        val docRef = firestore.collection(COLLECTION_USERS).document(uid)
        return try {
            val snap = docRef.get().await()
            val account = if (snap.exists()) {
                snap.toObject(StudentCloudAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun ensureAccountOnSignIn(
        uid: String,
        displayName: String,
        email: String,
        existingLocal: StudentProfileEntity?
    ): Result<StudentCloudAccount> {
        val firestore = requireDbOrError()
            ?: return Result.failure(IllegalStateException(FIREBASE_NOT_CONFIGURED_MSG))
        val docRef = firestore.collection(COLLECTION_USERS).document(uid)
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    StudentCloudAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: StudentCloudAccount(uid = uid, name = displayName, email = email)
                Result.success(existing)
            } else {
                val fresh = StudentCloudAccount(
                    uid = uid,
                    name = existingLocal?.name?.takeIf { it.isNotBlank() } ?: displayName.ifBlank { "Student" },
                    email = email.ifBlank { "student@unknown.local" },
                    accountStatus = StudentCloudAccount.STATUS_ACTIVE,
                    classLevel = existingLocal?.classLevel ?: StudentClassLevel.CLASS_12.name,
                    examTarget = existingLocal?.examTarget ?: ExamTargetType.JEE_MAIN.name,
                    dailyAvailableHours = (existingLocal?.dailyAvailableHours ?: 6.0f).toDouble(),
                    targetExamDateEpochDay = existingLocal?.targetExamDateEpochDay ?: 0L,
                    preferredLanguage = existingLocal?.preferredLanguage ?: StudyLanguage.ENGLISH.name,
                    preferredStudyTime = existingLocal?.preferredStudyTime ?: PreferredStudyTime.MORNING.name,
                    onboardingCompleted = existingLocal?.onboardingCompleted ?: false
                )
                docRef.set(fresh.toCreateMap()).await()
                val created = docRef.get().await().toObject(
                    StudentCloudAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: fresh
                Result.success(created)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveStudentProfile(
        uid: String,
        email: String,
        profile: StudentProfileEntity
    ): Result<Unit> {
        val firestore = requireDbOrError()
            ?: return Result.failure(IllegalStateException(FIREBASE_NOT_CONFIGURED_MSG))
        val docRef = firestore.collection(COLLECTION_USERS).document(uid)
        return try {
            val existingSnap = docRef.get().await()
            val account = StudentCloudAccount(
                uid = uid,
                name = profile.name.trim().ifBlank { "Student" },
                email = email.ifBlank { "student@unknown.local" },
                classLevel = profile.classLevel,
                examTarget = profile.examTarget,
                dailyAvailableHours = profile.dailyAvailableHours.toDouble(),
                targetExamDateEpochDay = profile.targetExamDateEpochDay,
                preferredLanguage = profile.preferredLanguage,
                preferredStudyTime = profile.preferredStudyTime,
                onboardingCompleted = profile.onboardingCompleted
            )
            if (existingSnap.exists()) {
                docRef.update(account.toProfileUpdateMap()).await()
            } else {
                docRef.set(account.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun checkIsAdmin(uid: String): Boolean {
        val firestore = requireDbOrError() ?: return false
        val docRef = firestore.collection(COLLECTION_ADMINS).document(uid)
        return try {
            docRef.get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            false
        }
    }

    fun observeAllStudentsForAdmin(): Flow<List<StudentCloudAccount>> {
        val firestore = requireDbOrError() ?: return flowOf(emptyList())
        val colRef = firestore.collection(COLLECTION_USERS)
        return colRef.snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    StudentCloudAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.registrationDate ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(fsErr ?: error, OperationType.LIST, colRef.path)
                throw (fsErr ?: error)
            }
    }

    suspend fun setStudentAccountStatus(targetUid: String, newStatus: String): Result<Unit> {
        require(newStatus == StudentCloudAccount.STATUS_ACTIVE || newStatus == StudentCloudAccount.STATUS_SUSPENDED)
        val firestore = requireDbOrError()
            ?: return Result.failure(IllegalStateException(FIREBASE_NOT_CONFIGURED_MSG))
        val docRef = firestore.collection(COLLECTION_USERS).document(targetUid)
        return try {
            docRef.update(
                mapOf(
                    "accountStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudentAccount(targetUid: String): Result<Unit> {
        val firestore = requireDbOrError()
            ?: return Result.failure(IllegalStateException(FIREBASE_NOT_CONFIGURED_MSG))
        val docRef = firestore.collection(COLLECTION_USERS).document(targetUid)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_ADMINS = "admins"
        private const val FIREBASE_NOT_CONFIGURED_MSG =
            "Firebase is not configured in this build. Set FIREBASE_GOOGLE_SERVICES_JSON_BASE64 secret or add app/google-services.json."

        private fun resolveFirestoreOrNull(context: Context): FirebaseFirestore? {
            return runCatching {
                val appCtx = context.applicationContext
                if (FirebaseApp.getApps(appCtx).isEmpty()) {
                    FirebaseApp.initializeApp(appCtx)
                }
                if (FirebaseApp.getApps(appCtx).isEmpty()) {
                    null
                } else {
                    val app = FirebaseApp.getInstance()
                    val databaseId = appCtx.getString(R.string.firestore_database_id)
                    if (app.options.projectId == "gen-lang-client-0649255927" && databaseId.isNotBlank()) {
                        FirebaseFirestore.getInstance(databaseId)
                    } else {
                        FirebaseFirestore.getInstance()
                    }
                }
            }.getOrNull()
        }
    }
}
