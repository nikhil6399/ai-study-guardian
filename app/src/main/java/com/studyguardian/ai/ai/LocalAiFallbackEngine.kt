package com.studyguardian.ai.ai

import com.studyguardian.ai.analytics.StudyAnalyticsSnapshot
import com.studyguardian.ai.data.ExamCountdownEntity
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.data.SubjectEntity
import com.studyguardian.ai.domain.AiTeacherMode
import com.studyguardian.ai.domain.GeneratedScheduleProposal
import com.studyguardian.ai.domain.ProposedScheduleSession
import com.studyguardian.ai.utils.TimeUtils
import kotlin.math.roundToInt

/**
 * Genuine deterministic local fallback used ONLY when the device is offline or Gemini quota/network is unavailable.
 * Clearly marks all outputs as offline local references without pretending to be live AI inference.
 */
object LocalAiFallbackEngine {

    fun generateLocalTeacherResponse(
        subject: String,
        mode: AiTeacherMode,
        question: String,
        reason: String
    ): String {
        val header = "[Offline / Local Reference Mode — $reason]\n\n"
        val cleanQ = question.trim()

        val subjectPack = when {
            subject.contains("Phys", ignoreCase = true) -> """
                Core Physics Formula & Concept Reference:
                • Kinematics: v = u + at, s = ut + 1/2 at^2, v^2 = u^2 + 2as
                • Newton's Laws & Impulse: F_net = dp/dt = ma, J = Δp
                • Work-Energy Theorem: W_total = ΔK = K_f - K_i; Power P = F·v
                • Electrostatics: F = k q1 q2 / r^2, E = -dV/dr, Gauss Law: Φ = q_in / ε₀
                • Current & Circuits: V = IR, P = I^2 R, Kirchhoff's Loop Rule ΣΔV = 0
                • Optics: 1/f = 1/v - 1/u (lens), 1/f = 1/v + 1/u (mirror)
            """.trimIndent()

            subject.contains("Chem", ignoreCase = true) -> """
                Core Chemistry Formula & Concept Reference:
                • Mole Concept: n = m/M = N/N_A = V_STP / 22.4 L
                • Ideal Gas: PV = nRT, K.E._avg = (3/2)RT per mole
                • Thermodynamics: ΔU = q + w, ΔG = ΔH - TΔS (spontaneous if ΔG < 0)
                • Equilibrium: ΔG° = -RT ln K, pH = -log[H+], Henderson: pH = pKa + log([A-]/[HA])
                • Kinetics (1st order): k = (2.303/t) log([A]₀/[A]), t_1/2 = 0.693/k
                • Electrochemistry: E_cell = E°_cell - (0.0591/n) log Q (at 298K)
            """.trimIndent()

            subject.contains("Math", ignoreCase = true) -> """
                Core Mathematics Formula & Concept Reference:
                • Quadratics: x = [-b ± √(b² - 4ac)] / 2a; α+β = -b/a, αβ = c/a
                • Progression: AP a_n = a+(n-1)d; GP S_∞ = a/(1-r) for |r|<1
                • Trigonometry: sin²θ + cos²θ = 1, sin(2θ) = 2sinθcosθ
                • Calculus: d/dx(x^n) = n x^(n-1); Integration by parts ∫u dv = uv - ∫v du
                • Vectors & 3D: a·b = |a||b|cosθ; Distance from point to plane |ax₁+by₁+cz₁+d|/√(a²+b²+c²)
                • Probability: P(A|B) = P(A∩B)/P(B), Bayes' Theorem
            """.trimIndent()

            else -> """
                Core Biology (NCERT / NEET) High-Yield Reference:
                • Cell Cycle: Interphase (G1 -> S DNA replication -> G2) -> M Phase
                • Photosynthesis: Light reaction (thylakoid: ATP + NADPH) -> Calvin cycle (stroma: RuBisCO fixes CO₂)
                • Respiration: Glycolysis (cytoplasm, net 2 ATP) -> Krebs cycle (matrix) -> ETS (inner membrane)
                • Genetics: DNA -> Transcription (mRNA) -> Translation (Protein); Lac Operon (inducible)
                • Human Physiology: Cardiac Output = Stroke Volume × Heart Rate (~5 L/min); GFR ~125 mL/min
            """.trimIndent()
        }

        val modeGuidance = when (mode) {
            AiTeacherMode.HINT_MODE -> "Problem-Solving Steps (Self-Solve Hint):\n1. List all given quantities in SI units.\n2. Identify the conserved quantity (energy, momentum, charge, or mass).\n3. Pick the matching relation from below and check boundary cases before plugging numbers."
            AiTeacherMode.SIMPLE_HINDI -> "Offline Hindi Study Guide:\n1. पहले सवाल में दिए गए मान (given values) लिखें।\n2. देखें कि कौन सा नियम या सूत्र लागू होता है।\n3. यूनिट्स (SI units) चेक करके हल करें। Live Gemini व्याख्या के लिए इंटरनेट से जुड़ें।"
            AiTeacherMode.FORMULAS -> "Offline Formula Sheet for $subject:"
            AiTeacherMode.REVISION_NOTES -> "Offline Quick Revision Checklist:\n• Revisit NCERT summary boxes & derivations.\n• Re-solve 10 previously marked tricky questions.\n• Write down error patterns in your mistake notebook."
            else -> "Offline Study Method for \"$cleanQ\":\nLive Gemini AI could not be reached right now, so here is your verified offline $subject reference sheet. Reconnect to the internet for step-by-step custom AI tutoring."
        }

        return "$header$modeGuidance\n\n$subjectPack\n\nNote: Verified offline reference formulas shown. Connect online for Gemini live explanation."
    }

