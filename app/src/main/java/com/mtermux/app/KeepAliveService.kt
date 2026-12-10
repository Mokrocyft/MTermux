package com.mtermux.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import com.mtermux.R

class KeepAliveService : Service() {

    private fun buildMinimalNotification(): Notification {
        val chId = "termux_session_channel"
        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel(chId, "MTermux", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
        )

        val openPi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, TermuxActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val exitIntent = Intent(this, KeepAliveService::class.java).apply {
            action = ACTION_EXIT_APP
        }
        val exitPi = PendingIntent.getService(
            this,
            1,
            exitIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val lang = prefs.getInt(KEY_APP_LANG, 0)
        val langCode = MTermuxI18n.resolveLangCode(lang)
        val exitLabel = MTermuxI18n.translate(langCode, "Выход", "Exit", "Вихід")

        val exitAction = Notification.Action.Builder(null, exitLabel, exitPi).build()

        return Notification.Builder(this, chId)
            .setContentTitle("MTermux")
            .setSmallIcon(R.drawable.ic_stat_terminal)
            .setContentIntent(openPi)
            .setOngoing(true)
            .addAction(exitAction)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        try {
            startForeground(1, buildMinimalNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (_: Throwable) {
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_EXIT_APP) {
            try {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } catch (_: Throwable) {
            }
            try {
                val nm = getSystemService(NotificationManager::class.java)
                nm?.cancelAll()
            } catch (_: Throwable) {
            }
            stopSelf()
            TermuxActivity.activeInstance?.exitAppCompletely() ?: run {
                try {
                    TermuxActivity.nativeDestroyAll()
                } catch (_: Throwable) {
                }
                kotlin.system.exitProcess(0)
            }
            return START_NOT_STICKY
        }
        try {
            startForeground(1, buildMinimalNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (_: Throwable) {
            try {
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(1, buildMinimalNotification())
            } catch (_: Throwable) {
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
