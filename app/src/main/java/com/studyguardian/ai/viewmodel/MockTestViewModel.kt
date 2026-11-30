package com.studyguardian.ai.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyguardian.ai.domain.GeneratedMockTest
import com.studyguardian.ai.domain.MockTestClassOption
import com.studyguardian.ai.domain.MockTestPattern
import com.studyguardian.ai.domain.MockTestScoreSummary
import com.studyguardian.ai.repository.GuardianRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MockTestUiState(
    val selectedClass: MockTestClassOption = MockTestClassOption.CLASS_12,
    val subject: String = "Physics",
    val pattern: MockTestPattern = MockTestPattern.JEE_MAIN,
    val topicFocus: String = "",
    val questionCount: Int = 50,
    val isGenerating: Boolean = false,
    val progressLabel: String = "",
    val activeTest: GeneratedMockTest? = null,
    val currentQuestionIndex: Int = 0,
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val markedForReview: Set<Int> = emptySet(),
    val remainingSeconds: Int = 0,
    val totalAllowedSeconds: Int = 0,
    val scoreSummary: MockTestScoreSummary? = null,
    val errorMessage: String? = null
)

class MockTestViewModel(
    private val repository: GuardianRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MockTestUiState())
    val uiState: StateFlow<MockTestUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            val profile = repository.profileFlow.firstOrNull()
            if (profile != null) {
                val mappedClass = MockTestClassOption.entries.firstOrNull {
                    it.name.equals(profile.classLevel, ignoreCase = true) ||
                        it.label.contains(profile.classLevel.replace("_", " "), ignoreCase = true)
                }
                val mappedPattern = when {
                    profile.examTarget.contains("NEET", ignoreCase = true) -> MockTestPattern.NEET_UG
                    profile.examTarget.contains("JEE", ignoreCase = true) -> MockTestPattern.JEE_MAIN
                    profile.examTarget.contains("CODING", ignoreCase = true) -> MockTestPattern.CODING_INTERVIEW
                    else -> MockTestPattern.NCERT_BOARD
                }
                _uiState.update { state ->
                    state.copy(
                        selectedClass = mappedClass ?: state.selectedClass,
                        pattern = mappedPattern
                    )
                }
            }
        }
    }

    fun selectClass(option: MockTestClassOption) {
        val updatedPattern = if (option == MockTestClassOption.CODING_TECH) {
            MockTestPattern.CODING_INTERVIEW
        } else {
            _uiState.value.pattern
        }
        val updatedSubject = if (option == MockTestClassOption.CODING_TECH &&
            _uiState.value.subject in listOf("Physics", "Chemistry", "Biology")
        ) {
            "Coding & DSA"
        } else {
            _uiState.value.subject
        }
        _uiState.update {
            it.copy(selectedClass = option, pattern = updatedPattern, subject = updatedSubject)
        }
    }

    fun selectSubject(subject: String) {
        _uiState.update { it.copy(subject = subject) }
    }

    fun selectPattern(pattern: MockTestPattern) {
        _uiState.update { it.copy(pattern = pattern) }
    }

    fun updateTopicFocus(topic: String) {
        _uiState.update { it.copy(topicFocus = topic) }
    }

    fun selectQuestionCount(count: Int) {
        _uiState.update { it.copy(questionCount = count.coerceIn(10, 50)) }
    }

    fun generateMockTest() {
        val snapshot = _uiState.value
        if (snapshot.isGenerating) return
        timerJob?.cancel()

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    progressLabel = "Preparing ${snapshot.selectedClass.label} • ${snapshot.questionCount} questions...",
                    errorMessage = null,
                    activeTest = null,
                    scoreSummary = null,
                    selectedAnswers = emptyMap(),
                    markedForReview = emptySet(),
                    currentQuestionIndex = 0
                )
            }
            val generated = repository.generateClassMockTest(
                classLabel = snapshot.selectedClass.label,
                subject = snapshot.subject,
                pattern = snapshot.pattern,
                topicFocus = snapshot.topicFocus,
                questionCount = snapshot.questionCount,
                onProgress = { progress ->
                    _uiState.update { it.copy(progressLabel = progress) }
                }
            )
            val totalSeconds = generated.questions.size * 60
            _uiState.update {
                it.copy(
                    isGenerating = false,
                    progressLabel = "",
                    activeTest = generated,
                    currentQuestionIndex = 0,
                    selectedAnswers = emptyMap(),
                    markedForReview = emptySet(),
                    remainingSeconds = totalSeconds,
                    totalAllowedSeconds = totalSeconds,
                    scoreSummary = null
                )
            }
            startCountdownTimer()
        }
    }

    private fun startCountdownTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _uiState.value
                if (state.activeTest == null || state.scoreSummary != null) break
                val next = state.remainingSeconds - 1
                if (next <= 0) {
                    _uiState.update { it.copy(remainingSeconds = 0) }
                    submitTest()
                    break
                } else {
                    _uiState.update { it.copy(remainingSeconds = next) }
                }
            }
        }
    }

    fun selectOption(questionIndex: Int, optionIndex: Int) {
        if (_uiState.value.scoreSummary != null) return
        _uiState.update { state ->
            state.copy(selectedAnswers = state.selectedAnswers + (questionIndex to optionIndex))
        }
    }

    fun clearOption(questionIndex: Int) {
        if (_uiState.value.scoreSummary != null) return
        _uiState.update { state ->
            state.copy(selectedAnswers = state.selectedAnswers - questionIndex)
        }
    }

    fun toggleMarkForReview(questionIndex: Int) {
        _uiState.update { state ->
            val updated = if (questionIndex in state.markedForReview) {
                state.markedForReview - questionIndex
            } else {
                state.markedForReview + questionIndex
            }
            state.copy(markedForReview = updated)
        }
    }

    fun goToQuestion(index: Int) {
        val total = _uiState.value.activeTest?.questions?.size ?: return
        if (index in 0 until total) {
            _uiState.update { it.copy(currentQuestionIndex = index) }
        }
    }

    fun submitTest() {
        val state = _uiState.value
        val test = state.activeTest ?: return
        if (state.scoreSummary != null) return
        timerJob?.cancel()

        var correct = 0
        var wrong = 0
        test.questions.forEachIndexed { idx, q ->
            val picked = state.selectedAnswers[idx]
            if (picked != null) {
                if (picked == q.correctIndex) correct++ else wrong++
            }
        }
        val attempted = correct + wrong
        val total = test.questions.size
        val marks = (correct * test.pattern.positiveMarks) - (wrong * test.pattern.negativeMarks)
        val maxMarks = total * test.pattern.positiveMarks
        val accuracy = if (attempted == 0) 0 else ((correct * 100f) / attempted).toInt().coerceIn(0, 100)
        val elapsedSeconds = (state.totalAllowedSeconds - state.remainingSeconds).coerceAtLeast(1)

        val summary = MockTestScoreSummary(
            totalQuestions = total,
            attempted = attempted,
            correct = correct,
            wrong = wrong,
            marksObtained = marks,
            maxMarks = maxMarks,
            accuracyPercent = accuracy,
            elapsedSeconds = elapsedSeconds
        )

        _uiState.update { it.copy(scoreSummary = summary) }

        viewModelScope.launch {
            val mins = (elapsedSeconds / 60).coerceAtLeast(1)
            repository.logStudySession(
                subjectName = test.subject,
                durationMinutes = mins,
                focusScore = accuracy.coerceAtLeast(50),
                questionsSolved = attempted,
                mockTestScore = "$marks/$maxMarks",
                sessionType = "MOCK_TEST",
                notes = "${test.classLabel} (${test.pattern.name})"
            )
        }
    }

    fun resetToSetup() {
        timerJob?.cancel()
        _uiState.update {
            it.copy(
                activeTest = null,
                scoreSummary = null,
                selectedAnswers = emptyMap(),
                markedForReview = emptySet(),
                currentQuestionIndex = 0,
                remainingSeconds = 0
            )
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}