    fun generateLocalTimetable(
        examTarget: String,
        subjects: List<String>,
        weakSubjects: List<String>,
        dailyHours: Float,
        preferredStartHour: Int,
        breakCount: Int,
        reason: String
    ): GeneratedScheduleProposal {
        val activeSubjects = subjects.ifEmpty { listOf("Physics", "Chemistry", "Mathematics") }
        val weightedList = buildList {
            activeSubjects.forEach { s ->
                add(s)
                if (weakSubjects.any { it.equals(s, ignoreCase = true) }) {
                    add(s) // Give extra priority slot to weak subjects
                }
            }
        }
        val totalMinutes = (dailyHours * 60f).roundToInt().coerceIn(60, 720)
        val slotsPerDay = (totalMinutes / 90).coerceIn(2, 5)
        val slotDuration = (totalMinutes / slotsPerDay).coerceIn(45, 120)
        val breakDuration = if (breakCount > 0) 15 else 0

        val sessions = mutableListOf<ProposedScheduleSession>()
        for (day in 1..7) {
            var cursor = (preferredStartHour * 60).coerceIn(300, 1260)
            val isSunday = day == 7
            for (idx in 0 until slotsPerDay) {
                val subject = if (isSunday && idx == slotsPerDay - 1) {
                    "Mock Test & Revision"
                } else {
                    weightedList[(day + idx) % weightedList.size]
                }
                val end = (cursor + slotDuration) % 1440
                val isWeak = weakSubjects.any { it.equals(subject, ignoreCase = true) }
                sessions.add(
                    ProposedScheduleSession(
                        dayOfWeek = day,
                        startMinuteOfDay = cursor,
                        endMinuteOfDay = end,
                        subjectName = subject,
                        isBreak = false,
                        notes = if (isWeak) "Priority weak-subject block ($examTarget)" else "Core concept + practice ($examTarget)"
                    )
                )
                cursor = end
                if (breakDuration > 0 && idx < slotsPerDay - 1 && idx < breakCount) {
                    val breakEnd = (cursor + breakDuration) % 1440
                    sessions.add(
                        ProposedScheduleSession(
                            dayOfWeek = day,
                            startMinuteOfDay = cursor,
                            endMinuteOfDay = breakEnd,
                            subjectName = "Recharge Break",
                            isBreak = true,
                            notes = "Hydrate and rest eyes"
                        )
                    )
                    cursor = breakEnd
                }
            }
        }

        return GeneratedScheduleProposal(
            summary = "Offline rule-based $examTarget timetable (${dailyHours}h/day, prioritizing weak subjects: ${weakSubjects.ifEmpty { listOf("Balanced") }.joinToString()})",
            sessions = sessions,
            isFromFallback = true,
            fallbackReason = reason
        )
    }

