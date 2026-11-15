package com.studyguardian.ai.repository

import com.example.base.FirestoreEmulatorTestBase
import com.google.firebase.firestore.FirebaseFirestoreException
import com.studyguardian.ai.data.StudentProfileEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentAccountRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun ensureAccountAndSaveProfile_authenticatedStudent_succeeds() = runBlocking {
        val aliceEmail = uniqueEmail("alice")
        val uid = signInTestUser(aliceEmail)
        val repo = StudentAccountRepository(firestore)

        val ensured = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.ensureAccountOnSignIn(
                uid = uid,
                displayName = "Alice",
                email = aliceEmail,
                existingLocal = null
            )
        }
        assertTrue("ensureAccountOnSignIn failed: ${ensured.exceptionOrNull()}", ensured.isSuccess)
        val account = ensured.getOrThrow()
        assertEquals(uid, account.uid)
        assertEquals(StudentCloudAccount.STATUS_ACTIVE, account.accountStatus)

        val saveResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.saveStudentProfile(
                uid = uid,
                email = aliceEmail,
                profile = StudentProfileEntity(
                    name = "Alice Topper",
                    classLevel = "CLASS_12",
                    examTarget = "JEE_ADVANCED",
                    dailyAvailableHours = 8.0f,
                    targetExamDateEpochDay = 20700L,
                    preferredLanguage = "ENGLISH",
                    preferredStudyTime = "MORNING",
                    onboardingCompleted = true
                )
            )
        }
        assertTrue("saveStudentProfile failed: ${saveResult.exceptionOrNull()}", saveResult.isSuccess)

        val fetched = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeUserAccount(uid).first { it != null && it.name == "Alice Topper" }
        }
        assertNotNull(fetched)
        assertEquals("JEE_ADVANCED", fetched?.examTarget)
    }

    @Test
    fun crossUserAccess_authenticatedBobReadingAlice_failsWithPermissionDenied() = runBlocking {
        val aliceEmail = uniqueEmail("alice")
        val bobEmail = uniqueEmail("bob")
        val aliceUid = signInTestUser(aliceEmail)
        val aliceRepo = StudentAccountRepository(firestore)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.ensureAccountOnSignIn(aliceUid, "Alice", aliceEmail, null).getOrThrow()
        }

        signInTestUser(bobEmail)
        val bobRepo = StudentAccountRepository(firestore)

        val readResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.getUserAccount(aliceUid)
        }
        assertTrue("Expected failure reading Alice doc as Bob", readResult.isFailure)
        val fsEx = readResult.exceptionOrNull()?.unwrapFirestoreException()
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
    }

    @Test
    fun unauthenticatedAccess_observeUserAccount_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(uniqueEmail("alice_unauth"))
        auth.signOut()
        val repo = StudentAccountRepository(firestore)

        var caught: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repo.observeUserAccount(aliceUid).first()
            }
        } catch (t: Throwable) {
            caught = t
        }
        assertNotNull(caught)
        val fsEx = caught?.unwrapFirestoreException()
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
    }

    @Test
    fun studentCannotPromoteSelfToAdmin_orListAllUsers() = runBlocking {
        val aliceUid = signInTestUser(uniqueEmail("alice_admin_check"))
        val repo = StudentAccountRepository(firestore)

        assertFalse(withTimeout(DEFAULT_TIMEOUT_MS) { repo.checkIsAdmin(aliceUid) })

        var adminWriteError: Throwable? = null
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("admins").document(aliceUid)
                    .set(mapOf("uid" to aliceUid, "role" to "owner"))
                    .await()
            }
        } catch (t: Throwable) {
            adminWriteError = t
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            adminWriteError?.unwrapFirestoreException()?.code
        )

        var listError: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repo.observeAllStudentsForAdmin().first()
            }
        } catch (t: Throwable) {
            listError = t
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            listError?.unwrapFirestoreException()?.code
        )
    }

    private fun uniqueEmail(prefix: String): String =
        "$prefix.${java.util.UUID.randomUUID().toString().take(8)}@test.com"

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 8000L
        const val FLOW_TIMEOUT_MS = 5000L
    }
}
