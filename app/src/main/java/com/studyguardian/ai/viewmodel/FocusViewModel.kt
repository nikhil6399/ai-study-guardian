package com.studyguardian.ai.viewmodel

import android.app.Application
import android.content.Context
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyguardian.ai.blocker.GuardianForegroundService
import com.studyguardian.ai.data.GuardianSettingsState
import com.studyguardian.ai.data.StudyLogEntity
import com.studyguardian.ai.data.SubjectEntity
import com.studyguardian.ai.domain.FocusTimerUiState
import com.studyguardian.ai.domain.TimerPresetMode
import com.studyguardian.ai.notifications.GuardianNotificationManager
import com.studyguardian.ai.repository.GuardianRepository
import com.studyguardian.ai.utils.TimeUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FocusScreenUiState(
    val timer: FocusTimerUiState = FocusTimerUiState(),
    val subjects: List<SubjectEntity> = emptyList(),
    val recentLogs: List<StudyLogEntity> = emptyList(),
    val settings: GuardianSettingsState = GuardianSettingsState(),
    val completionBanner: String? = null
)

class FocusViewModel(
    private val application: Application,
    private val repository: GuardianRepository
) : ViewModel() {

    private var tickerJob: Job? = null
    private val completionBanner = MutableStateFlow<String?>(null)

    val uiState: StateFlow<FocusScreenUiState> = combine(
        repository.timerFlow,
        repository.subjectsFlow,
        repository.studyLogsFlow,
        repository.settingsFlow,
        completionBanner
    ) { timer, subjects, logs, settings, banner ->
        FocusScreenUiState(
            timer = timer,
            subjects = subjects.filter { it.isSelected },
            recentLogs = logs.take(25),
            settings = settings,
            completionBanner = banner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FocusScreenUiState())

    init {
        viewModelScope.launch {
            val saved = repository.preferences.getTimerOnce()
            if (saved.isRunning && saved.remainingSeconds > 0) {
                startTickerLoop()
            }
        }
    }

    fun selectPreset(mode: TimerPresetMode, customMins: Int = 45) {
        viewModelScope.launch {
            tickerJob?.cancel()
            val mins = if (mode == TimerPresetMode.CUSTOM) customMins.coerceIn(5, 720) else mode.defaultMinutes
            val secs = mins * 60
            val currentSubject = uiState.value.timer.selectedSubject
            val next = FocusTimerUiState(
                mode = mode,
                totalSeconds = secs,
                remainingSeconds = secs,
                isRunning = false,
                selectedSubject = currentSubject,
                targetEndMillis = 0L,
                customMinutes = mins
            )
            repository.preferences.saveTimerState(next)
            GuardianForegroundService.stop(application)
        }
    }

    fun selectSubject(subject: String) {
        viewModelScope.launch {
            val current = repository.preferences.getTimerOnce()
            repository.preferences.saveTimerState(current.copy(selectedSubject = subject))
        }
    }

    fun startOrResume() {
        viewModelScope.launch {
            val current = repository.preferences.getTimerOnce()
            val remaining = if (current.remainingSeconds <= 0) current.totalSeconds else current.remainingSeconds
            val targetEnd = System.currentTimeMillis() + remaining * 1000L
            val runningState = current.copy(
                remainingSeconds = remaining,
                isRunning = true,
                targetEndMillis = targetEnd
            )
            repository.preferences.saveTimerState(runningState)
            completionBanner.value = null
            GuardianForegroundService.startOrUpdate(
                application,
                "${runningState.mode.displayName}: ${runningState.selectedSubject}",
                "Remaining: ${TimeUtils.formatSecondsTimer(remaining)}"
            )
            startTickerLoop()
        }
    }

    fun pause() {
        viewModelScope.launch {
            tickerJob?.cancel()
            val current = repository.preferences.getTimerOnce()
            val remaining = if (current.isRunning && current.targetEndMillis > 0L) {
                ((current.targetEndMillis - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            } else {
                current.remainingSeconds
            }
            repository.preferences.saveTimerState(
                current.copy(
                    isRunning = false,
                    remainingSeconds = remaining,
                    targetEndMillis = 0L
                )
            )
            GuardianForegroundService.stop(application)
        }
    }

    fun reset() {
        viewModelScope.launch {
            tickerJob?.cancel()
            val current = repository.preferences.getTimerOnce()
            repository.preferences.saveTimerState(
                current.copy(
                    isRunning = false,
                    remainingSeconds = current.totalSeconds,
                    targetEndMillis = 0L
                )
            )
            GuardianForegroundService.stop(application)
        }
    }

    fun logCompletedStudyWork(
        subject: String,
        minutes: Int,
        questionsSolved: Int,
        chaptersCompleted: Int,
        mockScore: String,
        notes: String
    ) {
        viewModelScope.launch {
            repository.logStudySession(
                subjectName = subject,
                durationMinutes = minutes.coerceAtLeast(1),
                focusScore = 100,
                questionsSolved = questionsSolved,
                chaptersCompleted = chaptersCompleted,
                mockTestScore = mockScore,
                sessionType = "MANUAL",
                notes = notes
            )
            completionBanner.value = "Logged ${minutes}m of $subject ($questionsSolved Qs)."
        }
    }

    fun dismissBanner() {
        completionBanner.value = null
    }

    private fun startTickerLoop() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = repository.preferences.getTimerOnce()
                if (!current.isRunning) break
                val rem = ((current.targetEndMillis - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
                if (rem <= 0) {
                    onTimerFinished(current)
                    break
                } else {
                    repository.preferences.saveTimerState(current.copy(remainingSeconds = rem))
                    if (rem % 15 == 0) {
                        GuardianForegroundService.startOrUpdate(
                            application,
                            "${current.mode.displayName}: ${current.selectedSubject}",
                            "Remaining: ${TimeUtils.formatSecondsTimer(rem)}"
                        )
                    }
                }
            }
        }
    }

    private suspend fun onTimerFinished(finished: FocusTimerUiState) {
        repository.preferences.saveTimerState(
            finished.copy(
                isRunning = false,
                remainingSeconds = finished.totalSeconds,
                targetEndMillis = 0L
            )
        )
        GuardianForegroundService.stop(application)

        val settings = repository.settingsFlow.first()
        val isBreak = finished.mode == TimerPresetMode.SHORT_BREAK_5 || finished.mode == TimerPresetMode.LONG_BREAK_15
        if (!isBreak) {
            val loggedMins = (finished.totalSeconds / 60).coerceAtLeast(1)
            repository.logStudySession(
                subjectName = finished.selectedSubject,
                durationMinutes = loggedMins,
                focusScore = 100,
                sessionType = "FOCUS",
                notes = "Completed ${finished.mode.displayName} timer"
            )
            completionBanner.value = "Focus session complete! Logged ${loggedMins}m for ${finished.selectedSubject}."
        } else {
            completionBanner.value = "Break finished! Ready for your next study block."
        }

        if (settings.notificationsEnabled) {
            GuardianNotificationManager.postScheduleReminder(
                application,
                if (isBreak) "Break Complete" else "Focus Session Complete!",
                if (isBreak) "Time to resume studying." else "Great work on ${finished.selectedSubject}. Take a short break!",
                GuardianNotificationManager.NOTIF_ID_TIMER_DONE
            )
        }
        if (settings.vibrationEnabled) triggerVibration()
        if (settings.soundEnabled) playNotificationTone()
    }

    private fun triggerVibration() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = application.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(450L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = application.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                v.vibrate(VibrationEffect.createOneShot(450L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    private fun playNotificationTone() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(application, uri)?.play()
        }
    }

    override fun onCleared() {
        tickerJob?.cancel()
        super.onCleared()
    }
}
