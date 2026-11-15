package com.studyguardian.ai.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.studyguardian.ai.data.GuardianPreferences
import com.studyguardian.ai.data.MissedSessionEntity
import com.studyguardian.ai.database.StudyGuardianDatabase
import com.studyguardian.ai.notifications.GuardianNotificationManager
import com.studyguardian.ai.utils.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object ScheduleSyncHelper {
    private const val WORK_NAME = "study_guardian_schedule_monitor"

    fun enqueuePeriodicMonitor(context: Context) {
        val appContext = context.applicationContext
        runCatching {
            if (!WorkManager.isInitialized()) {
                WorkManager.initialize(appContext, Configuration.Builder().build())
            }
            val request = PeriodicWorkRequestBuilder<ScheduleMonitorWorker>(15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED
        ) {
            ScheduleSyncHelper.enqueuePeriodicMonitor(context)
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = GuardianPreferences(context)
                    prefs.setLastTimezoneId(ZoneId.systemDefault().id)
                    ScheduleMonitorWorker.evaluateAndNotify(context)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}

class ScheduleAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "Study Session Reminder"
        val message = intent.getStringExtra("message") ?: "Time for your scheduled study block."
        GuardianNotificationManager.postScheduleReminder(context, title, message)
    }
}

class ScheduleMonitorWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        evaluateAndNotify(applicationContext)
        return Result.success()
    }

    companion object {
        suspend fun evaluateAndNotify(context: Context) {
            val db = StudyGuardianDatabase.getInstance(context)
            val prefs = GuardianPreferences(context)
            val settings = prefs.getSettingsOnce()
            if (settings.schedulePaused) return

            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val todayEpoch = today.toEpochDay()
            val nowMinute = TimeUtils.currentMinuteOfDay(zone)

            val allSessions = db.scheduleDao().getAllSessionsOnce()
            val status = ScheduleEngine.evaluateNow(allSessions, settings.activeScheduleMode, settings.schedulePaused, zone)

            if (settings.notificationsEnabled) {
                val minsToStudy = status.minutesUntilNextStudy
                val nextStudy = status.nextStudySession
                if (minsToStudy != null && nextStudy != null && minsToStudy in 1..15) {
                    GuardianNotificationManager.postScheduleReminder(
                        context,
                        "Upcoming Study: ${nextStudy.subjectName}",
                        "Starts in $minsToStudy min (${TimeUtils.formatMinuteOfDay(nextStudy.startMinuteOfDay)})"
                    )
                }
            }

            // Detect missed study sessions earlier today
            val todaySessions = ScheduleEngine.getEffectiveSessionsForDate(allSessions, today, settings.activeScheduleMode)
            val logsToday = db.studyLogDao().getAllLogsOnce().filter { it.dateEpochDay == todayEpoch }
            val missedDao = db.missedSessionDao()

            todaySessions
                .filter { !it.isBreak && it.endMinuteOfDay > it.startMinuteOfDay && it.endMinuteOfDay < nowMinute - 10 }
                .forEach { session ->
                    val alreadyLogged = missedDao.findByDateAndSession(todayEpoch, session.id) != null
                    val hasStudyActivity = logsToday.any {
                        it.subjectName.equals(session.subjectName, ignoreCase = true) || it.durationMinutes >= 15
                    }
                    if (!alreadyLogged && !hasStudyActivity) {
                        missedDao.insertMissedSession(
                            MissedSessionEntity(
                                scheduleSessionId = session.id,
                                subjectName = session.subjectName,
                                dateEpochDay = todayEpoch,
                                scheduledStartMinute = session.startMinuteOfDay,
                                scheduledEndMinute = session.endMinuteOfDay
                            )
                        )
                    }
                }
        }
    }
}
