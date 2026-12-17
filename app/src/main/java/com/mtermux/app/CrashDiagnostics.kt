package com.mtermux.app

import android.app.AlertDialog
import android.widget.ScrollView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight in-memory ring buffer for non-fatal caught exceptions plus reader/cleaner
 * for `~/.mtermux_crash.log` written by [MTermuxApplication].
 */
internal object CrashDiagnostics {
    private const val MAX_EVENTS = 50
    private val lock = Any()
    private val events = ArrayDeque<String>(MAX_EVENTS)

    fun record(tag: String, throwable: Throwable) {
        try {
            val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
            val msg = "[$ts] $tag: ${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()}"
            synchronized(lock) {
                if (events.size >= MAX_EVENTS) events.removeFirst()
                events.addLast(msg)
            }
        } catch (_: Throwable) {
        }
    }

    fun buildReport(homeDir: File): String {
        val sb = StringBuilder()
        val crashFile = File(homeDir, ".mtermux_crash.log")
        if (crashFile.isFile && crashFile.length() > 0L) {
            sb.append("=== Crash log (~/.mtermux_crash.log) ===\n")
            try {
                val raw = crashFile.readText(Charsets.UTF_8)
                val limit = 60_000
                if (raw.length > limit) {
                    sb.append("[...truncated, showing last 60K chars...]\n")
                    sb.append(raw.substring(raw.length - limit))
                } else {
                    sb.append(raw)
                }
            } catch (t: Throwable) {
                sb.append("Failed to read crash log: ${t.message}\n")
            }
            sb.append("\n")
        }
        val recent = synchronized(lock) { events.toList() }
        if (recent.isNotEmpty()) {
            sb.append("=== Recent non-fatal events (${recent.size}) ===\n")
            for (line in recent) {
                sb.append(line).append('\n')
            }
        }
        return sb.toString().trim()
    }

    fun clearAll(homeDir: File) {
        synchronized(lock) { events.clear() }
        try {
            val crashFile = File(homeDir, ".mtermux_crash.log")
            if (crashFile.exists()) crashFile.delete()
        } catch (_: Throwable) {
        }
    }
}

internal fun TermuxActivity.showCrashDiagnosticsDialog() {
    if (isFinishing || isDestroyed) return
    val homeDir = File(appRootDir, "home")
    bg {
        val report = CrashDiagnostics.buildReport(homeDir)
        safeRunOnUiThread {
            if (isFinishing || isDestroyed) return@safeRunOnUiThread
            val display = report.ifEmpty {
                tr("Ошибок и краш-логов не зафиксировано.", "No crashes or diagnostic errors recorded.")
            }
            val tv = tv(sp = 11.5f, color = COLOR_TEXT_BRIGHT, mono = true) {
                text = display
                setTextIsSelectable(true)
                setPadding(dp(16), dp(12), dp(16), dp(12))
            }
            val scroll = ScrollView(this).apply { addView(tv) }
            ignoreErr {
                AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle(tr("Диагностика и краш-логи", "Diagnostics & crash logs"))
                    .setView(scroll)
                    .setPositiveButton(tr("Копировать", "Copy")) { _, _ ->
                        if (report.isNotEmpty()) copyToClipboard(report, true)
                    }
                    .setNeutralButton(tr("Очистить", "Clear")) { _, _ ->
                        bg {
                            CrashDiagnostics.clearAll(homeDir)
                            safeRunOnUiThread { toast(tr("Логи очищены", "Logs cleared")) }
                        }
                    }
                    .setNegativeButton(tr("Закрыть", "Close"), null)
                    .show()
            }
        }
    }
}
