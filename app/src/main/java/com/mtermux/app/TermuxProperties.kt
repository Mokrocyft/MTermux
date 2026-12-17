package com.mtermux.app

import java.io.File

/**
 * Parses standard Termux configuration files in `~/.termux/`:
 * - `termux.properties` (`back-key`, `bell-character`, `volume-keys`, `terminal-cursor-style`, `allow-external-apps`)
 * - `font.ttf` / `font.otf` (`termux-styling` standard font override)
 */
internal data class TermuxProperties(
    val backKey: String = "back",
    val bellCharacter: String = "vibrate",
    val volumeKeys: String = "virtual",
    val terminalCursorStyle: Int? = null,
    val allowExternalApps: Boolean = false
) {
    companion object {
        fun load(homeDir: File): TermuxProperties {
            var backKey = "back"
            var bellCharacter = "vibrate"
            var volumeKeys = "virtual"
            var cursorStyle: Int? = null
            var allowExternalApps = false

            try {
                val propFile = File(homeDir, ".termux/termux.properties")
                if (propFile.isFile) {
                    for (raw in propFile.readLines()) {
                        val line = raw.substringBefore('#').trim()
                        val eq = line.indexOf('=')
                        if (eq <= 0) continue
                        val k = line.substring(0, eq).trim().lowercase()
                        val v = line.substring(eq + 1).trim().lowercase()
                        when (k) {
                            "back-key" -> if (v == "escape" || v == "back") backKey = v
                            "bell-character" -> if (v == "vibrate" || v == "beep" || v == "ignore") bellCharacter = v
                            "volume-keys" -> if (v == "volume" || v == "virtual") volumeKeys = v
                            "terminal-cursor-style" -> cursorStyle = when (v) {
                                "block" -> 0
                                "underline" -> 1
                                "bar" -> 2
                                else -> cursorStyle
                            }
                            "allow-external-apps" -> allowExternalApps = (v == "true")
                        }
                    }
                }
            } catch (t: Throwable) {
                CrashDiagnostics.record("TermuxProperties", t)
            }

            return TermuxProperties(
                backKey = backKey,
                bellCharacter = bellCharacter,
                volumeKeys = volumeKeys,
                terminalCursorStyle = cursorStyle,
                allowExternalApps = allowExternalApps
            )
        }

        fun findTermuxStylingFont(homeDir: File): File? {
            return try {
                val ttf = File(homeDir, ".termux/font.ttf")
                if (ttf.isFile && ttf.length() > 4096) return ttf
                val otf = File(homeDir, ".termux/font.otf")
                if (otf.isFile && otf.length() > 4096) return otf
                null
            } catch (_: Throwable) {
                null
            }
        }
    }
}
