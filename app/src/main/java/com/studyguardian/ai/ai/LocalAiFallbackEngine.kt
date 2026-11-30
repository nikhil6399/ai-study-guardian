package com.studyguardian.ai.ai

import com.studyguardian.ai.analytics.StudyAnalyticsSnapshot
import com.studyguardian.ai.data.ExamCountdownEntity
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.data.SubjectEntity
import com.studyguardian.ai.domain.AiTeacherMode
import com.studyguardian.ai.domain.GeneratedMockTest
import com.studyguardian.ai.domain.GeneratedScheduleProposal
import com.studyguardian.ai.domain.MockTestPattern
import com.studyguardian.ai.domain.MockTestQuestion
import com.studyguardian.ai.domain.ProposedScheduleSession
import com.studyguardian.ai.utils.TimeUtils
import java.util.Locale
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
        studyBlockMinutes: Int = 60,
        restBlockMinutes: Int = 15,
        reason: String
    ): GeneratedScheduleProposal {
        val activeSubjects = subjects.ifEmpty { listOf("Physics", "Chemistry", "Mathematics") }
        val weightedList = buildList {
            activeSubjects.forEach { s ->
                add(s)
                if (weakSubjects.any { it.equals(s, ignoreCase = true) }) {
                    add(s)
                }
            }
        }
        val slotDuration = studyBlockMinutes.coerceIn(30, 120)
        val breakDuration = restBlockMinutes.coerceIn(5, 60)
        val totalMinutes = (dailyHours * 60f).roundToInt().coerceIn(60, 720)
        val slotsPerDay = (totalMinutes / (slotDuration + breakDuration)).coerceIn(2, 6)

        val sessions = mutableListOf<ProposedScheduleSession>()
        for (day in 1..7) {
            var cursor = (preferredStartHour * 60).coerceIn(300, 1200)
            val isSunday = day == 7

            // 1. Morning Hydration & Healthy Breakfast before study
            val bfastStart = (cursor - 30).coerceAtLeast(300)
            val bfastEnd = cursor
            sessions.add(
                ProposedScheduleSession(
                    dayOfWeek = day,
                    startMinuteOfDay = bfastStart,
                    endMinuteOfDay = bfastEnd,
                    subjectName = "Healthy Breakfast & Hydration",
                    isBreak = true,
                    notes = "Oats, sprouts, fruits & warm water for brain energy"
                )
            )

            for (idx in 0 until slotsPerDay) {
                val subject = if (isSunday && idx == slotsPerDay - 1) {
                    "Mock Test & Comprehensive Revision"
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
                        notes = if (isWeak) "Priority weak-topic focused practice ($examTarget)" else "Core concepts & PYQs ($examTarget)"
                    )
                )
                cursor = end

                if (idx < slotsPerDay - 1) {
                    val breakEnd = (cursor + breakDuration) % 1440
                    val isMiddayLunch = idx == (slotsPerDay / 2) - 1
                    val breakName = if (isMiddayLunch) "Protein Lunch & 15m Power Nap" else "Active Rest, Stretching & Hydration"
                    val breakNote = if (isMiddayLunch) "Balanced protein-carb meal + short eye rest" else "Deep breathing, light walking & eye relaxation"
                    sessions.add(
                        ProposedScheduleSession(
                            dayOfWeek = day,
                            startMinuteOfDay = cursor,
                            endMinuteOfDay = breakEnd,
                            subjectName = breakName,
                            isBreak = true,
                            notes = breakNote
                        )
                    )
                    cursor = breakEnd
                }
            }

            // Evening Evening Fruit Snack & Walk + Dinner
            val eveningSnackStart = (cursor + 15).coerceAtMost(1200)
            val eveningSnackEnd = eveningSnackStart + 20
            sessions.add(
                ProposedScheduleSession(
                    dayOfWeek = day,
                    startMinuteOfDay = eveningSnackStart,
                    endMinuteOfDay = eveningSnackEnd,
                    subjectName = "Evening Fruit Snack & Fresh Air Walk",
                    isBreak = true,
                    notes = "Nuts, citrus fruit & 15-min light outdoor walk"
                )
            )

            val dinnerStart = 1260 // 9:00 PM
            val dinnerEnd = 1320 // 10:00 PM
            sessions.add(
                ProposedScheduleSession(
                    dayOfWeek = day,
                    startMinuteOfDay = dinnerStart,
                    endMinuteOfDay = dinnerEnd,
                    subjectName = "Dinner & Family Relaxation",
                    isBreak = true,
                    notes = "Light nutritious dinner & relaxed conversation"
                )
            )
        }

        return GeneratedScheduleProposal(
            summary = "Optimized $examTarget schedule (${dailyHours}h study, ${studyBlockMinutes}m focus blocks, ${restBlockMinutes}m rest & nutrition breaks, prioritizing: ${weakSubjects.ifEmpty { listOf("Balanced Subjects") }.joinToString()})",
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

    fun generateLocalMockTest(
        classLabel: String,
        subject: String,
        pattern: MockTestPattern,
        topicFocus: String,
        questionCount: Int,
        reason: String
    ): GeneratedMockTest {
        val count = questionCount.coerceIn(5, 50)
        val focusLabel = topicFocus.trim().ifBlank { "Core Syllabus" }
        val isCoding = subject.contains("Coding", ignoreCase = true) ||
            subject.contains("Computer", ignoreCase = true) ||
            subject.contains("Tech", ignoreCase = true)
        val isMath = subject.contains("Math", ignoreCase = true)
        val isChem = subject.contains("Chem", ignoreCase = true)
        val isBio = subject.contains("Bio", ignoreCase = true)

        val questions = (1..count).map { idx ->
            when {
                isCoding -> buildCodingQuestion(idx, classLabel)
                isMath -> buildMathQuestion(idx, classLabel)
                isChem -> buildChemistryQuestion(idx, classLabel)
                isBio -> buildBiologyQuestion(idx, classLabel)
                else -> buildPhysicsQuestion(idx, classLabel)
            }
        }

        return GeneratedMockTest(
            title = "$classLabel • $subject ($focusLabel) — Offline Practice",
            classLabel = classLabel,
            subject = subject,
            pattern = pattern,
            questions = questions,
            isFromFallback = true,
            fallbackReason = reason
        )
    }

    private fun buildPhysicsQuestion(idx: Int, classLabel: String): MockTestQuestion {
        val v0 = (idx % 9) + 2
        val a = (idx % 4) + 2
        val t = (idx % 5) + 2
        return when (idx % 4) {
            0 -> {
                val ans = v0 + a * t
                MockTestQuestion(
                    number = idx,
                    question = "[$classLabel] A particle starts with velocity $v0 m/s and uniform acceleration $a m/s² for $t s. What is its final velocity?",
                    options = listOf("$ans m/s", "${ans + 3} m/s", "${(ans - 2).coerceAtLeast(1)} m/s", "${v0 * t} m/s"),
                    correctIndex = 0,
                    explanation = "Using v = u + at = $v0 + ($a × $t) = $ans m/s.",
                    topic = "Kinematics"
                )
            }
            1 -> {
                val r = ((idx % 6) + 2) * 2
                val i = (idx % 4) + 1
                val v = i * r
                MockTestQuestion(
                    number = idx,
                    question = "[$classLabel] A resistor of $r Ω carries a steady current of $i A. What is the potential difference across it?",
                    options = listOf("${v + 4} V", "$v V", "${r + i} V", "${(v - 2).coerceAtLeast(1)} V"),
                    correctIndex = 1,
                    explanation = "By Ohm's Law, V = I × R = $i × $r = $v V.",
                    topic = "Current Electricity"
                )
            }
            2 -> {
                val m = (idx % 7) + 2
                val v = (idx % 5) + 3
                val ke = (m * v * v) / 2
                val exactStr = if ((m * v * v) % 2 == 0) "$ke J" else "${ke}.5 J"
                MockTestQuestion(
                    number = idx,
                    question = "[$classLabel] Calculate the kinetic energy of a $m kg block moving at $v m/s.",
                    options = listOf("${m * v} J", "${m * v * v} J", exactStr, "${ke + 5} J"),
                    correctIndex = 2,
                    explanation = "KE = ½ m v² = 0.5 × $m × ${v * v} = $exactStr.",
                    topic = "Work, Energy & Power"
                )
            }
            else -> {
                val f = (idx % 5) + 5
                MockTestQuestion(
                    number = idx,
                    question = "[$classLabel] A convex lens has a focal length of $f cm (0.${f.toString().padStart(2, '0')} m). What is its power in Diopters?",
                    options = listOf(
                        "${String.format(Locale.US, "%.2f", 100.0 / f)} D",
                        "${String.format(Locale.US, "%.2f", f / 10.0)} D",
                        "${String.format(Locale.US, "%.2f", -100.0 / f)} D",
                        "${String.format(Locale.US, "%.2f", 50.0 / f)} D"
                    ),
                    correctIndex = 0,
                    explanation = "Power P = 100 / f(cm) = 100 / $f = ${String.format(Locale.US, "%.2f", 100.0 / f)} D (positive for convex lens).",
                    topic = "Ray Optics"
                )
            }
        }
    }

    private fun buildMathQuestion(idx: Int, classLabel: String): MockTestQuestion {
        val a = (idx % 7) + 2
        val b = (idx % 5) + 3
        return when (idx % 4) {
            0 -> {
                val sum = a + b
                val prod = a * b
                MockTestQuestion(
                    number = idx,
                    question = "[$classLabel] If α and β are the roots of x² - ${sum}x + $prod = 0, what is α² + β²?",
                    options = listOf("${sum * sum - 2 * prod}", "${sum * sum}", "${prod * 2}", "${sum + prod}"),
                    correctIndex = 0,
                    explanation = "α + β = $sum and αβ = $prod, so α² + β² = (α + β)² - 2αβ = ${sum * sum} - ${2 * prod} = ${sum * sum - 2 * prod}.",
                    topic = "Quadratic Equations"
                )
            }
            1 -> {
                val n = (idx % 6) + 5
                val nth = a + (n - 1) * b
                MockTestQuestion(
                    number = idx,
                    question = "[$classLabel] In an Arithmetic Progression with first term $a and common difference $b, find the ${n}th term.",
                    options = listOf("${nth - b}", "$nth", "${nth + b}", "${a * n}"),
                    correctIndex = 1,
                    explanation = "aₙ = a + (n - 1)d = $a + (${n - 1} × $b) = $nth.",
                    topic = "Sequences & Series"
                )
            }
            2 -> {
                val k = (idx % 8) + 2
                val x = (idx % 4) + 2
                val deriv = 2 * k * x
                MockTestQuestion(
                    number = idx,
                    question = "[$classLabel] What is the derivative d/dx of f(x) = ${k}x² + ${b}x at x = $x?",
                    options = listOf("${deriv}", "${deriv + b}", "${k * x}", "${deriv - b}"),
                    correctIndex = 1,
                    explanation = "f'(x) = ${2 * k}x + $b. At x = $x, f'($x) = ${2 * k * x} + $b = ${deriv + b}.",
                    topic = "Differentiation"
                )
            }
            else -> {
                val fav = (idx % 5) + 1
                val total = fav + (idx % 4) + 3
                MockTestQuestion(
                    number = idx,
                    question = "[$classLabel] A bag contains $fav blue balls and ${total - fav} red balls. What is the probability of drawing a blue ball?",
                    options = listOf("${total - fav}/$total", "$fav/${total - fav}", "$fav/$total", "1/$total"),
                    correctIndex = 2,
                    explanation = "Probability = Favorable outcomes / Total outcomes = $fav / $total.",
                    topic = "Probability"
                )
            }
        }
    }

    private fun buildChemistryQuestion(idx: Int, classLabel: String): MockTestQuestion {
        val moles = (idx % 5) + 1
        return when (idx % 4) {
            0 -> MockTestQuestion(
                number = idx,
                question = "[$classLabel] What volume does $moles mole(s) of an ideal gas occupy at STP (22.4 L/mol)?",
                options = listOf("${String.format(Locale.US, "%.1f", moles * 22.4)} L", "${moles * 11} L", "${moles * 24} L", "22.4 L"),
                correctIndex = 0,
                explanation = "At STP, 1 mole occupies 22.4 L, so $moles mole(s) occupy ${String.format(Locale.US, "%.1f", moles * 22.4)} L.",
                topic = "Mole Concept"
            )
            1 -> {
                val pH = (idx % 5) + 2
                MockTestQuestion(
                    number = idx,
                    question = "[$classLabel] At 298 K, if an aqueous solution has pH = $pH, what is its pOH?",
                    options = listOf("$pH", "${14 - pH}", "${7 - pH}", "14"),
                    correctIndex = 1,
                    explanation = "At 298 K, pH + pOH = 14, so pOH = 14 - $pH = ${14 - pH}.",
                    topic = "Ionic Equilibrium"
                )
            }
            2 -> MockTestQuestion(
                number = idx,
                question = "[$classLabel] Which condition guarantees a chemical process is thermodynamically spontaneous at constant T and P? (Case #$idx)",
                options = listOf("ΔH > 0 and ΔS < 0", "ΔG > 0", "ΔG < 0", "ΔS = 0"),
                correctIndex = 2,
                explanation = "At constant temperature and pressure, ΔG = ΔH - TΔS < 0 indicates a spontaneous process.",
                topic = "Thermodynamics"
            )
            else -> {
                val n = (idx % 4) + 1
                MockTestQuestion(
                    number = idx,
                    question = "[$classLabel] How many sigma (σ) bonds are present in an alkane C${n}H${2 * n + 2}?",
                    options = listOf("${3 * n + 1}", "${2 * n + 2}", "${3 * n}", "${n + 1}"),
                    correctIndex = 0,
                    explanation = "An open-chain alkane CₙH₂ₙ₊₂ has (n - 1) C-C and (2n + 2) C-H σ bonds = ${3 * n + 1} σ bonds.",
                    topic = "Organic Chemistry"
                )
            }
        }
    }

    private fun buildBiologyQuestion(idx: Int, classLabel: String): MockTestQuestion {
        val bank = listOf(
            Triple("Which organelle is the site of oxidative phosphorylation (ATP synthesis via ETC)?", listOf("Mitochondria", "Golgi apparatus", "Lysosome", "Peroxisome"), "Inner mitochondrial membrane houses the Electron Transport Chain and ATP synthase."),
            Triple("Which enzyme fixes CO₂ in the Calvin cycle (C3 pathway)?", listOf("Hexokinase", "RuBisCO", "PEP carboxylase", "Catalase"), "RuBisCO catalyzes carboxylation of RuBP in the chloroplast stroma."),
            Triple("During which phase of the cell cycle does DNA replication occur?", listOf("G1 phase", "G2 phase", "S phase", "M phase"), "DNA synthesis (replication) takes place during the S (Synthesis) phase of interphase."),
            Triple("Which blood vessel carries oxygenated blood from the lungs to the left atrium?", listOf("Pulmonary artery", "Pulmonary vein", "Superior vena cava", "Aorta"), "Pulmonary veins return oxygenated blood from the lungs to the left atrium.")
        )
        val item = bank[idx % bank.size]
        val ansIdx = when (idx % 4) {
            0 -> 0
            1 -> 1
            2 -> 2
            else -> 1
        }
        return MockTestQuestion(
            number = idx,
            question = "[$classLabel • Set #$idx] ${item.first}",
            options = item.second,
            correctIndex = ansIdx,
            explanation = item.third,
            topic = "NCERT Biology"
        )
    }

    private fun buildCodingQuestion(idx: Int, classLabel: String): MockTestQuestion {
        val n = 1 shl ((idx % 4) + 3) // 8, 16, 32, 64
        return when (idx % 4) {
            0 -> MockTestQuestion(
                number = idx,
                question = "[$classLabel] What is the worst-case time complexity of Binary Search on a sorted array of $n elements?",
                options = listOf("O(log n)", "O(n)", "O(n log n)", "O(1)"),
                correctIndex = 0,
                explanation = "Binary Search halves the search space each step, taking O(log₂ $n) time.",
                topic = "Algorithms & DSA"
            )
            1 -> MockTestQuestion(
                number = idx,
                question = "[$classLabel] In Kotlin, which keyword launches a coroutine that returns a Deferred<T> result?",
                options = listOf("launch", "async", "runBlocking", "withTimeout"),
                correctIndex = 1,
                explanation = "async { ... } returns a Deferred<T> whose value is retrieved via .await().",
                topic = "Kotlin Coroutines"
            )
            2 -> MockTestQuestion(
                number = idx,
                question = "[$classLabel] Which data structure operates strictly in LIFO (Last-In, First-Out) order? (Q#$idx)",
                options = listOf("Queue", "Heap", "Stack", "HashMap"),
                correctIndex = 2,
                explanation = "A Stack pushes and pops elements from the top in Last-In, First-Out order.",
                topic = "Data Structures"
            )
            else -> MockTestQuestion(
                number = idx,
                question = "[$classLabel] In Jetpack Compose, which state holder retains a value across recompositions?",
                options = listOf("remember { ... }", "LaunchedEffect", "SideEffect", "CompositionLocal"),
                correctIndex = 0,
                explanation = "remember { ... } caches the object in the Composition across recompositions.",
                topic = "Jetpack Compose"
            )
        }
    }
}
