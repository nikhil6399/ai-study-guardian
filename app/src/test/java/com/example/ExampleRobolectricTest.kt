package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.database.StudyGuardianDatabase
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
}
