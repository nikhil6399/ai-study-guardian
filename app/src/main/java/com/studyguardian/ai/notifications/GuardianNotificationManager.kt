package com.studyguardian.ai.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object GuardianNotificationManager {

    const val CHANNEL_FOCUS = "channel_focus_timer"
    const val CHANNEL_SCHEDULE = "channel_study_schedule"
    const val CHANNEL_ALARM = "channel_study_alarms"
    const val NOTIF_ID_FOREGROUND = 1001
    const val NOTIF_ID_TIMER_DONE = 1002
    const val NOTIF_ID_SCHEDULE = 1003
    const val NOTIF_ID_MISSED = 1004
    const val NOTIF_ID_ALARM = 1005

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val focusChannel = NotificationChannel(
            CHANNEL_FOCUS,
            context.getString(R.string.channel_focus_timer_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_focus_timer_desc)
        }

        val scheduleChannel = NotificationChannel(
            CHANNEL_SCHEDULE,
            context.getString(R.string.channel_schedule_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_schedule_desc)
        }

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            context.getString(R.string.channel_alarm_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_alarm_desc)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        nm.createNotificationChannel(focusChannel)
        nm.createNotificationChannel(scheduleChannel)
        nm.createNotificationChannel(alarmChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildForegroundNotification(
        context: Context,
        title: String,
        body: String
    ): Notification {
        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_FOCUS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun postScheduleReminder(context: Context, title: String, message: String, notificationId: Int = NOTIF_ID_SCHEDULE) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_SCHEDULE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val canPost = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (!canPost) return

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission was revoked concurrently; ignore safely
        }
    }

    fun postAlarmNotification(
        context: Context,
        alarmId: Long,
        title: String,
        subjectName: String,
        snoozeMinutes: Int,
        fullScreenIntent: PendingIntent,
        dismissIntent: PendingIntent,
        snoozeIntent: PendingIntent
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val notification = NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Study Alarm: $title")
            .setContentText("Subject: $subjectName • Tap to open alarm")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenIntent, true)
            .setContentIntent(fullScreenIntent)
            .addAction(0, "Dismiss", dismissIntent)
            .addAction(0, "Snooze ${snoozeMinutes}m", snoozeIntent)
            .build()

        val canPost = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (!canPost) return

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_ALARM + (alarmId % 500).toInt(), notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun cancelAlarmNotifications(context: Context, alarmId: Long = -1L) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (alarmId >= 0L) {
            nm.cancel(NOTIF_ID_ALARM + (alarmId % 500).toInt())
        } else {
            nm.cancel(NOTIF_ID_ALARM)
        }
    }
}
