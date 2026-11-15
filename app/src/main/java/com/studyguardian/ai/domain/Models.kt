package com.studyguardian.ai.domain

enum class ExamTargetType(val displayName: String, val defaultSubjects: List<String>) {
    JEE_MAIN("JEE Main", listOf("Physics", "Chemistry", "Mathematics")),
    JEE_ADVANCED("JEE Advanced", listOf("Physics", "Chemistry", "Mathematics")),
    NEET("NEET UG", listOf("Physics", "Chemistry", "Biology")),
    BOARDS("Board Examinations", listOf("Physics", "Chemistry", "Mathematics", "English")),
    OTHER("Other Competitive Exam", listOf("Physics", "Chemistry", "Mathematics", "Biology"))
}

enum class StudentClassLevel(val displayName: String) {
    CLASS_9("Class 9"),
    CLASS_10("Class 10"),
    CLASS_11("Class 11"),
    CLASS_12("Class 12"),
    DROPPER("Dropper / Repeat Year"),
    OTHER("Other")
}

enum class StudyLanguage(val displayName: String) {
    ENGLISH("English"),
    HINDI("Simple Hindi"),
    BILINGUAL("Hinglish (English + Hindi)")
}

enum class PreferredStudyTime(val displayName: String, val defaultStartHour: Int) {
    EARLY_MORNING("Early Morning (5 AM - 9 AM)", 5),
    MORNING("Morning (8 AM - 1 PM)", 8),
    AFTERNOON("Afternoon (1 PM - 5 PM)", 13),
    EVENING("Evening (5 PM - 9 PM)", 17),
    LATE_NIGHT("Late Night (9 PM - 1 AM)", 21)
}

enum class ContentCategory(val displayName: String, val isDistractingByDefault: Boolean) {
    EDUCATIONAL("Educational", false),
    ENTERTAINMENT("Entertainment", true),
    SOCIAL_MEDIA("Social Media", true),
    GAMING("Gaming", true),
    SHORT_FORM_VIDEOS("Short-form Videos", true),
    MESSAGING("Messaging", false),
    UNKNOWN("Unknown", false)
}

enum class UnknownContentRule(val displayName: String, val description: String) {
    ASK_REVIEW("Ask & Review", "Show a review prompt when content classification is uncertain"),
    ALLOW("Allow with Notice", "Allow unknown content unless explicitly on your blocklist"),
    BLOCK("Strict Block", "Block unknown apps/content during active study sessions")
}

enum class BreakPermissionMode(val displayName: String, val description: String) {
    ALLOW_MESSAGING_ONLY("Messaging Only", "Allow messaging apps during scheduled breaks; keep Shorts/Gaming blocked"),
    ALLOW_ALL_EXCEPT_SHORTS("Allow Apps Except Shorts", "Allow regular apps during breaks while still blocking Shorts & Reels"),
    ALLOW_ALL("Unrestricted Break", "Pause all app restrictions during scheduled break intervals")
}

enum class ScheduleMode(val displayName: String) {
    REGULAR("Regular Week"),
    WEEKEND("Weekday + Weekend"),
    EXAM("Exam Crunch Mode")
}

enum class AiTeacherMode(val displayName: String, val promptInstruction: String) {
    ASK_DOUBT("Ask Question", "Answer the student's academic question clearly and accurately."),
    STEP_BY_STEP("Step-by-Step", "Explain the concept or problem step-by-step with clear reasoning."),
    SIMPLE_HINDI("Simple Hindi", "Explain clearly in simple, easy-to-understand Hindi (with standard scientific terms in English/Devanagari)."),
    ENGLISH_EXPLAIN("English", "Explain clearly in concise academic English."),
    HINT_MODE("Give Hint", "Do NOT reveal the final solution immediately. Give 2-3 progressive hints so the student can solve it."),
    PRACTICE_QUESTIONS("Practice Qs", "Generate 3 exam-level practice questions with difficulty tags and brief answer keys at the bottom."),
    QUIZ_MODE("Quick Quiz", "Generate a 4-question multiple-choice quiz with options (A-D) and explanations at the bottom."),
    EXPLAIN_MISTAKE("Explain Mistake", "Identify common conceptual mistakes or traps in this topic/attempt and show how to avoid them."),
    REVISION_NOTES("Revision Notes", "Create crisp, high-yield bulleted revision notes tailored to the exam level."),
    FORMULAS("Formulas", "List the essential formulas, units, sign conventions, and boundary conditions for this topic."),
    REVISION_PLAN("Topic Revision Plan", "Create a structured 3-day revision & practice plan for this topic.")
}

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Streaming(val partialText: String) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String, val isOfflineOrQuota: Boolean = false) : UiState<Nothing>
}

enum class TimerPresetMode(val displayName: String, val defaultMinutes: Int) {
    FOCUS_25("25m Focus", 25),
    SHORT_BREAK_5("5m Short Break", 5),
    LONG_BREAK_15("15m Long Break", 15),
    CUSTOM("Custom", 45)
}

data class FocusTimerUiState(
    val mode: TimerPresetMode = TimerPresetMode.FOCUS_25,
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val selectedSubject: String = "Physics",
    val targetEndMillis: Long = 0L,
    val customMinutes: Int = 45
)

data class GeneratedScheduleProposal(
    val summary: String,
    val sessions: List<ProposedScheduleSession>,
    val isFromFallback: Boolean,
    val fallbackReason: String? = null
)

data class ProposedScheduleSession(
    val dayOfWeek: Int,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val subjectName: String,
    val isBreak: Boolean,
    val notes: String
)

data class ClassificationDecision(
    val category: ContentCategory,
    val shouldBlock: Boolean,
    val reason: String,
    val isUncertain: Boolean,
    val isShortFormVideo: Boolean,
    val usedAi: Boolean = false
)
