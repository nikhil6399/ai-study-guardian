package com.studyguardian.ai.blocker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.MainActivity
import com.example.ui.theme.AIStudyGuardianTheme
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyVoid
import com.studyguardian.ai.data.AppRuleEntity
import com.studyguardian.ai.data.GuardianPreferences
import com.studyguardian.ai.database.StudyGuardianDatabase
import com.studyguardian.ai.utils.TimeUtils
import kotlinx.coroutines.launch

class BlockingOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val blockedPackage = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL) ?: "Distracting Content"
        val category = intent.getStringExtra(EXTRA_CATEGORY) ?: "Distraction"
        val reason = intent.getStringExtra(EXTRA_REASON) ?: "Blocked during active study protection."
        val remainingMinutes = intent.getIntExtra(EXTRA_REMAINING_MINUTES, 0)
        val eventId = intent.getLongExtra(EXTRA_EVENT_ID, -1L)

        setContent {
            AIStudyGuardianTheme {
                val scope = rememberCoroutineScope()
                var falsePositiveMarked by remember { mutableStateOf(false) }

                Scaffold(containerColor = NavyVoid) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(NavyVoid, NavyCard.copy(alpha = 0.7f), NavyVoid)
                                )
                            )
                            .padding(padding)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 520.dp)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .background(ElectricBlue.copy(alpha = 0.18f))
                                    .border(2.dp, ElectricCyan, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = "Study Shield Active",
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(44.dp)
                                )
                            }

                            Text(
                                text = "Focus Shield Activated",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )

                            Surface(
                                color = AlertCoral.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    text = "$appLabel • $category",
                                    color = AlertCoral,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }

                            Surface(
                                color = NavyCard,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Why this was blocked",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ElectricCyan
                                    )
                                    Text(
                                        text = reason,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (remainingMinutes > 0) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Remaining study time: ${TimeUtils.formatDurationMinutes(remainingMinutes)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = ElectricCyan
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val homeIntent = Intent(this@BlockingOverlayActivity, MainActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    }
                                    startActivity(homeIntent)
                                    finish()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("return_to_study_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricCyan,
                                    contentColor = NavyVoid
                                )
                            ) {
                                Icon(Icons.Filled.School, contentDescription = null)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Return to Study", fontWeight = FontWeight.Bold)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val db = StudyGuardianDatabase.getInstance(applicationContext)
                                            if (eventId > 0) {
                                                db.blockerDao().markFalsePositive(eventId)
                                            }
                                            if (blockedPackage.isNotBlank()) {
                                                db.blockerDao().upsertAppRule(
                                                    AppRuleEntity(
                                                        packageName = blockedPackage,
                                                        appLabel = appLabel,
                                                        ruleType = "EXCEPTION",
                                                        categoryHint = "EDUCATIONAL"
                                                    )
                                                )
                                            }
                                            falsePositiveMarked = true
                                        }
                                    },
                                    enabled = !falsePositiveMarked,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("false_positive_button")
                                ) {
                                    Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(if (falsePositiveMarked) "Exception Added" else "False Positive")
                                }

                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            val prefs = GuardianPreferences(applicationContext)
                                            prefs.triggerEmergencyExit(
                                                untilMillis = System.currentTimeMillis() + 5 * 60_000L,
                                                epochDay = TimeUtils.currentEpochDay()
                                            )
                                            finish()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("emergency_exit_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.ExitToApp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Emergency (5m)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_pkg"
        const val EXTRA_APP_LABEL = "extra_label"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_REASON = "extra_reason"
        const val EXTRA_REMAINING_MINUTES = "extra_remaining_mins"
        const val EXTRA_EVENT_ID = "extra_event_id"
    }
}
