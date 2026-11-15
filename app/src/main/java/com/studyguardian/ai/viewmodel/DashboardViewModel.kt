package com.studyguardian.ai.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyguardian.ai.accessibility.StudyGuardianAccessibilityService
import com.studyguardian.ai.analytics.StudyAnalyticsCalculator
import com.studyguardian.ai.analytics.StudyAnalyticsSnapshot
import com.studyguardian.ai.data.ExamCountdownEntity
import com.studyguardian.ai.data.GuardianSettingsState
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.repository.GuardianRepository
import com.studyguardian.ai.scheduler.ScheduleEngine
import com.studyguardian.ai.scheduler.ScheduleRuntimeStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val profile: StudentProfileEntity? = null,
    val analytics: StudyAnalyticsSnapshot = StudyAnalyticsCalculator.compute(null, emptyList(), emptyList(), emptyList(), emptyList()),
    val scheduleStatus: ScheduleRuntimeStatus = ScheduleRuntimeStatus(),
    val settings: GuardianSettingsState = GuardianSettingsState(),
    val nearestExam: ExamCountdownEntity? = null,
    val accessibilityEnabled: Boolean = false
)

class DashboardViewModel(
    private val application: Application,
    private val repository: GuardianRepository
) : ViewModel() {

    private val minuteTicker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000L)
        }
    }

    private val accessibilityEnabledFlow = MutableStateFlow(
        StudyGuardianAccessibilityService.isServiceEnabled(application)
    )

    fun refreshAccessibilityStatus() {
        accessibilityEnabledFlow.value = StudyGuardianAccessibilityService.isServiceEnabled(application)
    }

    fun toggleProtection(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setProtectionEnabled(enabled)
        }
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.profileFlow,
        repository.subjectsFlow,
        repository.studyLogsFlow,
        repository.blockedEventsFlow,
        repository.scheduleFlow,
        repository.settingsFlow,
        repository.examsFlow,
        minuteTicker,
        accessibilityEnabledFlow
    ) { values ->
        val profile = values[0] as StudentProfileEntity?
        @Suppress("UNCHECKED_CAST")
        val subjects = values[1] as List<com.studyguardian.ai.data.SubjectEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = values[2] as List<com.studyguardian.ai.data.StudyLogEntity>
        @Suppress("UNCHECKED_CAST")
        val blocked = values[3] as List<com.studyguardian.ai.data.BlockedEventEntity>
        @Suppress("UNCHECKED_CAST")
        val sessions = values[4] as List<com.studyguardian.ai.data.ScheduleSessionEntity>
        val settings = values[5] as GuardianSettingsState
        @Suppress("UNCHECKED_CAST")
        val exams = values[6] as List<ExamCountdownEntity>
        val a11yEnabled = values[8] as Boolean

        val snapshot = StudyAnalyticsCalculator.compute(profile, subjects, logs, blocked, sessions)
        val schedStatus = ScheduleEngine.evaluateNow(sessions, settings.activeScheduleMode, settings.schedulePaused)

        DashboardUiState(
            profile = profile,
            analytics = snapshot,
            scheduleStatus = schedStatus,
            settings = settings,
            nearestExam = exams.firstOrNull(),
            accessibilityEnabled = a11yEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )
}