    fun generateLocalStudyPlanText(
        profile: StudentProfileEntity?,
        subjects: List<SubjectEntity>,
        exams: List<ExamCountdownEntity>,
        snapshot: StudyAnalyticsSnapshot,
        planType: String,
        reason: String
    ): Pair<String, String> {
        val weak = subjects.filter { it.isSelected && it.isWeak }.map { it.name }
        val active = subjects.filter { it.isSelected }.map { it.name }
        val nextExam = exams.firstOrNull()
        val daysLeft = nextExam?.let { TimeUtils.daysRemainingUntil(it.examDateEpochDay) }
        val targetHours = profile?.dailyAvailableHours ?: 6f

        val tasks = buildList {
            if (weak.isNotEmpty()) {
                add("Dedicate 40% of today's ${targetHours}h target to weak subject(s): ${weak.joinToString(", ")}")
            }
            active.take(3).forEach { sub ->
                val stat = snapshot.subjectStats.firstOrNull { it.subjectName == sub }
                val doneMins = stat?.studiedMinutesWeek ?: 0
                add("$sub: Complete 1 concept revision block + 25 PYQs (logged this week: ${TimeUtils.formatDurationMinutes(doneMins)})")
            }
            if (daysLeft != null && daysLeft >= 0) {
                add("Exam focus (${nextExam.examName} in $daysLeft days): Review mistake log & formula sheet for 30 min")
            } else {
                add("End-of-day active recall: summarize key formulas learned today without looking at notes")
            }
        }

        val summary = buildString {
            append("[Offline Local Plan — $reason]\n")
            append("$planType Plan based on your recorded ${TimeUtils.formatDurationMinutes(snapshot.weeklyTotalMinutes)} this week ")
            append("and ${snapshot.revisionProgressPercent}% syllabus chapter progress.")
        }

        return summary to tasks.joinToString("\n• ", prefix = "• ")
    }

    fun generateLocalWeeklyReport(
        snapshot: StudyAnalyticsSnapshot,
        subjects: List<SubjectEntity>,
        reason: String
    ): String {
        val weak = subjects.filter { it.isSelected && it.isWeak }.map { it.name }
        val topSubject = snapshot.subjectStats.maxByOrNull { it.studiedMinutesWeek }
        return buildString {
            append("[Offline Weekly Analytics Report — $reason]\n\n")
            append("• Total Study Logged (7 days): ${TimeUtils.formatDurationMinutes(snapshot.weeklyTotalMinutes)}\n")
            append("• Current Streak: ${snapshot.currentStreakDays} day(s)\n")
            append("• Today's Focus Score: ${snapshot.focusScore}/100\n")
            append("• Distractions Blocked (7 days): ${snapshot.blockedWeekCount}\n")
            if (topSubject != null) {
                append("• Most Studied Subject: ${topSubject.subjectName} (${TimeUtils.formatDurationMinutes(topSubject.studiedMinutesWeek)})\n")
            }
            if (weak.isNotEmpty()) {
                append("• Priority Weak Subjects: ${weak.joinToString(", ")} — schedule extra timed practice blocks here.\n")
            }
            append("\nConnect online for personalized Gemini AI weekly coaching insights.")
        }
    }
}
