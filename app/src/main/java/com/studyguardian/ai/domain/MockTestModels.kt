package com.studyguardian.ai.domain

enum class MockTestClassOption(val label: String) {
    CLASS_6("Class 6"),
    CLASS_7("Class 7"),
    CLASS_8("Class 8"),
    CLASS_9("Class 9"),
    CLASS_10("Class 10"),
    CLASS_11("Class 11"),
    CLASS_12("Class 12"),
    DROPPER("Dropper (JEE / NEET)"),
    CODING_TECH("B.Tech / Coding & Tech")
}

enum class MockTestPattern(val label: String, val positiveMarks: Int, val negativeMarks: Int) {
    NCERT_BOARD("Board / NCERT (+1 / 0)", 1, 0),
    JEE_MAIN("JEE Pattern (+4 / -1)", 4, 1),
    NEET_UG("NEET Pattern (+4 / -1)", 4, 1),
    CODING_INTERVIEW("Coding & Tech (+1 / 0)", 1, 0)
}

data class MockTestQuestion(
    val number: Int,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val topic: String = ""
)

data class GeneratedMockTest(
    val title: String,
    val classLabel: String,
    val subject: String,
    val pattern: MockTestPattern,
    val questions: List<MockTestQuestion>,
    val isFromFallback: Boolean,
    val fallbackReason: String? = null
)

data class MockTestScoreSummary(
    val totalQuestions: Int,
    val attempted: Int,
    val correct: Int,
    val wrong: Int,
    val marksObtained: Int,
    val maxMarks: Int,
    val accuracyPercent: Int,
    val elapsedSeconds: Int
)
