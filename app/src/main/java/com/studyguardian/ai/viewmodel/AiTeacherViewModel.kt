package com.studyguardian.ai.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyguardian.ai.ai.AiStreamChunk
import com.studyguardian.ai.data.AiChatMessageEntity
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.data.SubjectEntity
import com.studyguardian.ai.domain.AiTeacherMode
import com.studyguardian.ai.domain.UiState
import com.studyguardian.ai.repository.GuardianRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AiTeacherUiState(
    val messages: List<AiChatMessageEntity> = emptyList(),
    val profile: StudentProfileEntity? = null,
    val subjects: List<SubjectEntity> = emptyList(),
    val selectedSubject: String = "Physics",
    val selectedMode: AiTeacherMode = AiTeacherMode.ASK_DOUBT,
    val streamState: UiState<String> = UiState.Idle
)

class AiTeacherViewModel(private val repository: GuardianRepository) : ViewModel() {

    private val selectedSubject = MutableStateFlow("Physics")
    private val selectedMode = MutableStateFlow(AiTeacherMode.ASK_DOUBT)
    private val streamState = MutableStateFlow<UiState<String>>(UiState.Idle)

    val uiState: StateFlow<AiTeacherUiState> = combine(
        repository.aiMessagesFlow,
        repository.profileFlow,
        repository.subjectsFlow,
        selectedSubject,
        selectedMode,
        streamState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val msgs = values[0] as List<AiChatMessageEntity>
        val profile = values[1] as StudentProfileEntity?
        @Suppress("UNCHECKED_CAST")
        val subjects = values[2] as List<SubjectEntity>
        val sub = values[3] as String
        val mode = values[4] as AiTeacherMode
        @Suppress("UNCHECKED_CAST")
        val stream = values[5] as UiState<String>

        AiTeacherUiState(
            messages = msgs,
            profile = profile,
            subjects = subjects,
            selectedSubject = sub,
            selectedMode = mode,
            streamState = stream
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AiTeacherUiState())

    fun selectSubject(subject: String) {
        selectedSubject.value = subject
    }

    fun selectMode(mode: AiTeacherMode) {
        selectedMode.value = mode
    }

    fun askQuestion(question: String) {
        val clean = question.trim()
        if (clean.isBlank()) return

        val snapshot = uiState.value
        val weak = snapshot.subjects.filter { it.isSelected && it.isWeak }.map { it.name }

        viewModelScope.launch {
            streamState.value = UiState.Loading
            repository.streamAiTeacher(
                profile = snapshot.profile,
                subject = snapshot.selectedSubject,
                mode = snapshot.selectedMode,
                question = clean,
                weakSubjects = weak
            ).collect { chunk ->
                when (chunk) {
                    is AiStreamChunk.Delta -> {
                        streamState.value = UiState.Streaming(chunk.accumulatedText)
                    }
                    is AiStreamChunk.Completed -> {
                        repository.saveAiChatMessage(
                            AiChatMessageEntity(
                                subject = snapshot.selectedSubject,
                                mode = snapshot.selectedMode.displayName,
                                userPrompt = clean,
                                aiResponse = chunk.finalText,
                                isFromFallback = chunk.isFromFallback
                            )
                        )
                        streamState.value = UiState.Success(chunk.finalText)
                    }
                    is AiStreamChunk.Failed -> {
                        repository.saveAiChatMessage(
                            AiChatMessageEntity(
                                subject = snapshot.selectedSubject,
                                mode = snapshot.selectedMode.displayName,
                                userPrompt = clean,
                                aiResponse = chunk.fallbackText,
                                isFromFallback = true
                            )
                        )
                        streamState.value = UiState.Error(chunk.errorMessage, isOfflineOrQuota = true)
                    }
                }
            }
        }
    }

    fun dismissStatus() {
        streamState.value = UiState.Idle
    }
}
