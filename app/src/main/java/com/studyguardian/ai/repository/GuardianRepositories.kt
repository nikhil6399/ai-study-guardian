package com.studyguardian.ai.repository

import android.content.Context
import com.studyguardian.ai.ai.AiStreamChunk
import com.studyguardian.ai.ai.AiStudyPlanResult
import com.studyguardian.ai.ai.GeminiAiService
import com.studyguardian.ai.security.SecureAiKeyStore
import com.studyguardian.ai.analytics.StudyAnalyticsSnapshot
import com.studyguardian.ai.data.AiChatMessageEntity
import com.studyguardian.ai.data.AppRuleEntity
import com.studyguardian.ai.data.BlockedEventEntity
import com.studyguardian.ai.data.ExamCountdownEntity
import com.studyguardian.ai.data.GuardianPreferences
import com.studyguardian.ai.data.GuardianSettingsState
import com.studyguardian.ai.data.MissedSessionEntity
import com.studyguardian.ai.data.ScheduleSessionEntity
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.data.StudyAlarmEntity
import com.studyguardian.ai.data.StudyLogEntity
import com.studyguardian.ai.data.StudyPlanEntity
import com.studyguardian.ai.data.SubjectEntity
import com.studyguardian.ai.database.StudyGuardianDatabase
import com.studyguardian.ai.domain.AiTeacherMode
import com.studyguardian.ai.domain.ExamTargetType
import com.studyguardian.ai.domain.FocusTimerUiState
import com.studyguardian.ai.domain.GeneratedMockTest
import com.studyguardian.ai.domain.GeneratedScheduleProposal
import com.studyguardian.ai.domain.MockTestPattern
import com.studyguardian.ai.utils.TimeUtils
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

