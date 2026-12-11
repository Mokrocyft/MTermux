package com.mtermux.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import com.mtermux.R

internal const val ACTION_TOGGLE_WAKELOCK = "com.mtermux.ACTION_TOGGLE_WAKELOCK"
internal const val ACTION_REFRESH_STATUS = "com.mtermux.ACTION_REFRESH_STATUS"

class KeepAliveService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var powerSaveReceiverRegistered = false
    private val ecoWakeHandler = Handler(Looper.getMainLooper())

    private val ecoWakeCheckRunnable = object : Runnable {
        override fun run() {
            if (!isWakeLockHeld()) return
            val shouldDrop = try {
                TermuxActivity.nativeShouldAutoReleaseWakeLock()
            } catch (_: Throwable) {
                false
            }
            if (shouldDrop) {
                releaseSmartWakeLock()
                updateNotificationSafely()
            } else {
                ecoWakeHandler.postDelayed(this, ECOWAKE_POLL_INTERVAL_MS)
            }
        }
    }

    private val powerSaveReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            syncPowerSaveModeToNative()
            updateNotificationSafely()
        }
    }

    private fun isSystemPowerSaveMode(): Boolean {
        return try {
            val pm = getSystemService(PowerManager::class.java)
            pm?.isPowerSaveMode == true
        } catch (_: Throwable) {
            false
        }
    }

    private fun syncPowerSaveModeToNative() {
        try {
            TermuxActivity.nativeSetPowerSaveMode(isSystemPowerSaveMode())
        } catch (_: Throwable) {
        }
    }

    private fun isWakeLockHeld(): Boolean {
        return try {
            wakeLock?.isHeld == true
        } catch (_: Throwable) {
            false
        }
    }

    private fun acquireSmartWakeLock() {
        try {
            if (isWakeLockHeld()) return
            val pm = getSystemService(PowerManager::class.java) ?: return
            val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MTermux::EcoWakeLock").apply {
                setReferenceCounted(false)
                // 4-hour hard safety ceiling; Smart EcoWake auto-drops much earlier if PTY is idle
                acquire(4L * 60L * 60L * 1000L)
            }
            wakeLock = wl
            ecoWakeHandler.removeCallbacks(ecoWakeCheckRunnable)
            ecoWakeHandler.postDelayed(ecoWakeCheckRunnable, ECOWAKE_POLL_INTERVAL_MS)
        } catch (_: Throwable) {
        }
    }

    private fun releaseSmartWakeLock() {
        ecoWakeHandler.removeCallbacks(ecoWakeCheckRunnable)
        try {
            wakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
        } catch (_: Throwable) {
        }
        wakeLock = null
    }

    private fun updateNotificationSafely() {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(1, buildMinimalNotification())
        } catch (_: Throwable) {
        }
    }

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
            Intent(this, TermuxActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val wakePi = PendingIntent.getService(
            this,
            2,
            Intent(this, KeepAliveService::class.java).apply {
                action = ACTION_TOGGLE_WAKELOCK
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val exitPi = PendingIntent.getService(
            this,
            1,
            Intent(this, KeepAliveService::class.java).apply {
                action = ACTION_EXIT_APP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val lang = prefs.getInt(KEY_APP_LANG, 0)
        val langCode = MTermuxI18n.resolveLangCode(lang)
        val exitLabel = MTermuxI18n.translate(langCode, "Выход", "Exit", "Вихід")

        val sessions = try {
            TermuxActivity.nativeGetSessionCount().coerceAtLeast(1)
        } catch (_: Throwable) {
            1
        }
        val wlHeld = isWakeLockHeld()
        val powerSave = isSystemPowerSaveMode()
        val wakeLabel = if (wlHeld) {
            MTermuxI18n.translate(langCode, "EcoWake: ВКЛ", "EcoWake: ON", "EcoWake: УВІМК")
        } else {
            MTermuxI18n.translate(langCode, "EcoWake: ВЫКЛ", "EcoWake: OFF", "EcoWake: ВИМК")
        }
        val statusText = when {
            wlHeld -> MTermuxI18n.translate(
                langCode,
                "Сессий: $sessions · EcoWake (автосброс в простое)",
                "Sessions: $sessions · EcoWake (auto-release on idle)",
                "Сесій: $sessions · EcoWake (автоскидання у простої)"
            )
            powerSave -> MTermuxI18n.translate(
                langCode,
                "Сессий: $sessions · Ultra-Eco (энергосбережение)",
                "Sessions: $sessions · Ultra-Eco (Power Saver)",
                "Сесій: $sessions · Ultra-Eco (енергозбереження)"
            )
            else -> MTermuxI18n.translate(
                langCode,
                "Сессий: $sessions · EcoCore (0 Гц в простое)",
                "Sessions: $sessions · EcoCore (0 Hz idle)",
                "Сесій: $sessions · EcoCore (0 Гц у простої)"
            )
        }

        val wakeAction = Notification.Action.Builder(null, wakeLabel, wakePi).build()
        val exitAction = Notification.Action.Builder(null, exitLabel, exitPi).build()

        return Notification.Builder(this, chId)
            .setContentTitle("MTermux")
            .setContentText(statusText)
            .setSmallIcon(R.drawable.ic_stat_terminal)
            .setContentIntent(openPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(wakeAction)
            .addAction(exitAction)
            .build()
    }

    private fun unregisterPowerSaveReceiverSafely() {
        if (!powerSaveReceiverRegistered) return
        try {
            unregisterReceiver(powerSaveReceiver)
        } catch (_: Throwable) {
        }
        powerSaveReceiverRegistered = false
    }

    private fun shutdownServiceAndNotification() {
        releaseSmartWakeLock()
        unregisterPowerSaveReceiverSafely()
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Throwable) {
        }
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.cancel(1)
            nm?.cancelAll()
        } catch (_: Throwable) {
        }
        stopSelf()
    }

    override fun onCreate() {
        super.onCreate()
        syncPowerSaveModeToNative()
        try {
            registerReceiver(
                powerSaveReceiver,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                Context.RECEIVER_NOT_EXPORTED
            )
            powerSaveReceiverRegistered = true
        } catch (_: Throwable) {
        }
        try {
            startForeground(1, buildMinimalNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (_: Throwable) {
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        syncPowerSaveModeToNative()
        when (intent?.action) {
            ACTION_EXIT_APP -> {
                shutdownServiceAndNotification()
                TermuxActivity.activeInstance?.exitAppCompletely() ?: run {
                    try {
                        TermuxActivity.nativeDestroyAll()
                    } catch (_: Throwable) {
                    }
                    kotlin.system.exitProcess(0)
                }
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_WAKELOCK -> {
                if (isWakeLockHeld()) {
                    releaseSmartWakeLock()
                } else {
                    acquireSmartWakeLock()
                }
            }
        }

        // Guard against ghost foreground service when all terminal sessions are already closed
        val activeSessions = try {
            TermuxActivity.nativeGetSessionCount()
        } catch (_: Throwable) {
            0
        }
        if (activeSessions <= 0 && TermuxActivity.activeInstance == null) {
            shutdownServiceAndNotification()
            return START_NOT_STICKY
        }

        try {
            startForeground(1, buildMinimalNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (_: Throwable) {
            updateNotificationSafely()
        }
        // START_NOT_STICKY guarantees Android never resurrects a ghost service after exit
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val activeSessions = try {
            TermuxActivity.nativeGetSessionCount()
        } catch (_: Throwable) {
            0
        }
        if (activeSessions <= 0) {
            shutdownServiceAndNotification()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        releaseSmartWakeLock()
        unregisterPowerSaveReceiverSafely()
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Throwable) {
        }
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.cancel(1)
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val ECOWAKE_POLL_INTERVAL_MS = 60_000L

        fun refreshStatus(context: Context) {
            try {
                val intent = Intent(context, KeepAliveService::class.java).apply {
                    action = ACTION_REFRESH_STATUS
                }
                context.startService(intent)
            } catch (_: Throwable) {
            }
        }

        fun stopCompletely(context: Context) {
            try {
                context.stopService(Intent(context, KeepAliveService::class.java))
            } catch (_: Throwable) {
            }
            try {
                val nm = context.getSystemService(NotificationManager::class.java)
                nm?.cancel(1)
                nm?.cancelAll()
            } catch (_: Throwable) {
            }
        }
    }
}
