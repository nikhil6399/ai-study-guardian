package com.studyguardian.ai.ai

import android.content.Context
import android.util.Log
import com.studyguardian.ai.analytics.StudyAnalyticsSnapshot
import com.studyguardian.ai.data.ExamCountdownEntity
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.data.SubjectEntity
import com.studyguardian.ai.domain.AiTeacherMode
import com.studyguardian.ai.domain.ContentCategory
import com.studyguardian.ai.domain.GeneratedScheduleProposal
import com.studyguardian.ai.domain.ProposedScheduleSession
import com.studyguardian.ai.security.SecureAiKeyStore
import com.studyguardian.ai.utils.NetworkUtils
import com.studyguardian.ai.utils.TimeUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "GeminiAiService"

sealed interface AiStreamChunk {
    data class Delta(val accumulatedText: String) : AiStreamChunk
    data class Completed(val finalText: String, val isFromFallback: Boolean, val note: String? = null) : AiStreamChunk
    data class Failed(val errorMessage: String, val fallbackText: String) : AiStreamChunk
}

data class AiStudyPlanResult(
    val title: String,
    val summary: String,
    val tasks: List<String>,
    val breakRecommendation: String,
    val isFromFallback: Boolean,
    val fallbackNote: String? = null
)

data class AiContentClassificationResult(
    val category: ContentCategory,
    val reason: String
)

