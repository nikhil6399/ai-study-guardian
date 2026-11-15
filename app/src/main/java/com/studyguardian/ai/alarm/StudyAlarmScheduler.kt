package com.studyguardian.ai.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.studyguardian.ai.data.StudyAlarmEntity
import com.studyguardian.ai.database.StudyGuardianDatabase
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

object StudyAlarmScheduler {

    const val ACTION_ALARM_TRIGGER = "com.studyguardian.ai.ACTION_STUDY_ALARM_TRIGGER"
    const val ACTION_ALARM_DISMISS = "com.studyguardian.ai.ACTION_STUDY_ALARM_DISMISS"
    const val ACTION_ALARM_SNOOZE = "com.studyguardian.ai.ACTION_STUDY_ALARM_SNOOZE"

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_ALARM_TITLE = "extra_alarm_title"
    const val EXTRA_ALARM_SUBJECT = "extra_alarm_subject"
    const val EXTRA_ALARM_SOUND = "extra_alarm_sound"
    const val EXTRA_ALARM_VIBRATE = "extra_alarm_vibrate"
    const val EXTRA_ALARM_SNOOZE_MINS = "extra_alarm_snooze_mins"
    const val EXTRA_ALARM_AUTO_FOCUS = "extra_alarm_auto_focus"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"

    /**
     * Computes the exact next epoch-millisecond trigger time for a StudyAlarmEntity.
     * repeatDaysMask bits: bit 0 = Monday (dayOfWeek 1) .. bit 6 = Sunday (dayOfWeek 7).
     * If repeatDaysMask == 0, triggers once at the next occurrence of hour:minute.
     */
    fun computeNextTriggerMillis(
        alarm: StudyAlarmEntity,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val nowZdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zoneId)
        val baseToday = nowZdt
            .withHour(alarm.hour.coerceIn(0, 23))
            .withMinute(alarm.minute.coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)

        if (alarm.repeatDaysMask == 0) {
            val candidate = if (baseToday.toInstant().toEpochMilli() > nowMillis) {
                baseToday
            } else {
                baseToday.plusDays(1)
            }
            return candidate.toInstant().toEpochMilli()
        }

        for (offset in 0L..7L) {
            val candidate = baseToday.plusDays(offset)
            val dayBit = 1 shl (candidate.dayOfWeek.value - 1) // Mon=1 -> bit 0 .. Sun=7 -> bit 6
            if ((alarm.repeatDaysMask and dayBit) != 0) {
                val millis = candidate.toInstant().toEpochMilli()
                if (millis > nowMillis) {
                    return millis
                }
            }
        }
        return baseToday.plusDays(1).toInstant().toEpochMilli()
    }

    fun formatTime12Hour(hour: Int, minute: Int): String {
        val h24 = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%02d:%02d %s", h12, m, amPm)
    }

    fun formatRepeatDays(mask: Int): String {
        if (mask == 0) return "Once"
        if (mask == 0b1111111) return "Every day"
        if (mask == 0b0011111) return "Mon–Fri"
        if (mask == 0b1100000) return "Weekends"
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val selected = labels.indices.filter { (mask and (1 shl it)) != 0 }.map { labels[it] }
        return if (selected.isEmpty()) "Once" else selected.joinToString(", ")
    }

    fun formatCountdownUntil(triggerMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diffMins = ((triggerMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
        val days = diffMins / (24 * 60)
        val hours = (diffMins % (24 * 60)) / 60
        val mins = diffMins % 60
        return when {
            days > 0 -> "${days}d ${hours}h ${mins}m"
            hours > 0 -> "${hours}h ${mins}m"
            mins > 0 -> "${mins}m"
            else -> "< 1m"
        }
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleAlarm(context: Context, alarm: StudyAlarmEntity) {
        if (!alarm.isEnabled) {
            cancelAlarm(context, alarm.id)
            return
        }
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = computeNextTriggerMillis(alarm)
        val pi = buildTriggerPendingIntent(
            context = context,
            alarmId = alarm.id,
            title = alarm.title,
            subjectName = alarm.subjectName,
            soundEnabled = alarm.soundEnabled,
            vibrate = alarm.vibrate,
            snoozeMinutes = alarm.snoozeMinutes,
            autoStartFocus = alarm.autoStartFocusTimer,
            isSnooze = false
        )

        scheduleInternal(context, am, triggerAt, pi)
    }

    fun scheduleSnooze(
        context: Context,
        alarmId: Long,
        title: String,
        subjectName: String,
        snoozeMinutes: Int,
        soundEnabled: Boolean,
        vibrate: Boolean,
        autoStartFocus: Boolean = false
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = System.currentTimeMillis() + snoozeMinutes.coerceIn(1, 30) * 60_000L
        val pi = buildTriggerPendingIntent(
            context = context,
            alarmId = alarmId,
            title = "$title (Snoozed)",
            subjectName = subjectName,
            soundEnabled = soundEnabled,
            vibrate = vibrate,
            snoozeMinutes = snoozeMinutes,
            autoStartFocus = autoStartFocus,
            isSnooze = true
        )
        scheduleInternal(context, am, triggerAt, pi)
    }

    fun cancelAlarm(context: Context, alarmId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = ACTION_ALARM_TRIGGER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarmRequestCode(alarmId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    suspend fun rescheduleAllEnabledAlarms(context: Context) {
        val alarms = StudyGuardianDatabase.getInstance(context).alarmDao().getAlarmsOnce()
        alarms.forEach { alarm ->
            if (alarm.isEnabled) {
                scheduleAlarm(context, alarm)
            } else {
                cancelAlarm(context, alarm.id)
            }
        }
    }

    private fun scheduleInternal(
        context: Context,
        am: AlarmManager,
        triggerAtMillis: Long,
        operation: PendingIntent
    ) {
        val showIntent = Intent(context, AlarmRingActivity::class.java)
        val showPi = PendingIntent.getActivity(
            context,
            0,
            showIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            if (canScheduleExactAlarms(context)) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMillis, showPi), operation)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            }
        }.onFailure {
            runCatching {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            }
        }
    }

    private fun buildTriggerPendingIntent(
        context: Context,
        alarmId: Long,
        title: String,
        subjectName: String,
        soundEnabled: Boolean,
        vibrate: Boolean,
        snoozeMinutes: Int,
        autoStartFocus: Boolean,
        isSnooze: Boolean
    ): PendingIntent {
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = ACTION_ALARM_TRIGGER
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_ALARM_TITLE, title)
            putExtra(EXTRA_ALARM_SUBJECT, subjectName)
            putExtra(EXTRA_ALARM_SOUND, soundEnabled)
            putExtra(EXTRA_ALARM_VIBRATE, vibrate)
            putExtra(EXTRA_ALARM_SNOOZE_MINS, snoozeMinutes)
            putExtra(EXTRA_ALARM_AUTO_FOCUS, autoStartFocus)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
        }
        return PendingIntent.getBroadcast(
            context,
            alarmRequestCode(alarmId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun alarmRequestCode(alarmId: Long): Int = 40_000 + (alarmId % 10_000L).toInt()
}
