package com.mtermux.app

import android.app.Service
import android.content.Intent
import android.os.IBinder
import java.io.File

/**
 * Handles external `com.mtermux.RUN_COMMAND` intents (Tasker / automation),
 * strictly gated behind `allow-external-apps=true` in `~/.termux/termux.properties`.
 */
class RunCommandService : Service() {

    private fun isExternalAppsAllowed(): Boolean {
        return try {
            val home = File(filesDir.parentFile, "file/home")
            val propFile = File(home, ".termux/termux.properties")
            if (!propFile.isFile) return false
            propFile.readLines().any { raw ->
                val line = raw.substringBefore('#').trim()
                val eq = line.indexOf('=')
                eq > 0 &&
                    line.substring(0, eq).trim().equals("allow-external-apps", ignoreCase = true) &&
                    line.substring(eq + 1).trim().equals("true", ignoreCase = true)
            }
        } catch (_: Throwable) {
            false
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null && isExternalAppsAllowed()) {
            val cmdPath = intent.getStringExtra(EXTRA_COMMAND_PATH)?.trim().orEmpty()
            val args = intent.getStringArrayExtra(EXTRA_ARGUMENTS)
            val workDir = intent.getStringExtra(EXTRA_WORKDIR)?.trim().orEmpty()
            if (cmdPath.isNotEmpty()) {
                val sb = StringBuilder()
                if (workDir.isNotEmpty()) {
                    sb.append("cd ").append(shellQuote(workDir)).append(" && ")
                }
                sb.append(shellQuote(cmdPath))
                args?.forEach { a ->
                    sb.append(' ').append(shellQuote(a))
                }
                sb.append('\n')
                val launch = Intent(this, TermuxActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(EXTRA_RUN_COMMAND_LINE, sb.toString())
                }
                try {
                    startActivity(launch)
                } catch (_: Throwable) {
                }
            }
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }

    private fun shellQuote(s: String): String = "'" + s.replace("'", "'\"'\"'") + "'"

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_RUN_COMMAND = "com.mtermux.RUN_COMMAND"
        const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
        const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
        const val EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR"
        const val EXTRA_RUN_COMMAND_LINE = "com.mtermux.EXTRA_RUN_COMMAND_LINE"
    }
}
