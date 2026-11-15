package com.studyguardian.ai.alarm

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.studyguardian.ai.database.StudyGuardianDatabase
import com.studyguardian.ai.notifications.GuardianNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class StudyAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: StudyAlarmScheduler.ACTION_ALARM_TRIGGER
        val alarmId = intent.getLongExtra(StudyAlarmScheduler.EXTRA_ALARM_ID, -1L)
        val title = intent.getStringExtra(StudyAlarmScheduler.EXTRA_ALARM_TITLE) ?: "Study Session"
        val subject = intent.getStringExtra(StudyAlarmScheduler.EXTRA_ALARM_SUBJECT) ?: "General Study"
        val soundEnabled = intent.getBooleanExtra(StudyAlarmScheduler.EXTRA_ALARM_SOUND, true)
        val vibrate = intent.getBooleanExtra(StudyAlarmScheduler.EXTRA_ALARM_VIBRATE, true)
        val snoozeMins = intent.getIntExtra(StudyAlarmScheduler.EXTRA_ALARM_SNOOZE_MINS, 5)
        val autoFocus = intent.getBooleanExtra(StudyAlarmScheduler.EXTRA_ALARM_AUTO_FOCUS, false)
        val isSnooze = intent.getBooleanExtra(StudyAlarmScheduler.EXTRA_IS_SNOOZE, false)

        when (action) {
            StudyAlarmScheduler.ACTION_ALARM_DISMISS -> {
                AlarmPlaybackController.stopRinging()
                GuardianNotificationManager.cancelAlarmNotifications(context, alarmId)
                return
            }

            StudyAlarmScheduler.ACTION_ALARM_SNOOZE -> {
                AlarmPlaybackController.stopRinging()
                GuardianNotificationManager.cancelAlarmNotifications(context, alarmId)
                StudyAlarmScheduler.scheduleSnooze(
                    context = context,
                    alarmId = alarmId,
                    title = title.removeSuffix(" (Snoozed)"),
                    subjectName = subject,
                    snoozeMinutes = snoozeMins,
                    soundEnabled = soundEnabled,
                    vibrate = vibrate,
                    autoStartFocus = autoFocus
                )
                return
            }

            else -> {
                AlarmPlaybackController.startRinging(context, soundEnabled, vibrate)

                val ringIntent = Intent(context, AlarmRingActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_ID, alarmId)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_TITLE, title)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_SUBJECT, subject)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_SNOOZE_MINS, snoozeMins)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_SOUND, soundEnabled)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_VIBRATE, vibrate)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_AUTO_FOCUS, autoFocus)
                }

                val fullScreenPi = PendingIntent.getActivity(
                    context,
                    50_000 + ((alarmId.coerceAtLeast(0L)) % 1000L).toInt(),
                    ringIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val dismissIntent = Intent(context, StudyAlarmReceiver::class.java).apply {
                    this.action = StudyAlarmScheduler.ACTION_ALARM_DISMISS
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_ID, alarmId)
                }
                val dismissPi = PendingIntent.getBroadcast(
                    context,
                    51_000 + ((alarmId.coerceAtLeast(0L)) % 1000L).toInt(),
                    dismissIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val snoozeIntent = Intent(context, StudyAlarmReceiver::class.java).apply {
                    this.action = StudyAlarmScheduler.ACTION_ALARM_SNOOZE
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_ID, alarmId)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_TITLE, title)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_SUBJECT, subject)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_SNOOZE_MINS, snoozeMins)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_SOUND, soundEnabled)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_VIBRATE, vibrate)
                    putExtra(StudyAlarmScheduler.EXTRA_ALARM_AUTO_FOCUS, autoFocus)
                }
                val snoozePi = PendingIntent.getBroadcast(
                    context,
                    52_000 + ((alarmId.coerceAtLeast(0L)) % 1000L).toInt(),
                    snoozeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                GuardianNotificationManager.postAlarmNotification(
                    context = context,
                    alarmId = alarmId.coerceAtLeast(0L),
                    title = title,
                    subjectName = subject,
                    snoozeMinutes = snoozeMins,
                    fullScreenIntent = fullScreenPi,
                    dismissIntent = dismissPi,
                    snoozeIntent = snoozePi
                )

                runCatching {
                    context.startActivity(ringIntent)
                }

                if (alarmId > 0L && !isSnooze) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val dao = StudyGuardianDatabase.getInstance(context).alarmDao()
                            val entity = dao.getAlarmById(alarmId)
                            if (entity != null) {
                                if (entity.repeatDaysMask == 0) {
                                    dao.setAlarmEnabled(alarmId, false)
                                } else {
                                    StudyAlarmScheduler.scheduleAlarm(context, entity)
                                }
                            }
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
        }
    }
}
