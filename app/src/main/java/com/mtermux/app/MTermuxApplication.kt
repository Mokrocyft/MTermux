package com.mtermux.app

import android.app.Application
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MTermuxApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val home = File(filesDir.parentFile, "file/home")
                if (home.isDirectory || home.mkdirs()) {
                    val logFile = File(home, ".mtermux_crash.log")
                    val sw = StringWriter()
                    throwable.printStackTrace(PrintWriter(sw))
                    val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                    logFile.appendText("[$ts] Thread: ${thread.name}\n$sw\n")
                }
            } catch (_: Throwable) {
            }
            prev?.uncaughtException(thread, throwable)
        }
    }
}
