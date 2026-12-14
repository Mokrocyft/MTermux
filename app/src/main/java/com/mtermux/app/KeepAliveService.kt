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
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import com.mtermux.R

internal const val ACTION_TOGGLE_WAKELOCK = "com.mtermux.ACTION_TOGGLE_WAKELOCK"
internal const val ACTION_REFRESH_STATUS = "com.mtermux.ACTION_REFRESH_STATUS"

class KeepAliveService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var powerSaveReceiverRegistered = false
    private val idleWakeHandler = Handler(Looper.getMainLooper())

    private val idleWakeCheckRunnable = object : Runnable {
        override fun run() {
            if (!isWakeLockHeld()) return
            val shouldDrop = try {
                TermuxActivity.nativeShouldAutoReleaseWakeLock()
            } catch (_: Throwable) {
                false
            }
            if (shouldDrop) {
                releaseWakeLock()
                updateNotificationSafely()
            } else {
                idleWakeHandler.postDelayed(this, IDLE_WAKELOCK_POLL_MS)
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
        ignoreErr { TermuxActivity.nativeSetPowerSaveMode(isSystemPowerSaveMode()) }
    }

    private fun isWakeLockHeld(): Boolean {
        return try {
            wakeLock?.isHeld == true
        } catch (_: Throwable) {
            false
        }
    }

    private fun acquireWakeLock() {
        try {
            if (isWakeLockHeld()) return
            val pm = getSystemService(PowerManager::class.java) ?: return
            val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MTermux::WakeLock").apply {
                setReferenceCounted(false)
                // 4-hour hard safety ceiling; Idle WakeLock auto-drops much earlier if PTY is idle
                acquire(4L * 60L * 60L * 1000L)
            }
            wakeLock = wl
            try {
                val wm = applicationContext.getSystemService(WifiManager::class.java)
                wifiLock = wm?.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "MTermux::WifiLock")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            } catch (_: Throwable) {
            }
            idleWakeHandler.removeCallbacks(idleWakeCheckRunnable)
            idleWakeHandler.postDelayed(idleWakeCheckRunnable, IDLE_WAKELOCK_POLL_MS)
        } catch (_: Throwable) {
        }
    }

    private fun releaseWakeLock() {
        idleWakeHandler.removeCallbacks(idleWakeCheckRunnable)
        try {
            wakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
        } catch (_: Throwable) {
        }
        wakeLock = null
        try {
            wifiLock?.let { wfl ->
                if (wfl.isHeld) wfl.release()
            }
        } catch (_: Throwable) {
        }
        wifiLock = null
    }

    internal fun updateNotificationSafely() {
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
            Intent(this, KeepAliveService::class.java).apply { action = ACTION_TOGGLE_WAKELOCK },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val exitPi = PendingIntent.getService(
            this,
            1,
            Intent(this, KeepAliveService::class.java).apply { action = ACTION_EXIT_APP },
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
            MTermuxI18n.translate(langCode, "WakeLock: ВКЛ", "WakeLock: ON", "WakeLock: УВІМК")
        } else {
            MTermuxI18n.translate(langCode, "WakeLock: ВЫКЛ", "WakeLock: OFF", "WakeLock: ВИМК")
        }
        val statusText = when {
            wlHeld -> MTermuxI18n.translate(
                langCode,
                "Сессий: $sessions · WakeLock + WiFi (автосброс)",
                "Sessions: $sessions · WakeLock + WiFi (auto-release)",
                "Сесій: $sessions · WakeLock + WiFi (автоскидання)"
            )
            powerSave -> MTermuxI18n.translate(
                langCode,
                "Сессий: $sessions · Ultra-Eco (энергосбережение)",
                "Sessions: $sessions · Ultra-Eco (Power Saver)",
                "Сесій: $sessions · Ultra-Eco (енергозбереження)"
            )
            else -> MTermuxI18n.translate(
                langCode,
                "Сессий: $sessions · Фоновый режим",
                "Sessions: $sessions · Background",
                "Сесій: $sessions · Фоновий режим"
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
        ignoreErr { unregisterReceiver(powerSaveReceiver) }
        powerSaveReceiverRegistered = false
    }

    private fun shutdownServiceAndNotification() {
        releaseWakeLock()
        unregisterPowerSaveReceiverSafely()
        ignoreErr { stopForeground(STOP_FOREGROUND_REMOVE) }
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
        activeInstance = this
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
        ignoreErr { startForeground(1, buildMinimalNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        activeInstance = this
        syncPowerSaveModeToNative()
        when (intent?.action) {
            ACTION_EXIT_APP -> {
                shutdownServiceAndNotification()
                TermuxActivity.activeInstance?.exitAppCompletely() ?: run {
                    ignoreErr { TermuxActivity.nativeDestroyAll() }
                    kotlin.system.exitProcess(0)
                }
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_WAKELOCK -> {
                if (isWakeLockHeld()) releaseWakeLock() else acquireWakeLock()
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
        if (activeSessions <= 0) shutdownServiceAndNotification()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        if (activeInstance === this) activeInstance = null
        releaseWakeLock()
        unregisterPowerSaveReceiverSafely()
        ignoreErr { stopForeground(STOP_FOREGROUND_REMOVE) }
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.cancel(1)
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val IDLE_WAKELOCK_POLL_MS = 60_000L

        @Volatile
        internal var activeInstance: KeepAliveService? = null

        fun refreshStatus(context: Context) {
            val inst = activeInstance
            if (inst != null) {
                inst.updateNotificationSafely()
            }
        }

        fun stopCompletely(context: Context) {
            ignoreErr { context.stopService(Intent(context, KeepAliveService::class.java)) }
            try {
                val nm = context.getSystemService(NotificationManager::class.java)
                nm?.cancel(1)
                nm?.cancelAll()
            } catch (_: Throwable) {
            }
        }
    }
}
