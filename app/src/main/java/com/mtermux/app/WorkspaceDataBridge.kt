package com.mtermux.app

import android.app.Dialog
import android.content.Context
import android.widget.Toast
import com.mtermux.app.TermuxActivity.Companion.nativeBuildSshCommand
import com.mtermux.app.TermuxActivity.Companion.nativeExecRemoteSftp
import com.mtermux.app.TermuxActivity.Companion.nativeGetInstalledPackages
import com.mtermux.app.TermuxActivity.Companion.nativeSendText
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun TermuxActivity.encryptSshSecret(plain: String): String = SshCryptoStore.encryptSecret(plain)
internal fun TermuxActivity.decryptSshSecret(stored: String): String = SshCryptoStore.decryptSecret(stored)

internal fun TermuxActivity.loadSshServers(): MutableList<SshServerProfile> {
    val rawV3 = prefs.getString("ssh_servers_v3", null)
    val isFromV3 = rawV3 != null
    val raw = rawV3 ?: prefs.getString(KEY_SSH_SERVERS_V2, null) ?: (prefs.getString(KEY_SSH_SERVERS_V1, "") ?: "")
    if (raw.isBlank()) return mutableListOf()
    val list = mutableListOf<SshServerProfile>()
    for (line in raw.split("\n")) {
        if (line.isBlank()) continue
        val parts = line.split("\t")
        if (parts.size >= 6) {
            list.add(
                SshServerProfile(
                    id = parts[0],
                    label = parts[1],
                    host = parts[2],
                    port = parts[3].toIntOrNull() ?: 22,
                    username = parts[4],
                    authType = parts[5].toIntOrNull() ?: 0,
                    secretOrKeyPath = decryptSshSecret(parts.getOrNull(6) ?: ""),
                    startupCommand = parts.getOrNull(7) ?: "",
                    useCompression = if (isFromV3) (parts.getOrNull(8) == "1") else false,
                    forwardAgent = (parts.getOrNull(9) ?: "0") == "1",
                    localForwards = parts.getOrNull(10) ?: "",
                    remoteForwards = parts.getOrNull(11) ?: "",
                    dynamicSocksPort = parts.getOrNull(12) ?: "",
                    jumpHost = parts.getOrNull(13) ?: "",
                    keepAliveSec = if (isFromV3) (parts.getOrNull(14)?.toIntOrNull() ?: 0) else 0,
                    tunnelOnlyN = (parts.getOrNull(15) ?: "0") == "1",
                    ipv4Only = (parts.getOrNull(16) ?: "0") == "1",
                    customFlags = parts.getOrNull(17) ?: ""
                )
            )
        }
    }
    return list
}

internal fun TermuxActivity.saveSshServers(servers: List<SshServerProfile>) {
    val clean = { s: String -> s.replace("\t", " ").replace("\n", " ").replace("\r", "") }
    val serialized = servers.joinToString("\n") { s ->
        listOf(
            clean(s.id),
            clean(s.label),
            clean(s.host),
            s.port.toString(),
            clean(s.username),
            s.authType.toString(),
            clean(encryptSshSecret(s.secretOrKeyPath)),
            clean(s.startupCommand),
            if (s.useCompression) "1" else "0",
            if (s.forwardAgent) "1" else "0",
            clean(s.localForwards),
            clean(s.remoteForwards),
            clean(s.dynamicSocksPort),
            clean(s.jumpHost),
            s.keepAliveSec.toString(),
            if (s.tunnelOnlyN) "1" else "0",
            if (s.ipv4Only) "1" else "0",
            clean(s.customFlags)
        ).joinToString("\t")
    }
    prefs.edit().putString("ssh_servers_v3", serialized).apply()
}

internal fun TermuxActivity.shellEscapeSingle(s: String): String {
    return "'" + s.replace("'", "'\"'\"'") + "'"
}

internal fun TermuxActivity.buildSshCommandViaCpp26(server: SshServerProfile, withAskPass: Boolean): String {
    return nativeBuildSshCommand(
        server.host,
        server.port,
        server.username,
        server.authType,
        server.secretOrKeyPath,
        server.localForwards,
        server.remoteForwards,
        server.dynamicSocksPort,
        server.jumpHost,
        server.keepAliveSec,
        server.tunnelOnlyN,
        server.useCompression,
        server.forwardAgent,
        server.ipv4Only,
        server.customFlags,
        server.startupCommand,
        withAskPass
    )
}

internal fun TermuxActivity.connectToSshServerInTerminal(server: SshServerProfile, dlgToDismiss: Dialog? = null) {
    dlgToDismiss?.dismiss()
    createSession(false, runStartupCmd = false)
    val fullCmd = buildSshCommandViaCpp26(server, withAskPass = true) + "\n"
    terminalSurface.postDelayed({
        nativeSendText(fullCmd, false)
    }, 120L)
}

internal fun TermuxActivity.runRemoteSftpViaCpp26(server: SshServerProfile, remoteShCommand: String): Pair<Boolean, String> {
    val raw = nativeExecRemoteSftp(
        server.host,
        server.port,
        server.username,
        server.authType,
        server.secretOrKeyPath,
        server.jumpHost,
        remoteShCommand
    )
    return if (raw.startsWith("OK\n")) {
        true to raw.substring(3)
    } else if (raw.startsWith("ERR\n")) {
        false to raw.substring(4)
    } else {
        false to raw
    }
}

internal fun TermuxActivity.formatSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}

internal fun TermuxActivity.formatTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return try {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(epochMs))
    } catch (_: Throwable) {
        ""
    }
}

internal fun TermuxActivity.parseInstalledDpkgPackagesViaCpp26(): List<DpkgPackageInfo> {
    val raw = nativeGetInstalledPackages()
    if (raw.isBlank()) return emptyList()
    val out = ArrayList<DpkgPackageInfo>()
    for (line in raw.lineSequence()) {
        if (line.isBlank()) continue
        val cols = line.split("\t")
        if (cols.size >= 4) {
            out.add(
                DpkgPackageInfo(
                    name = cols[0],
                    version = cols[1],
                    sizeKb = cols[2].toLongOrNull() ?: 0L,
                    description = cols[3],
                    isCore = (cols.getOrNull(4) ?: "0") == "1"
                )
            )
        }
    }
    return out
}

// Material 3 Expressive Workspace Hub: Servers | SFTP | Packages
// (Borderless Tonal Design + Predictive Back + BakaSU Morphing Pull-to-Refresh)
private val sftpRemoteDirCache = java.util.concurrent.ConcurrentHashMap<String, List<SftpItemEntry>>()
