package com.studyguardian.ai.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyguardian.ai.data.GuardianSettingsState
import com.studyguardian.ai.data.MissedSessionEntity
import com.studyguardian.ai.data.ScheduleSessionEntity
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.data.SubjectEntity
import com.studyguardian.ai.domain.GeneratedScheduleProposal
import com.studyguardian.ai.domain.ProposedScheduleSession
import com.studyguardian.ai.domain.ScheduleMode
import com.studyguardian.ai.domain.UiState
import com.studyguardian.ai.repository.GuardianRepository
import com.studyguardian.ai.scheduler.ScheduleEngine
import com.studyguardian.ai.scheduler.ScheduleRuntimeStatus
import com.studyguardian.ai.utils.TimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ScheduleUiState(
    val sessions: List<ScheduleSessionEntity> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val profile: StudentProfileEntity? = null,
    val settings: GuardianSettingsState = GuardianSettingsState(),
    val runtimeStatus: ScheduleRuntimeStatus = ScheduleRuntimeStatus(),
    val missedSessions: List<MissedSessionEntity> = emptyList(),
    val selectedDayOfWeek: Int = TimeUtils.currentDayOfWeek(),
    val selectedScheduleType: String = "REGULAR", // REGULAR, WEEKEND, EXAM, TEMPORARY
    val overlapWarning: String? = null
)

class ScheduleViewModel(private val repository: GuardianRepository) : ViewModel() {

    private val selectedDay = MutableStateFlow(TimeUtils.currentDayOfWeek())
    private val selectedType = MutableStateFlow("REGULAR")
    private val overlapWarning = MutableStateFlow<String?>(null)

    private val _aiProposalState = MutableStateFlow<UiState<GeneratedScheduleProposal>>(UiState.Idle)
    val aiProposalState: StateFlow<UiState<GeneratedScheduleProposal>> = _aiProposalState.asStateFlow()

    val uiState: StateFlow<ScheduleUiState> = combine(
        repository.scheduleFlow,
        repository.subjectsFlow,
        repository.profileFlow,
        repository.settingsFlow,
        repository.missedSessionsFlow,
        selectedDay,
        selectedType,
        overlapWarning
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val sessions = values[0] as List<ScheduleSessionEntity>
        @Suppress("UNCHECKED_CAST")
        val subjects = values[1] as List<SubjectEntity>
        val profile = values[2] as StudentProfileEntity?
        val settings = values[3] as GuardianSettingsState
        @Suppress("UNCHECKED_CAST")
        val missed = values[4] as List<MissedSessionEntity>
        val day = values[5] as Int
        val type = values[6] as String
        val warn = values[7] as String?

        ScheduleUiState(
            sessions = sessions,
            subjects = subjects,
            profile = profile,
            settings = settings,
            runtimeStatus = ScheduleEngine.evaluateNow(sessions, settings.activeScheduleMode, settings.schedulePaused),
            missedSessions = missed.filter { !it.acknowledged },
            selectedDayOfWeek = day,
            selectedScheduleType = type,
            overlapWarning = warn
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScheduleUiState())

    fun selectDay(dayOfWeek: Int) {
        selectedDay.value = dayOfWeek.coerceIn(1, 7)
        overlapWarning.value = null
    }

    fun selectScheduleType(type: String) {
        selectedType.value = type
        overlapWarning.value = null
    }

    fun setActiveScheduleMode(mode: ScheduleMode) {
        viewModelScope.launch {
            repository.preferences.setActiveScheduleMode(mode)
        }
    }

    fun setSchedulePaused(paused: Boolean) {
        viewModelScope.launch {
            repository.preferences.setSchedulePaused(paused)
        }
    }

    fun clearWarning() {
        overlapWarning.value = null
    }

    fun saveSession(session: ScheduleSessionEntity) {
        viewModelScope.launch {
            if (session.startMinuteOfDay == session.endMinuteOfDay) {
                overlapWarning.value = "Start and end time cannot be identical."
                return@launch
            }
            val current = uiState.value.sessions
            val conflict = ScheduleEngine.findOverlap(current, session)
            if (conflict != null) {
                overlapWarning.value =
                    "Overlaps with '${conflict.subjectName}' (${TimeUtils.formatMinuteOfDay(conflict.startMinuteOfDay)} - ${TimeUtils.formatMinuteOfDay(conflict.endMinuteOfDay)})."
                return@launch
            }
            overlapWarning.value = null
            repository.upsertScheduleSession(session)
        }
    }

    fun deleteSession(id: Long) {
        viewModelScope.launch {
            repository.deleteScheduleSession(id)
        }
    }

    fun duplicateDay(sourceDay: Int, targetDay: Int, scheduleType: String) {
        viewModelScope.launch {
            repository.duplicateDaySchedule(sourceDay, targetDay, scheduleType)
        }
    }

    fun toggleDayEnabled(dayOfWeek: Int, enabled: Boolean) {
        viewModelScope.launch {
            repository.setDayEnabled(dayOfWeek, enabled)
        }
    }

    fun acknowledgeMissedSession(id: Long) {
        viewModelScope.launch {
            repository.acknowledgeMissedSession(id)
        }
    }

    // AI Schedule Generator Flow (Preview -> Edit -> Explicit Approve or Reject)
    fun generateAiSchedule(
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
    ) {
        viewModelScope.launch {
            _aiProposalState.value = UiState.Loading
            val proposal = repository.generateAiTimetableProposal(
                examTarget = examTarget,
                examDateLabel = examDateLabel,
                selectedSubjects = selectedSubjects,
                weakSubjects = weakSubjects,
                dailyHours = dailyHours,
                preferredTimeLabel = preferredTimeLabel,
                preferredStartHour = preferredStartHour,
                breakCount = breakCount,
                studyBlockMinutes = studyBlockMinutes,
                restBlockMinutes = restBlockMinutes
            )
            _aiProposalState.value = UiState.Success(proposal)
        }
    }

    fun updateProposalSession(index: Int, updated: ProposedScheduleSession) {
        val current = (_aiProposalState.value as? UiState.Success)?.data ?: return
        val mutable = current.sessions.toMutableList()
        if (index in mutable.indices) {
            mutable[index] = updated
            _aiProposalState.value = UiState.Success(current.copy(sessions = mutable))
        }
    }

    fun removeProposalSession(index: Int) {
        val current = (_aiProposalState.value as? UiState.Success)?.data ?: return
        val mutable = current.sessions.toMutableList()
        if (index in mutable.indices) {
            mutable.removeAt(index)
            _aiProposalState.value = UiState.Success(current.copy(sessions = mutable))
        }
    }

    fun approveProposal(replaceExisting: Boolean, onDone: () -> Unit) {
        val current = (_aiProposalState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.activateAiScheduleProposal(current, replaceExisting)
            _aiProposalState.value = UiState.Idle
            onDone()
        }
    }

    fun rejectProposal() {
        _aiProposalState.value = UiState.Idle
    }
}
