package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import com.google.firebase.firestore.FirebaseFirestore
import com.studyguardian.ai.ai.configureAppCheck
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.database.StudyGuardianDatabase
import com.studyguardian.ai.repository.StudentAccountRepository
import com.studyguardian.ai.repository.StudyGuardianContainer
import com.studyguardian.ai.viewmodel.AuthSessionViewModel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: StudyGuardianDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, StudyGuardianDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read app_name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AI Study Guardian", appName)
    }

    @Test
    fun `profile persists in Room database`() = runTest {
        val profile = StudentProfileEntity(
            name = "Priya",
            classLevel = "CLASS_12",
            examTarget = "NEET",
            dailyAvailableHours = 7.5f,
            onboardingCompleted = true
        )
        db.profileDao().upsertProfile(profile)
        val loaded = db.profileDao().getProfileOnce()
        assertNotNull(loaded)
        assertEquals("Priya", loaded?.name)
        assertEquals(7.5f, loaded?.dailyAvailableHours)
    }

    @Test
    fun `app startup initializes safely when Firebase is unconfigured`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        configureAppCheck(app, null)
        val repo = StudyGuardianContainer.getRepository(app)
        val keyStore = StudyGuardianContainer.getSecureKeyStore(app)
        val accountRepo = StudentAccountRepository(null as FirebaseFirestore?)
        val authViewModel = AuthSessionViewModel(
            application = app,
            guardianRepo = repo,
            accountRepo = accountRepo,
            keyStore = keyStore,
            auth = null
        )
        assertNotNull(authViewModel.gateState.value)
        assertFalse(authViewModel.gateState.value.isAdmin)
    }

    @Test
    fun `MainActivity boots cleanly through Splash and Welcome`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        shadowOf(Looper.getMainLooper()).idleFor(1500, TimeUnit.MILLISECONDS)
        assertFalse(activity.isFinishing)
        assertNotNull(RecaptchaAppCheckProviderFactory.getInstance(activity.getString(R.string.recaptcha_site_key)))
        controller.pause().stop().destroy()
    }

    @Test
    fun `continueAsGuest activates guest mode without login`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = StudyGuardianContainer.getRepository(app)
        val keyStore = StudyGuardianContainer.getSecureKeyStore(app)
        val accountRepo = StudentAccountRepository(null as FirebaseFirestore?)
        val authViewModel = AuthSessionViewModel(
            application = app,
            guardianRepo = repo,
            accountRepo = accountRepo,
            keyStore = keyStore,
            auth = null
        )

        repo.setGuestMode(true)
        authViewModel.continueAsGuest()
        shadowOf(Looper.getMainLooper()).idleFor(500, TimeUnit.MILLISECONDS)

        val state = authViewModel.gateState.value
        org.junit.Assert.assertTrue(state.welcomeCompleted)
        org.junit.Assert.assertTrue(state.isGuestMode)
        org.junit.Assert.assertNull(state.firebaseUid)
    }
}
