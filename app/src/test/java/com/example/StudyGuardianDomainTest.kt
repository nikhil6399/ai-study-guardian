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
import com.studyguardian.ai.domain.ScheduleMode
import com.studyguardian.ai.domain.UnknownContentRule
import com.studyguardian.ai.scheduler.ScheduleEngine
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
}
