package com.example

import com.studyguardian.ai.ai.LocalAiFallbackEngine
import com.studyguardian.ai.analytics.StudyAnalyticsCalculator
import com.studyguardian.ai.blocker.ContentClassifier
import com.studyguardian.ai.blocker.ShortsReelsDetector
import com.studyguardian.ai.data.AppRuleEntity
import com.studyguardian.ai.data.BlockedEventEntity
import com.studyguardian.ai.data.GuardianSettingsState
import com.studyguardian.ai.data.ScheduleSessionEntity
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.data.StudyLogEntity
import com.studyguardian.ai.data.SubjectEntity
import com.studyguardian.ai.domain.BreakPermissionMode
import com.studyguardian.ai.domain.ContentCategory
import com.studyguardian.ai.domain.MockTestPattern
import com.studyguardian.ai.domain.ScheduleMode
import com.studyguardian.ai.domain.UnknownContentRule
import com.studyguardian.ai.scheduler.ScheduleEngine
import com.studyguardian.ai.studytube.StudyTubeFilter
import com.studyguardian.ai.utils.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StudyGuardianDomainTest {

    @Test
    fun `midnight crossing duration and window detection work accurately`() {
        val start = 23 * 60 // 11:00 PM
        val end = 1 * 60 // 1:00 AM
        assertEquals(120, TimeUtils.sessionDurationMinutes(start, end))
        assertTrue(TimeUtils.isMinuteInWindow(23 * 60 + 30, start, end))
        assertTrue(TimeUtils.isMinuteInWindow(30, start, end))
        assertFalse(TimeUtils.isMinuteInWindow(14 * 60, start, end))
    }

    @Test
    fun `schedule engine detects overlapping sessions`() {
        val existing = listOf(
            ScheduleSessionEntity(
                id = 1,
                dayOfWeek = 1,
                startMinuteOfDay = 9 * 60,
                endMinuteOfDay = 10 * 60 + 30,
                subjectName = "Physics"
            )
        )
        val overlapping = ScheduleSessionEntity(
            id = 0,
            dayOfWeek = 1,
            startMinuteOfDay = 10 * 60,
            endMinuteOfDay = 11 * 60,
            subjectName = "Chemistry"
        )
        val nonOverlapping = ScheduleSessionEntity(
            id = 0,
            dayOfWeek = 1,
            startMinuteOfDay = 10 * 60 + 30,
            endMinuteOfDay = 11 * 60 + 30,
            subjectName = "Chemistry"
        )
        assertNotNull(ScheduleEngine.findOverlap(existing, overlapping))
        assertNull(ScheduleEngine.findOverlap(existing, nonOverlapping))
    }

    @Test
    fun `temporary schedule override takes precedence over regular schedule`() {
        val today = LocalDate.of(2026, 11, 16) // Monday
        val regular = ScheduleSessionEntity(
            id = 1, dayOfWeek = 1, startMinuteOfDay = 480, endMinuteOfDay = 540,
            subjectName = "Physics", scheduleType = "REGULAR"
        )
        val temp = ScheduleSessionEntity(
            id = 2, dayOfWeek = 1, startMinuteOfDay = 540, endMinuteOfDay = 600,
            subjectName = "Mock Test", scheduleType = "TEMPORARY", temporaryDateEpochDay = today.toEpochDay()
        )
        val resolved = ScheduleEngine.getEffectiveSessionsForDate(listOf(regular, temp), today, ScheduleMode.REGULAR)
        assertEquals(1, resolved.size)
        assertEquals("Mock Test", resolved.first().subjectName)
    }

    @Test
    fun `smart mode allows educational youtube lecture but blocks youtube shorts`() {
        val settings = GuardianSettingsState(
            protectionEnabled = true,
            smartModeEnabled = true,
            shortsBlockerEnabled = true,
            blockYoutubeShorts = true
        )
        val lectureDecision = ContentClassifier.classifyLocal(
            packageName = "com.google.android.youtube",
            appLabel = "YouTube",
            accessibleTexts = listOf("JEE Physics Electrostatics Lecture 1 - Physics Wallah"),
            viewIds = listOf("com.google.android.youtube:id/watch_player"),
            rules = emptyList(),
            settings = settings,
            isDuringBreak = false
        )
        assertFalse(lectureDecision.shouldBlock)
        assertEquals(ContentCategory.EDUCATIONAL, lectureDecision.category)

        val shortsDecision = ContentClassifier.classifyLocal(
            packageName = "com.google.android.youtube",
            appLabel = "YouTube",
            accessibleTexts = listOf("Funny Comedy Shorts"),
            viewIds = listOf("com.google.android.youtube:id/reel_player_page_container"),
            rules = emptyList(),
            settings = settings,
            isDuringBreak = false
        )
        assertTrue(shortsDecision.shouldBlock)
        assertTrue(shortsDecision.isShortFormVideo)
        assertEquals(ContentCategory.SHORT_FORM_VIDEOS, shortsDecision.category)

        val shortNotesLecture = ContentClassifier.classifyLocal(
            packageName = "com.google.android.youtube",
            appLabel = "YouTube",
            accessibleTexts = listOf("Physics Electrostatics Short Notes Revision"),
            viewIds = listOf("com.google.android.youtube:id/watch_player"),
            rules = emptyList(),
            settings = settings,
            isDuringBreak = false
        )
        assertFalse(shortNotesLecture.shouldBlock)
        assertFalse(shortNotesLecture.isShortFormVideo)
        assertEquals(ContentCategory.EDUCATIONAL, shortNotesLecture.category)
    }

    @Test
    fun `instagram reels detection and break messaging rules work properly`() {
        val settings = GuardianSettingsState(
            shortsBlockerEnabled = true,
            blockInstagramReels = true,
            breakPermissionMode = BreakPermissionMode.ALLOW_MESSAGING_ONLY,
            unknownContentRule = UnknownContentRule.ASK_REVIEW
        )
        val reels = ShortsReelsDetector.detectShortForm(
            packageName = "com.instagram.android",
            accessibleTexts = listOf("Reels"),
            viewIds = listOf("com.instagram.android:id/clips_viewer_view_pager"),
            settings = settings
        )
        assertTrue(reels.detected)

        val whatsappBreak = ContentClassifier.classifyLocal(
            packageName = "com.whatsapp",
            appLabel = "WhatsApp",
            accessibleTexts = emptyList(),
            viewIds = emptyList(),
            rules = emptyList(),
            settings = settings,
            isDuringBreak = true
        )
        assertFalse(whatsappBreak.shouldBlock)
    }

    @Test
    fun `analytics calculator computes streak and ignores false positives`() {
        val today = LocalDate.now().toEpochDay()
        val profile = StudentProfileEntity(name = "Aarav", dailyAvailableHours = 4f)
        val subjects = listOf(SubjectEntity(id = 1, name = "Physics", isSelected = true, chaptersTotal = 10, chaptersCompleted = 4))
        val logs = listOf(
            StudyLogEntity(id = 1, dateEpochDay = today, subjectName = "Physics", durationMinutes = 60, focusScore = 95),
            StudyLogEntity(id = 2, dateEpochDay = today - 1, subjectName = "Physics", durationMinutes = 45, focusScore = 90)
        )
        val blocked = listOf(
            BlockedEventEntity(id = 1, packageName = "com.instagram.android", appLabel = "Instagram", categoryName = "Short-form Videos", reason = "Reels", isFalsePositive = false, dateEpochDay = today),
            BlockedEventEntity(id = 2, packageName = "org.khanacademy.android", appLabel = "Khan Academy", categoryName = "Educational", reason = "Test", isFalsePositive = true, dateEpochDay = today)
        )

        val snap = StudyAnalyticsCalculator.compute(profile, subjects, logs, blocked, emptyList())
        assertEquals(60, snap.todayMinutes)
        assertEquals(180, snap.remainingTargetMinutes)
        assertEquals(2, snap.currentStreakDays)
        assertEquals(1, snap.blockedTodayCount)
        assertEquals(40, snap.revisionProgressPercent)
    }

    @Test
    fun `offline fallback timetable generates valid non-empty sessions`() {
        val proposal = LocalAiFallbackEngine.generateLocalTimetable(
            examTarget = "NEET UG",
            subjects = listOf("Physics", "Chemistry", "Biology"),
            weakSubjects = listOf("Physics"),
            dailyHours = 6f,
            preferredStartHour = 8,
            breakCount = 2,
            reason = "Offline"
        )
        assertTrue(proposal.isFromFallback)
        assertTrue(proposal.sessions.isNotEmpty())
        assertTrue(proposal.sessions.any { it.subjectName == "Physics" })
    }

    @Test
    fun `study tube filter blocks shorts and distracting queries while allowing study coding and tech`() {
        assertTrue(StudyTubeFilter.isShortsUrl("https://m.youtube.com/shorts/abc123"))
        assertFalse(StudyTubeFilter.isAllowedNavigationUrl("https://m.youtube.com/shorts/abc123"))
        assertFalse(StudyTubeFilter.isAllowedNavigationUrl("https://m.youtube.com/gaming"))
        assertTrue(StudyTubeFilter.isDistractingText("BGMI funny prank comedy"))

        assertFalse(StudyTubeFilter.isDistractingText("Kotlin Jetpack Compose Tutorial"))
        assertFalse(StudyTubeFilter.isDistractingText("Class 12 Physics Electrostatics Lecture"))
        assertTrue(StudyTubeFilter.isAllowedNavigationUrl("https://m.youtube.com/watch?v=xyz123"))
        assertTrue(StudyTubeFilter.isAllowedNavigationUrl("https://m.youtube.com/results?search_query=DSA+Java+Course"))
        assertFalse(StudyTubeFilter.isAllowedNavigationUrl("https://evil.example.com/phishing"))
    }

    @Test
    fun `offline mock test generator creates 50 unique numbered class wise questions`() {
        val mockTest = LocalAiFallbackEngine.generateLocalMockTest(
            classLabel = "Class 12",
            subject = "Physics",
            pattern = MockTestPattern.JEE_MAIN,
            topicFocus = "Full Syllabus",
            questionCount = 50,
            reason = "Offline test"
        )
        assertEquals(50, mockTest.questions.size)
        assertEquals(1, mockTest.questions.first().number)
        assertEquals(50, mockTest.questions.last().number)
        assertTrue(mockTest.questions.all { it.options.size == 4 && it.correctIndex in 0..3 })
        assertTrue(mockTest.questions.first().question.contains("Class 12"))
    }

    @Test
    fun `focus timer formats up to 12 hours and study tube blocks external app prompts while allowing optional login`() {
        assertEquals("25:00", TimeUtils.formatSecondsTimer(25 * 60))
        assertEquals("01:00:00", TimeUtils.formatSecondsTimer(60 * 60))
        assertEquals("12:00:00", TimeUtils.formatSecondsTimer(12 * 60 * 60))

        assertFalse(StudyTubeFilter.isAccountOrExternalPromptUrl("https://accounts.google.com/ServiceLogin"))
        assertTrue(StudyTubeFilter.isAllowedNavigationUrl("https://accounts.google.com/ServiceLogin"))
        assertTrue(StudyTubeFilter.isAccountOrExternalPromptUrl("intent://www.youtube.com/watch?v=123"))
        assertTrue(StudyTubeFilter.isAccountOrExternalPromptUrl("https://play.google.com/store/apps/details?id=com.google.android.youtube"))
        assertFalse(StudyTubeFilter.isDistractingText("Class 6 Science NCERT Full Chapter"))
        assertFalse(StudyTubeFilter.isDistractingText("UPSC Polity Laxmikanth Full Lecture"))
    }

    @Test
    fun `custom study and rest duration timetable includes meals, walks, and exact block lengths`() {
        val proposal = LocalAiFallbackEngine.generateLocalTimetable(
            examTarget = "JEE Main",
            subjects = listOf("Physics", "Mathematics"),
            weakSubjects = listOf("Physics"),
            dailyHours = 6f,
            preferredStartHour = 7,
            breakCount = 3,
            studyBlockMinutes = 90,
            restBlockMinutes = 20,
            reason = "Custom block test"
        )
        val firstStudy = proposal.sessions.first { !it.isBreak }
        assertEquals(90, firstStudy.endMinuteOfDay - firstStudy.startMinuteOfDay)
        assertTrue(proposal.sessions.any { it.isBreak && it.subjectName.contains("Breakfast", ignoreCase = true) })
        assertTrue(proposal.sessions.any { it.isBreak && it.subjectName.contains("Dinner", ignoreCase = true) })
        assertTrue(proposal.sessions.any { it.isBreak && it.subjectName.contains("Walk", ignoreCase = true) })
    }
}
