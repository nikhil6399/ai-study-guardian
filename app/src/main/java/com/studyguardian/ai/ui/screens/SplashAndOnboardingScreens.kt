package com.studyguardian.ai.ui.screens

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.domain.ExamTargetType
import com.studyguardian.ai.domain.PreferredStudyTime
import com.studyguardian.ai.domain.StudentClassLevel
import com.studyguardian.ai.domain.StudyLanguage
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.GuardianStepIndicator
import com.studyguardian.ai.utils.TimeUtils
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun SplashScreen() {
    val transition = rememberInfiniteTransition(label = "splash_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyVoid)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_guardian_splash),
            contentDescription = "AI Study Guardian Splash",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.55f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(NavyVoid.copy(alpha = 0.45f), NavyVoid.copy(alpha = 0.85f))
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .scale(pulse)
                    .clip(CircleShape)
                    .background(ElectricBlue.copy(alpha = 0.22f))
                    .border(2.dp, ElectricCyan, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = "AI Study Guardian Emblem",
                    tint = ElectricCyan,
                    modifier = Modifier.size(48.dp)
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "AI STUDY GUARDIAN",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Smart Focus Shield • Gemini AI Tutor • Offline First",
                style = MaterialTheme.typography.bodyMedium,
                color = ElectricCyan,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialName: String = "",
    onComplete: (StudentProfileEntity, List<String>, List<String>) -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }

    var studentName by remember(initialName) { mutableStateOf(initialName) }
    var classLevel by remember { mutableStateOf(StudentClassLevel.CLASS_12) }
    var examTarget by remember { mutableStateOf(ExamTargetType.JEE_MAIN) }
    var dailyHours by remember { mutableFloatStateOf(6f) }
    var targetDateEpoch by remember { mutableLongStateOf(LocalDate.now().plusMonths(4).toEpochDay()) }
    var language by remember { mutableStateOf(StudyLanguage.ENGLISH) }
    var preferredTime by remember { mutableStateOf(PreferredStudyTime.MORNING) }

    val availableSubjects = listOf("Physics", "Chemistry", "Mathematics", "Biology", "English", "Computer Science")
    val selectedSubjects = remember { mutableStateListOf("Physics", "Chemistry", "Mathematics") }
    val weakSubjects = remember { mutableStateListOf<String>() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyVoid)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Profile Setup",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                GuardianStepIndicator(currentStep = step, totalSteps = 3)
            }

            AnimatedContent(targetState = step, label = "onboarding_steps") { currentStep ->
                when (currentStep) {
                    0 -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.img_onboarding_focus),
                            contentDescription = "Distraction protection illustration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(175.dp)
                                .clip(RoundedCornerShape(20.dp))
                        )
                        GuardianCard(glowAccent = ElectricCyan) {
                            Text(
                                text = "Build Your Academic Identity",
                                style = MaterialTheme.typography.titleLarge,
                                color = ElectricCyan
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Stored locally on your device. Gemini uses your class and exam target only when you ask for AI tutoring or planning.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedTextField(
                                value = studentName,
                                onValueChange = { studentName = it },
                                label = { Text("Your Name") },
                                placeholder = { Text("e.g. Aarav Sharma") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_name_input")
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Class / Level", style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StudentClassLevel.entries.forEach { lvl ->
                                    FilterChip(
                                        selected = classLevel == lvl,
                                        onClick = { classLevel = lvl },
                                        label = { Text(lvl.displayName) }
                                    )
                                }
                            }
                        }
                    }

                    1 -> GuardianCard(glowAccent = ElectricBlue) {
                        Text(
                            text = "Exam Target & Subjects",
                            style = MaterialTheme.typography.titleLarge,
                            color = ElectricCyan
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Primary Exam Goal", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ExamTargetType.entries.forEach { target ->
                                FilterChip(
                                    selected = examTarget == target,
                                    onClick = {
                                        examTarget = target
                                        selectedSubjects.clear()
                                        selectedSubjects.addAll(target.defaultSubjects)
                                        weakSubjects.retainAll { it in selectedSubjects }
                                    },
                                    label = { Text(target.displayName) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Selected Subjects", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableSubjects.forEach { sub ->
                                val isSel = sub in selectedSubjects
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        if (isSel && selectedSubjects.size > 1) {
                                            selectedSubjects.remove(sub)
                                            weakSubjects.remove(sub)
                                        } else if (!isSel) {
                                            selectedSubjects.add(sub)
                                        }
                                    },
                                    label = { Text(sub) },
                                    leadingIcon = if (isSel) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Subjects Needing Extra Attention (Weak)", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            selectedSubjects.forEach { sub ->
                                val isWeak = sub in weakSubjects
                                FilterChip(
                                    selected = isWeak,
                                    onClick = {
                                        if (isWeak) weakSubjects.remove(sub) else weakSubjects.add(sub)
                                    },
                                    label = { Text(sub) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AmberPulse.copy(alpha = 0.25f),
                                        selectedLabelColor = AmberPulse
                                    )
                                )
                            }
                        }
                    }

                    else -> GuardianCard(glowAccent = ElectricCyan) {
                        Text(
                            text = "Daily Routine & Preferences",
                            style = MaterialTheme.typography.titleLarge,
                            color = ElectricCyan
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Daily Study Target: ${(dailyHours * 10).roundToInt() / 10f} hours/day",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Slider(
                            value = dailyHours,
                            onValueChange = { dailyHours = (it * 2f).roundToInt() / 2f },
                            valueRange = 1f..14f,
                            colors = SliderDefaults.colors(
                                thumbColor = ElectricCyan,
                                activeTrackColor = ElectricCyan
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Target Examination Date", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                val current = LocalDate.ofEpochDay(targetDateEpoch)
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        targetDateEpoch = LocalDate.of(y, m + 1, d).toEpochDay()
                                    },
                                    current.year,
                                    current.monthValue - 1,
                                    current.dayOfMonth
                                ).show()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(TimeUtils.formatEpochDay(targetDateEpoch))
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Preferred Explanation Language", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudyLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = language == lang,
                                    onClick = { language = lang },
                                    label = { Text(lang.displayName) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Preferred Peak Study Window", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PreferredStudyTime.entries.forEach { pref ->
                                FilterChip(
                                    selected = preferredTime == pref,
                                    onClick = { preferredTime = pref },
                                    label = { Text(pref.displayName) }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    TextButton(onClick = { step-- }) {
                        Text("Back")
                    }
                } else {
                    Spacer(modifier = Modifier.size(1.dp))
                }

                Button(
                    onClick = {
                        if (step < 2) {
                            step++
                        } else {
                            onComplete(
                                StudentProfileEntity(
                                    name = studentName.trim().ifBlank { "Scholar" },
                                    classLevel = classLevel.name,
                                    examTarget = examTarget.name,
                                    dailyAvailableHours = dailyHours,
                                    targetExamDateEpochDay = targetDateEpoch,
                                    preferredLanguage = language.name,
                                    preferredStudyTime = preferredTime.name,
                                    onboardingCompleted = true
                                ),
                                selectedSubjects.toList(),
                                weakSubjects.toList()
                            )
                        }
                    },
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("onboarding_next_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = NavyVoid
                    )
                ) {
                    Text(
                        text = if (step < 2) "Continue" else "Launch Guardian",
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