class GeminiAiService(
    private val context: Context,
    private val keyStore: SecureAiKeyStore
) {

    private fun activeProvider(): AiProvider =
        AiProviderRegistry.getProvider(SecureAiKeyStore.PROVIDER_GEMINI)

    suspend fun testPersonalApiKey(rawKey: String): AiConnectionTestResult {
        if (!NetworkUtils.isOnline(context)) {
            return AiConnectionTestResult(
                isSuccess = false,
                errorType = AiProviderErrorType.NETWORK_ERROR,
                message = "Device is offline. Connect to the internet to test your Gemini API key."
            )
        }
        return activeProvider().testConnection(rawKey)
    }

    fun askTeacherStream(
        profile: StudentProfileEntity?,
        subject: String,
        mode: AiTeacherMode,
        question: String,
        weakSubjects: List<String>
    ): Flow<AiStreamChunk> = flow {
        val personalKey = keyStore.getApiKey(SecureAiKeyStore.PROVIDER_GEMINI)
        if (personalKey.isNullOrBlank()) {
            val note = "Personal Gemini API key not configured. Add your key in Profile → AI Settings → Gemini API Key."
            val fallback = LocalAiFallbackEngine.generateLocalTeacherResponse(subject, mode, question, note)
            emit(AiStreamChunk.Failed(note, fallback))
            return@flow
        }

        if (keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI)) {
            val note = "Online AI is paused because your personal API quota was exhausted. Offline reference is active; update or re-test your key in AI Settings."
            val fallback = LocalAiFallbackEngine.generateLocalTeacherResponse(subject, mode, question, note)
            emit(AiStreamChunk.Failed(note, fallback))
            return@flow
        }

        if (!NetworkUtils.isOnline(context)) {
            val fallback = LocalAiFallbackEngine.generateLocalTeacherResponse(
                subject = subject,
                mode = mode,
                question = question,
                reason = "Device is offline"
            )
            emit(AiStreamChunk.Failed("Offline mode: Gemini AI unavailable without internet.", fallback))
            return@flow
        }

        val studentContext = buildString {
            append("You are AI Study Guardian's academic tutor. ")
            append("Student class: ${profile?.classLevel ?: "Class 12"}, ")
            append("Exam target: ${profile?.examTarget ?: "JEE/NEET"}, ")
            append("Preferred language: ${profile?.preferredLanguage ?: "English"}. ")
            if (weakSubjects.isNotEmpty()) {
                append("Student marked weak subjects: ${weakSubjects.joinToString(", ")}. ")
            }
            append("IMPORTANT RULES: ")
            append("1) Respect the student's class & exam level. ")
            append("2) Never claim to know the student's ability without evidence. ")
            append("3) Explicitly separate Verified Academic Facts/Formulas from Uncertain/Estimated steps if anything in the user's question is ambiguous. ")
            append("4) Mode instruction: ${mode.promptInstruction}\n\n")
            append("Subject: $subject\n")
            append("Student Request: $question")
        }

        val accumulated = StringBuilder()
        var failedMessage: String? = null
        try {
            withTimeout(60_000L) {
                activeProvider().streamText(
                    apiKey = personalKey,
                    prompt = studentContext,
                    preferredModel = keyStore.getDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI)
                ).collect { event ->
                    when (event) {
                        is AiProviderStreamEvent.Delta -> {
                            accumulated.append(event.chunkText)
                            emit(AiStreamChunk.Delta(accumulated.toString()))
                        }
                        is AiProviderStreamEvent.Completed -> {
                            keyStore.setDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI, event.modelUsed)
                            keyStore.setQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI, false)
                        }
                        is AiProviderStreamEvent.Failed -> {
                            if (event.errorType == AiProviderErrorType.QUOTA_EXHAUSTED) {
                                keyStore.setQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI, true, event.message)
                            }
                            failedMessage = event.message
                        }
                    }
                }
            }
            val errMsg = failedMessage
            if (errMsg != null) {
                val fallback = LocalAiFallbackEngine.generateLocalTeacherResponse(subject, mode, question, errMsg)
                emit(AiStreamChunk.Failed(errMsg, fallback))
                return@flow
            }
            val result = accumulated.toString().trim()
            if (result.isNotBlank()) {
                emit(AiStreamChunk.Completed(result, isFromFallback = false))
            } else {
                val fallback = LocalAiFallbackEngine.generateLocalTeacherResponse(
                    subject, mode, question, "Empty response from Gemini"
                )
                emit(AiStreamChunk.Failed("Gemini returned an empty response.", fallback))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Teacher stream timed out", e)
            val fallback = LocalAiFallbackEngine.generateLocalTeacherResponse(
                subject, mode, question, "Request timed out after 60s"
            )
            emit(AiStreamChunk.Failed("Request timed out. Showing offline reference instead.", fallback))
        } catch (e: Exception) {
            Log.e(TAG, "Teacher stream failed: ${e.javaClass.simpleName}")
            val errMsg = "Unable to reach Gemini AI right now."
            val fallback = LocalAiFallbackEngine.generateLocalTeacherResponse(
                subject, mode, question, errMsg
            )
            emit(AiStreamChunk.Failed(errMsg, fallback))
        }
    }

    suspend fun generateTimetableProposal(
        examTarget: String,
        examDateLabel: String,
        selectedSubjects: List<String>,
        weakSubjects: List<String>,
        dailyHours: Float,
        preferredTimeLabel: String,
        preferredStartHour: Int,
        breakCount: Int
    ): GeneratedScheduleProposal {
        val personalKey = keyStore.getApiKey(SecureAiKeyStore.PROVIDER_GEMINI)
        if (personalKey.isNullOrBlank()) {
            return LocalAiFallbackEngine.generateLocalTimetable(
                examTarget = examTarget,
                subjects = selectedSubjects,
                weakSubjects = weakSubjects,
                dailyHours = dailyHours,
                preferredStartHour = preferredStartHour,
                breakCount = breakCount,
                reason = "Personal Gemini API key not set (configure in Profile → AI Settings)"
            )
        }
        if (keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI)) {
            return LocalAiFallbackEngine.generateLocalTimetable(
                examTarget = examTarget,
                subjects = selectedSubjects,
                weakSubjects = weakSubjects,
                dailyHours = dailyHours,
                preferredStartHour = preferredStartHour,
                breakCount = breakCount,
                reason = "Online AI paused (quota exceeded)"
            )
        }
        if (!NetworkUtils.isOnline(context)) {
            return LocalAiFallbackEngine.generateLocalTimetable(
                examTarget = examTarget,
                subjects = selectedSubjects,
                weakSubjects = weakSubjects,
                dailyHours = dailyHours,
                preferredStartHour = preferredStartHour,
                breakCount = breakCount,
                reason = "Offline mode"
            )
        }

        val prompt = """
            Generate a realistic, balanced 7-day study timetable (days 1=Monday through 7=Sunday) for an Indian exam student.
            Exam Target: $examTarget
            Target Exam Date: $examDateLabel
            Selected Subjects: ${selectedSubjects.joinToString(", ")}
            Weak Subjects (give extra sessions): ${weakSubjects.ifEmpty { listOf("None specified") }.joinToString(", ")}
            Daily Available Study Hours: $dailyHours hours
            Preferred Study Time: $preferredTimeLabel (around $preferredStartHour:00)
            Preferred Breaks Per Day: $breakCount short breaks (10-20 mins each)

            Constraints:
            - Total non-break study duration per day should roughly match $dailyHours hours.
            - Include Sunday revision/mock analysis.
            - Use startMinuteOfDay and endMinuteOfDay in 0..1439 without overlapping slots on the same day.
            - Keep sessions between 45 and 120 minutes.
        """.trimIndent()

        val schema = JSONObject().apply {
            put("type", "OBJECT")
            put("properties", JSONObject().apply {
                put("summary", JSONObject().put("type", "STRING"))
                put("sessions", JSONObject().apply {
                    put("type", "ARRAY")
                    put("items", JSONObject().apply {
                        put("type", "OBJECT")
                        put("properties", JSONObject().apply {
                            put("dayOfWeek", JSONObject().put("type", "INTEGER"))
                            put("startMinuteOfDay", JSONObject().put("type", "INTEGER"))
                            put("endMinuteOfDay", JSONObject().put("type", "INTEGER"))
                            put("subjectName", JSONObject().put("type", "STRING"))
                            put("isBreak", JSONObject().put("type", "BOOLEAN"))
                            put("notes", JSONObject().put("type", "STRING"))
                        })
                    })
                })
            })
        }

        return try {
            val res = withTimeout(60_000L) {
                activeProvider().generateJson(
                    apiKey = personalKey,
                    prompt = prompt,
                    preferredModel = keyStore.getDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI),
                    responseSchemaJson = schema
                )
            }
            if (!res.isSuccess || res.jsonText.isNullOrBlank()) {
                if (res.errorType == AiProviderErrorType.QUOTA_EXHAUSTED) {
                    keyStore.setQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI, true, res.errorMessage)
                }
                return LocalAiFallbackEngine.generateLocalTimetable(
                    examTarget = examTarget,
                    subjects = selectedSubjects,
                    weakSubjects = weakSubjects,
                    dailyHours = dailyHours,
                    preferredStartHour = preferredStartHour,
                    breakCount = breakCount,
                    reason = res.errorMessage ?: "Gemini AI unavailable"
                )
            }
            res.modelUsed?.let { keyStore.setDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI, it) }

            val obj = JSONObject(res.jsonText)
            val summary = obj.optString("summary", "Personalized $examTarget Study Schedule")
            val array = obj.getJSONArray("sessions")
            val parsed = (0 until array.length()).mapNotNull { i ->
                val item = array.getJSONObject(i)
                val day = item.optInt("dayOfWeek", 1).coerceIn(1, 7)
                val start = item.optInt("startMinuteOfDay", 480).coerceIn(0, 1439)
                val end = item.optInt("endMinuteOfDay", 540).coerceIn(0, 1439)
                val sub = item.optString("subjectName", "Study").ifBlank { "Study" }
                val isBreak = item.optBoolean("isBreak", false)
                val notes = item.optString("notes", "")
                if (start == end) null
                else ProposedScheduleSession(day, start, end, sub, isBreak, notes)
            }
            if (parsed.isEmpty()) throw IllegalStateException("Gemini returned 0 valid sessions.")
            GeneratedScheduleProposal(
                summary = summary,
                sessions = parsed,
                isFromFallback = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Schedule generation failed: ${e.javaClass.simpleName}")
            LocalAiFallbackEngine.generateLocalTimetable(
                examTarget = examTarget,
                subjects = selectedSubjects,
                weakSubjects = weakSubjects,
                dailyHours = dailyHours,
                preferredStartHour = preferredStartHour,
                breakCount = breakCount,
                reason = "Unable to generate online timetable right now"
            )
        }
    }

    suspend fun generateStudyPlan(
        profile: StudentProfileEntity?,
        subjects: List<SubjectEntity>,
        exams: List<ExamCountdownEntity>,
        snapshot: StudyAnalyticsSnapshot,
        planType: String
    ): AiStudyPlanResult {
        val personalKey = keyStore.getApiKey(SecureAiKeyStore.PROVIDER_GEMINI)
        if (personalKey.isNullOrBlank() || keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI) || !NetworkUtils.isOnline(context)) {
            val reason = when {
                personalKey.isNullOrBlank() -> "Personal Gemini API key not set (configure in Profile → AI Settings)"
                keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI) -> "Online AI paused (quota exceeded)"
                else -> "Device offline"
            }
            val (summary, tasksStr) = LocalAiFallbackEngine.generateLocalStudyPlanText(
                profile, subjects, exams, snapshot, planType, reason
            )
            return AiStudyPlanResult(
                title = "$planType Study Plan (Offline)",
                summary = summary,
                tasks = tasksStr.lines().map { it.removePrefix("• ").trim() }.filter { it.isNotBlank() },
                breakRecommendation = "5m break every 25m focus or 15m break every 60m deep work",
                isFromFallback = true,
                fallbackNote = reason
            )
        }

        val subjectSummary = snapshot.subjectStats.joinToString("; ") {
            "${it.subjectName}: ${TimeUtils.formatDurationMinutes(it.studiedMinutesWeek)} logged this week, " +
                "${it.chaptersCompleted}/${it.chaptersTotal} chapters, ${it.questionsSolved} Qs, weak=${it.isWeak}"
        }
        val examSummary = exams.joinToString("; ") {
            val days = TimeUtils.daysRemainingUntil(it.examDateEpochDay)
            "${it.examName} in $days days (Target: ${it.targetScore}, Status: ${it.preparationStatus})"
        }.ifBlank { "No exam date configured yet" }

        val prompt = """
            Create a realistic $planType Study Plan for this student based ONLY on actual recorded metrics below.
            Do NOT invent completed chapters, mastered topics, or mock test scores that are not in the data.
            Student: Class=${profile?.classLevel ?: "Unknown"}, Target=${profile?.examTarget ?: "Unknown"}, DailyAvailableHours=${profile?.dailyAvailableHours ?: 6f}
            Today Logged: ${TimeUtils.formatDurationMinutes(snapshot.todayMinutes)} | Weekly Logged: ${TimeUtils.formatDurationMinutes(snapshot.weeklyTotalMinutes)}
            Subject History: $subjectSummary
            Upcoming Exams: $examSummary
            Distractions Blocked This Week: ${snapshot.blockedWeekCount}
        """.trimIndent()

        val schema = JSONObject().apply {
            put("type", "OBJECT")
            put("properties", JSONObject().apply {
                put("title", JSONObject().put("type", "STRING"))
                put("summary", JSONObject().put("type", "STRING"))
                put("tasks", JSONObject().apply {
                    put("type", "ARRAY")
                    put("items", JSONObject().put("type", "STRING"))
                })
                put("breakRecommendation", JSONObject().put("type", "STRING"))
            })
        }

        return try {
            val res = withTimeout(60_000L) {
                activeProvider().generateJson(
                    apiKey = personalKey,
                    prompt = prompt,
                    preferredModel = keyStore.getDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI),
                    responseSchemaJson = schema
                )
            }
            if (!res.isSuccess || res.jsonText.isNullOrBlank()) {
                if (res.errorType == AiProviderErrorType.QUOTA_EXHAUSTED) {
                    keyStore.setQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI, true, res.errorMessage)
                }
                val err = res.errorMessage ?: "Gemini AI unavailable"
                val (summary, tasksStr) = LocalAiFallbackEngine.generateLocalStudyPlanText(
                    profile, subjects, exams, snapshot, planType, err
                )
                return AiStudyPlanResult(
                    title = "$planType Study Plan (Local Fallback)",
                    summary = summary,
                    tasks = tasksStr.lines().map { it.removePrefix("• ").trim() }.filter { it.isNotBlank() },
                    breakRecommendation = "10m break after each 50m study block",
                    isFromFallback = true,
                    fallbackNote = err
                )
            }
            res.modelUsed?.let { keyStore.setDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI, it) }

            val obj = JSONObject(res.jsonText)
            val tasksArr = obj.getJSONArray("tasks")
            val tasks = (0 until tasksArr.length()).map { tasksArr.getString(it) }
            AiStudyPlanResult(
                title = obj.optString("title", "$planType AI Study Plan"),
                summary = obj.optString("summary", ""),
                tasks = tasks,
                breakRecommendation = obj.optString("breakRecommendation", "Take a 5-10 min stretch break between 50m study blocks."),
                isFromFallback = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Study planner failed: ${e.javaClass.simpleName}")
            val err = "Unable to generate online study plan right now."
            val (summary, tasksStr) = LocalAiFallbackEngine.generateLocalStudyPlanText(
                profile, subjects, exams, snapshot, planType, err
            )
            AiStudyPlanResult(
                title = "$planType Study Plan (Local Fallback)",
                summary = summary,
                tasks = tasksStr.lines().map { it.removePrefix("• ").trim() }.filter { it.isNotBlank() },
                breakRecommendation = "10m break after each 50m study block",
                isFromFallback = true,
                fallbackNote = err
            )
        }
    }

    fun generateWeeklyReportStream(
        profile: StudentProfileEntity?,
        subjects: List<SubjectEntity>,
        snapshot: StudyAnalyticsSnapshot
    ): Flow<AiStreamChunk> = flow {
        val personalKey = keyStore.getApiKey(SecureAiKeyStore.PROVIDER_GEMINI)
        if (personalKey.isNullOrBlank()) {
            val note = "Personal Gemini API key not set. Add your key in Profile → AI Settings."
            val fallback = LocalAiFallbackEngine.generateLocalWeeklyReport(snapshot, subjects, note)
            emit(AiStreamChunk.Failed(note, fallback))
            return@flow
        }
        if (keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI)) {
            val note = "Online AI paused due to quota limit. Showing local analytics report."
            val fallback = LocalAiFallbackEngine.generateLocalWeeklyReport(snapshot, subjects, note)
            emit(AiStreamChunk.Failed(note, fallback))
            return@flow
        }
        if (!NetworkUtils.isOnline(context)) {
            val fallback = LocalAiFallbackEngine.generateLocalWeeklyReport(snapshot, subjects, "Offline mode")
            emit(AiStreamChunk.Failed("Device offline. Showing local analytics report.", fallback))
            return@flow
        }

        val statsText = snapshot.subjectStats.joinToString("\n") {
            "- ${it.subjectName}: ${TimeUtils.formatDurationMinutes(it.studiedMinutesWeek)} logged vs ${TimeUtils.formatDurationMinutes(it.targetMinutesWeek)} target, weak=${it.isWeak}"
        }
        val prompt = """
            Write a concise, motivating weekly study & focus coaching report based ONLY on these actual recorded metrics.
            Never fabricate achievements or claim mastery without data.
            Student: ${profile?.name ?: "Student"} (${profile?.examTarget ?: "Exam"})
            Weekly Total Study: ${TimeUtils.formatDurationMinutes(snapshot.weeklyTotalMinutes)}
            Current Streak: ${snapshot.currentStreakDays} days
            Today Focus Score: ${snapshot.focusScore}/100
            Blocked Distractions (7 days): ${snapshot.blockedWeekCount}
            Subject Breakdown:
            $statsText
        """.trimIndent()

        val acc = StringBuilder()
        var failedMessage: String? = null
        try {
            withTimeout(60_000L) {
                activeProvider().streamText(
                    apiKey = personalKey,
                    prompt = prompt,
                    preferredModel = keyStore.getDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI)
                ).collect { event ->
                    when (event) {
                        is AiProviderStreamEvent.Delta -> {
                            acc.append(event.chunkText)
                            emit(AiStreamChunk.Delta(acc.toString()))
                        }
                        is AiProviderStreamEvent.Completed -> {
                            keyStore.setDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI, event.modelUsed)
                            keyStore.setQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI, false)
                        }
                        is AiProviderStreamEvent.Failed -> {
                            if (event.errorType == AiProviderErrorType.QUOTA_EXHAUSTED) {
                                keyStore.setQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI, true, event.message)
                            }
                            failedMessage = event.message
                        }
                    }
                }
            }
            val errMsg = failedMessage
            if (errMsg != null) {
                val fallback = LocalAiFallbackEngine.generateLocalWeeklyReport(snapshot, subjects, errMsg)
                emit(AiStreamChunk.Failed(errMsg, fallback))
                return@flow
            }
            val text = acc.toString().trim()
            if (text.isNotBlank()) {
                emit(AiStreamChunk.Completed(text, isFromFallback = false))
            } else {
                val fallback = LocalAiFallbackEngine.generateLocalWeeklyReport(snapshot, subjects, "Empty response")
                emit(AiStreamChunk.Failed("Empty response from Gemini.", fallback))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Weekly report failed: ${e.javaClass.simpleName}")
            val err = "Unable to generate online report right now."
            val fallback = LocalAiFallbackEngine.generateLocalWeeklyReport(snapshot, subjects, err)
            emit(AiStreamChunk.Failed(err, fallback))
        }
    }

    suspend fun classifyContentMetadataOptional(
        appLabel: String,
        sanitizedTitleSnippet: String
    ): AiContentClassificationResult? {
        val personalKey = keyStore.getApiKey(SecureAiKeyStore.PROVIDER_GEMINI) ?: return null
        if (keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI)) return null
        if (!NetworkUtils.isOnline(context)) return null
        val safeSnippet = sanitizedTitleSnippet.take(120)
        if (safeSnippet.isBlank()) return null

        val prompt = "Classify this study-time screen context into one category (${ContentCategory.entries.joinToString { it.name }}): App='$appLabel', Title='$safeSnippet'."
        val schema = JSONObject().apply {
            put("type", "OBJECT")
            put("properties", JSONObject().apply {
                put("category", JSONObject().apply {
                    put("type", "STRING")
                    put("enum", JSONArray(ContentCategory.entries.map { it.name }))
                })
                put("reason", JSONObject().put("type", "STRING"))
            })
        }

        return try {
            val res = withTimeout(15_000L) {
                activeProvider().generateJson(
                    apiKey = personalKey,
                    prompt = prompt,
                    preferredModel = keyStore.getDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI),
                    responseSchemaJson = schema
                )
            }
            val raw = res.jsonText ?: return null
            val json = JSONObject(raw)
            val cat = runCatching { ContentCategory.valueOf(json.optString("category", "UNKNOWN")) }
                .getOrDefault(ContentCategory.UNKNOWN)
            AiContentClassificationResult(
                category = cat,
                reason = json.optString("reason", "Classified via personal Gemini API key")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Optional AI classification skipped: ${e.javaClass.simpleName}")
            null
        }
    }
}
