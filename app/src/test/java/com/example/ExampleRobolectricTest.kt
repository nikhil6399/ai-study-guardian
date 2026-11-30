package com.example

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.database.StudyGuardianDatabase
import com.studyguardian.ai.repository.StudyGuardianContainer
import com.studyguardian.ai.viewmodel.AuthSessionViewModel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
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
    fun `read app name from resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("AI Study Guardian", context.getString(R.string.app_name))
    }

    @Test
    fun `profile persists in Room database`() = runTest {
        val profile = StudentProfileEntity(
            name = "Student",
            classLevel = "CLASS_12",
            examTarget = "NEET",
            dailyAvailableHours = 7.5f,
            onboardingCompleted = true
        )
        db.profileDao().upsertProfile(profile)
        val loaded = db.profileDao().getProfileOnce()
        assertNotNull(loaded)
        assertEquals("Student", loaded?.name)
        assertEquals(7.5f, loaded?.dailyAvailableHours)
    }

    @Test
    fun `session always starts in local guest mode without remote identity`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = StudyGuardianContainer.getRepository(app)
        val keyStore = StudyGuardianContainer.getSecureKeyStore(app)
        val viewModel = AuthSessionViewModel(repo, keyStore)
        val state = viewModel.gateState.value
        assertNotNull(state)
        assertFalse(state.isAdmin)
        assertNull(state.firebaseUid)
        assertEquals(true, state.isGuestMode)
    }

    @Test
    fun `MainActivity boots without a remote account service`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        shadowOf(Looper.getMainLooper()).idleFor(1500, TimeUnit.MILLISECONDS)
        assertFalse(activity.isFinishing)
        controller.pause().stop().destroy()
    }
}
