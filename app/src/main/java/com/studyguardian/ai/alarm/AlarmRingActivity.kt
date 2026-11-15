package com.studyguardian.ai.alarm

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.MainActivity
import com.example.ui.theme.AIStudyGuardianTheme
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyVoid
import com.studyguardian.ai.notifications.GuardianNotificationManager
import com.studyguardian.ai.ui.components.GlowingStatusPill
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class AlarmRingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        enableEdgeToEdge()

        val alarmId = intent.getLongExtra(StudyAlarmScheduler.EXTRA_ALARM_ID, -1L)
        val title = intent.getStringExtra(StudyAlarmScheduler.EXTRA_ALARM_TITLE) ?: "Study Time!"
        val subject = intent.getStringExtra(StudyAlarmScheduler.EXTRA_ALARM_SUBJECT) ?: "General Study"
        val snoozeMins = intent.getIntExtra(StudyAlarmScheduler.EXTRA_ALARM_SNOOZE_MINS, 5)
        val soundEnabled = intent.getBooleanExtra(StudyAlarmScheduler.EXTRA_ALARM_SOUND, true)
        val vibrate = intent.getBooleanExtra(StudyAlarmScheduler.EXTRA_ALARM_VIBRATE, true)

        setContent {
            AIStudyGuardianTheme {
                var currentTimeStr by remember { mutableStateOf(formatCurrentTime()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        currentTimeStr = formatCurrentTime()
                        delay(10_000L)
                    }
                }

                val pulse by rememberInfiniteTransition(label = "alarm_pulse").animateFloat(
                    initialValue = 0.94f,
                    targetValue = 1.08f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(650),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "scale"
                )

                Scaffold(containerColor = NavyVoid) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(NavyVoid, NavyCard.copy(alpha = 0.85f), NavyVoid)
                                )
                            )
                            .safeDrawingPadding()
                            .padding(padding)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 500.dp)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(104.dp)
                                    .scale(pulse)
                                    .clip(CircleShape)
                                    .background(ElectricBlue.copy(alpha = 0.22f))
                                    .border(2.dp, ElectricCyan, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Alarm,
                                    contentDescription = "Study Alarm Ringing",
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(52.dp)
                                )
                            }

                            GlowingStatusPill(
                                text = subject.uppercase(Locale.US),
                                color = AmberPulse
                            )

                            Text(
                                text = currentTimeStr,
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = ElectricCyan,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = "Time to begin your scheduled study block.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    stopAndClear(alarmId)
                                    val launch = Intent(this@AlarmRingActivity, MainActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    }
                                    startActivity(launch)
                                    finish()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("alarm_start_studying_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Dismiss & Start Studying", fontWeight = FontWeight.Bold)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        stopAndClear(alarmId)
                                        StudyAlarmScheduler.scheduleSnooze(
                                            context = this@AlarmRingActivity,
                                            alarmId = alarmId,
                                            title = title.removeSuffix(" (Snoozed)"),
                                            subjectName = subject,
                                            snoozeMinutes = snoozeMins,
                                            soundEnabled = soundEnabled,
                                            vibrate = vibrate
                                        )
                                        finish()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("alarm_snooze_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Filled.Snooze, contentDescription = null, tint = AmberPulse, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Snooze ${snoozeMins}m")
                                }

                                OutlinedButton(
                                    onClick = {
                                        stopAndClear(alarmId)
                                        finish()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("alarm_dismiss_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCoral)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun stopAndClear(alarmId: Long) {
        AlarmPlaybackController.stopRinging()
        GuardianNotificationManager.cancelAlarmNotifications(this, alarmId.coerceAtLeast(0L))
    }

    private fun formatCurrentTime(): String {
        return LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a", Locale.US))
    }

    override fun onDestroy() {
        AlarmPlaybackController.stopRinging()
        super.onDestroy()
    }
}
