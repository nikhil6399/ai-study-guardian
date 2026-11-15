package com.studyguardian.ai.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.studyguardian.ai.domain.ExamTargetType
import com.studyguardian.ai.domain.PreferredStudyTime
import com.studyguardian.ai.domain.StudentClassLevel
import com.studyguardian.ai.domain.StudyLanguage

@Entity(tableName = "student_profile")
data class StudentProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val classLevel: String = StudentClassLevel.CLASS_12.name,
    val examTarget: String = ExamTargetType.JEE_MAIN.name,
    val dailyAvailableHours: Float = 6.0f,
    val targetExamDateEpochDay: Long = 0L,
    val preferredLanguage: String = StudyLanguage.ENGLISH.name,
    val preferredStudyTime: String = PreferredStudyTime.MORNING.name,
    val onboardingCompleted: Boolean = false,
    val settingsPinCode: String = ""
)

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val isSelected: Boolean = true,
    val isWeak: Boolean = false,
    val targetHoursPerWeek: Float = 8.0f,
    val chaptersTotal: Int = 20,
    val chaptersCompleted: Int = 0,
    val questionsSolved: Int = 0,
    val mockTestsCompleted: Int = 0,
    val colorHex: Long = 0xFF00E5FF
)

@Entity(tableName = "schedule_sessions")
data class ScheduleSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dayOfWeek: Int, // 1 = Monday .. 7 = Sunday
    val startMinuteOfDay: Int, // 0 .. 1439
    val endMinuteOfDay: Int, // 0 .. 1439 (if < startMinuteOfDay, crosses midnight)
    val subjectName: String,
    val isBreak: Boolean = false,
    val isEnabled: Boolean = true,
    val scheduleType: String = "REGULAR", // REGULAR, WEEKEND, EXAM, TEMPORARY
    val temporaryDateEpochDay: Long? = null,
    val notes: String = "",
    val createdByAi: Boolean = false
)

@Entity(tableName = "study_logs")
data class StudyLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateEpochDay: Long,
    val subjectName: String,
    val durationMinutes: Int,
    val focusScore: Int = 100,
    val questionsSolved: Int = 0,
    val chaptersCompleted: Int = 0,
    val mockTestScore: String = "",
    val sessionType: String = "FOCUS", // FOCUS, SCHEDULED, MANUAL
    val timestampMillis: Long = System.currentTimeMillis(),
    val notes: String = ""
)

@Entity(tableName = "blocked_events")
data class BlockedEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val appLabel: String,
    val categoryName: String,
    val reason: String,
    val wasShortForm: Boolean = false,
    val isFalsePositive: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis(),
    val dateEpochDay: Long
)

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val ruleType: String, // ALLOWLIST, BLOCKLIST, EXCEPTION
    val categoryHint: String = "UNKNOWN",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "exam_countdowns")
data class ExamCountdownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val examName: String,
    val examDateEpochDay: Long,
    val targetScore: String,
    val preparationStatus: String = "In Progress",
    val weeklyGoalHours: Float = 30f,
    val revisionProgressPercent: Int = 0,
    val upcomingTargets: String = ""
)

@Entity(tableName = "study_plans")
data class StudyPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val planType: String, // DAILY, WEEKLY
    val title: String,
    val summary: String,
    val tasksJson: String,
    val breakRecommendation: String,
    val generatedAtMillis: Long = System.currentTimeMillis(),
    val isAiGenerated: Boolean = true
)

@Entity(tableName = "ai_chat_messages")
data class AiChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subject: String,
    val mode: String,
    val userPrompt: String,
    val aiResponse: String,
    val isFromFallback: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "missed_sessions")
data class MissedSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val scheduleSessionId: Long,
    val subjectName: String,
    val dateEpochDay: Long,
    val scheduledStartMinute: Int,
    val scheduledEndMinute: Int,
    val reason: String = "No recorded study activity during scheduled window",
    val acknowledged: Boolean = false
)

@Entity(tableName = "study_alarms")
data class StudyAlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val subjectName: String = "General Study",
    val hour: Int, // 0..23
    val minute: Int, // 0..59
    val repeatDaysMask: Int = 0, // Bit 0 = Mon .. Bit 6 = Sun; 0 = One-time alarm
    val isEnabled: Boolean = true,
    val vibrate: Boolean = true,
    val soundEnabled: Boolean = true,
    val snoozeMinutes: Int = 5,
    val autoStartFocusTimer: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)
