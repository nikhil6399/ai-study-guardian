package com.studyguardian.ai.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ui.theme.AppThemeMode
import com.studyguardian.ai.data.GuardianSettingsState
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.repository.GuardianRepository
import com.studyguardian.ai.repository.StudyGuardianContainer
import com.studyguardian.ai.scheduler.ScheduleSyncHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppEntryState(
    val showSplash: Boolean = true,
    val isLoading: Boolean = true,
    val profile: StudentProfileEntity? = null,
    val themeMode: AppThemeMode = AppThemeMode.DARK
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: GuardianRepository = StudyGuardianContainer.getRepository(application)
    private val splashElapsed = MutableStateFlow(false)

    init {
        ScheduleSyncHelper.enqueuePeriodicMonitor(application)
        viewModelScope.launch {
            delay(1000L)
            splashElapsed.value = true
        }
    }

    val entryState: StateFlow<AppEntryState> = combine(
        splashElapsed,
        repository.profileFlow,
        repository.settingsFlow
    ) { splashDone, profile, settings ->
        AppEntryState(
            showSplash = !splashDone,
            isLoading = false,
            profile = profile,
            themeMode = settings.themeMode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppEntryState()
    )

    val settingsState: StateFlow<GuardianSettingsState> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GuardianSettingsState())

    fun completeOnboarding(
        profile: StudentProfileEntity,
        selectedSubjects: List<String>,
        weakSubjects: List<String>
    ) {
        viewModelScope.launch {
            repository.saveProfileAndSeedSubjects(
                profile = profile.copy(onboardingCompleted = true),
                selectedSubjects = selectedSubjects,
                weakSubjects = weakSubjects
            )
        }
    }
}

class GuardianViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val repo = StudyGuardianContainer.getRepository(application)
        val accountRepo = StudyGuardianContainer.getStudentAccountRepository(application)
        val keyStore = StudyGuardianContainer.getSecureKeyStore(application)
        return when {
            modelClass.isAssignableFrom(MainViewModel::class.java) -> MainViewModel(application) as T
            modelClass.isAssignableFrom(AuthSessionViewModel::class.java) ->
                AuthSessionViewModel(application, repo, accountRepo, keyStore) as T
            modelClass.isAssignableFrom(AiSettingsViewModel::class.java) ->
                AiSettingsViewModel(keyStore, repo.aiService) as T
            modelClass.isAssignableFrom(DashboardViewModel::class.java) -> DashboardViewModel(application, repo) as T
            modelClass.isAssignableFrom(ScheduleViewModel::class.java) -> ScheduleViewModel(repo) as T
            modelClass.isAssignableFrom(FocusViewModel::class.java) -> FocusViewModel(application, repo) as T
            modelClass.isAssignableFrom(StudyMusicViewModel::class.java) -> StudyMusicViewModel(application) as T
            modelClass.isAssignableFrom(AiTeacherViewModel::class.java) -> AiTeacherViewModel(repo) as T
            modelClass.isAssignableFrom(BlockerViewModel::class.java) -> BlockerViewModel(application, repo) as T
            modelClass.isAssignableFrom(PlannerViewModel::class.java) -> PlannerViewModel(repo) as T
            modelClass.isAssignableFrom(AnalyticsViewModel::class.java) -> AnalyticsViewModel(repo) as T
            modelClass.isAssignableFrom(ExamViewModel::class.java) -> ExamViewModel(repo) as T
            modelClass.isAssignableFrom(ProfileSettingsViewModel::class.java) ->
                ProfileSettingsViewModel(repo, accountRepo) as T
            modelClass.isAssignableFrom(AlarmViewModel::class.java) -> AlarmViewModel(application) as T
            modelClass.isAssignableFrom(MockTestViewModel::class.java) -> MockTestViewModel(repo) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
