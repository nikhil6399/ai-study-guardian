package com.studyguardian.ai.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ui.theme.AppThemeMode
import com.studyguardian.ai.accessibility.StudyGuardianAccessibilityService
import com.studyguardian.ai.ai.AiStreamChunk
import com.studyguardian.ai.ai.AiStudyPlanResult
import com.studyguardian.ai.analytics.StudyAnalyticsCalculator
import com.studyguardian.ai.analytics.StudyAnalyticsSnapshot
import com.studyguardian.ai.data.AppRuleEntity
import com.studyguardian.ai.data.BlockedEventEntity
import com.studyguardian.ai.data.ExamCountdownEntity
import com.studyguardian.ai.data.GuardianSettingsState
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.data.StudyPlanEntity
import com.studyguardian.ai.data.SubjectEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.studyguardian.ai.domain.BreakPermissionMode
import com.studyguardian.ai.domain.UiState
import com.studyguardian.ai.domain.UnknownContentRule
import com.studyguardian.ai.repository.GuardianRepository
import com.studyguardian.ai.repository.StudentAccountRepository
import com.studyguardian.ai.scheduler.ScheduleEngine
import com.studyguardian.ai.scheduler.ScheduleRuntimeStatus
import com.studyguardian.ai.utils.InstalledAppInfo
import com.studyguardian.ai.utils.InstalledAppsHelper
import com.studyguardian.ai.utils.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// --- 1. Blocker / Smart Protection ViewModel ---
data class BlockerUiState(
    val settings: GuardianSettingsState = GuardianSettingsState(),
    val appRules: List<AppRuleEntity> = emptyList(),
    val blockedEvents: List<BlockedEventEntity> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val scheduleStatus: ScheduleRuntimeStatus = ScheduleRuntimeStatus(),
    val accessibilityEnabled: Boolean = false
)

class BlockerViewModel(
    private val application: Application,
    private val repository: GuardianRepository
) : ViewModel() {

    private val installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val a11yEnabled = MutableStateFlow(StudyGuardianAccessibilityService.isServiceEnabled(application))

    init {
        viewModelScope.launch {
            installedApps.value = withContext(Dispatchers.IO) {
                InstalledAppsHelper.getLaunchableApps(application)
            }
        }
    }

    val uiState: StateFlow<BlockerUiState> = combine(
        repository.settingsFlow,
        repository.appRulesFlow,
        repository.blockedEventsFlow,
        repository.scheduleFlow,
        installedApps,
        a11yEnabled
    ) { values ->
        val settings = values[0] as GuardianSettingsState
        @Suppress("UNCHECKED_CAST")
        val rules = values[1] as List<AppRuleEntity>
        @Suppress("UNCHECKED_CAST")
        val events = values[2] as List<BlockedEventEntity>
        @Suppress("UNCHECKED_CAST")
        val sessions = values[3] as List<com.studyguardian.ai.data.ScheduleSessionEntity>
        @Suppress("UNCHECKED_CAST")
        val apps = values[4] as List<InstalledAppInfo>
        val enabled = values[5] as Boolean

        BlockerUiState(
            settings = settings,
            appRules = rules,
            blockedEvents = events,
            installedApps = apps,
            scheduleStatus = ScheduleEngine.evaluateNow(sessions, settings.activeScheduleMode, settings.schedulePaused),
            accessibilityEnabled = enabled
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BlockerUiState())

    fun refreshAccessibilityStatus() {
        a11yEnabled.value = StudyGuardianAccessibilityService.isServiceEnabled(application)
    }

    fun setProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setProtectionEnabled(enabled) }
    }

    fun setSmartMode(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setSmartModeEnabled(enabled) }
    }

    fun setShortsBlocker(master: Boolean? = null, yt: Boolean? = null, ig: Boolean? = null, fb: Boolean? = null) {
        viewModelScope.launch { repository.preferences.setShortsBlocker(master, yt, ig, fb) }
    }

    fun setUnknownContentRule(rule: UnknownContentRule) {
        viewModelScope.launch { repository.preferences.setUnknownContentRule(rule) }
    }

    fun setBreakPermissionMode(mode: BreakPermissionMode) {
        viewModelScope.launch { repository.preferences.setBreakPermissionMode(mode) }
    }

    fun setAiClassifyOptIn(optIn: Boolean) {
        viewModelScope.launch { repository.preferences.setAiClassificationOptIn(optIn) }
    }

    fun pauseTemporarily(minutes: Int) {
        viewModelScope.launch {
            val until = if (minutes <= 0) 0L else System.currentTimeMillis() + minutes * 60_000L
            repository.preferences.setTemporaryPauseUntil(until)
        }
    }

    fun triggerEmergencyExit() {
        viewModelScope.launch {
            repository.preferences.triggerEmergencyExit(
                untilMillis = System.currentTimeMillis() + 5 * 60_000L,
                epochDay = TimeUtils.currentEpochDay()
            )
        }
    }

    fun setAppRule(packageName: String, label: String, ruleType: String) {
        viewModelScope.launch {
            repository.upsertAppRule(
                AppRuleEntity(packageName = packageName, appLabel = label, ruleType = ruleType)
            )
        }
    }

    fun removeAppRule(packageName: String) {
        viewModelScope.launch { repository.deleteAppRule(packageName) }
    }

    fun reportFalsePositive(event: BlockedEventEntity) {
        viewModelScope.launch { repository.markBlockedEventFalsePositive(event) }
    }
}

