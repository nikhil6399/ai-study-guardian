package com.studyguardian.ai.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.studyguardian.ai.alarm.StudyAlarmScheduler
import com.studyguardian.ai.data.StudyAlarmEntity
import com.studyguardian.ai.repository.GuardianRepository
import com.studyguardian.ai.repository.StudyGuardianContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AlarmViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: GuardianRepository = StudyGuardianContainer.getRepository(application)

    val alarms: StateFlow<List<StudyAlarmEntity>> = repository.alarmsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun upsertAlarm(alarm: StudyAlarmEntity) {
        viewModelScope.launch {
            val id = repository.upsertAlarm(alarm)
            val saved = alarm.copy(id = if (alarm.id == 0L) id else alarm.id)
            if (saved.isEnabled) {
                StudyAlarmScheduler.scheduleAlarm(getApplication(), saved)
            } else {
                StudyAlarmScheduler.cancelAlarm(getApplication(), saved.id)
            }
        }
    }

    fun setAlarmEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.setAlarmEnabled(id, enabled)
            val alarm = repository.getAlarmById(id)
            if (alarm != null) {
                if (enabled) {
                    StudyAlarmScheduler.scheduleAlarm(getApplication(), alarm)
                } else {
                    StudyAlarmScheduler.cancelAlarm(getApplication(), id)
                }
            }
        }
    }

    fun deleteAlarm(id: Long) {
        viewModelScope.launch {
            StudyAlarmScheduler.cancelAlarm(getApplication(), id)
            repository.deleteAlarm(id)
        }
    }
}
