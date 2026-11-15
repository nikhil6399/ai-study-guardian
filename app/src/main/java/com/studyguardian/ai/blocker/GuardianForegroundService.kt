package com.studyguardian.ai.blocker

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.studyguardian.ai.notifications.GuardianNotificationManager

class GuardianForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Focus Session Active"
                val body = intent?.getStringExtra(EXTRA_BODY) ?: "AI Study Guardian shield is active."
                val notification = GuardianNotificationManager.buildForegroundNotification(this, title, body)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceCompat.startForeground(
                        this,
                        GuardianNotificationManager.NOTIF_ID_FOREGROUND,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } else {
                    startForeground(GuardianNotificationManager.NOTIF_ID_FOREGROUND, notification)
                }
            }
        }
        return START_STICKY
    }

    companion object {
        const val ACTION_START_OR_UPDATE = "com.studyguardian.ai.ACTION_START_FGS"
        const val ACTION_STOP = "com.studyguardian.ai.ACTION_STOP_FGS"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"

        fun startOrUpdate(context: Context, title: String, body: String) {
            val intent = Intent(context, GuardianForegroundService::class.java).apply {
                action = ACTION_START_OR_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, body)
            }
            runCatching {
                context.startForegroundService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, GuardianForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.stopService(intent)
            }
        }
    }
}