// --- 2. Study Planner ViewModel ---
data class PlannerUiState(
    val plans: List<StudyPlanEntity> = emptyList(),
    val profile: StudentProfileEntity? = null,
    val subjects: List<SubjectEntity> = emptyList(),
    val exams: List<ExamCountdownEntity> = emptyList(),
    val snapshot: StudyAnalyticsSnapshot = StudyAnalyticsCalculator.compute(null, emptyList(), emptyList(), emptyList(), emptyList()),
    val generationState: UiState<AiStudyPlanResult> = UiState.Idle
)

class PlannerViewModel(private val repository: GuardianRepository) : ViewModel() {
    private val genState = MutableStateFlow<UiState<AiStudyPlanResult>>(UiState.Idle)

    val uiState: StateFlow<PlannerUiState> = combine(
        repository.plansFlow,
        repository.profileFlow,
        repository.subjectsFlow,
        repository.studyLogsFlow,
        repository.blockedEventsFlow,
        repository.scheduleFlow,
        repository.examsFlow,
        genState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val plans = values[0] as List<StudyPlanEntity>
        val profile = values[1] as StudentProfileEntity?
        @Suppress("UNCHECKED_CAST")
        val subjects = values[2] as List<SubjectEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = values[3] as List<com.studyguardian.ai.data.StudyLogEntity>
        @Suppress("UNCHECKED_CAST")
        val blocked = values[4] as List<com.studyguardian.ai.data.BlockedEventEntity>
        @Suppress("UNCHECKED_CAST")
        val sessions = values[5] as List<com.studyguardian.ai.data.ScheduleSessionEntity>
        @Suppress("UNCHECKED_CAST")
        val exams = values[6] as List<ExamCountdownEntity>
        @Suppress("UNCHECKED_CAST")
        val gState = values[7] as UiState<AiStudyPlanResult>

        val snap = StudyAnalyticsCalculator.compute(profile, subjects, logs, blocked, sessions)
        PlannerUiState(plans, profile, subjects, exams, snap, gState)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlannerUiState())

    fun generatePlan(planType: String) {
        val current = uiState.value
        viewModelScope.launch {
            genState.value = UiState.Loading
            val res = repository.generateAndSaveStudyPlan(
                profile = current.profile,
                subjects = current.subjects,
                exams = current.exams,
                snapshot = current.snapshot,
                planType = planType
            )
            genState.value = UiState.Success(res)
        }
    }

    fun deletePlan(id: Long) {
        viewModelScope.launch { repository.deleteStudyPlan(id) }
    }
}

// --- 3. Analytics ViewModel ---
data class AnalyticsUiState(
    val snapshot: StudyAnalyticsSnapshot = StudyAnalyticsCalculator.compute(null, emptyList(), emptyList(), emptyList(), emptyList()),
    val profile: StudentProfileEntity? = null,
    val subjects: List<SubjectEntity> = emptyList(),
    val weeklyAiReportState: UiState<String> = UiState.Idle
)

class AnalyticsViewModel(private val repository: GuardianRepository) : ViewModel() {
    private val reportState = MutableStateFlow<UiState<String>>(UiState.Idle)

