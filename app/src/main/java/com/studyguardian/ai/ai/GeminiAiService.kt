package com.studyguardian.ai.ai

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import com.studyguardian.ai.analytics.StudyAnalyticsSnapshot
import com.studyguardian.ai.data.ExamCountdownEntity
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.data.SubjectEntity
import com.studyguardian.ai.domain.AiTeacherMode
import com.studyguardian.ai.domain.ContentCategory
import com.studyguardian.ai.domain.GeneratedMockTest
import com.studyguardian.ai.domain.GeneratedScheduleProposal
import com.studyguardian.ai.domain.MockTestPattern
import com.studyguardian.ai.domain.MockTestQuestion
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
private const val DEFAULT_MODEL = "gemini-3.8-flash"
private const val LITE_MODEL = "gemini-3.5-flash-lite"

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
    private val appContext = context.applicationContext ?: context

    private val teacherTextModel by lazy {
        Firebase.ai.generativeModel(DEFAULT_MODEL)
    }

    private val timetableSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(description = "Brief summary of the weekly study timetable"),
                "sessions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "dayOfWeek" to Schema.integer(description = "1=Monday through 7=Sunday"),
                            "startMinuteOfDay" to Schema.integer(description = "Start minute of day 0..1439"),
                            "endMinuteOfDay" to Schema.integer(description = "End minute of day 0..1439"),
                            "subjectName" to Schema.string(description = "Study subject or break label"),
                            "isBreak" to Schema.boolean(description = "True if recharge break"),
                            "notes" to Schema.string(description = "Study focus note")
                        )
                    ),
                    description = "Non-overlapping study and break sessions across days 1..7"
                )
            )
        )
    }

    private val timetableJsonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = timetableSchema
            }
        )
    }

    private val studyPlanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Short title of the study plan"),
                "summary" to Schema.string(description = "Summary of focus targets based on recorded metrics"),
                "tasks" to Schema.array(
                    items = Schema.string(),
                    description = "Actionable study tasks"
                ),
                "breakRecommendation" to Schema.string(description = "Recommended break cadence")
            )
        )
    }

    private val studyPlanJsonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = studyPlanSchema
            }
        )
    }

    private val classifierSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "category" to Schema.enumeration(
                    values = ContentCategory.entries.map { it.name },
                    description = "Best matching category for the screen title"
                ),
                "reason" to Schema.string(description = "Short classification explanation")
            )
        )
    }

    private val classifierJsonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = LITE_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = classifierSchema
            }
        )
    }

    private val mockTestSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Descriptive mock test title"),
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string(description = "Complete question stem"),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "Exactly 4 distinct MCQ choices"
                            ),
                            "correctIndex" to Schema.integer(description = "Zero-based index 0..3 of correct option"),
                            "explanation" to Schema.string(description = "Step-by-step concise solution"),
                            "topic" to Schema.string(description = "Chapter or subtopic name")
                        )
                    ),
                    description = "Unique MCQ questions matching the requested class and pattern"
                )
            )
        )
    }

    private val mockTestJsonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = mockTestSchema
            }
        )
    }

    private fun activeProvider(): AiProvider =
        AiProviderRegistry.getProvider(SecureAiKeyStore.PROVIDER_GEMINI)

    private fun isFirebaseAiReady(): Boolean = runCatching {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        FirebaseApp.getApps(appContext).isNotEmpty()
    }.getOrDefault(false)

    suspend fun testPersonalApiKey(rawKey: String): AiConnectionTestResult {
        if (!NetworkUtils.isOnline(appContext)) {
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
        val activePersonalKey = personalKey?.takeIf { it.isNotBlank() && !keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI) }
        val firebaseReady = activePersonalKey == null && isFirebaseAiReady()

        if (activePersonalKey == null && !firebaseReady) {
            val note = if (keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI)) {
                "Online AI is paused because your personal API quota was exhausted. Offline reference is active; update or remove your key in AI Settings."
            } else {
                "Gemini AI backend is not configured in this build. Add your personal Gemini API key in Profile → AI Settings."
            }
            val fallback = LocalAiFallbackEngine.generateLocalTeacherResponse(subject, mode, question, note)
            emit(AiStreamChunk.Failed(note, fallback))
            return@flow
        }

        if (!NetworkUtils.isOnline(appContext)) {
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
            if (activePersonalKey != null) {
                withTimeout(60_000L) {
                    activeProvider().streamText(
                        apiKey = activePersonalKey,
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
            } else {
                withTimeout(60_000L) {
                    teacherTextModel.generateContentStream(studentContext).collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            accumulated.append(chunkText)
                            emit(AiStreamChunk.Delta(accumulated.toString()))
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
            Log.e(TAG, "Teacher stream timed out.")
            val fallback = LocalAiFallbackEngine.generateLocalTeacherResponse(
                subject, mode, question, "Request timed out after 60s"
            )
            emit(AiStreamChunk.Failed("Request timed out after 60 seconds. Showing offline reference instead.", fallback))
        } catch (e: Exception) {
            Log.e(TAG, "Teacher stream failed (" + e.javaClass.simpleName + ").")
            val errMsg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to reach Gemini AI right now."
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
        breakCount: Int,
        studyBlockMinutes: Int = 60,
        restBlockMinutes: Int = 15
    ): GeneratedScheduleProposal {
        val personalKey = keyStore.getApiKey(SecureAiKeyStore.PROVIDER_GEMINI)
        val activePersonalKey = personalKey?.takeIf { it.isNotBlank() && !keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI) }
        val firebaseReady = activePersonalKey == null && isFirebaseAiReady()

        if (activePersonalKey == null && !firebaseReady) {
            val reason = if (keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI)) {
                "Online AI paused (personal key quota exceeded)"
            } else {
                "Gemini backend not configured (add personal API key in Profile → AI Settings)"
            }
            return LocalAiFallbackEngine.generateLocalTimetable(
                examTarget = examTarget,
                subjects = selectedSubjects,
                weakSubjects = weakSubjects,
                dailyHours = dailyHours,
                preferredStartHour = preferredStartHour,
                breakCount = breakCount,
                studyBlockMinutes = studyBlockMinutes,
                restBlockMinutes = restBlockMinutes,
                reason = reason
            )
        }
        if (!NetworkUtils.isOnline(appContext)) {
            return LocalAiFallbackEngine.generateLocalTimetable(
                examTarget = examTarget,
                subjects = selectedSubjects,
                weakSubjects = weakSubjects,
                dailyHours = dailyHours,
                preferredStartHour = preferredStartHour,
                breakCount = breakCount,
                studyBlockMinutes = studyBlockMinutes,
                restBlockMinutes = restBlockMinutes,
                reason = "Offline mode"
            )
        }

        val prompt = """
            Generate a realistic, balanced, healthy 7-day study timetable (days 1=Monday through 7=Sunday) for an Indian exam student.
            Exam Target: $examTarget
            Target Exam Date: $examDateLabel
            Selected Subjects: ${selectedSubjects.joinToString(", ")}
            Weak Subjects (give extra sessions): ${weakSubjects.ifEmpty { listOf("None specified") }.joinToString(", ")}
            Daily Available Study Hours: $dailyHours hours
            Preferred Study Time: $preferredTimeLabel (around $preferredStartHour:00)
            Preferred Study Block Duration: $studyBlockMinutes minutes per study slot
            Preferred Rest & Break Duration: $restBlockMinutes minutes per break
            Preferred Breaks Per Day: $breakCount breaks

            Constraints:
            - Total non-break study duration per day should roughly match $dailyHours hours, structured in ~$studyBlockMinutes-minute study sessions.
            - Include wholesome rest, nutritious food, and physical activity breaks (e.g., Healthy Breakfast & Hydration, Protein Lunch & Short Power Nap, Active Rest/Stretching, Evening Fruit Snack & Fresh Air Walk, Dinner & Family Relaxation) with isBreak=true lasting ~$restBlockMinutes minutes (or 30-60 mins for full meals).
            - Include Sunday revision/mock analysis.
            - Use startMinuteOfDay and endMinuteOfDay in 0..1439 without overlapping slots on the same day.
        """.trimIndent()

        return try {
            val rawJson: String = if (activePersonalKey != null) {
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
                val res = withTimeout(60_000L) {
                    activeProvider().generateJson(
                        apiKey = activePersonalKey,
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
                        studyBlockMinutes = studyBlockMinutes,
                        restBlockMinutes = restBlockMinutes,
                        reason = res.errorMessage ?: "Gemini AI unavailable"
                    )
                }
                res.modelUsed?.let { keyStore.setDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI, it) }
                res.jsonText
            } else {
                val response = withTimeout(60_000L) {
                    timetableJsonModel.generateContent(prompt)
                }
                response.text?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Firebase AI returned an empty timetable response.")
            }

            val obj = JSONObject(rawJson)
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
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Schedule generation timed out.")
            LocalAiFallbackEngine.generateLocalTimetable(
                examTarget = examTarget,
                subjects = selectedSubjects,
                weakSubjects = weakSubjects,
                dailyHours = dailyHours,
                preferredStartHour = preferredStartHour,
                breakCount = breakCount,
                studyBlockMinutes = studyBlockMinutes,
                restBlockMinutes = restBlockMinutes,
                reason = "Request timed out after 60 seconds"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Schedule generation failed (" + e.javaClass.simpleName + ").")
            LocalAiFallbackEngine.generateLocalTimetable(
                examTarget = examTarget,
                subjects = selectedSubjects,
                weakSubjects = weakSubjects,
                dailyHours = dailyHours,
                preferredStartHour = preferredStartHour,
                breakCount = breakCount,
                studyBlockMinutes = studyBlockMinutes,
                restBlockMinutes = restBlockMinutes,
                reason = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to generate online timetable right now"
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
        val activePersonalKey = personalKey?.takeIf { it.isNotBlank() && !keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI) }
        val firebaseReady = activePersonalKey == null && isFirebaseAiReady()

        if ((activePersonalKey == null && !firebaseReady) || !NetworkUtils.isOnline(appContext)) {
            val reason = when {
                !NetworkUtils.isOnline(appContext) -> "Device offline"
                keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI) -> "Online AI paused (quota exceeded)"
                else -> "Gemini backend not configured (add personal API key in Profile → AI Settings)"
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

        return try {
            val rawJson: String = if (activePersonalKey != null) {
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
                val res = withTimeout(60_000L) {
                    activeProvider().generateJson(
                        apiKey = activePersonalKey,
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
                res.jsonText
            } else {
                val response = withTimeout(60_000L) {
                    studyPlanJsonModel.generateContent(prompt)
                }
                response.text?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Firebase AI returned an empty study plan response.")
            }

            val obj = JSONObject(rawJson)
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
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Study planner timed out.")
            val err = "Study plan generation timed out after 60 seconds."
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
        } catch (e: Exception) {
            Log.e(TAG, "Study planner failed (" + e.javaClass.simpleName + ").")
            val err = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to generate online study plan right now."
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
        val activePersonalKey = personalKey?.takeIf { it.isNotBlank() && !keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI) }
        val firebaseReady = activePersonalKey == null && isFirebaseAiReady()

        if (activePersonalKey == null && !firebaseReady) {
            val note = if (keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI)) {
                "Online AI paused due to quota limit. Showing local analytics report."
            } else {
                "Gemini backend not configured. Add your personal API key in Profile → AI Settings."
            }
            val fallback = LocalAiFallbackEngine.generateLocalWeeklyReport(snapshot, subjects, note)
            emit(AiStreamChunk.Failed(note, fallback))
            return@flow
        }
        if (!NetworkUtils.isOnline(appContext)) {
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
            if (activePersonalKey != null) {
                withTimeout(60_000L) {
                    activeProvider().streamText(
                        apiKey = activePersonalKey,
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
            } else {
                withTimeout(60_000L) {
                    teacherTextModel.generateContentStream(prompt).collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            acc.append(chunkText)
                            emit(AiStreamChunk.Delta(acc.toString()))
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
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Weekly report timed out.")
            val err = "Weekly report timed out after 60 seconds."
            val fallback = LocalAiFallbackEngine.generateLocalWeeklyReport(snapshot, subjects, err)
            emit(AiStreamChunk.Failed(err, fallback))
        } catch (e: Exception) {
            Log.e(TAG, "Weekly report failed (" + e.javaClass.simpleName + ").")
            val err = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to generate online report right now."
            val fallback = LocalAiFallbackEngine.generateLocalWeeklyReport(snapshot, subjects, err)
            emit(AiStreamChunk.Failed(err, fallback))
        }
    }

    suspend fun classifyContentMetadataOptional(
        appLabel: String,
        sanitizedTitleSnippet: String
    ): AiContentClassificationResult? {
        val personalKey = keyStore.getApiKey(SecureAiKeyStore.PROVIDER_GEMINI)
        val activePersonalKey = personalKey?.takeIf { it.isNotBlank() && !keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI) }
        val firebaseReady = activePersonalKey == null && isFirebaseAiReady()
        if (activePersonalKey == null && !firebaseReady) return null
        if (!NetworkUtils.isOnline(appContext)) return null
        val safeSnippet = sanitizedTitleSnippet.take(120)
        if (safeSnippet.isBlank()) return null

        val prompt = "Classify this study-time screen context into one category (${ContentCategory.entries.joinToString { it.name }}): App='$appLabel', Title='$safeSnippet'."

        return try {
            val raw = if (activePersonalKey != null) {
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
                val res = withTimeout(15_000L) {
                    activeProvider().generateJson(
                        apiKey = activePersonalKey,
                        prompt = prompt,
                        preferredModel = keyStore.getDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI),
                        responseSchemaJson = schema
                    )
                }
                res.jsonText ?: return null
            } else {
                val res = withTimeout(15_000L) {
                    classifierJsonModel.generateContent(prompt)
                }
                res.text?.takeIf { it.isNotBlank() } ?: return null
            }

            val json = JSONObject(raw)
            val cat = runCatching { ContentCategory.valueOf(json.optString("category", "UNKNOWN")) }
                .getOrDefault(ContentCategory.UNKNOWN)
            AiContentClassificationResult(
                category = cat,
                reason = json.optString("reason", if (activePersonalKey != null) "Classified via personal Gemini API key" else "Classified via Gemini 3.5 Flash-Lite")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Optional AI classification skipped (" + e.javaClass.simpleName + ").")
            null
        }
    }

    suspend fun generateClassMockTest(
        classLabel: String,
        subject: String,
        pattern: MockTestPattern,
        topicFocus: String,
        questionCount: Int,
        onProgress: (String) -> Unit = {}
    ): GeneratedMockTest {
        val targetCount = questionCount.coerceIn(5, 50)
        val personalKey = keyStore.getApiKey(SecureAiKeyStore.PROVIDER_GEMINI)
        val activePersonalKey = personalKey?.takeIf { it.isNotBlank() && !keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI) }
        val firebaseReady = activePersonalKey == null && isFirebaseAiReady()

        if (activePersonalKey == null && !firebaseReady) {
            val reason = if (keyStore.isQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI)) {
                "Online AI paused (personal key quota exceeded)"
            } else {
                "Gemini backend not configured"
            }
            return LocalAiFallbackEngine.generateLocalMockTest(
                classLabel = classLabel,
                subject = subject,
                pattern = pattern,
                topicFocus = topicFocus,
                questionCount = targetCount,
                reason = reason
            )
        }
        if (!NetworkUtils.isOnline(appContext)) {
            return LocalAiFallbackEngine.generateLocalMockTest(
                classLabel = classLabel,
                subject = subject,
                pattern = pattern,
                topicFocus = topicFocus,
                questionCount = targetCount,
                reason = "Device offline"
            )
        }

        val batchSizes = if (targetCount <= 25) {
            listOf(targetCount)
        } else {
            val firstBatch = (targetCount + 1) / 2
            val secondBatch = targetCount - firstBatch
            listOf(firstBatch, secondBatch)
        }

        val collected = mutableListOf<MockTestQuestion>()
        var generatedTitle = "$classLabel • $subject Mock Test (${pattern.label})"

        try {
            for ((batchIdx, batchCount) in batchSizes.withIndex()) {
                onProgress("Generating batch ${batchIdx + 1} of ${batchSizes.size} ($batchCount questions)...")
                val existingStems = collected.map { it.question.take(90) }
                val avoidSection = if (existingStems.isEmpty()) {
                    ""
                } else {
                    "\nDO NOT repeat or rephrase any of these already generated questions:\n- " +
                        existingStems.joinToString("\n- ")
                }
                val focusLine = topicFocus.trim().takeIf { it.isNotBlank() }
                    ?: "Full $classLabel syllabus mix across core chapters"

                val prompt = """
                    Generate $batchCount unique, exam-accurate multiple-choice questions (MCQs).
                    Student Class / Level: $classLabel
                    Subject: $subject
                    Exam Pattern: ${pattern.label}
                    Chapter / Topic Focus: $focusLine
                    Batch: ${batchIdx + 1} of ${batchSizes.size} (ensure distinct topics & progressive difficulty: easy, moderate, conceptual/numerical).
                    $avoidSection

                    Strict requirements:
                    - Every question MUST have exactly 4 distinct options (A, B, C, D strings without letter prefixes).
                    - correctIndex MUST be an integer from 0 to 3 matching the right option.
                    - explanation MUST concisely verify why the correct option works.
                    - Questions must be 100% appropriate for $classLabel $subject.
                """.trimIndent()

                val rawJson: String = if (activePersonalKey != null) {
                    val schema = JSONObject().apply {
                        put("type", "OBJECT")
                        put("properties", JSONObject().apply {
                            put("title", JSONObject().put("type", "STRING"))
                            put("questions", JSONObject().apply {
                                put("type", "ARRAY")
                                put("items", JSONObject().apply {
                                    put("type", "OBJECT")
                                    put("properties", JSONObject().apply {
                                        put("question", JSONObject().put("type", "STRING"))
                                        put("options", JSONObject().apply {
                                            put("type", "ARRAY")
                                            put("items", JSONObject().put("type", "STRING"))
                                        })
                                        put("correctIndex", JSONObject().put("type", "INTEGER"))
                                        put("explanation", JSONObject().put("type", "STRING"))
                                        put("topic", JSONObject().put("type", "STRING"))
                                    })
                                })
                            })
                        })
                    }
                    val res = withTimeout(60_000L) {
                        activeProvider().generateJson(
                            apiKey = activePersonalKey,
                            prompt = prompt,
                            preferredModel = keyStore.getDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI),
                            responseSchemaJson = schema
                        )
                    }
                    if (!res.isSuccess || res.jsonText.isNullOrBlank()) {
                        if (res.errorType == AiProviderErrorType.QUOTA_EXHAUSTED) {
                            keyStore.setQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI, true, res.errorMessage)
                        }
                        throw IllegalStateException(res.errorMessage ?: "Gemini AI unavailable")
                    }
                    res.modelUsed?.let { keyStore.setDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI, it) }
                    res.jsonText
                } else {
                    val response = withTimeout(60_000L) {
                        mockTestJsonModel.generateContent(prompt)
                    }
                    response.text?.takeIf { it.isNotBlank() }
                        ?: throw IllegalStateException("Firebase AI returned an empty mock test batch.")
                }

                val obj = JSONObject(rawJson)
                if (batchIdx == 0) {
                    obj.optString("title").takeIf { it.isNotBlank() }?.let { generatedTitle = it }
                }
                val qArr = obj.optJSONArray("questions") ?: JSONArray()
                for (i in 0 until qArr.length()) {
                    val item = qArr.optJSONObject(i) ?: continue
                    val qText = item.optString("question").trim()
                    if (qText.isBlank()) continue
                    val optsArr = item.optJSONArray("options") ?: continue
                    val opts = (0 until optsArr.length()).mapNotNull { idx ->
                        optsArr.optString(idx).trim().takeIf { it.isNotBlank() }
                    }
                    if (opts.size < 4) continue
                    val finalOpts = opts.take(4)
                    val correctIdx = item.optInt("correctIndex", 0).coerceIn(0, finalOpts.lastIndex)
                    val explanation = item.optString("explanation").trim()
                        .ifBlank { "Correct answer: ${finalOpts[correctIdx]}" }
                    val topic = item.optString("topic").trim().ifBlank { subject }
                    if (collected.none { it.question.equals(qText, ignoreCase = true) }) {
                        collected.add(
                            MockTestQuestion(
                                number = collected.size + 1,
                                question = qText,
                                options = finalOpts,
                                correctIndex = correctIdx,
                                explanation = explanation,
                                topic = topic
                            )
                        )
                    }
                }
            }

            if (collected.isEmpty()) {
                throw IllegalStateException("Gemini returned 0 valid MCQ items.")
            }

            // If AI returned slightly fewer than targetCount, top up cleanly only if short, keeping AI questions first
            val finalQuestions = if (collected.size >= targetCount) {
                collected.take(targetCount).mapIndexed { idx, q -> q.copy(number = idx + 1) }
            } else {
                val supplement = LocalAiFallbackEngine.generateLocalMockTest(
                    classLabel = classLabel,
                    subject = subject,
                    pattern = pattern,
                    topicFocus = topicFocus,
                    questionCount = targetCount - collected.size,
                    reason = "Supplemented remainder"
                ).questions
                (collected + supplement).take(targetCount).mapIndexed { idx, q -> q.copy(number = idx + 1) }
            }

            return GeneratedMockTest(
                title = generatedTitle,
                classLabel = classLabel,
                subject = subject,
                pattern = pattern,
                questions = finalQuestions,
                isFromFallback = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Mock test generation timed out.")
            return LocalAiFallbackEngine.generateLocalMockTest(
                classLabel = classLabel,
                subject = subject,
                pattern = pattern,
                topicFocus = topicFocus,
                questionCount = targetCount,
                reason = "Request timed out after 60s — loaded offline practice set"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Mock test generation failed (" + e.javaClass.simpleName + ").")
            return LocalAiFallbackEngine.generateLocalMockTest(
                classLabel = classLabel,
                subject = subject,
                pattern = pattern,
                topicFocus = topicFocus,
                questionCount = targetCount,
                reason = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "AI unavailable right now"
            )
        }
    }
}