class GuardianRepository(
    private val db: StudyGuardianDatabase,
    val preferences: GuardianPreferences,
    val aiService: GeminiAiService,
    val keyStore: SecureAiKeyStore
) {
    val profileFlow: Flow<StudentProfileEntity?> = db.profileDao().observeProfile()
    val subjectsFlow: Flow<List<SubjectEntity>> = db.subjectDao().observeSubjects()
    val scheduleFlow: Flow<List<ScheduleSessionEntity>> = db.scheduleDao().observeAllSessions()
    val studyLogsFlow: Flow<List<StudyLogEntity>> = db.studyLogDao().observeAllLogs()
    val blockedEventsFlow: Flow<List<BlockedEventEntity>> = db.blockerDao().observeBlockedEvents()
    val appRulesFlow: Flow<List<AppRuleEntity>> = db.blockerDao().observeAppRules()
    val examsFlow: Flow<List<ExamCountdownEntity>> = db.examCountdownDao().observeExams()
    val plansFlow: Flow<List<StudyPlanEntity>> = db.studyPlanDao().observePlans()
    val aiMessagesFlow: Flow<List<AiChatMessageEntity>> = db.aiChatDao().observeMessages()
    val missedSessionsFlow: Flow<List<MissedSessionEntity>> = db.missedSessionDao().observeMissedSessions()
    val alarmsFlow: Flow<List<StudyAlarmEntity>> = db.alarmDao().observeAlarms()
    val settingsFlow: Flow<GuardianSettingsState> = preferences.settingsFlow
    val timerFlow: Flow<FocusTimerUiState> = preferences.timerFlow
    val guestModeFlow: Flow<Boolean> = preferences.guestModeFlow

    suspend fun setGuestMode(enabled: Boolean) {
        preferences.setGuestMode(enabled)
    }

    suspend fun saveProfileAndSeedSubjects(
        profile: StudentProfileEntity,
        selectedSubjects: List<String>,
        weakSubjects: List<String>
    ) {
        db.profileDao().upsertProfile(profile)
        val existing = db.subjectDao().getSubjectsOnce()
        val palette = listOf(0xFF00E5FF, 0xFF2979FF, 0xFF00E676, 0xFF8C6EFF, 0xFFFFB300)

        if (existing.isEmpty()) {
            val allDefault = (ExamTargetType.entries.flatMap { it.defaultSubjects } + selectedSubjects).distinct()
            val entities = allDefault.mapIndexed { idx, name ->
                SubjectEntity(
                    name = name,
                    isSelected = selectedSubjects.any { it.equals(name, ignoreCase = true) },
                    isWeak = weakSubjects.any { it.equals(name, ignoreCase = true) },
                    targetHoursPerWeek = (profile.dailyAvailableHours * 7f / selectedSubjects.size.coerceAtLeast(1)).coerceIn(3f, 25f),
                    colorHex = palette[idx % palette.size]
                )
            }
            db.subjectDao().insertAll(entities)
        } else {
            existing.forEach { sub ->
                val isSel = selectedSubjects.any { it.equals(sub.name, ignoreCase = true) }
                val isWk = weakSubjects.any { it.equals(sub.name, ignoreCase = true) }
                db.subjectDao().upsertSubject(sub.copy(isSelected = isSel, isWeak = isWk))
            }
            selectedSubjects.forEachIndexed { idx, name ->
                if (existing.none { it.name.equals(name, ignoreCase = true) }) {
                    db.subjectDao().upsertSubject(
                        SubjectEntity(
                            name = name,
                            isSelected = true,
                            isWeak = weakSubjects.any { it.equals(name, ignoreCase = true) },
                            colorHex = palette[idx % palette.size]
                        )
                    )
                }
            }
        }

        // Seed default app rules if empty (popular study vs entertainment defaults, all editable by student)
        if (db.blockerDao().getAppRulesOnce().isEmpty()) {
            val defaults = listOf(
                AppRuleEntity("org.khanacademy.android", "Khan Academy", "ALLOWLIST", "EDUCATIONAL"),
                AppRuleEntity("xyz.penpencil.physicswala", "Physics Wallah", "ALLOWLIST", "EDUCATIONAL"),
                AppRuleEntity("com.unacademyapp", "Unacademy", "ALLOWLIST", "EDUCATIONAL"),
                AppRuleEntity("com.instagram.android", "Instagram", "BLOCKLIST", "SOCIAL_MEDIA"),
                AppRuleEntity("com.zhiliaoapp.musically", "TikTok", "BLOCKLIST", "SHORT_FORM_VIDEOS")
            )
            defaults.forEach { db.blockerDao().upsertAppRule(it) }
        }
    }

    suspend fun upsertSubject(subject: SubjectEntity) {
        db.subjectDao().upsertSubject(subject)
    }

    suspend fun deleteSubject(subject: SubjectEntity) {
        db.subjectDao().deleteSubject(subject)
    }

    suspend fun upsertScheduleSession(session: ScheduleSessionEntity) {
        db.scheduleDao().insertSession(session)
    }

    suspend fun deleteScheduleSession(id: Long) {
        db.scheduleDao().deleteSessionById(id)
    }

    suspend fun duplicateDaySchedule(sourceDay: Int, targetDay: Int, scheduleType: String) {
        val all = db.scheduleDao().getAllSessionsOnce()
        val sourceSlots = all.filter { it.dayOfWeek == sourceDay && it.scheduleType == scheduleType }
        if (sourceSlots.isEmpty()) return
        db.scheduleDao().deleteDaySchedule(targetDay, scheduleType)
        db.scheduleDao().insertAll(
            sourceSlots.map { it.copy(id = 0L, dayOfWeek = targetDay) }
        )
    }

    suspend fun setDayEnabled(dayOfWeek: Int, enabled: Boolean) {
        db.scheduleDao().setDayEnabled(dayOfWeek, enabled)
    }

    suspend fun activateAiScheduleProposal(proposal: GeneratedScheduleProposal, replaceRegular: Boolean) {
        if (replaceRegular) {
            db.scheduleDao().deleteByScheduleType("REGULAR")
        }
        val entities = proposal.sessions.map {
            ScheduleSessionEntity(
                dayOfWeek = it.dayOfWeek,
                startMinuteOfDay = it.startMinuteOfDay,
                endMinuteOfDay = it.endMinuteOfDay,
                subjectName = it.subjectName,
                isBreak = it.isBreak,
                isEnabled = true,
                scheduleType = "REGULAR",
                notes = it.notes,
                createdByAi = true
            )
        }
        db.scheduleDao().insertAll(entities)
    }

    suspend fun logStudySession(
        subjectName: String,
        durationMinutes: Int,
        focusScore: Int = 100,
        questionsSolved: Int = 0,
        chaptersCompleted: Int = 0,
        mockTestScore: String = "",
        sessionType: String = "FOCUS",
        notes: String = ""
    ) {
        db.studyLogDao().insertLog(
            StudyLogEntity(
                dateEpochDay = TimeUtils.currentEpochDay(),
                subjectName = subjectName,
                durationMinutes = durationMinutes,
                focusScore = focusScore,
                questionsSolved = questionsSolved,
                chaptersCompleted = chaptersCompleted,
                mockTestScore = mockTestScore,
                sessionType = sessionType,
                notes = notes
            )
        )
        // Update matching subject counters
        if (questionsSolved > 0 || chaptersCompleted > 0 || mockTestScore.isNotBlank()) {
            val subject = db.subjectDao().getSubjectsOnce()
                .firstOrNull { it.name.equals(subjectName, ignoreCase = true) }
            if (subject != null) {
                db.subjectDao().upsertSubject(
                    subject.copy(
                        questionsSolved = subject.questionsSolved + questionsSolved,
                        chaptersCompleted = (subject.chaptersCompleted + chaptersCompleted)
                            .coerceAtMost(subject.chaptersTotal),
                        mockTestsCompleted = subject.mockTestsCompleted + if (mockTestScore.isNotBlank()) 1 else 0
                    )
                )
            }
        }
    }

    suspend fun upsertExam(exam: ExamCountdownEntity) {
        db.examCountdownDao().upsertExam(exam)
    }

    suspend fun deleteExam(id: Long) {
        db.examCountdownDao().deleteExamById(id)
    }

    suspend fun upsertAppRule(rule: AppRuleEntity) {
        db.blockerDao().upsertAppRule(rule)
    }

    suspend fun deleteAppRule(packageName: String) {
        db.blockerDao().deleteAppRule(packageName)
    }

    suspend fun markBlockedEventFalsePositive(event: BlockedEventEntity) {
        db.blockerDao().markFalsePositive(event.id)
        db.blockerDao().upsertAppRule(
            AppRuleEntity(
                packageName = event.packageName,
                appLabel = event.appLabel,
                ruleType = "EXCEPTION",
                categoryHint = "EDUCATIONAL"
            )
        )
    }

    suspend fun acknowledgeMissedSession(id: Long) {
        db.missedSessionDao().acknowledge(id)
    }

    suspend fun saveAiChatMessage(message: AiChatMessageEntity) {
        db.aiChatDao().insertMessage(message)
    }

    fun streamAiTeacher(
        profile: StudentProfileEntity?,
        subject: String,
        mode: AiTeacherMode,
        question: String,
        weakSubjects: List<String>
    ): Flow<AiStreamChunk> = aiService.askTeacherStream(profile, subject, mode, question, weakSubjects)

    suspend fun generateAiTimetableProposal(
        examTarget: String,
        examDateLabel: String,
        selectedSubjects: List<String>,
        weakSubjects: List<String>,
        dailyHours: Float,
        preferredTimeLabel: String,
        preferredStartHour: Int,
        breakCount: Int,
        studyBlockMinutes: Int = 60,
        restBlockMinutes: Int = 15
    ): GeneratedScheduleProposal = aiService.generateTimetableProposal(
        examTarget, examDateLabel, selectedSubjects, weakSubjects,
        dailyHours, preferredTimeLabel, preferredStartHour, breakCount,
        studyBlockMinutes, restBlockMinutes
    )

    suspend fun generateAndSaveStudyPlan(
        profile: StudentProfileEntity?,
        subjects: List<SubjectEntity>,
        exams: List<ExamCountdownEntity>,
        snapshot: StudyAnalyticsSnapshot,
        planType: String
    ): AiStudyPlanResult {
        val result = aiService.generateStudyPlan(profile, subjects, exams, snapshot, planType)
        val arr = JSONArray(result.tasks)
        db.studyPlanDao().insertPlan(
            StudyPlanEntity(
                planType = planType,
                title = result.title,
                summary = result.summary,
                tasksJson = arr.toString(),
                breakRecommendation = result.breakRecommendation,
                isAiGenerated = !result.isFromFallback
            )
        )
        return result
    }

    suspend fun deleteStudyPlan(id: Long) {
        db.studyPlanDao().deletePlanById(id)
    }

    fun streamWeeklyAiReport(
        profile: StudentProfileEntity?,
        subjects: List<SubjectEntity>,
        snapshot: StudyAnalyticsSnapshot
    ): Flow<AiStreamChunk> = aiService.generateWeeklyReportStream(profile, subjects, snapshot)

    suspend fun generateClassMockTest(
        classLabel: String,
        subject: String,
        pattern: MockTestPattern,
        topicFocus: String,
        questionCount: Int,
        onProgress: (String) -> Unit = {}
    ): GeneratedMockTest = aiService.generateClassMockTest(
        classLabel = classLabel,
        subject = subject,
        pattern = pattern,
        topicFocus = topicFocus,
        questionCount = questionCount,
        onProgress = onProgress
    )

    suspend fun upsertAlarm(alarm: StudyAlarmEntity): Long {
        return db.alarmDao().upsertAlarm(alarm)
    }

    suspend fun setAlarmEnabled(id: Long, enabled: Boolean) {
        db.alarmDao().setAlarmEnabled(id, enabled)
    }

    suspend fun deleteAlarm(id: Long) {
        db.alarmDao().deleteAlarmById(id)
    }

    suspend fun getAlarmById(id: Long): StudyAlarmEntity? = db.alarmDao().getAlarmById(id)

    suspend fun getAlarmsOnce(): List<StudyAlarmEntity> = db.alarmDao().getAlarmsOnce()

    suspend fun deleteAllLocalData() {
        db.profileDao().clearAll()
        db.subjectDao().clearAll()
        db.scheduleDao().clearAll()
        db.studyLogDao().clearAll()
        db.blockerDao().clearEvents()
        db.blockerDao().clearRules()
        db.examCountdownDao().clearAll()
        db.studyPlanDao().clearAll()
        db.aiChatDao().clearAll()
        db.missedSessionDao().clearAll()
        db.alarmDao().clearAll()
        preferences.clearAllPreferences()
        keyStore.clearAllOnSignOutOrWipe()
    }
}

object StudyGuardianContainer {
    @Volatile
    private var repository: GuardianRepository? = null

    @Volatile
    private var secureKeyStore: SecureAiKeyStore? = null

    @Volatile
    private var studentAccountRepository: StudentAccountRepository? = null

    fun getSecureKeyStore(context: Context): SecureAiKeyStore {
        return secureKeyStore ?: synchronized(this) {
            secureKeyStore ?: SecureAiKeyStore(context.applicationContext).also { secureKeyStore = it }
        }
    }

    fun getStudentAccountRepository(context: Context): StudentAccountRepository {
        return studentAccountRepository ?: synchronized(this) {
            studentAccountRepository ?: StudentAccountRepository(context.applicationContext)
                .also { studentAccountRepository = it }
        }
    }

    fun getRepository(context: Context): GuardianRepository {
        return repository ?: synchronized(this) {
            repository ?: run {
                val appContext = context.applicationContext
                val keyStore = getSecureKeyStore(appContext)
                GuardianRepository(
                    db = StudyGuardianDatabase.getInstance(appContext),
                    preferences = GuardianPreferences(appContext),
                    aiService = GeminiAiService(appContext, keyStore),
                    keyStore = keyStore
                )
            }.also { repository = it }
        }
    }
}