    val uiState: StateFlow<AnalyticsUiState> = combine(
        repository.profileFlow,
        repository.subjectsFlow,
        repository.studyLogsFlow,
        repository.blockedEventsFlow,
        repository.scheduleFlow,
        reportState
    ) { values ->
        val profile = values[0] as StudentProfileEntity?
        @Suppress("UNCHECKED_CAST")
        val subjects = values[1] as List<SubjectEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = values[2] as List<com.studyguardian.ai.data.StudyLogEntity>
        @Suppress("UNCHECKED_CAST")
        val blocked = values[3] as List<com.studyguardian.ai.data.BlockedEventEntity>
        @Suppress("UNCHECKED_CAST")
        val sessions = values[4] as List<com.studyguardian.ai.data.ScheduleSessionEntity>
        @Suppress("UNCHECKED_CAST")
        val rState = values[5] as UiState<String>

        val snap = StudyAnalyticsCalculator.compute(profile, subjects, logs, blocked, sessions)
        AnalyticsUiState(snap, profile, subjects, rState)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnalyticsUiState())

    fun generateWeeklyAiReport() {
        val current = uiState.value
        viewModelScope.launch {
            reportState.value = UiState.Loading
            repository.streamWeeklyAiReport(current.profile, current.subjects, current.snapshot).collect { chunk ->
                when (chunk) {
                    is AiStreamChunk.Delta -> reportState.value = UiState.Streaming(chunk.accumulatedText)
                    is AiStreamChunk.Completed -> reportState.value = UiState.Success(chunk.finalText)
                    is AiStreamChunk.Failed -> reportState.value = UiState.Success(chunk.fallbackText)
                }
            }
        }
    }
}

// --- 4. Exam Countdown ViewModel ---
class ExamViewModel(private val repository: GuardianRepository) : ViewModel() {
    val exams: StateFlow<List<ExamCountdownEntity>> = repository.examsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveExam(exam: ExamCountdownEntity) {
        viewModelScope.launch { repository.upsertExam(exam) }
    }

    fun deleteExam(id: Long) {
        viewModelScope.launch { repository.deleteExam(id) }
    }
}

// --- 5. Profile, Subjects & Settings ViewModel ---
data class ProfileSettingsUiState(
    val profile: StudentProfileEntity? = null,
    val subjects: List<SubjectEntity> = emptyList(),
    val settings: GuardianSettingsState = GuardianSettingsState(),
    val dataClearedMessage: String? = null
)

class ProfileSettingsViewModel(
    private val repository: GuardianRepository,
    private val accountRepo: StudentAccountRepository? = null
) : ViewModel() {
    private val clearedMsg = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ProfileSettingsUiState> = combine(
        repository.profileFlow,
        repository.subjectsFlow,
        repository.settingsFlow,
        clearedMsg
    ) { profile, subjects, settings, msg ->
        ProfileSettingsUiState(profile, subjects, settings, msg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileSettingsUiState())

    fun saveProfile(
        profile: StudentProfileEntity,
        selectedSubjects: List<String>,
        weakSubjects: List<String>
    ) {
        viewModelScope.launch {
            repository.saveProfileAndSeedSubjects(profile, selectedSubjects, weakSubjects)
            val user = runCatching { Firebase.auth.currentUser }.getOrNull()
            if (user != null && accountRepo != null) {
                accountRepo.saveStudentProfile(user.uid, user.email.orEmpty(), profile)
            }
        }
    }

    fun upsertSubject(subject: SubjectEntity) {
        viewModelScope.launch { repository.upsertSubject(subject) }
    }

    fun deleteSubject(subject: SubjectEntity) {
        viewModelScope.launch { repository.deleteSubject(subject) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.preferences.setThemeMode(mode) }
    }

    fun setAudioVisual(sound: Boolean? = null, vibration: Boolean? = null, notifications: Boolean? = null) {
        viewModelScope.launch { repository.preferences.setAudioVisualSettings(sound, vibration, notifications) }
    }

    fun setAiClassifyOptIn(optIn: Boolean) {
        viewModelScope.launch { repository.preferences.setAiClassificationOptIn(optIn) }
    }

    fun deleteAllLocalData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllLocalData()
            val user = runCatching { Firebase.auth.currentUser }.getOrNull()
            if (user != null && accountRepo != null) {
                accountRepo.deleteStudentAccount(user.uid)
            }
            clearedMsg.value = "All local data deleted."
            onComplete()
        }
    }
}
