@file:Suppress("DEPRECATION", "ClickableViewAccessibility", "SetTextI18n", "UNUSED_PARAMETER", "UNUSED_VARIABLE", "UNUSED_VALUE", "NAME_SHADOWING", "RedundantOverride")

package com.mtermux.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.view.ViewOutlineProvider
import android.provider.OpenableColumns
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderNode
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.animation.LinearInterpolator
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.text.SpannableStringBuilder
import android.util.TypedValue
import android.animation.ValueAnimator
import android.view.ActionMode
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.view.GestureDetector
import android.view.Gravity
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsAnimation
import android.text.TextUtils
import android.view.WindowManager
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.CorrectionInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.SurroundingText
import android.view.inputmethod.TextAttribute
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.OverScroller
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.mtermux.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

import com.mtermux.app.TermuxActivity.BakaSuMorphingIndicatorView
import com.mtermux.app.TermuxActivity.BakaSuPullToRefreshLayout
import com.mtermux.app.TermuxActivity.MaterialIconView
import com.mtermux.app.TermuxActivity.Companion.nativeBuildSshCommand
import com.mtermux.app.TermuxActivity.Companion.nativeCalculateDirWeight
import com.mtermux.app.TermuxActivity.Companion.nativeComputeLiquidPillStep
import com.mtermux.app.TermuxActivity.Companion.nativeConvertChmodInfo
import com.mtermux.app.TermuxActivity.Companion.nativeExecLocalRootCmd
import com.mtermux.app.TermuxActivity.Companion.nativeExecRemoteSftp
import com.mtermux.app.TermuxActivity.Companion.nativeGetInstalledPackages
import com.mtermux.app.TermuxActivity.Companion.nativeListLocalDir
import com.mtermux.app.TermuxActivity.Companion.nativeListRemoteSftpDir
import com.mtermux.app.TermuxActivity.Companion.nativeParseSshCommand
import com.mtermux.app.TermuxActivity.Companion.nativePingHostMs
import com.mtermux.app.TermuxActivity.Companion.nativeSendText
import com.mtermux.app.TermuxActivity.Companion.nativeStageKeyOrParseFileZillaXml
import com.mtermux.app.TermuxActivity.Companion.nativeTokenizeCodeSyntax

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

internal fun TermuxActivity.showWorkspaceHubDialog(initialTab: Int = 0) {
    val dlg = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
    dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(0x00000000))
        addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        clearFlags(
            WindowManager.LayoutParams.FLAG_DIM_BEHIND or
                WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
        )
        setDimAmount(0f)
        setWindowAnimations(0)
        setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        if (Build.VERSION.SDK_INT >= 29) {
            isStatusBarContrastEnforced = false
            isNavigationBarContrastEnforced = false
        }
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        attributes = attributes.apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        setDecorFitsSystemWindows(false)
    }

    var currentHubImeLiftPx = 0f
    var activeHubBottomBarUpdater: ((Float, Boolean) -> Unit)? = null

    val root = FrameLayout(this).apply {
        setBackgroundColor(COLOR_AMOLED_BG)
    }
    root.setWindowInsetsAnimationCallback(
        object : WindowInsetsAnimation.Callback(WindowInsetsAnimation.Callback.DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
            override fun onProgress(
                insets: WindowInsets,
                runningAnimations: MutableList<WindowInsetsAnimation>
            ): WindowInsets {
                val imeBottom = insets.getInsets(WindowInsets.Type.ime()).bottom
                val navBottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                currentHubImeLiftPx = (imeBottom - navBottom).coerceAtLeast(0).toFloat()
                activeHubBottomBarUpdater?.invoke(currentHubImeLiftPx, true)
                return insets
            }

            override fun onEnd(animation: WindowInsetsAnimation) {
                val rw = root.rootWindowInsets
                if (rw != null) {
                    val imeBottom = rw.getInsets(WindowInsets.Type.ime()).bottom
                    val navBottom = rw.getInsets(WindowInsets.Type.navigationBars()).bottom
                    currentHubImeLiftPx = (imeBottom - navBottom).coerceAtLeast(0).toFloat()
                    activeHubBottomBarUpdater?.invoke(currentHubImeLiftPx, false)
                }
            }
        }
    )
    root.setOnApplyWindowInsetsListener { v, insets ->
        val sysBars = insets.getInsets(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        )
        val fallbackStatusBarPx = try {
            val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
            if (resId > 0) resources.getDimensionPixelSize(resId) else dp(34)
        } catch (_: Throwable) {
            dp(34)
        }
        val safeTop = max(sysBars.top, fallbackStatusBarPx) + dp(4)
        val safeBottom = sysBars.bottom + dp(6)
        v.setPadding(sysBars.left, safeTop, sysBars.right, safeBottom)
        val imeBottom = insets.getInsets(WindowInsets.Type.ime()).bottom
        val navBottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
        currentHubImeLiftPx = (imeBottom - navBottom).coerceAtLeast(0).toFloat()
        activeHubBottomBarUpdater?.invoke(currentHubImeLiftPx, false)
        insets
    }
    root.post { root.requestApplyInsets() }

    // Layer 1: Main Hub view (Top Nav + Tab Content) — pitch-black AMOLED background
    val mainCol = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(COLOR_AMOLED_BG)
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }
    root.addView(mainCol)

    // Layer 2: Full-screen Sub-Page Layer (for SSH Server Settings, SSH Key Vault & Code Editor)
    val subPageLayer = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(COLOR_AMOLED_BG)
        visibility = View.GONE
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }
    root.addView(subPageLayer)

    var inHubSubPage = false
    var activeTab = initialTab.coerceIn(0, 2) // 0 = SSH, 1 = Файлы, 2 = Пакеты
    var previousTab = activeTab
    var activeSftpServer: SshServerProfile? = null
    // Unified App root directory (/data/data/com.mtermux/file) containing both home and usr!
    val appRootDir = File("/data/data/com.mtermux/file").let {
        if (!it.exists()) it.mkdirs()
        if (it.exists()) it else File(applicationInfo.dataDir)
    }
    val sdDirGlobal = Environment.getExternalStorageDirectory()
    val fsRootDir = File("/")
    val savedSftpPath = prefs.getString(KEY_SFTP_LAST_SAVED_PATH, null)
    var localCurrentDir = if (!savedSftpPath.isNullOrEmpty()) {
        val f = File(savedSftpPath)
        val isRootSys = savedSftpPath == "/" ||
            savedSftpPath.startsWith("/data") ||
            savedSftpPath.startsWith("/system") ||
            savedSftpPath.startsWith("/vendor") ||
            savedSftpPath.startsWith("/product") ||
            savedSftpPath.startsWith("/apex") ||
            savedSftpPath.startsWith("/sdcard") ||
            savedSftpPath.startsWith("/storage")
        if ((f.exists() && f.isDirectory) || isRootSys) f else appRootDir
    } else {
        appRootDir
    }
    var remoteCurrentPath = "/root"
    var sftpTreeMode = false
    var sftpShowHidden = true
    val expandedTreePaths = HashSet<String>()
    var newlyExpandedTreePath: String? = null
    var justToggledTreeFolderPath: String? = null
    var justRevealedHiddenFiles = false
    val selectedSftpPaths = LinkedHashSet<String>()
    var lastRenderedEntries: List<SftpItemEntry> = emptyList()
    val selectedPackageNames = LinkedHashSet<String>()
    var lastUserPackageNames: List<String> = emptyList()
    val batchClipSources = ArrayList<String>()
    var batchClipIsMove = false
    var sftpSearchActive = false
    var sftpSearchQuery = ""
    var sftpSearchFilterType = 0 // 0 = All, 1 = Folders, 2 = Files
    var sftpSortMode = 0 // 0 = Name, 1 = Size, 2 = Date
    var activeCloseSftpSearchCallback: (() -> Unit)? = null
    var prevSftpSourceIdx = 0
    var sftpTransitionDir = 0 // -1 = backward/left, 0 = none, +1 = forward/right
    var termDrawerExpanded = false
    var trashConfirmExpanded = false

    lateinit var renderActiveTab: () -> Unit
    lateinit var rebuildUniversalTermPill: (Boolean) -> Unit
    lateinit var openSshKeyVaultSubPage: (() -> Unit) -> Unit
    lateinit var openSshServerSubPageRef: (SshServerProfile?, () -> Unit) -> Unit
    var activeSftpRefreshCallback: ((Boolean, (() -> Unit)?) -> Unit)? = null
    var activeSftpBreadcrumbsCallback: ((Boolean) -> Unit)? = null
    var activeSftpPopulateRowsCallback: ((String?, List<SftpItemEntry>) -> Unit)? = null
    var activePackagesPopulateCallback: (() -> Unit)? = null

    // Reliable local & remote .zip archive creator (pure JVM ZipOutputStream with CLI/Python fallback)
    fun compressPathsToZipAsync(
        srv: SshServerProfile?,
        baseDirStr: String,
        targetPaths: List<String>,
        outZipPath: String,
        onFinished: (Boolean, String) -> Unit
    ) {
        Thread {
            if (srv == null) {
                var okZip = false
                try {
                    val outFile = File(outZipPath)
                    if (outFile.parentFile?.canWrite() == true && targetPaths.all { File(it).canRead() }) {
                        java.util.zip.ZipOutputStream(java.io.BufferedOutputStream(java.io.FileOutputStream(outFile))).use { zos ->
                            fun addFileToZip(f: File, relPrefix: String) {
                                val entryName = if (relPrefix.isEmpty()) f.name else "$relPrefix/${f.name}"
                                if (f.isDirectory) {
                                    val children = f.listFiles()
                                    if (children.isNullOrEmpty()) {
                                        zos.putNextEntry(java.util.zip.ZipEntry("$entryName/"))
                                        zos.closeEntry()
                                    } else {
                                        for (ch in children) addFileToZip(ch, entryName)
                                    }
                                } else if (f.isFile) {
                                    zos.putNextEntry(java.util.zip.ZipEntry(entryName))
                                    java.io.FileInputStream(f).use { fis -> fis.copyTo(zos) }
                                    zos.closeEntry()
                                }
                            }
                            for (p in targetPaths) {
                                val f = File(p)
                                if (f.exists() && f.absolutePath != outFile.absolutePath) {
                                    addFileToZip(f, "")
                                }
                            }
                        }
                        okZip = outFile.exists() && outFile.length() > 0L
                    }
                } catch (_: Throwable) {
                    okZip = false
                }
                if (!okZip) {
                    val relNames = targetPaths.map { it.substringAfterLast('/') }.filter { it.isNotEmpty() }
                    val joinedArgs = relNames.joinToString(" ") { shellEscapeSingle(it) }
                    val zipCmd = "cd -- ${shellEscapeSingle(baseDirStr)} && (zip -rq ${shellEscapeSingle(outZipPath)} -- $joinedArgs || python3 -m zipfile -c ${shellEscapeSingle(outZipPath)} $joinedArgs)"
                    val res = nativeExecLocalRootCmd(zipCmd)
                    okZip = File(outZipPath).exists() || res.startsWith("OK")
                }
                safeRunOnUiThread {
                    onFinished(okZip, outZipPath.substringAfterLast('/'))
                }
            } else {
                val relNames = targetPaths.map { it.substringAfterLast('/') }.filter { it.isNotEmpty() }
                val joinedArgs = relNames.joinToString(" ") { shellEscapeSingle(it) }
                val zipCmd = "cd -- ${shellEscapeSingle(baseDirStr)} && (zip -rq ${shellEscapeSingle(outZipPath)} -- $joinedArgs || python3 -m zipfile -c ${shellEscapeSingle(outZipPath)} $joinedArgs)"
                val (ok, _) = runRemoteSftpViaCpp26(srv, zipCmd)
                safeRunOnUiThread {
                    onFinished(ok, outZipPath.substringAfterLast('/'))
                }
            }
        }.start()
    }

    fun openHubSubPage(populateSubPage: (LinearLayout, () -> Unit) -> Unit) {
        inHubSubPage = true
        subPageLayer.removeAllViews()
        val closeSubPage: () -> Unit = {
            if (inHubSubPage) {
                inHubSubPage = false
                ensureCenteredPivot(mainCol)
                ensureCenteredPivot(subPageLayer)
                mainCol.visibility = View.VISIBLE
                mainCol.animate()
                    .translationX(0f)
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(210L)
                    .setInterpolator(predictiveCommitInterpolator)
                    .start()
                subPageLayer.animate()
                    .scaleX(0.88f)
                    .scaleY(0.88f)
                    .alpha(0f)
                    .setDuration(200L)
                    .setInterpolator(predictiveCommitInterpolator)
                    .withEndAction {
                        if (!inHubSubPage) {
                            subPageLayer.visibility = View.GONE
                            subPageLayer.removeAllViews()
                            subPageLayer.translationX = 0f
                            subPageLayer.translationY = 0f
                            subPageLayer.scaleX = 1f
                            subPageLayer.scaleY = 1f
                            subPageLayer.alpha = 1f
                            applyRoundedCornersProgress(subPageLayer, 0f)
                        }
                    }
                    .start()
            }
        }
        populateSubPage(subPageLayer, closeSubPage)
        subPageLayer.visibility = View.VISIBLE
        ensureCenteredPivot(subPageLayer)
        ensureCenteredPivot(mainCol)
        applyRoundedCornersProgress(subPageLayer, 0f)
        subPageLayer.translationX = 0f
        subPageLayer.translationY = 0f
        subPageLayer.alpha = 0f
        subPageLayer.scaleX = 0.92f
        subPageLayer.scaleY = 0.92f
        subPageLayer.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(230L)
            .setInterpolator(aosp17SpatialInterpolator)
            .start()
        mainCol.animate()
            .translationX(0f)
            .scaleX(0.94f)
            .scaleY(0.94f)
            .alpha(0.50f)
            .setDuration(230L)
            .setInterpolator(aosp17SpatialInterpolator)
            .start()
    }

    // Exact same padding (dp(10), 0, dp(10), dp(4)) as headerBar on Terminal screen!
    val topNavRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(0x00000000)
        setPadding(dp(10), 0, dp(10), dp(4))
        clipChildren = false
        clipToPadding = false
    }

    val sessionsOuterPillView: View? = if (isTabOuterContainerReady) tabOuterContainer else (tabStrip.parent as? View)
    val startSessionsPillWidth = (sessionsOuterPillView?.width ?: 0).takeIf { it > 0 } ?: dp(68)
    val pillInnerH = dp(31) // Exact same 31dp inner height (+ 4dp*2 outer padding = 39dp total) as Sessions!
    val pillOuterR = pillInnerH * 0.5f
    val pillInnerR = dpF(5f)

    val termOuterFrame = FrameLayout(this).apply {
        background = tonalBg(uiSurfaceLow, dp(22))
        setPadding(dp(4), dp(4), dp(4), dp(4))
        clipChildren = true
        clipToPadding = true
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            marginEnd = dp(8)
        }
    }

    // Liquid Glass Capsule Tracker & Animator (shared by top tabs, source hotbar, hero icon hotbar, breadcrumbs & chmod):
    // Tracks live bounds of both `prevFromTab` and `currentTargetTab` on every frame and every layout pass
    // via OnLayoutChangeListener so the pill NEVER desyncs when adjacent views (like `termOuterFrame`) resize!
    class LiquidPillTrackerState(
        var currentTargetTab: View? = null,
        var prevFromTab: View? = null,
        var fallbackStartLeft: Float = 0f,
        var fallbackStartRight: Float = 0f,
        var movingRight: Boolean = true,
        var animProgress: Float = 1f,
        var animator: ValueAnimator? = null,
        var observedParent: View? = null,
        var observedRow: View? = null
    )

    fun syncLiquidPillGeometryNow(pillView: View, parentOuter: View, state: LiquidPillTrackerState) {
        val targetTab = state.currentTargetTab ?: return
        if (targetTab.width <= 0 || targetTab.height <= 0) return

        val liveOuterW = (parentOuter.width - parentOuter.paddingLeft - parentOuter.paddingRight)
            .toFloat().coerceAtLeast(dpF(24f))
        val liveTabW = targetTab.width.toFloat().coerceAtLeast(1f)
        val liveTabH = targetTab.height.coerceAtLeast(1)
        val endLeft = safeClamp(targetTab.left.toFloat(), 0f, max(0f, liveOuterW - liveTabW))
        val endRight = safeClamp(endLeft + liveTabW, endLeft + 1f, max(endLeft + 1f, liveOuterW))
        val fromView = state.prevFromTab
        val sLeft = if (fromView != null && fromView !== targetTab && fromView.parent === targetTab.parent && fromView.width > 0) {
            fromView.left.toFloat()
        } else state.fallbackStartLeft
        val sRight = if (fromView != null && fromView !== targetTab && fromView.parent === targetTab.parent && fromView.width > 0) {
            fromView.right.toFloat()
        } else state.fallbackStartRight

        val step = nativeComputeLiquidPillStep(
            state.animProgress,
            state.movingRight,
            sLeft,
            sRight,
            endLeft,
            endRight,
            liveOuterW,
            liveTabW,
            dpF(12f)
        )
        val clampedLeft = step[0]
        val curW = step[1].roundToInt().coerceAtLeast(1)
        pillView.scaleY = step[2]
        pillView.translationX = clampedLeft

        val lp = pillView.layoutParams as? FrameLayout.LayoutParams
            ?: FrameLayout.LayoutParams(curW, liveTabH)
        if (lp.width != curW || lp.height != liveTabH) {
            lp.width = curW
            lp.height = liveTabH
            pillView.layoutParams = lp
        }
        if (parentOuter.isLaidOut) {
            val pLeft = parentOuter.paddingLeft
            val pTop = pillView.top.takeIf { it > 0 } ?: parentOuter.paddingTop
            pillView.layout(pLeft, pTop, pLeft + curW, pTop + liveTabH)
            pillView.invalidateOutline()
            pillView.invalidate()
        }
    }

    fun animateLiquidSegmentedPill(
        pillView: View,
        parentOuter: View,
        targetTab: View,
        animate: Boolean
    ) {
        val state = (pillView.tag as? LiquidPillTrackerState) ?: LiquidPillTrackerState().also {
            pillView.tag = it
        }
        state.animator?.cancel()
        pillView.scaleX = 1f

        if (state.observedParent !== parentOuter) {
            state.observedParent = parentOuter
            parentOuter.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                syncLiquidPillGeometryNow(pillView, parentOuter, state)
            }
        }
        val rowParent = targetTab.parent as? View
        if (rowParent != null && rowParent !== parentOuter && state.observedRow !== rowParent) {
            state.observedRow = rowParent
            rowParent.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                syncLiquidPillGeometryNow(pillView, parentOuter, state)
            }
        }

        val prevTab = state.currentTargetTab
        val curLpW = pillView.layoutParams?.width ?: 0
        val curLeftNow = pillView.translationX
        val curRightNow = curLeftNow + curLpW.toFloat().coerceAtLeast(dpF(16f))

        state.currentTargetTab = targetTab
        if (targetTab.width <= 0) {
            state.animProgress = 1f
            state.prevFromTab = targetTab
            return
        }

        if (!animate || curLpW <= 0) {
            state.animProgress = 1f
            state.prevFromTab = targetTab
            syncLiquidPillGeometryNow(pillView, parentOuter, state)
            return
        }

        val initTargetLeft = targetTab.left.toFloat()
        val initTargetW = targetTab.width.toFloat().coerceAtLeast(1f)
        if (prevTab === targetTab && abs(initTargetLeft - curLeftNow) < 1f && abs(initTargetW - curLpW) < 1f) {
            state.animProgress = 1f
            syncLiquidPillGeometryNow(pillView, parentOuter, state)
            return
        }

        state.prevFromTab = if (prevTab != null && prevTab !== targetTab) prevTab else null
        state.fallbackStartLeft = curLeftNow
        state.fallbackStartRight = curRightNow
        val refStartLeft = if (prevTab != null && prevTab !== targetTab && prevTab.width > 0) {
            prevTab.left.toFloat()
        } else {
            curLeftNow
        }
        state.movingRight = initTargetLeft >= refStartLeft
        state.animProgress = 0f

        state.animator = animEngine.drive(pillView, 300L, -1, onStep = { raw ->
            state.animProgress = safeClamp(raw, 0f, 1f)
            syncLiquidPillGeometryNow(pillView, parentOuter, state)
        }, onEnd = {
            state.animProgress = 1f
            state.prevFromTab = state.currentTargetTab
            syncLiquidPillGeometryNow(pillView, parentOuter, state)
        })
    }

    // Right-side Tab Capsule [ SSH | Файлы | Пакеты ] with Liquid Sliding Pill (like chmod hotbar!)
    val activePillColor = blendColor(uiSurfaceHigh, uiAccentContainer, 0.42f)
    val hubTabsOuter = FrameLayout(this).apply {
        background = tonalBg(uiSurfaceLow, dp(22))
        setPadding(dp(4), dp(4), dp(4), dp(4))
        clipChildren = true
        clipToPadding = true
        layoutParams = LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        )
    }
    val hubSlidingPill = View(this).apply {
        background = makeLiquidGlassPillDrawable(activePillColor, pillOuterR.roundToInt())
        layoutParams = FrameLayout.LayoutParams(0, pillInnerH)
    }
    hubTabsOuter.addView(hubSlidingPill)

    val hubTabsRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            pillInnerH
        )
    }
    hubTabsOuter.addView(hubTabsRow)

    val hubTabSpecs = listOf(
        M3Icon.SERVER to "SSH",
        M3Icon.FOLDER to tr("Файлы", "Files"),
        M3Icon.ALL_PACKAGES to tr("Пакеты", "Packages")
    )
    val hubTabContainers = ArrayList<LinearLayout>(3)
    val hubTabIcons = ArrayList<MaterialIconView>(3)
    val hubTabViews = ArrayList<TextView>(3)
    val hubTabSelProg = FloatArray(3) { idx -> if (idx == activeTab) 1f else 0f }
    val hubTabPressProg = FloatArray(3)
    val hubTabPressAnims = arrayOfNulls<ValueAnimator>(3)
    var hubTabSwitchAnim: ValueAnimator? = null

    fun updateHubTabsBentoGeometry() {
        for (i in 0 until 3) {
            val selF = safeClamp(hubTabSelProg[i], 0f, 1f)
            val pF = safeClamp(hubTabPressProg[i], 0f, 1f)

            val ic = hubTabIcons[i]
            val icLp = ic.layoutParams as LinearLayout.LayoutParams
            val targetIcW = (dpF(16f) * selF).roundToInt()
            val targetIcMargin = (dpF(5f) * selF).roundToInt()
            ic.visibility = View.VISIBLE
            ic.alpha = selF
            ic.scaleX = 0.65f + 0.35f * selF
            ic.scaleY = 0.65f + 0.35f * selF
            if (icLp.width != targetIcW || icLp.marginEnd != targetIcMargin) {
                icLp.width = targetIcW
                icLp.marginEnd = targetIcMargin
                ic.layoutParams = icLp
            }
            ic.tintColor = blendColor(COLOR_TEXT_DIM, uiOnAccentContainer, selF)
            ic.invalidate()

            val tv = hubTabViews[i]
            tv.setTextColor(blendColor(COLOR_TEXT_DIM, COLOR_TEXT_BRIGHT, max(selF, pF * 0.7f)))

            val box = hubTabContainers[i]
            box.scaleX = 1f - 0.03f * pF
            box.scaleY = 1f - 0.03f * pF
            val lp = box.layoutParams as LinearLayout.LayoutParams
            val targetWeight = 0.86f + 0.42f * selF
            if (abs(lp.weight - targetWeight) > 0.004f) {
                lp.weight = targetWeight
                box.layoutParams = lp
            }
        }
        (hubSlidingPill.tag as? LiquidPillTrackerState)?.let { st ->
            syncLiquidPillGeometryNow(hubSlidingPill, hubTabsOuter, st)
        }
    }

    for (i in 0 until 3) {
        val tabIdx = i
        val (tabIcon, tabTitle) = hubTabSpecs[i]
        var downMs = 0L
        fun animateHubTabPress(holding: Boolean) {
            hubTabPressAnims[tabIdx]?.cancel()
            val startP = hubTabPressProg[tabIdx]
            val endP = if (holding) 1f else 0f
            hubTabPressAnims[tabIdx] = animEngine.drive( null, if (holding) 110L else 240L, 0, onStep = { t ->
                hubTabPressProg[tabIdx] = startP + (endP - startP) * safeClamp(t, 0f, 1f)
                updateHubTabsBentoGeometry()
            })
        }
        val relRun = Runnable { animateHubTabPress(false) }

        val icView = MaterialIconView(this, tabIcon, uiOnAccentContainer, 15.5f, 2.0f).apply {
            layoutParams = LinearLayout.LayoutParams(
                if (i == activeTab) dp(16) else 0,
                dp(16)
            ).apply {
                marginEnd = if (i == activeTab) dp(5) else 0
            }
            alpha = if (i == activeTab) 1f else 0f
        }
        val tv = TextView(this).apply {
            text = tabTitle
            gravity = Gravity.CENTER
            setSingleLine(true)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f)
        }
        val tabBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), 0, dp(4), 0)
            layoutParams = LinearLayout.LayoutParams(0, pillInnerH, if (i == activeTab) 1.28f else 0.86f)
            addView(icView)
            addView(tv)
            setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.removeCallbacks(relRun)
                        downMs = SystemClock.uptimeMillis()
                        triggerHaptic(0.8f)
                        animateHubTabPress(true)
                        false
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val held = SystemClock.uptimeMillis() - downMs
                        if (held < 110L) {
                            v.postDelayed(relRun, (110L - held).coerceIn(35L, 100L))
                        } else {
                            relRun.run()
                        }
                        false
                    }
                    else -> false
                }
            }
            setOnClickListener {
                if (activeTab != tabIdx) {
                    previousTab = activeTab
                    activeTab = tabIdx
                    termDrawerExpanded = false
                    trashConfirmExpanded = false
                    renderActiveTab()
                }
            }
        }
        hubTabIcons.add(icView)
        hubTabViews.add(tv)
        hubTabContainers.add(tabBox)
        hubTabsRow.addView(tabBox)
    }
    updateHubTabsBentoGeometry()
    hubTabsRow.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
        override fun onPreDraw(): Boolean {
            if (hubTabsRow.viewTreeObserver.isAlive) {
                hubTabsRow.viewTreeObserver.removeOnPreDrawListener(this)
            }
            val activeView = hubTabContainers.getOrNull(activeTab) ?: return true
            animateLiquidSegmentedPill(hubSlidingPill, hubTabsOuter, activeView, animate = false)
            return true
        }
    })

    fun exitToTerminalAnimated() {
        triggerHaptic(0.85f)
        val curOuterW = termOuterFrame.width.toFloat().coerceAtLeast(dpF(76f))
        val targetSessW = startSessionsPillWidth.toFloat().coerceAtLeast(dpF(54f))
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 190L
            interpolator = aosp17SpatialInterpolator
            addUpdateListener { va ->
                val p = safeClamp(va.animatedValue as Float, 0f, 1f)
                val lp = termOuterFrame.layoutParams as LinearLayout.LayoutParams
                lp.width = (curOuterW + (targetSessW - curOuterW) * p).roundToInt()
                lp.weight = 0f
                termOuterFrame.layoutParams = lp
            }
            start()
        }
        ensureCenteredPivot(root)
        animEngine.morph(root, alpha = 0f, sx = 0.90f, sy = 0.90f, durationMs = 180L, interp = predictiveCommitInterpolator) {
            root.visibility = View.INVISIBLE
            dlg.dismiss()
            sessionsOuterPillView?.let { pill ->
                pill.scaleX = 0.92f
                pill.scaleY = 0.88f
                animEngine.morph(pill, sx = 1f, sy = 1f, durationMs = 260L, interp = animEngine.overshootSoftInterp)
            }
        }
    }

    fun currentSftpSourceCode(): Int = when {
        activeSftpServer != null -> 3
        localCurrentDir.absolutePath.startsWith(sdDirGlobal.absolutePath) ||
            localCurrentDir.absolutePath.startsWith("/sdcard") ||
            localCurrentDir.absolutePath.startsWith("/storage") -> 1
        localCurrentDir.absolutePath.startsWith(appRootDir.absolutePath) -> 0
        else -> 2
    }

    // State tracking for termOuterFrame so selecting additional files/packages
    // updates the counter in-place WITHOUT rebuilding or twitching the top bar!
    var currentTermPillMode = -1 // 0 = collapsed, 1 = fileSel, 2 = pkgSel, 3 = sourceDrawer
    var lastTermPillTrashConfirm = false
    var lastTermPillHasClip = false
    var lastTermPillSrvNull = true
    var lastTermPillSrcCode = -1
    var termPillCountTv: TextView? = null
    var termAccessoryProg = if (activeTab == 1) 1f else 0f
    var termAccessoryAnim: ValueAnimator? = null
    var termExpandAnim: ValueAnimator? = null

    rebuildUniversalTermPill = rebuildPillLambda@ { animateMorph ->
        if (activeTab != 1) {
            termDrawerExpanded = false
        }
        val isFileSelectionMode = (activeTab == 1 && selectedSftpPaths.isNotEmpty())
        val isPkgSelectionMode = (activeTab == 2 && selectedPackageNames.isNotEmpty())
        val targetMode = when {
            isFileSelectionMode -> 1
            isPkgSelectionMode -> 2
            activeTab == 1 && termDrawerExpanded -> 3
            else -> 0
        }
        val hasPasteClipboard = (activeTab == 1 && activeSftpServer == null && (fileClipSource != null || batchClipSources.isNotEmpty()))
        val srvNull = (activeSftpServer == null)
        val srcCodeNow = currentSftpSourceCode()

        // Fast in-place counter update when already in File or Package selection mode!
        if (
            (targetMode == 1 || targetMode == 2) &&
            targetMode == currentTermPillMode &&
            trashConfirmExpanded == lastTermPillTrashConfirm &&
            srvNull == lastTermPillSrvNull &&
            termPillCountTv != null
        ) {
            val countView = termPillCountTv ?: return@rebuildPillLambda
            val newCountText = if (targetMode == 1) "${selectedSftpPaths.size}" else "${selectedPackageNames.size}"
            if (countView.text.toString() != newCountText) {
                countView.text = newCountText
                animEngine.pulse(countView, 0.82f, 160L)
            }
            return@rebuildPillLambda
        }

        fun makeSegmentPill(
            icon: M3Icon?,
            label: String?,
            leftR: Float,
            rightR: Float,
            fillCol: Int,
            tintCol: Int,
            marginEndDp: Int = 2,
            weightVal: Float = 0f,
            minW: Int = dp(34),
            captureLabelRef: Boolean = false,
            onClick: () -> Unit
        ): LinearLayout {
            return LinearLayout(this@showWorkspaceHubDialog).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                minimumWidth = minW
                background = makeConnectedSegmentDrawable(fillCol, leftR, rightR)
                val hPad = if (label.isNullOrEmpty()) dp(8) else dp(10)
                setPadding(hPad, 0, hPad, 0)
                layoutParams = LinearLayout.LayoutParams(
                    if (weightVal > 0f) 0 else ViewGroup.LayoutParams.WRAP_CONTENT,
                    pillInnerH,
                    weightVal
                ).apply {
                    if (marginEndDp > 0) marginEnd = dp(marginEndDp)
                }
                if (icon != null) {
                    addView(
                        MaterialIconView(this@showWorkspaceHubDialog, icon, tintCol, 17.5f, 2.0f).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                                if (!label.isNullOrEmpty()) marginEnd = dp(5)
                            }
                        }
                    )
                }
                if (!label.isNullOrEmpty()) {
                    val tv = TextView(this@showWorkspaceHubDialog).apply {
                        text = label
                        setSingleLine(true)
                        setTextColor(tintCol)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    }
                    if (captureLabelRef) {
                        termPillCountTv = tv
                    }
                    addView(tv)
                }
                attachSmoothPressAnimation(this, 0.93f)
                setOnClickListener {
                    triggerHaptic(0.8f)
                    onClick()
                }
            }
        }

        fun createAccessoryPillView(): LinearLayout {
            return if (hasPasteClipboard) {
                val countClip = if (batchClipSources.isNotEmpty()) batchClipSources.size else 1
                makeSegmentPill(
                    icon = M3Icon.COPY,
                    label = tr("Вставить ($countClip)", "Paste ($countClip)"),
                    leftR = pillInnerR,
                    rightR = pillOuterR,
                    fillCol = uiSurfaceHigh,
                    tintCol = uiAccent,
                    marginEndDp = 0
                ) {
                    val sources = if (batchClipSources.isNotEmpty()) {
                        batchClipSources.map { File(it) }
                    } else {
                        listOfNotNull(fileClipSource)
                    }
                    val isMove = if (batchClipSources.isNotEmpty()) batchClipIsMove else fileClipIsMove
                    Thread {
                        for (srcFile in sources) {
                            val dst = File(localCurrentDir, srcFile.name)
                            var handledDirect = false
                            try {
                                if (srcFile.exists() && localCurrentDir.canWrite()) {
                                    if (srcFile.isDirectory) srcFile.copyRecursively(dst, overwrite = true)
                                    else srcFile.copyTo(dst, overwrite = true)
                                    if (isMove) srcFile.deleteRecursively()
                                    handledDirect = true
                                }
                            } catch (_: Throwable) {}
                            if (!handledDirect) {
                                val op = if (isMove) "mv -f" else "cp -rf"
                                nativeExecLocalRootCmd("$op -- ${shellEscapeSingle(srcFile.absolutePath)} ${shellEscapeSingle(dst.absolutePath)}")
                            }
                        }
                        safeRunOnUiThread {
                            fileClipSource = null
                            batchClipSources.clear()
                            rebuildUniversalTermPill(true)
                            activeSftpRefreshCallback?.invoke(true, null)
                        }
                    }.start()
                }
            } else {
                val srcIcon = when (srcCodeNow) {
                    0 -> M3Icon.FOLDER
                    1 -> M3Icon.STORAGE
                    2 -> M3Icon.ROOT_HASH
                    else -> M3Icon.SERVER
                }
                makeSegmentPill(
                    icon = srcIcon,
                    label = "▸",
                    leftR = pillInnerR,
                    rightR = pillOuterR,
                    fillCol = uiSurfaceHigh,
                    tintCol = uiAccent,
                    marginEndDp = 0,
                    minW = 0
                ) {
                    if (activeTab == 1) {
                        termDrawerExpanded = true
                        rebuildUniversalTermPill(true)
                    }
                }
            }
        }

        fun buildContentRow(mode: Int, fixedInnerW: Int = -1): LinearLayout {
            val contentRow = LinearLayout(this@showWorkspaceHubDialog).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    when {
                        fixedInnerW > 0 -> fixedInnerW
                        mode != 0 -> FrameLayout.LayoutParams.MATCH_PARENT
                        else -> FrameLayout.LayoutParams.WRAP_CONTENT
                    },
                    pillInnerH,
                    Gravity.START or Gravity.CENTER_VERTICAL
                )
            }

            when (mode) {
                1 -> {
                    val srv = activeSftpServer
                    contentRow.addView(
                        makeSegmentPill(
                            icon = M3Icon.TERMINAL,
                            label = "${selectedSftpPaths.size}",
                            leftR = pillOuterR,
                            rightR = pillInnerR,
                            fillCol = uiAccentContainer,
                            tintCol = uiOnAccentContainer,
                            weightVal = 1.05f,
                            minW = dp(54),
                            captureLabelRef = true
                        ) {
                            exitToTerminalAnimated()
                        }
                    )
                    contentRow.addView(
                        makeSegmentPill(
                            icon = M3Icon.SELECT_ALL,
                            label = null,
                            leftR = pillInnerR,
                            rightR = pillInnerR,
                            fillCol = uiSurfaceHigh,
                            tintCol = COLOR_TEXT_BRIGHT,
                            weightVal = 0.85f
                        ) {
                            trashConfirmExpanded = false
                            if (selectedSftpPaths.size >= lastRenderedEntries.size && lastRenderedEntries.isNotEmpty()) {
                                selectedSftpPaths.clear()
                                rebuildUniversalTermPill(true)
                            } else {
                                for (e in lastRenderedEntries) {
                                    selectedSftpPaths.add(e.path)
                                }
                                rebuildUniversalTermPill(false)
                            }
                            activeSftpPopulateRowsCallback?.invoke(null, lastRenderedEntries)
                        }
                    )
                    if (srv == null) {
                        contentRow.addView(
                            makeSegmentPill(
                                icon = M3Icon.COPY,
                                label = null,
                                leftR = pillInnerR,
                                rightR = pillInnerR,
                                fillCol = uiSurfaceHigh,
                                tintCol = COLOR_TEXT_BRIGHT,
                                weightVal = 0.85f
                            ) {
                                trashConfirmExpanded = false
                                batchClipSources.clear()
                                batchClipSources.addAll(selectedSftpPaths)
                                batchClipIsMove = false
                                fileClipSource = null
                                selectedSftpPaths.clear()
                                triggerHaptic(0.9f)
                                Toast.makeText(this@showWorkspaceHubDialog, tr("Скопировано в буфер", "Copied to clipboard"), Toast.LENGTH_SHORT).show()
                                rebuildUniversalTermPill(true)
                                activeSftpPopulateRowsCallback?.invoke(null, lastRenderedEntries)
                            }
                        )
                        contentRow.addView(
                            makeSegmentPill(
                                icon = M3Icon.CUT,
                                label = null,
                                leftR = pillInnerR,
                                rightR = pillInnerR,
                                fillCol = uiSurfaceHigh,
                                tintCol = COLOR_TEXT_BRIGHT,
                                weightVal = 0.85f
                            ) {
                                trashConfirmExpanded = false
                                batchClipSources.clear()
                                batchClipSources.addAll(selectedSftpPaths)
                                batchClipIsMove = true
                                fileClipSource = null
                                selectedSftpPaths.clear()
                                triggerHaptic(0.9f)
                                Toast.makeText(this@showWorkspaceHubDialog, tr("Вырезано в буфер", "Cut to clipboard"), Toast.LENGTH_SHORT).show()
                                rebuildUniversalTermPill(true)
                                activeSftpPopulateRowsCallback?.invoke(null, lastRenderedEntries)
                            }
                        )
                    }
                    val trashBtn = LinearLayout(this@showWorkspaceHubDialog).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                        background = makeConnectedSegmentDrawable(
                            COLOR_ROOT_CONTAINER,
                            if (trashConfirmExpanded) pillOuterR else pillInnerR,
                            if (trashConfirmExpanded) pillOuterR else pillInnerR
                        )
                        val hPad = if (trashConfirmExpanded) dp(12) else dp(8)
                        setPadding(hPad, 0, hPad, 0)
                        layoutParams = LinearLayout.LayoutParams(
                            0,
                            pillInnerH,
                            if (trashConfirmExpanded) 2.2f else 0.85f
                        ).apply {
                            marginEnd = dp(2)
                        }
                        addView(
                            MaterialIconView(this@showWorkspaceHubDialog, M3Icon.TRASH, COLOR_ROOT, 17.5f, 2.0f).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                                    if (trashConfirmExpanded) marginEnd = dp(5)
                                }
                            }
                        )
                        if (trashConfirmExpanded) {
                            addView(TextView(this@showWorkspaceHubDialog).apply {
                                text = tr("Уверены?", "Sure?")
                                setSingleLine(true)
                                setTextColor(COLOR_ROOT)
                                typeface = Typeface.DEFAULT_BOLD
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            })
                        }
                        attachSmoothPressAnimation(this, 0.93f)
                        setOnClickListener {
                            if (!trashConfirmExpanded) {
                                triggerHaptic(1.1f)
                                trashConfirmExpanded = true
                                rebuildUniversalTermPill(true)
                            } else {
                                triggerHaptic(1.35f)
                                val targets = selectedSftpPaths.toList()
                                selectedSftpPaths.clear()
                                trashConfirmExpanded = false
                                rebuildUniversalTermPill(true)
                                Thread {
                                    if (srv != null) {
                                        for (p in targets) {
                                            try {
                                                runRemoteSftpViaCpp26(srv, "rm -rf -- ${shellEscapeSingle(p)}")
                                            } catch (_: Throwable) {}
                                        }
                                    } else {
                                        for (p in targets) {
                                            val f = File(p)
                                            var ok = false
                                            try {
                                                if (f.exists()) {
                                                    if (f.isDirectory) f.deleteRecursively() else f.delete()
                                                    ok = !f.exists()
                                                }
                                            } catch (_: Throwable) {}
                                            if (!ok && f.exists()) {
                                                nativeExecLocalRootCmd("rm -rf -- ${shellEscapeSingle(p)}")
                                            }
                                        }
                                    }
                                    safeRunOnUiThread {
                                        activeSftpRefreshCallback?.invoke(true, null)
                                    }
                                }.start()
                            }
                        }
                    }
                    contentRow.addView(trashBtn)

                    contentRow.addView(
                        makeSegmentPill(
                            icon = M3Icon.CLOSE,
                            label = null,
                            leftR = pillInnerR,
                            rightR = pillOuterR,
                            fillCol = uiSurfaceHigh,
                            tintCol = COLOR_TEXT_BRIGHT,
                            marginEndDp = 0,
                            weightVal = 0.85f
                        ) {
                            trashConfirmExpanded = false
                            selectedSftpPaths.clear()
                            rebuildUniversalTermPill(true)
                            activeSftpPopulateRowsCallback?.invoke(null, lastRenderedEntries)
                        }
                    )
                }
                2 -> {
                    contentRow.addView(
                        makeSegmentPill(
                            icon = M3Icon.TERMINAL,
                            label = "${selectedPackageNames.size}",
                            leftR = pillOuterR,
                            rightR = pillInnerR,
                            fillCol = uiAccentContainer,
                            tintCol = uiOnAccentContainer,
                            weightVal = 1.0f,
                            minW = dp(54),
                            captureLabelRef = true
                        ) {
                            exitToTerminalAnimated()
                        }
                    )
                    contentRow.addView(
                        makeSegmentPill(
                            icon = M3Icon.SELECT_ALL,
                            label = tr("Все", "All"),
                            leftR = pillInnerR,
                            rightR = pillInnerR,
                            fillCol = uiSurfaceHigh,
                            tintCol = COLOR_TEXT_BRIGHT,
                            weightVal = 1.15f
                        ) {
                            trashConfirmExpanded = false
                            if (selectedPackageNames.size >= lastUserPackageNames.size && lastUserPackageNames.isNotEmpty()) {
                                selectedPackageNames.clear()
                                rebuildUniversalTermPill(true)
                            } else {
                                selectedPackageNames.addAll(lastUserPackageNames)
                                rebuildUniversalTermPill(false)
                            }
                            activePackagesPopulateCallback?.invoke()
                        }
                    )
                    val pkgTrashBtn = LinearLayout(this@showWorkspaceHubDialog).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                        background = makeConnectedSegmentDrawable(
                            COLOR_ROOT_CONTAINER,
                            if (trashConfirmExpanded) pillOuterR else pillInnerR,
                            if (trashConfirmExpanded) pillOuterR else pillInnerR
                        )
                        setPadding(dp(12), 0, dp(12), 0)
                        layoutParams = LinearLayout.LayoutParams(
                            0,
                            pillInnerH,
                            if (trashConfirmExpanded) 2.1f else 1.25f
                        ).apply {
                            marginEnd = dp(2)
                        }
                        addView(
                            MaterialIconView(this@showWorkspaceHubDialog, M3Icon.TRASH, COLOR_ROOT, 17.5f, 2.0f).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                                    marginEnd = dp(5)
                                }
                            }
                        )
                        addView(TextView(this@showWorkspaceHubDialog).apply {
                            text = if (trashConfirmExpanded) tr("Уверены?", "Sure?") else tr("Удалить", "Remove")
                            setSingleLine(true)
                            setTextColor(COLOR_ROOT)
                            typeface = Typeface.DEFAULT_BOLD
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        })
                        attachSmoothPressAnimation(this, 0.93f)
                        setOnClickListener {
                            if (!trashConfirmExpanded) {
                                triggerHaptic(1.1f)
                                trashConfirmExpanded = true
                                rebuildUniversalTermPill(true)
                            } else {
                                triggerHaptic(1.35f)
                                val safePkgs = selectedPackageNames
                                    .filter { it.matches(Regex("^[a-zA-Z0-9][a-zA-Z0-9+._-]*$")) }
                                    .joinToString(" ") { shellEscapeSingle(it) }
                                selectedPackageNames.clear()
                                trashConfirmExpanded = false
                                dlg.dismiss()
                                if (safePkgs.isNotEmpty()) {
                                    nativeSendText("apt remove -y -- $safePkgs\n", false)
                                }
                            }
                        }
                    }
                    contentRow.addView(pkgTrashBtn)

                    contentRow.addView(
                        makeSegmentPill(
                            icon = M3Icon.CLOSE,
                            label = null,
                            leftR = pillInnerR,
                            rightR = pillOuterR,
                            fillCol = uiSurfaceHigh,
                            tintCol = COLOR_TEXT_BRIGHT,
                            marginEndDp = 0,
                            weightVal = 0.85f
                        ) {
                            trashConfirmExpanded = false
                            selectedPackageNames.clear()
                            rebuildUniversalTermPill(true)
                            activePackagesPopulateCallback?.invoke()
                        }
                    )
                }
                3 -> {
                    // Left terminal icon chip positioned at exact same x=12dp & size=19dp as compact mode!
                    val termDrawerChip = LinearLayout(this@showWorkspaceHubDialog).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        minimumWidth = dp(42)
                        background = makeConnectedSegmentDrawable(uiAccentContainer, pillOuterR, pillInnerR)
                        setPadding(dp(12), 0, dp(11), 0)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            pillInnerH
                        ).apply {
                            marginEnd = dp(3)
                        }
                        addView(
                            MaterialIconView(this@showWorkspaceHubDialog, M3Icon.TERMINAL, uiOnAccentContainer, 18f, 2.0f).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(19), dp(19))
                            }
                        )
                        attachSmoothPressAnimation(this, 0.93f)
                        setOnClickListener {
                            triggerHaptic(0.8f)
                            exitToTerminalAnimated()
                        }
                    }
                    contentRow.addView(termDrawerChip)

                    val curSrc = currentSftpSourceCode()
                    val srcHotbarOuter = FrameLayout(this@showWorkspaceHubDialog).apply {
                        clipChildren = true
                        clipToPadding = true
                        layoutParams = LinearLayout.LayoutParams(0, pillInnerH, 1f).apply {
                            marginEnd = dp(3)
                        }
                    }
                    val srcSlidingPill = View(this@showWorkspaceHubDialog).apply {
                        background = makeLiquidGlassPillDrawable(activePillColor, pillOuterR.roundToInt())
                        layoutParams = FrameLayout.LayoutParams(0, pillInnerH)
                    }
                    srcHotbarOuter.addView(srcSlidingPill)

                    val srcHotbarRow = LinearLayout(this@showWorkspaceHubDialog).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            pillInnerH
                        )
                    }
                    srcHotbarOuter.addView(srcHotbarRow)

                    val sources = listOf(
                        Triple(0, M3Icon.FOLDER, "Termux"),
                        Triple(1, M3Icon.STORAGE, "SD"),
                        Triple(2, M3Icon.ROOT_HASH, "Root"),
                        Triple(3, M3Icon.SERVER, "SSH")
                    )
                    val srcTabViews = ArrayList<LinearLayout>(4)
                    val srcIcons = ArrayList<MaterialIconView>(4)
                    val srcLabels = ArrayList<TextView>(4)
                    val srcSelProgs = FloatArray(4) { idx -> if (idx == curSrc) 1f else 0f }
                    var srcSwitchAnim: ValueAnimator? = null

                    fun updateSrcHotbarGeometry() {
                        for (idx in 0 until 4) {
                            val sf = safeClamp(srcSelProgs[idx], 0f, 1f)
                            val ic = srcIcons[idx]
                            val icLp = ic.layoutParams as LinearLayout.LayoutParams
                            val icW = (dpF(15f) * sf).roundToInt()
                            val icM = (dpF(4f) * sf).roundToInt()
                            ic.visibility = View.VISIBLE
                            ic.alpha = sf
                            ic.scaleX = 0.65f + 0.35f * sf
                            ic.scaleY = 0.65f + 0.35f * sf
                            if (icLp.width != icW || icLp.marginEnd != icM) {
                                icLp.width = icW
                                icLp.marginEnd = icM
                                ic.layoutParams = icLp
                            }
                            val box = srcTabViews[idx]
                            val lp = box.layoutParams as LinearLayout.LayoutParams
                            val targetW = 0.86f + 0.50f * sf
                            if (abs(lp.weight - targetW) > 0.004f) {
                                lp.weight = targetW
                                box.layoutParams = lp
                            }
                            srcLabels[idx].setTextColor(blendColor(COLOR_TEXT_DIM, COLOR_TEXT_BRIGHT, sf))
                        }
                        (srcSlidingPill.tag as? LiquidPillTrackerState)?.let { st ->
                            syncLiquidPillGeometryNow(srcSlidingPill, srcHotbarOuter, st)
                        }
                    }

                    fun selectSourceAnimated(sCode: Int, targetBox: LinearLayout, onSwitched: () -> Unit) {
                        srcSwitchAnim?.cancel()
                        val startProgs = FloatArray(4) { srcSelProgs[it] }
                        srcSwitchAnim = animEngine.drive("srcSwitch", 230L, 0, onStep = { t ->
                            val p = safeClamp(t, 0f, 1f)
                            for (i in 0 until 4) {
                                val goal = if (i == sCode) 1f else 0f
                                srcSelProgs[i] = startProgs[i] + (goal - startProgs[i]) * p
                            }
                            updateSrcHotbarGeometry()
                        })
                        animateLiquidSegmentedPill(srcSlidingPill, srcHotbarOuter, targetBox, animate = true)
                        srcHotbarRow.postDelayed({
                            onSwitched()
                        }, 175L)
                    }

                    for ((sCode, sIcon, sLbl) in sources) {
                        val isSel = (curSrc == sCode)
                        val ic = MaterialIconView(this@showWorkspaceHubDialog, sIcon, uiOnAccentContainer, 15f, 2.0f).apply {
                            layoutParams = LinearLayout.LayoutParams(if (isSel) dp(15) else 0, dp(15)).apply {
                                marginEnd = if (isSel) dp(4) else 0
                            }
                            alpha = if (isSel) 1f else 0f
                        }
                        val tv = TextView(this@showWorkspaceHubDialog).apply {
                            text = sLbl
                            setSingleLine(true)
                            setTextColor(if (isSel) COLOR_TEXT_BRIGHT else COLOR_TEXT_DIM)
                            typeface = Typeface.DEFAULT_BOLD
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f)
                        }
                        val box = LinearLayout(this@showWorkspaceHubDialog).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER
                            setPadding(dp(4), 0, dp(4), 0)
                            layoutParams = LinearLayout.LayoutParams(
                                0,
                                pillInnerH,
                                if (isSel) 1.36f else 0.86f
                            )
                            addView(ic)
                            addView(tv)
                            attachSmoothPressAnimation(this, 0.94f)
                            setOnClickListener {
                                triggerHaptic(0.85f)
                                when (sCode) {
                                    0 -> {
                                        selectSourceAnimated(0, this) {
                                            activeSftpServer = null
                                            localCurrentDir = appRootDir
                                            prefs.edit().putString(KEY_SFTP_LAST_SAVED_PATH, localCurrentDir.absolutePath).apply()
                                            termDrawerExpanded = false
                                            rebuildUniversalTermPill(true)
                                            activeSftpBreadcrumbsCallback?.invoke(true)
                                            activeSftpRefreshCallback?.invoke(false, null)
                                        }
                                    }
                                    1 -> {
                                        val switchToSd = {
                                            selectSourceAnimated(1, this) {
                                                activeSftpServer = null
                                                localCurrentDir = sdDirGlobal
                                                prefs.edit().putString(KEY_SFTP_LAST_SAVED_PATH, localCurrentDir.absolutePath).apply()
                                                termDrawerExpanded = false
                                                rebuildUniversalTermPill(true)
                                                activeSftpBreadcrumbsCallback?.invoke(true)
                                                activeSftpRefreshCallback?.invoke(false, null)
                                            }
                                        }
                                        if (!hasAllFilesAccessPermission() && !hasStandardStoragePermission()) {
                                            showStoragePermissionsModal { switchToSd() }
                                        } else {
                                            switchToSd()
                                        }
                                    }
                                    2 -> {
                                        selectSourceAnimated(2, this) {
                                            activeSftpServer = null
                                            localCurrentDir = fsRootDir
                                            prefs.edit().putString(KEY_SFTP_LAST_SAVED_PATH, localCurrentDir.absolutePath).apply()
                                            termDrawerExpanded = false
                                            rebuildUniversalTermPill(true)
                                            activeSftpBreadcrumbsCallback?.invoke(true)
                                            activeSftpRefreshCallback?.invoke(false, null)
                                        }
                                    }
                                    3 -> {
                                        val saved = loadSshServers()
                                        if (saved.isEmpty()) {
                                            Toast.makeText(this@showWorkspaceHubDialog, tr("Сначала добавьте SSH-сервер во вкладке SSH", "Add an SSH server in the SSH tab first"), Toast.LENGTH_SHORT).show()
                                        } else if (saved.size == 1 && activeSftpServer == null) {
                                            val srv = saved[0]
                                            selectSourceAnimated(3, this) {
                                                activeSftpServer = srv
                                                remoteCurrentPath = if (srv.username == "root") "/root" else "/home/${srv.username}"
                                                termDrawerExpanded = false
                                                rebuildUniversalTermPill(true)
                                                activeSftpBreadcrumbsCallback?.invoke(true)
                                                activeSftpRefreshCallback?.invoke(false, null)
                                            }
                                        } else {
                                            val curIdx = saved.indexOfFirst { it.id == activeSftpServer?.id }.coerceAtLeast(0)
                                            showBakaSuChooseDialog(
                                                title = tr("Выберите SSH-сервер", "Select SSH Server"),
                                                items = saved.map { it.label },
                                                descriptions = saved.map { "${it.username}@${it.host}:${it.port}" },
                                                selectedIndex = curIdx
                                            ) { chosen ->
                                                val srv = saved[chosen]
                                                selectSourceAnimated(3, this) {
                                                    activeSftpServer = srv
                                                    remoteCurrentPath = if (srv.username == "root") "/root" else "/home/${srv.username}"
                                                    termDrawerExpanded = false
                                                    rebuildUniversalTermPill(true)
                                                    activeSftpBreadcrumbsCallback?.invoke(true)
                                                    activeSftpRefreshCallback?.invoke(false, null)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        srcTabViews.add(box)
                        srcIcons.add(ic)
                        srcLabels.add(tv)
                        srcHotbarRow.addView(box)
                    }
                    contentRow.addView(srcHotbarOuter)

                    val closeChip = makeSegmentPill(
                        icon = M3Icon.CLOSE,
                        label = null,
                        leftR = pillInnerR,
                        rightR = pillOuterR,
                        fillCol = uiSurfaceHigh,
                        tintCol = COLOR_TEXT_BRIGHT,
                        marginEndDp = 0,
                        weightVal = 0f,
                        minW = dp(34)
                    ) {
                        termDrawerExpanded = false
                        rebuildUniversalTermPill(true)
                    }
                    contentRow.addView(closeChip)

                    val curTargetBox = srcTabViews.getOrNull(curSrc)
                    if (curTargetBox != null) {
                        animateLiquidSegmentedPill(srcSlidingPill, srcHotbarOuter, curTargetBox, animate = false)
                    }
                    srcHotbarRow.post {
                        val cb = srcTabViews.getOrNull(curSrc)
                        if (cb != null) {
                            animateLiquidSegmentedPill(srcSlidingPill, srcHotbarOuter, cb, animate = false)
                        }
                    }
                }
                else -> {
                    // Mode 0: Default Compact State
                    val showSourceAccessory = (activeTab == 1)
                    val wantAccessory = hasPasteClipboard || showSourceAccessory
                    val mainLeftR = pillOuterR
                    val mainRightR = if (wantAccessory) pillInnerR else pillOuterR
                    val termBackChipBg = makeConnectedSegmentDrawable(uiAccentContainer, mainLeftR, mainRightR)

                    val termBackIcon = MaterialIconView(this@showWorkspaceHubDialog, M3Icon.TERMINAL, uiOnAccentContainer, 18f, 2.0f).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply {
                            marginEnd = dp(5)
                        }
                    }
                    val termBackLabel = TextView(this@showWorkspaceHubDialog).apply {
                        text = tr("Терминал", "Terminal")
                        setSingleLine(true)
                        setTextColor(uiOnAccentContainer)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    }
                    var swipeStartX = 0f
                    var swipeTriggered = false
                    val termBackChip = LinearLayout(this@showWorkspaceHubDialog).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                        background = termBackChipBg
                        setPadding(dp(12), 0, dp(13), 0)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            pillInnerH
                        ).apply {
                            if (wantAccessory) marginEnd = dp(2)
                        }
                        addView(termBackIcon)
                        addView(termBackLabel)
                        attachSmoothPressAnimation(this, 0.94f)
                        if (activeTab == 1) {
                            setOnTouchListener { _, ev ->
                                when (ev.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> {
                                        swipeStartX = ev.rawX
                                        swipeTriggered = false
                                        false
                                    }
                                    MotionEvent.ACTION_MOVE -> {
                                        if (!swipeTriggered && (ev.rawX - swipeStartX) > dpF(26f)) {
                                            swipeTriggered = true
                                            triggerHaptic(1.0f)
                                            termDrawerExpanded = true
                                            rebuildUniversalTermPill(true)
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    else -> swipeTriggered
                                }
                            }
                            setOnLongClickListener {
                                triggerHaptic(1.15f)
                                termDrawerExpanded = true
                                rebuildUniversalTermPill(true)
                                true
                            }
                        }
                        setOnClickListener {
                            if (!swipeTriggered) {
                                exitToTerminalAnimated()
                            }
                        }
                    }
                    contentRow.addView(termBackChip)

                    if (wantAccessory) {
                        val accessoryPill = createAccessoryPillView()
                        contentRow.addView(accessoryPill)
                    }
                }
            }

            if (fixedInnerW > 0) {
                contentRow.measure(
                    View.MeasureSpec.makeMeasureSpec(fixedInnerW, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(pillInnerH, View.MeasureSpec.EXACTLY)
                )
                contentRow.layout(0, 0, fixedInnerW, pillInnerH)
            }
            return contentRow
        }

        val prevMode = currentTermPillMode
        currentTermPillMode = targetMode
        lastTermPillTrashConfirm = trashConfirmExpanded
        lastTermPillHasClip = hasPasteClipboard
        lastTermPillSrvNull = srvNull
        lastTermPillSrcCode = srcCodeNow
        termPillCountTv = null

        termExpandAnim?.cancel()
        termAccessoryAnim?.cancel()

        val startTermW = termOuterFrame.width
        val totalNavW = (topNavRow.width - topNavRow.paddingLeft - topNavRow.paddingRight)
            .takeIf { it > 0 } ?: (resources.displayMetrics.widthPixels - dp(28))
        val expandedInnerW = (totalNavW - termOuterFrame.paddingLeft - termOuterFrame.paddingRight).coerceAtLeast(dp(200))

        if (animateMorph && prevMode > 0 && targetMode == 0 && termOuterFrame.childCount > 0 && startTermW > dp(140)) {
            // Liquid Expressive Collapse: lock oldRow at its full expandedInnerW so its tabs never squish while closing!
            while (termOuterFrame.childCount > 1) {
                termOuterFrame.removeViewAt(0)
            }
            val oldRow = termOuterFrame.getChildAt(0) as? LinearLayout
            if (oldRow != null) {
                val lockedW = oldRow.width.takeIf { it > dp(160) } ?: expandedInnerW
                oldRow.layoutParams = FrameLayout.LayoutParams(
                    lockedW,
                    pillInnerH,
                    Gravity.START or Gravity.CENTER_VERTICAL
                )
            }

            val newRow = buildContentRow(0)
            newRow.measure(
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(pillInnerH, View.MeasureSpec.EXACTLY)
            )
            val compactInnerW = newRow.measuredWidth.coerceAtLeast(dp(100))
            newRow.layoutParams = FrameLayout.LayoutParams(
                compactInnerW,
                pillInnerH,
                Gravity.START or Gravity.CENTER_VERTICAL
            )
            val exactCompactW = compactInnerW + termOuterFrame.paddingLeft + termOuterFrame.paddingRight
            newRow.alpha = 1f
            if (newRow.childCount > 0) {
                newRow.getChildAt(0).alpha = 0f
            }
            if (newRow.childCount > 1) {
                val accCh = newRow.getChildAt(1)
                accCh.alpha = 0f
                accCh.translationX = -dpF(14f)
                accCh.scaleX = 0.82f
                accCh.scaleY = 0.82f
            }
            termOuterFrame.addView(newRow)

            hubTabsOuter.visibility = View.VISIBLE
            hubTabsOuter.alpha = 0f
            hubTabsOuter.translationX = dpF(20f)
            hubTabsOuter.scaleX = 0.90f
            hubTabsOuter.scaleY = 0.92f

            termExpandAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 370L
                interpolator = PathInterpolator(0.30f, 0.0f, 0.12f, 1.0f)
                addUpdateListener { va ->
                    val p = safeClamp(va.animatedValue as Float, 0f, 1f)
                    val curW = (startTermW + (exactCompactW - startTermW) * p).roundToInt()
                    val lp = termOuterFrame.layoutParams as LinearLayout.LayoutParams
                    lp.width = curW
                    lp.weight = 0f
                    lp.marginEnd = (dpF(8f) * p).roundToInt()
                    termOuterFrame.layoutParams = lp
                    // Subtle liquid vertical tension & rebound
                    val liqScaleY = 1f - 0.032f * kotlin.math.sin(Math.PI.toFloat() * p)
                    termOuterFrame.scaleY = liqScaleY

                    if (oldRow != null) {
                        if (oldRow.childCount > 0) {
                            oldRow.getChildAt(0).alpha = (1f - p * p).coerceIn(0f, 1f)
                        }
                        for (cIdx in 1 until oldRow.childCount) {
                            val ch = oldRow.getChildAt(cIdx)
                            val fadeOut = safeClamp(1f - p * 1.35f, 0f, 1f)
                            ch.alpha = fadeOut
                            ch.translationX = -dpF(26f) * p
                            ch.scaleX = 1f - 0.12f * p
                            ch.scaleY = 1f - 0.12f * p
                        }
                    }

                    if (newRow.childCount > 0) {
                        val chip0 = newRow.getChildAt(0)
                        val pChip0 = safeClamp(p * 1.25f, 0f, 1f)
                        chip0.alpha = pChip0
                    }
                    if (newRow.childCount > 1) {
                        val accCh = newRow.getChildAt(1)
                        val pAcc = safeClamp((p - 0.10f) / 0.90f, 0f, 1f)
                        accCh.alpha = pAcc
                        accCh.translationX = -dpF(14f) * (1f - pAcc)
                        accCh.scaleX = 0.82f + 0.18f * pAcc
                        accCh.scaleY = 0.82f + 0.18f * pAcc
                    }

                    val pTab = safeClamp((p - 0.08f) / 0.92f, 0f, 1f)
                    hubTabsOuter.alpha = pTab
                    hubTabsOuter.translationX = dpF(20f) * (1f - pTab)
                    hubTabsOuter.scaleX = 0.90f + 0.10f * pTab
                    hubTabsOuter.scaleY = 0.92f + 0.08f * pTab
                    (hubSlidingPill.tag as? LiquidPillTrackerState)?.let { st ->
                        syncLiquidPillGeometryNow(hubSlidingPill, hubTabsOuter, st)
                    }
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    private var isCancelled = false
                    override fun onAnimationCancel(animation: android.animation.Animator) {
                        isCancelled = true
                    }
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (isCancelled) return
                        while (termOuterFrame.childCount > 1) {
                            termOuterFrame.removeViewAt(0)
                        }
                        termOuterFrame.scaleY = 1f
                        newRow.alpha = 1f
                        for (cIdx in 0 until newRow.childCount) {
                            val ch = newRow.getChildAt(cIdx)
                            ch.alpha = 1f
                            ch.translationX = 0f
                            ch.scaleX = 1f
                            ch.scaleY = 1f
                        }
                        newRow.layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            pillInnerH,
                            Gravity.START or Gravity.CENTER_VERTICAL
                        )
                        val finalLp = termOuterFrame.layoutParams as LinearLayout.LayoutParams
                        finalLp.width = ViewGroup.LayoutParams.WRAP_CONTENT
                        finalLp.weight = 0f
                        finalLp.marginEnd = dp(8)
                        termOuterFrame.layoutParams = finalLp
                        hubTabsOuter.alpha = 1f
                        hubTabsOuter.translationX = 0f
                        hubTabsOuter.scaleX = 1f
                        hubTabsOuter.scaleY = 1f
                        (hubSlidingPill.tag as? LiquidPillTrackerState)?.let { st ->
                            syncLiquidPillGeometryNow(hubSlidingPill, hubTabsOuter, st)
                        }
                    }
                })
                start()
            }
        } else if (animateMorph && prevMode == 0 && targetMode > 0 && termOuterFrame.childCount > 0) {
            // Liquid Expressive Expand: lock oldRow at its compact width and pre-layout newRow at expandedInnerW!
            while (termOuterFrame.childCount > 1) {
                termOuterFrame.removeViewAt(0)
            }
            val oldRow = termOuterFrame.getChildAt(0) as? LinearLayout
            if (oldRow != null && oldRow.width > 0) {
                oldRow.layoutParams = FrameLayout.LayoutParams(
                    oldRow.width,
                    pillInnerH,
                    Gravity.START or Gravity.CENTER_VERTICAL
                )
            }
            val newRow = buildContentRow(targetMode, expandedInnerW)
            for (cIdx in 0 until newRow.childCount) {
                val ch = newRow.getChildAt(cIdx)
                ch.alpha = if (cIdx == 0) 0.35f else 0f
                if (cIdx > 0) {
                    ch.translationX = -dpF(22f)
                    ch.scaleX = 0.86f
                    ch.scaleY = 0.86f
                }
            }
            termOuterFrame.addView(newRow)

            termExpandAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 390L
                interpolator = PathInterpolator(0.30f, 0.0f, 0.12f, 1.0f)
                addUpdateListener { va ->
                    val p = safeClamp(va.animatedValue as Float, 0f, 1f)
                    val curW = (startTermW + (totalNavW - startTermW) * p).roundToInt()
                    val lp = termOuterFrame.layoutParams as LinearLayout.LayoutParams
                    lp.width = curW
                    lp.weight = 0f
                    lp.marginEnd = (dpF(8f) * (1f - p)).roundToInt()
                    termOuterFrame.layoutParams = lp
                    // Subtle liquid vertical squeeze & rebound
                    val liqScaleY = 1f - 0.032f * kotlin.math.sin(Math.PI.toFloat() * p)
                    termOuterFrame.scaleY = liqScaleY

                    if (oldRow != null) {
                        if (oldRow.childCount > 0) {
                            oldRow.getChildAt(0).alpha = (1f - p * 1.45f).coerceIn(0f, 1f)
                        }
                        if (oldRow.childCount > 1) {
                            val accOld = oldRow.getChildAt(1)
                            accOld.alpha = (1f - p * 1.65f).coerceIn(0f, 1f)
                            accOld.translationX = dpF(24f) * p
                            accOld.scaleX = 1f - 0.15f * p
                            accOld.scaleY = 1f - 0.15f * p
                        }
                    }
                    if (newRow.childCount > 0) {
                        newRow.getChildAt(0).alpha = safeClamp(0.35f + p * 1.25f, 0f, 1f)
                    }
                    for (cIdx in 1 until newRow.childCount) {
                        val ch = newRow.getChildAt(cIdx)
                        val stagger = (cIdx - 1) * 0.06f
                        val pNew = safeClamp((p - 0.06f - stagger) / (0.90f - stagger).coerceAtLeast(0.4f), 0f, 1f)
                        ch.alpha = pNew
                        ch.translationX = -dpF(22f) * (1f - pNew)
                        ch.scaleX = 0.86f + 0.14f * pNew
                        ch.scaleY = 0.86f + 0.14f * pNew
                    }

                    hubTabsOuter.alpha = (1f - p * 1.35f).coerceIn(0f, 1f)
                    hubTabsOuter.translationX = dpF(20f) * p
                    hubTabsOuter.scaleX = 1f - 0.10f * p
                    hubTabsOuter.scaleY = 1f - 0.08f * p
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    private var isCancelled = false
                    override fun onAnimationCancel(animation: android.animation.Animator) {
                        isCancelled = true
                    }
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (isCancelled) return
                        while (termOuterFrame.childCount > 1) {
                            termOuterFrame.removeViewAt(0)
                        }
                        termOuterFrame.scaleY = 1f
                        for (cIdx in 0 until newRow.childCount) {
                            val ch = newRow.getChildAt(cIdx)
                            ch.alpha = 1f
                            ch.translationX = 0f
                            ch.scaleX = 1f
                            ch.scaleY = 1f
                        }
                        newRow.layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            pillInnerH,
                            Gravity.START or Gravity.CENTER_VERTICAL
                        )
                        val finalLp = termOuterFrame.layoutParams as LinearLayout.LayoutParams
                        finalLp.width = 0
                        finalLp.weight = 1f
                        finalLp.marginEnd = 0
                        termOuterFrame.layoutParams = finalLp
                        hubTabsOuter.visibility = View.GONE
                        hubTabsOuter.alpha = 1f
                        hubTabsOuter.translationX = 0f
                        hubTabsOuter.scaleX = 1f
                        hubTabsOuter.scaleY = 1f
                    }
                })
                start()
            }
        } else if (animateMorph && prevMode == 0 && targetMode == 0 && termOuterFrame.childCount > 0) {
            while (termOuterFrame.childCount > 1) {
                termOuterFrame.removeViewAt(0)
            }
            val oldRow = termOuterFrame.getChildAt(0)
            val newRow = buildContentRow(0)
            newRow.measure(
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(pillInnerH, View.MeasureSpec.EXACTLY)
            )
            val endW = newRow.measuredWidth + termOuterFrame.paddingLeft + termOuterFrame.paddingRight
            newRow.alpha = 0f
            termOuterFrame.addView(newRow)

            termExpandAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 190L
                interpolator = PathInterpolator(0.18f, 1.0f, 0.24f, 1.0f)
                addUpdateListener { va ->
                    val p = safeClamp(va.animatedValue as Float, 0f, 1f)
                    if (startTermW > 0 && abs(endW - startTermW) > 2) {
                        val lp = termOuterFrame.layoutParams as LinearLayout.LayoutParams
                        lp.width = (startTermW + (endW - startTermW) * p).roundToInt()
                        lp.weight = 0f
                        lp.marginEnd = dp(8)
                        termOuterFrame.layoutParams = lp
                    }
                    oldRow.alpha = 1f - p
                    newRow.alpha = p
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    private var isCancelled = false
                    override fun onAnimationCancel(animation: android.animation.Animator) {
                        isCancelled = true
                    }
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (isCancelled) return
                        while (termOuterFrame.childCount > 1) {
                            termOuterFrame.removeViewAt(0)
                        }
                        newRow.alpha = 1f
                        val finalLp = termOuterFrame.layoutParams as LinearLayout.LayoutParams
                        finalLp.width = ViewGroup.LayoutParams.WRAP_CONTENT
                        finalLp.weight = 0f
                        finalLp.marginEnd = dp(8)
                        termOuterFrame.layoutParams = finalLp
                    }
                })
                start()
            }
        } else {
            termOuterFrame.removeAllViews()
            val newRow = buildContentRow(targetMode, if (targetMode != 0) expandedInnerW else -1)
            if (targetMode != 0) {
                newRow.layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    pillInnerH,
                    Gravity.START or Gravity.CENTER_VERTICAL
                )
            }
            termOuterFrame.addView(newRow)
            val lp = termOuterFrame.layoutParams as LinearLayout.LayoutParams
            if (targetMode != 0) {
                lp.width = 0
                lp.weight = 1f
                lp.marginEnd = 0
                hubTabsOuter.visibility = View.GONE
            } else {
                lp.width = ViewGroup.LayoutParams.WRAP_CONTENT
                lp.weight = 0f
                lp.marginEnd = dp(8)
                hubTabsOuter.visibility = View.VISIBLE
                hubTabsOuter.alpha = 1f
                hubTabsOuter.scaleX = 1f
                hubTabsOuter.scaleY = 1f
                hubTabsRow.post {
                    val activeView = hubTabContainers.getOrNull(activeTab)
                    if (activeView != null) {
                        (hubSlidingPill.tag as? LiquidPillTrackerState)?.let { st ->
                            syncLiquidPillGeometryNow(hubSlidingPill, hubTabsOuter, st)
                        }
                    }
                }
            }
            termOuterFrame.layoutParams = lp
        }
    }

    rebuildUniversalTermPill(false)

    // Initial shared-element morph from top-left Sessions pill into "Терминал" capsule
    termOuterFrame.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
        override fun onPreDraw(): Boolean {
            if (termOuterFrame.viewTreeObserver.isAlive) {
                termOuterFrame.viewTreeObserver.removeOnPreDrawListener(this)
            }
            val finalOuterW = termOuterFrame.width.takeIf { it > 0 } ?: dp(124)
            val fromW = startSessionsPillWidth.toFloat()
            val toW = finalOuterW.toFloat()
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 280L
                interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                addUpdateListener { va ->
                    val t = safeClamp(va.animatedValue as Float, 0f, 1f)
                    if (!termDrawerExpanded && selectedSftpPaths.isEmpty() && selectedPackageNames.isEmpty()) {
                        val lp = termOuterFrame.layoutParams as LinearLayout.LayoutParams
                        lp.width = (fromW + (toW - fromW) * t).roundToInt().coerceAtLeast(dp(56))
                        termOuterFrame.layoutParams = lp
                    }
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (!termDrawerExpanded && selectedSftpPaths.isEmpty() && selectedPackageNames.isEmpty()) {
                            val lp = termOuterFrame.layoutParams as LinearLayout.LayoutParams
                            lp.width = ViewGroup.LayoutParams.WRAP_CONTENT
                            termOuterFrame.layoutParams = lp
                        }
                    }
                })
                start()
            }
            return true
        }
    })

    topNavRow.addView(termOuterFrame)
    topNavRow.addView(hubTabsOuter)
    mainCol.addView(topNavRow)

    val contentFrame = object : FrameLayout(this) {
        private var downX = 0f
        private var downY = 0f
        private var downTimeMs = 0L
        private var isSwipingTab = false
        private val touchSlopPx = ViewConfiguration.get(context).scaledTouchSlop

        private fun canChildScrollHoriz(v: View, dx: Int, x: Int, y: Int): Boolean {
            if (v is ViewGroup) {
                val scrollX = v.scrollX
                val scrollY = v.scrollY
                for (i in v.childCount - 1 downTo 0) {
                    val child = v.getChildAt(i)
                    if (child.visibility == View.VISIBLE &&
                        x + scrollX >= child.left && x + scrollX < child.right &&
                        y + scrollY >= child.top && y + scrollY < child.bottom
                    ) {
                        if (canChildScrollHoriz(child, dx, x + scrollX - child.left, y + scrollY - child.top)) {
                            return true
                        }
                    }
                }
            }
            return v !== this && v.canScrollHorizontally(dx)
        }

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    downY = ev.y
                    downTimeMs = SystemClock.uptimeMillis()
                    isSwipingTab = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.x - downX
                    val dy = ev.y - downY
                    val edgeGuard = dpF(26f)
                    val inEdge = (downX < edgeGuard || downX > width - edgeGuard)
                    if (!isSwipingTab && !inEdge &&
                        abs(dx) > touchSlopPx * 1.4f &&
                        abs(dx) > abs(dy) * 1.45f &&
                        !canChildScrollHoriz(this, (-dx).toInt(), ev.x.toInt(), ev.y.toInt())
                    ) {
                        if ((dx > 0f && activeTab > 0) || (dx < 0f && activeTab < 2)) {
                            isSwipingTab = true
                            parent?.requestDisallowInterceptTouchEvent(true)
                            return true
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isSwipingTab = false
                }
            }
            return super.onInterceptTouchEvent(ev)
        }

        override fun onTouchEvent(ev: MotionEvent): Boolean {
            if (!isSwipingTab) return super.onTouchEvent(ev)
            val activeChild = if (childCount > 0) getChildAt(0) else null
            when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.x - downX
                    val clampedDx = when {
                        activeTab == 0 && dx > 0f -> dx * 0.22f
                        activeTab == 2 && dx < 0f -> dx * 0.22f
                        else -> dx * 0.55f
                    }
                    activeChild?.let { ch ->
                        ch.translationX = clampedDx
                        val frac = (abs(dx) / max(1f, width.toFloat())).coerceIn(0f, 1f)
                        ch.alpha = 1f - 0.22f * frac
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dx = ev.x - downX
                    val dt = max(1L, SystemClock.uptimeMillis() - downTimeMs)
                    val velPxPerSec = abs(dx) * 1000f / dt.toFloat()
                    val triggered = (ev.actionMasked == MotionEvent.ACTION_UP) &&
                        (abs(dx) > dpF(56f) || (abs(dx) > dpF(24f) && velPxPerSec > 420f))
                    isSwipingTab = false
                    if (triggered && dx < 0f && activeTab < 2) {
                        previousTab = activeTab
                        activeTab += 1
                        termDrawerExpanded = false
                        trashConfirmExpanded = false
                        triggerHaptic(0.8f)
                        renderActiveTab()
                    } else if (triggered && dx > 0f && activeTab > 0) {
                        previousTab = activeTab
                        activeTab -= 1
                        termDrawerExpanded = false
                        trashConfirmExpanded = false
                        triggerHaptic(0.8f)
                        renderActiveTab()
                    } else {
                        activeChild?.animate()
                            ?.translationX(0f)
                            ?.alpha(1f)
                            ?.setDuration(180L)
                            ?.setInterpolator(aosp17SpatialInterpolator)
                            ?.start()
                    }
                    return true
                }
            }
            return super.onTouchEvent(ev)
        }
    }.apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        )
    }
    mainCol.addView(contentFrame)

    // Official Android 14–17 Material 3 Predictive Back on Workspace Hub & Sub-Pages
    val hubPredictiveBack = object : OnBackAnimationCallback {
        override fun onBackStarted(backEvent: BackEvent) {
            root.animate().cancel()
            mainCol.animate().cancel()
            subPageLayer.animate().cancel()
        }

        override fun onBackProgressed(backEvent: BackEvent) {
            if (inHubSubPage) {
                applyPredictiveBackPreview(subPageLayer, mainCol, backEvent)
            } else {
                applyPredictiveBackPreview(root, null, backEvent)
            }
        }

        override fun onBackCancelled() {
            if (inHubSubPage) {
                cancelPredictiveBackPreview(subPageLayer, mainCol)
            } else {
                cancelPredictiveBackPreview(root, null)
            }
        }

        override fun onBackInvoked() {
            triggerHaptic(0.75f)
            if (inHubSubPage) {
                inHubSubPage = false
                ensureCenteredPivot(mainCol)
                ensureCenteredPivot(subPageLayer)
                mainCol.visibility = View.VISIBLE
                animEngine.morph(mainCol, alpha = 1f, tx = 0f, ty = 0f, sx = 1f, sy = 1f, durationMs = 210L, interp = predictiveCommitInterpolator)
                animEngine.morph(subPageLayer, alpha = 0f, sx = 0.88f, sy = 0.88f, durationMs = 200L, interp = predictiveCommitInterpolator) {
                    subPageLayer.visibility = View.GONE
                    subPageLayer.removeAllViews()
                    subPageLayer.translationX = 0f
                    subPageLayer.translationY = 0f
                    subPageLayer.scaleX = 1f
                    subPageLayer.scaleY = 1f
                    subPageLayer.alpha = 1f
                    applyRoundedCornersProgress(subPageLayer, 0f)
                }
            } else if (activeTab == 1 && selectedSftpPaths.isNotEmpty()) {
                trashConfirmExpanded = false
                selectedSftpPaths.clear()
                cancelPredictiveBackPreview(root, null)
                rebuildUniversalTermPill(true)
                activeSftpPopulateRowsCallback?.invoke(null, lastRenderedEntries)
            } else if (activeTab == 2 && selectedPackageNames.isNotEmpty()) {
                trashConfirmExpanded = false
                selectedPackageNames.clear()
                cancelPredictiveBackPreview(root, null)
                rebuildUniversalTermPill(true)
                activePackagesPopulateCallback?.invoke()
            } else if (termDrawerExpanded) {
                termDrawerExpanded = false
                cancelPredictiveBackPreview(root, null)
                rebuildUniversalTermPill(true)
            } else if (activeTab == 1 && sftpSearchActive) {
                cancelPredictiveBackPreview(root, null)
                activeCloseSftpSearchCallback?.invoke()
            } else {
                ensureCenteredPivot(root)
                animEngine.morph(root, alpha = 0f, sx = 0.88f, sy = 0.88f, durationMs = 180L, interp = predictiveCommitInterpolator) {
                    root.visibility = View.INVISIBLE
                    dlg.dismiss()
                }
            }
        }
    }
    dlg.onBackInvokedDispatcher.registerOnBackInvokedCallback(
        OnBackInvokedDispatcher.PRIORITY_DEFAULT,
        hubPredictiveBack
    )

    fun isImageFileName(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".png") ||
            lower.endsWith(".jpg") ||
            lower.endsWith(".jpeg") ||
            lower.endsWith(".webp") ||
            lower.endsWith(".gif") ||
            lower.endsWith(".bmp") ||
            lower.endsWith(".ico") ||
            lower.endsWith(".svg")
    }

    fun detectSyntaxLanguageBadge(name: String): String {
        val lower = name.lowercase()
        return when {
            lower.endsWith(".sh") || lower.endsWith(".bash") || lower.endsWith(".zsh") || lower == ".bashrc" || lower == ".profile" -> "Shell / Bash"
            lower.endsWith(".py") || lower.endsWith(".pyw") -> "Python"
            lower.endsWith(".cpp") || lower.endsWith(".cc") || lower.endsWith(".cxx") || lower.endsWith(".hpp") || lower.endsWith(".h") || lower.endsWith(".c") -> "C / C++26"
            lower.endsWith(".kt") || lower.endsWith(".kts") -> "Kotlin"
            lower.endsWith(".rs") -> "Rust"
            lower.endsWith(".go") -> "Go"
            lower.endsWith(".java") -> "Java"
            lower.endsWith(".js") || lower.endsWith(".ts") || lower.endsWith(".jsx") || lower.endsWith(".tsx") -> "JS / TS"
            lower.endsWith(".json") -> "JSON"
            lower.endsWith(".yaml") || lower.endsWith(".yml") -> "YAML"
            lower.endsWith(".toml") || lower.endsWith(".ini") || lower.endsWith(".conf") || lower.endsWith(".cfg") -> "Config / INI"
            lower.endsWith(".xml") || lower.endsWith(".html") || lower.endsWith(".htm") || lower.endsWith(".svg") -> "XML / SVG"
            lower.endsWith(".md") || lower.endsWith(".markdown") -> "Markdown"
            else -> "Code"
        }
    }

    // Full-screen Sub-Page: Code Viewer & Editor with Native C++26 Syntax Highlighting
    fun openCodeViewerAndEditorSubPage(
        fileName: String,
        fullPath: String,
        initialContent: String,
        onSaveContent: (String) -> Unit
    ) {
        openHubSubPage { pageCol, closeSubPage ->
            var viewerFontScale = 1.0f
            var syntaxHighlightEnabled = true

            val topBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(8), dp(16), dp(6))
            }
            topBar.addView(
                FrameLayout(this).apply {
                    background = tonalBg(uiSurfaceContainer, dp(20))
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                        marginEnd = dp(12)
                    }
                    addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
                    attachSmoothPressAnimation(this, 0.90f)
                    setOnClickListener {
                        triggerHaptic(0.8f)
                        closeSubPage()
                    }
                }
            )
            val titleCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            titleCol.addView(TextView(this).apply {
                text = fileName
                setSingleLine(true)
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            })
            titleCol.addView(TextView(this).apply {
                text = fullPath
                setSingleLine(true)
                setTextColor(COLOR_TEXT_DIM)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            })
            topBar.addView(titleCol)

            val editorEt = EditText(this).apply {
                setText(initialContent)
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                gravity = Gravity.TOP or Gravity.START
                background = tonalBg(uiSurfaceLow, dp(20))
                setPadding(dp(16), dp(14), dp(16), dp(14))
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            }

            val appliedSyntaxSpans = ArrayList<android.text.style.ForegroundColorSpan>(256)
            var isApplyingSyntaxSpans = false

            fun applyCpp26SyntaxHighlightNow() {
                if (isApplyingSyntaxSpans) return
                val editable = editorEt.text ?: return
                isApplyingSyntaxSpans = true
                try {
                    for (oldSpan in appliedSyntaxSpans) {
                        editable.removeSpan(oldSpan)
                    }
                    appliedSyntaxSpans.clear()
                    if (!syntaxHighlightEnabled || editable.isEmpty()) return

                    val rawText = editable.toString()
                    val triples = nativeTokenizeCodeSyntax(rawText, fileName)
                    val textLen = editable.length
                    var idx = 0
                    while (idx + 2 < triples.size) {
                        val s = triples[idx]
                        val e = triples[idx + 1]
                        val cat = triples[idx + 2]
                        idx += 3
                        if (s >= 0 && e > s && e <= textLen) {
                            val tokenColor = when (cat) {
                                1 -> 0xFFC792EA.toInt() // Keyword: Expressive Violet
                                2 -> 0xFFC3E88D.toInt() // String: Pastel Mint Green
                                3 -> 0xFF697098.toInt() // Comment: Muted Slate
                                4 -> 0xFFF78C6C.toInt() // Number / Bool: Warm Coral
                                5 -> 0xFF82AAFF.toInt() // Function / $VAR / Builtin: Sky Blue
                                6 -> 0xFF89DDFF.toInt() // Preprocessor / @Annot / --flag: Ice Cyan
                                7 -> 0xFFFFCB6B.toInt() // Tag / Config Key / Heading: Golden Amber
                                else -> 0
                            }
                            if (tokenColor != 0) {
                                val span = android.text.style.ForegroundColorSpan(tokenColor)
                                editable.setSpan(span, s, e, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                appliedSyntaxSpans.add(span)
                            }
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    isApplyingSyntaxSpans = false
                }
            }

            val zoomLabel = TextView(this).apply {
                text = "100%"
                setTextColor(uiAccent)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setPadding(dp(6), 0, dp(6), 0)
            }
            topBar.addView(makeExpressiveChip("A-", false) {
                viewerFontScale = (viewerFontScale - 0.1f).coerceIn(0.6f, 2.2f)
                editorEt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f * viewerFontScale)
                zoomLabel.text = "${(viewerFontScale * 100).roundToInt()}%"
            })
            topBar.addView(zoomLabel)
            topBar.addView(makeExpressiveChip("A+", false) {
                viewerFontScale = (viewerFontScale + 0.1f).coerceIn(0.6f, 2.2f)
                editorEt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f * viewerFontScale)
                zoomLabel.text = "${(viewerFontScale * 100).roundToInt()}%"
            })
            topBar.addView(makeExpressiveChip(tr("Сохранить", "Save"), true) {
                onSaveContent(editorEt.text.toString())
                closeSubPage()
            })
            pageCol.addView(topBar)

            // Sub-bar: C++26 Syntax Language Badge + Line/Char Counter + Syntax Toggle Chip
            val syntaxSubBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(2), dp(16), dp(6))
            }
            val langBadgeTv = TextView(this).apply {
                val langName = detectSyntaxLanguageBadge(fileName)
                val lineCnt = max(1, initialContent.count { it == '\n' } + 1)
                text = "C++26 • $langName • $lineCnt ${tr("стр.", "lines")}"
                setTextColor(uiAccent)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            syntaxSubBar.addView(langBadgeTv)

            var syntaxToggleChip: TextView? = null
            syntaxToggleChip = makeExpressiveChip(
                tr("Подсветка: ВКЛ", "Syntax: ON"),
                true
            ) {
                syntaxHighlightEnabled = !syntaxHighlightEnabled
                syntaxToggleChip?.apply {
                    text = if (syntaxHighlightEnabled) tr("Подсветка: ВКЛ", "Syntax: ON") else tr("Подсветка: ВЫКЛ", "Syntax: OFF")
                    setTextColor(if (syntaxHighlightEnabled) uiAccent else COLOR_TEXT)
                    background = tonalBg(if (syntaxHighlightEnabled) uiAccentContainer else uiSurfaceLow, dp(12))
                }
                applyCpp26SyntaxHighlightNow()
            }
            syntaxSubBar.addView(syntaxToggleChip)
            pageCol.addView(syntaxSubBar)

            val rehighlightRunnable = Runnable {
                val curText = editorEt.text?.toString().orEmpty()
                val langName = detectSyntaxLanguageBadge(fileName)
                val lineCnt = max(1, curText.count { it == '\n' } + 1)
                langBadgeTv.text = "C++26 • $langName • $lineCnt ${tr("стр.", "lines")}"
                applyCpp26SyntaxHighlightNow()
            }

            editorEt.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    if (isApplyingSyntaxSpans) return
                    editorEt.removeCallbacks(rehighlightRunnable)
                    editorEt.postDelayed(rehighlightRunnable, 130L)
                }
            })

            val vScroll = ScrollView(this).apply {
                isFillViewport = true
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                ).apply {
                    setMargins(dp(14), dp(2), dp(14), dp(12))
                }
            }
            vScroll.addView(editorEt)
            pageCol.addView(vScroll)

            editorEt.post { applyCpp26SyntaxHighlightNow() }
        }
    }

    // Lightweight Native SVG Vector Graphics Renderer for File Explorer Preview
    fun parseSvgColor(raw: String?, fallback: Int): Int {
        val s = raw?.trim()?.lowercase().orEmpty()
        if (s.isEmpty() || s == "none" || s == "transparent") return 0
        if (s == "currentcolor" || s == "white" || s == "#fff") return 0xFFFFFFFF.toInt()
        if (s == "black" || s == "#000") return 0xFF000000.toInt()
        return try {
            if (s.startsWith("#") && s.length == 4) {
                val r = s[1]; val g = s[2]; val b = s[3]
                android.graphics.Color.parseColor("#$r$r$g$g$b$b")
            } else {
                android.graphics.Color.parseColor(s)
            }
        } catch (_: Throwable) {
            fallback
        }
    }

    fun parseSvgPathData(d: String): Path {
        val path = Path()
        var i = 0
        val n = d.length
        var curX = 0f
        var curY = 0f
        var startX = 0f
        var startY = 0f
        var lastCtrlX = 0f
        var lastCtrlY = 0f
        var cmd = ' '

        fun skipSep() {
            while (i < n && (d[i] <= ' ' || d[i] == ',')) i++
        }
        fun hasNextNumber(): Boolean {
            skipSep()
            if (i >= n) return false
            val c = d[i]
            return (c in '0'..'9') || c == '-' || c == '+' || c == '.'
        }
        fun nextFloat(): Float {
            skipSep()
            val start = i
            if (i < n && (d[i] == '-' || d[i] == '+')) i++
            var seenDot = false
            while (i < n) {
                val c = d[i]
                if (c in '0'..'9') {
                    i++
                } else if (c == '.' && !seenDot) {
                    seenDot = true
                    i++
                } else if ((c == 'e' || c == 'E') && i + 1 < n) {
                    i++
                    if (d[i] == '-' || d[i] == '+') i++
                } else {
                    break
                }
            }
            return d.substring(start, i).toFloatOrNull() ?: 0f
        }

        while (i < n) {
            skipSep()
            if (i >= n) break
            val ch = d[i]
            if (ch.isLetter()) {
                cmd = ch
                i++
            }
            when (cmd) {
                'M', 'm' -> {
                    val x = nextFloat()
                    val y = nextFloat()
                    curX = if (cmd == 'm') curX + x else x
                    curY = if (cmd == 'm') curY + y else y
                    path.moveTo(curX, curY)
                    startX = curX; startY = curY
                    lastCtrlX = curX; lastCtrlY = curY
                    cmd = if (cmd == 'm') 'l' else 'L'
                }
                'L', 'l' -> {
                    while (hasNextNumber()) {
                        val x = nextFloat()
                        val y = nextFloat()
                        curX = if (cmd == 'l') curX + x else x
                        curY = if (cmd == 'l') curY + y else y
                        path.lineTo(curX, curY)
                        lastCtrlX = curX; lastCtrlY = curY
                    }
                }
                'H', 'h' -> {
                    while (hasNextNumber()) {
                        val x = nextFloat()
                        curX = if (cmd == 'h') curX + x else x
                        path.lineTo(curX, curY)
                        lastCtrlX = curX; lastCtrlY = curY
                    }
                }
                'V', 'v' -> {
                    while (hasNextNumber()) {
                        val y = nextFloat()
                        curY = if (cmd == 'v') curY + y else y
                        path.lineTo(curX, curY)
                        lastCtrlX = curX; lastCtrlY = curY
                    }
                }
                'C', 'c' -> {
                    while (hasNextNumber()) {
                        val x1 = nextFloat(); val y1 = nextFloat()
                        val x2 = nextFloat(); val y2 = nextFloat()
                        val x = nextFloat(); val y = nextFloat()
                        val ax1 = if (cmd == 'c') curX + x1 else x1
                        val ay1 = if (cmd == 'c') curY + y1 else y1
                        val ax2 = if (cmd == 'c') curX + x2 else x2
                        val ay2 = if (cmd == 'c') curY + y2 else y2
                        val ax = if (cmd == 'c') curX + x else x
                        val ay = if (cmd == 'c') curY + y else y
                        path.cubicTo(ax1, ay1, ax2, ay2, ax, ay)
                        lastCtrlX = ax2; lastCtrlY = ay2
                        curX = ax; curY = ay
                    }
                }
                'S', 's' -> {
                    while (hasNextNumber()) {
                        val x2 = nextFloat(); val y2 = nextFloat()
                        val x = nextFloat(); val y = nextFloat()
                        val ax1 = 2f * curX - lastCtrlX
                        val ay1 = 2f * curY - lastCtrlY
                        val ax2 = if (cmd == 's') curX + x2 else x2
                        val ay2 = if (cmd == 's') curY + y2 else y2
                        val ax = if (cmd == 's') curX + x else x
                        val ay = if (cmd == 's') curY + y else y
                        path.cubicTo(ax1, ay1, ax2, ay2, ax, ay)
                        lastCtrlX = ax2; lastCtrlY = ay2
                        curX = ax; curY = ay
                    }
                }
                'Q', 'q' -> {
                    while (hasNextNumber()) {
                        val x1 = nextFloat(); val y1 = nextFloat()
                        val x = nextFloat(); val y = nextFloat()
                        val ax1 = if (cmd == 'q') curX + x1 else x1
                        val ay1 = if (cmd == 'q') curY + y1 else y1
                        val ax = if (cmd == 'q') curX + x else x
                        val ay = if (cmd == 'q') curY + y else y
                        path.quadTo(ax1, ay1, ax, ay)
                        lastCtrlX = ax1; lastCtrlY = ay1
                        curX = ax; curY = ay
                    }
                }
                'Z', 'z' -> {
                    path.close()
                    curX = startX; curY = startY
                    lastCtrlX = curX; lastCtrlY = curY
                }
                else -> {
                    if (hasNextNumber()) nextFloat() else i++
                }
            }
        }
        return path
    }

    fun renderSvgBytesToBitmap(svgBytes: ByteArray, targetMaxPx: Int = 1024): android.graphics.Bitmap? {
        val svgText = try { String(svgBytes, Charsets.UTF_8) } catch (_: Throwable) { return null }
        if (!svgText.contains("<svg", ignoreCase = true)) return null
        val vbMatch = Regex("viewBox\\s*=\\s*[\"']\\s*([-\\d.]+)[,\\s]+([-\\d.]+)[,\\s]+([\\d.]+)[,\\s]+([\\d.]+)\\s*[\"']", RegexOption.IGNORE_CASE).find(svgText)
        val wMatch = Regex("\\bwidth\\s*=\\s*[\"']\\s*([\\d.]+)", RegexOption.IGNORE_CASE).find(svgText)
        val hMatch = Regex("\\bheight\\s*=\\s*[\"']\\s*([\\d.]+)", RegexOption.IGNORE_CASE).find(svgText)

        val vbX = vbMatch?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 0f
        val vbY = vbMatch?.groupValues?.getOrNull(2)?.toFloatOrNull() ?: 0f
        val vbW = (vbMatch?.groupValues?.getOrNull(3)?.toFloatOrNull() ?: wMatch?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 24f).coerceAtLeast(1f)
        val vbH = (vbMatch?.groupValues?.getOrNull(4)?.toFloatOrNull() ?: hMatch?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 24f).coerceAtLeast(1f)

        val aspect = (vbW / vbH).coerceIn(0.1f, 10f)
        val bmpW = if (aspect >= 1f) targetMaxPx else (targetMaxPx * aspect).roundToInt().coerceAtLeast(64)
        val bmpH = if (aspect >= 1f) (targetMaxPx / aspect).roundToInt().coerceAtLeast(64) else targetMaxPx

        val bmp = android.graphics.Bitmap.createBitmap(bmpW, bmpH, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val scale = min(bmpW / vbW, bmpH / vbH)
        canvas.translate((bmpW - vbW * scale) * 0.5f - vbX * scale, (bmpH - vbH * scale) * 0.5f - vbY * scale)
        canvas.scale(scale, scale)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val tagRegex = Regex("<(path|rect|circle|ellipse|line)\\b([^>]*)/?>", RegexOption.IGNORE_CASE)
        fun attrVal(attrs: String, name: String): String? {
            return Regex("\\b$name\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.getOrNull(1)
        }
        val rootFill = attrVal(svgText.substringBefore(">"), "fill")
        val rootStroke = attrVal(svgText.substringBefore(">"), "stroke")

        for (m in tagRegex.findAll(svgText)) {
            val tag = m.groupValues[1].lowercase()
            val attrs = m.groupValues[2]
            val p = when (tag) {
                "path" -> parseSvgPathData(attrVal(attrs, "d").orEmpty())
                "rect" -> Path().apply {
                    val x = attrVal(attrs, "x")?.toFloatOrNull() ?: 0f
                    val y = attrVal(attrs, "y")?.toFloatOrNull() ?: 0f
                    val w = attrVal(attrs, "width")?.toFloatOrNull() ?: 0f
                    val h = attrVal(attrs, "height")?.toFloatOrNull() ?: 0f
                    val rx = attrVal(attrs, "rx")?.toFloatOrNull() ?: 0f
                    if (w > 0f && h > 0f) addRoundRect(RectF(x, y, x + w, y + h), rx, rx, Path.Direction.CW)
                }
                "circle" -> Path().apply {
                    val cx = attrVal(attrs, "cx")?.toFloatOrNull() ?: 0f
                    val cy = attrVal(attrs, "cy")?.toFloatOrNull() ?: 0f
                    val r = attrVal(attrs, "r")?.toFloatOrNull() ?: 0f
                    if (r > 0f) addCircle(cx, cy, r, Path.Direction.CW)
                }
                "ellipse" -> Path().apply {
                    val cx = attrVal(attrs, "cx")?.toFloatOrNull() ?: 0f
                    val cy = attrVal(attrs, "cy")?.toFloatOrNull() ?: 0f
                    val rx = attrVal(attrs, "rx")?.toFloatOrNull() ?: 0f
                    val ry = attrVal(attrs, "ry")?.toFloatOrNull() ?: 0f
                    if (rx > 0f && ry > 0f) addOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), Path.Direction.CW)
                }
                "line" -> Path().apply {
                    moveTo(attrVal(attrs, "x1")?.toFloatOrNull() ?: 0f, attrVal(attrs, "y1")?.toFloatOrNull() ?: 0f)
                    lineTo(attrVal(attrs, "x2")?.toFloatOrNull() ?: 0f, attrVal(attrs, "y2")?.toFloatOrNull() ?: 0f)
                }
                else -> null
            } ?: continue

            val fillRaw = attrVal(attrs, "fill") ?: rootFill
            val strokeRaw = attrVal(attrs, "stroke") ?: rootStroke
            val fillCol = if (fillRaw == null && strokeRaw == null) uiAccent else parseSvgColor(fillRaw, uiAccent)
            val strokeCol = parseSvgColor(strokeRaw, 0)
            val strokeW = attrVal(attrs, "stroke-width")?.toFloatOrNull() ?: 1.8f

            if (fillCol != 0) {
                paint.style = Paint.Style.FILL
                paint.color = fillCol
                canvas.drawPath(p, paint)
            }
            if (strokeCol != 0) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = strokeW
                paint.color = strokeCol
                canvas.drawPath(p, paint)
            }
        }
        return bmp
    }

    // Full-screen Sub-Page: Built-in Image & Graphics Viewer in File Explorer
    fun openImageViewerSubPage(
        fileName: String,
        fullPath: String,
        imageBytes: ByteArray,
        onEditSvgCode: (() -> Unit)? = null
    ) {
        openHubSubPage { pageCol, closeSubPage ->
            val isSvg = fileName.lowercase().endsWith(".svg")
            val decodedBitmap: android.graphics.Bitmap? = try {
                if (isSvg) {
                    renderSvgBytesToBitmap(imageBytes, 1024)
                        ?: android.graphics.BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                } else {
                    android.graphics.BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                }
            } catch (_: Throwable) {
                null
            }

            var zoomScale = 1.0f
            var panX = 0f
            var panY = 0f
            var rotationDeg = 0f
            var bgMode = 0 // 0 = Checkerboard grid, 1 = Pure AMOLED black, 2 = Light surface

            val topBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(8), dp(16), dp(8))
            }
            topBar.addView(
                FrameLayout(this).apply {
                    background = tonalBg(uiSurfaceContainer, dp(20))
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                        marginEnd = dp(12)
                    }
                    addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
                    attachSmoothPressAnimation(this, 0.90f)
                    setOnClickListener {
                        triggerHaptic(0.8f)
                        closeSubPage()
                    }
                }
            )
            val titleCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            titleCol.addView(TextView(this).apply {
                text = fileName
                setSingleLine(true)
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            })
            titleCol.addView(TextView(this).apply {
                text = fullPath
                setSingleLine(true)
                setTextColor(COLOR_TEXT_DIM)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            })
            topBar.addView(titleCol)

            val zoomBadgeTv = TextView(this).apply {
                text = "100%"
                setTextColor(uiAccent)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(dp(8), 0, dp(8), 0)
            }
            topBar.addView(zoomBadgeTv)

            var canvasViewRef: View? = null

            topBar.addView(makeExpressiveChip(tr("Поворот 90°", "Rotate 90°"), false) {
                rotationDeg = (rotationDeg + 90f) % 360f
                canvasViewRef?.invalidate()
            })
            if (isSvg && onEditSvgCode != null) {
                topBar.addView(makeExpressiveChip(tr("Код SVG", "SVG Code"), true) {
                    closeSubPage()
                    onEditSvgCode()
                })
            }
            pageCol.addView(topBar)

            // Secondary controls bar: Background Mode (Grid / AMOLED / Light) + Reset Zoom
            val ctrlBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(2), dp(16), dp(6))
            }
            val metaTv = TextView(this).apply {
                val wPx = decodedBitmap?.width ?: 0
                val hPx = decodedBitmap?.height ?: 0
                val ext = fileName.substringAfterLast('.', "IMG").uppercase()
                text = if (wPx > 0 && hPx > 0) {
                    "$wPx × $hPx px • $ext • ${formatSize(imageBytes.size.toLong())}"
                } else {
                    "$ext • ${formatSize(imageBytes.size.toLong())}"
                }
                setTextColor(COLOR_TEXT_DIM)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            ctrlBar.addView(metaTv)

            var bgChip: TextView? = null
            bgChip = makeExpressiveChip(tr("Фон: Сетка", "BG: Grid"), false) {
                bgMode = (bgMode + 1) % 3
                bgChip?.text = when (bgMode) {
                    0 -> tr("Фон: Сетка", "BG: Grid")
                    1 -> tr("Фон: AMOLED", "BG: AMOLED")
                    else -> tr("Фон: Светлый", "BG: Light")
                }
                canvasViewRef?.invalidate()
            }
            ctrlBar.addView(bgChip)
            ctrlBar.addView(makeExpressiveChip(tr("Сброс 1:1", "Reset 1:1"), false) {
                zoomScale = 1.0f
                panX = 0f
                panY = 0f
                rotationDeg = 0f
                zoomBadgeTv.text = "100%"
                canvasViewRef?.invalidate()
            })
            pageCol.addView(ctrlBar)

            val imgCanvas = object : View(this) {
                private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                private val gridPaint = Paint()
                private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = dpF(1.2f)
                }
                private val clipRect = RectF()

                private val scaleDetect = ScaleGestureDetector(
                    context,
                    object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                        override fun onScale(detector: ScaleGestureDetector): Boolean {
                            val prev = zoomScale
                            val next = (zoomScale * detector.scaleFactor).coerceIn(0.5f, 8.0f)
                            val factor = next / prev
                            val fx = detector.focusX - width * 0.5f
                            val fy = detector.focusY - height * 0.5f
                            panX = fx - (fx - panX) * factor
                            panY = fy - (fy - panY) * factor
                            zoomScale = next
                            zoomBadgeTv.text = "${(zoomScale * 100f).roundToInt()}%"
                            invalidate()
                            return true
                        }
                    }
                )

                private val gestureDetect = GestureDetector(
                    context,
                    object : GestureDetector.SimpleOnGestureListener() {
                        override fun onDown(e: MotionEvent): Boolean = true

                        override fun onScroll(
                            e1: MotionEvent?,
                            e2: MotionEvent,
                            distanceX: Float,
                            distanceY: Float
                        ): Boolean {
                            if (scaleDetect.isInProgress) return false
                            panX -= distanceX
                            panY -= distanceY
                            invalidate()
                            return true
                        }

                        override fun onDoubleTap(e: MotionEvent): Boolean {
                            triggerHaptic(0.85f)
                            val startScale = zoomScale
                            val targetScale = if (zoomScale < 1.8f) 2.75f else 1.0f
                            val startX = panX
                            val startY = panY
                            val targetX = if (targetScale == 1.0f) 0f else (width * 0.5f - e.x) * 1.2f
                            val targetY = if (targetScale == 1.0f) 0f else (height * 0.5f - e.y) * 1.2f
                            ValueAnimator.ofFloat(0f, 1f).apply {
                                duration = 240L
                                interpolator = aosp17SpatialInterpolator
                                addUpdateListener { va ->
                                    val t = va.animatedValue as Float
                                    zoomScale = startScale + (targetScale - startScale) * t
                                    panX = startX + (targetX - startX) * t
                                    panY = startY + (targetY - startY) * t
                                    zoomBadgeTv.text = "${(zoomScale * 100f).roundToInt()}%"
                                    invalidate()
                                }
                                start()
                            }
                            return true
                        }
                    }
                )

                override fun onTouchEvent(event: MotionEvent): Boolean {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    scaleDetect.onTouchEvent(event)
                    gestureDetect.onTouchEvent(event)
                    return true
                }

                override fun onDraw(canvas: Canvas) {
                    super.onDraw(canvas)
                    val w = width.toFloat()
                    val h = height.toFloat()
                    if (w <= 0f || h <= 0f) return

                    clipRect.set(0f, 0f, w, h)
                    val rad = dpF(22f)
                    val clipPath = Path().apply { addRoundRect(clipRect, rad, rad, Path.Direction.CW) }
                    canvas.save()
                    canvas.clipPath(clipPath)

                    when (bgMode) {
                        1 -> canvas.drawColor(0xFF000000.toInt())
                        2 -> canvas.drawColor(0xFFEAECEF.toInt())
                        else -> {
                            canvas.drawColor(0xFF12161F.toInt())
                            val cell = dpF(14f)
                            gridPaint.color = 0xFF1C2230.toInt()
                            var y = 0f
                            var rowIdx = 0
                            while (y < h) {
                                var x = if (rowIdx % 2 == 0) 0f else cell
                                while (x < w) {
                                    canvas.drawRect(x, y, min(w, x + cell), min(h, y + cell), gridPaint)
                                    x += cell * 2f
                                }
                                y += cell
                                rowIdx++
                            }
                        }
                    }

                    val bmp = decodedBitmap
                    if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                        val pad = dpF(20f)
                        val availW = (w - pad * 2f).coerceAtLeast(1f)
                        val availH = (h - pad * 2f).coerceAtLeast(1f)
                        val fitScale = min(availW / bmp.width.toFloat(), availH / bmp.height.toFloat())

                        canvas.save()
                        canvas.translate(w * 0.5f + panX, h * 0.5f + panY)
                        canvas.scale(zoomScale * fitScale, zoomScale * fitScale)
                        canvas.rotate(rotationDeg)
                        canvas.drawBitmap(bmp, -bmp.width * 0.5f, -bmp.height * 0.5f, bmpPaint)
                        canvas.restore()
                    } else {
                        gridPaint.color = COLOR_TEXT_DIM
                        gridPaint.textSize = dpF(14f)
                        gridPaint.textAlign = Paint.Align.CENTER
                        canvas.drawText(
                            tr("Не удалось декодировать изображение", "Failed to decode image"),
                            w * 0.5f,
                            h * 0.5f,
                            gridPaint
                        )
                    }

                    borderPaint.color = withAlpha(uiAccent, 42)
                    canvas.drawRoundRect(clipRect, rad, rad, borderPaint)
                    canvas.restore()
                }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                ).apply {
                    setMargins(dp(14), dp(4), dp(14), dp(14))
                }
            }
            canvasViewRef = imgCanvas
            pageCol.addView(imgCanvas)
        }
    }

    // SSH Key Vault Helper & Full-Screen Sub-Page (Item 6)
    val sshVaultDir = File(appRootDir, "home/.ssh").apply {
        if (!exists()) mkdirs()
        try {
            Runtime.getRuntime().exec(arrayOf("/system/bin/chmod", "700", absolutePath)).waitFor()
        } catch (_: Throwable) {}
    }

    fun listSshVaultPrivateKeys(): List<File> {
        if (!sshVaultDir.exists()) sshVaultDir.mkdirs()
        val ignoredNames = setOf("known_hosts", "known_hosts.old", "authorized_keys", "config", "environment")
        return sshVaultDir.listFiles()
            ?.filter { f ->
                f.isFile &&
                    !f.name.endsWith(".pub", ignoreCase = true) &&
                    !f.name.startsWith(".") &&
                    f.name !in ignoredNames
            }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun detectSshKeyAlgorithmBadge(privFile: File): String {
        val pubFile = File(privFile.parentFile, "${privFile.name}.pub")
        val pubTxt = try { if (pubFile.exists()) pubFile.readText() else "" } catch (_: Throwable) { "" }
        val nameLow = privFile.name.lowercase()
        return when {
            pubTxt.startsWith("ssh-ed25519") || nameLow.contains("ed25519") -> "ED25519"
            pubTxt.startsWith("ssh-rsa") || nameLow.contains("rsa") -> "RSA"
            pubTxt.startsWith("ecdsa-") || nameLow.contains("ecdsa") -> "ECDSA"
            else -> "SSH KEY"
        }
    }

    fun generateSshKeyPairInVault(
        keyFileName: String,
        algo: String,
        comment: String,
        onDone: (Boolean, String, File?) -> Unit
    ) {
        val cleanName = keyFileName.trim().replace("[^a-zA-Z0-9._-]".toRegex(), "_").ifEmpty {
            if (algo == "rsa") "id_rsa" else "id_ed25519"
        }
        val targetPriv = File(sshVaultDir, cleanName)
        val targetPub = File(sshVaultDir, "$cleanName.pub")
        Thread {
            try {
                if (!sshVaultDir.exists()) sshVaultDir.mkdirs()
                if (targetPriv.exists()) targetPriv.delete()
                if (targetPub.exists()) targetPub.delete()
                val usrPrefix = File(appRootDir, "usr")
                val keygenBin = File(usrPrefix, "bin/ssh-keygen")
                val args = if (algo == "rsa") {
                    arrayOf(
                        keygenBin.absolutePath,
                        "-t", "rsa",
                        "-b", "4096",
                        "-N", "",
                        "-C", comment.ifEmpty { "termux@android" },
                        "-f", targetPriv.absolutePath
                    )
                } else {
                    arrayOf(
                        keygenBin.absolutePath,
                        "-t", "ed25519",
                        "-N", "",
                        "-C", comment.ifEmpty { "termux@android" },
                        "-f", targetPriv.absolutePath
                    )
                }
                val env = arrayOf(
                    "HOME=${File(appRootDir, "home").absolutePath}",
                    "PREFIX=${usrPrefix.absolutePath}",
                    "PATH=${usrPrefix.absolutePath}/bin:/system/bin",
                    "LD_LIBRARY_PATH=${usrPrefix.absolutePath}/lib"
                )
                val proc = Runtime.getRuntime().exec(args, env, sshVaultDir)
                val errOut = proc.errorStream.bufferedReader().readText()
                val stdOut = proc.inputStream.bufferedReader().readText()
                val code = proc.waitFor()
                if (code == 0 && targetPriv.exists()) {
                    try {
                        Runtime.getRuntime().exec(arrayOf("/system/bin/chmod", "600", targetPriv.absolutePath)).waitFor()
                        if (targetPub.exists()) {
                            Runtime.getRuntime().exec(arrayOf("/system/bin/chmod", "644", targetPub.absolutePath)).waitFor()
                        }
                    } catch (_: Throwable) {}
                    safeRunOnUiThread {
                        onDone(true, targetPriv.absolutePath, targetPriv)
                    }
                } else {
                    safeRunOnUiThread {
                        onDone(false, (errOut + "\n" + stdOut).trim().ifEmpty { "ssh-keygen exit $code" }, null)
                    }
                }
            } catch (e: Throwable) {
                safeRunOnUiThread {
                    onDone(false, e.message ?: "ssh-keygen error", null)
                }
            }
        }.start()
    }

    openSshKeyVaultSubPage = { onVaultClosed ->
        openHubSubPage { pageCol, closeSubPage ->
            val toolbar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(8), dp(16), dp(10))
            }
            val backBtn = FrameLayout(this).apply {
                background = tonalBg(uiSurfaceContainer, dp(20))
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginEnd = dp(14)
                }
                addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
                attachSmoothPressAnimation(this, 0.90f)
                setOnClickListener {
                    triggerHaptic(0.8f)
                    closeSubPage()
                    onVaultClosed()
                }
            }
            val titleCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            titleCol.addView(TextView(this).apply {
                text = tr("Хранилище ключей SSH", "SSH Key Vault")
                setTextColor(COLOR_TEXT_BRIGHT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 19.5f)
                typeface = Typeface.DEFAULT_BOLD
            })
            titleCol.addView(TextView(this).apply {
                text = sshVaultDir.absolutePath
                setSingleLine(true)
                setTextColor(uiAccent)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            })
            toolbar.addView(backBtn)
            toolbar.addView(titleCol)
            pageCol.addView(toolbar)

            val vaultScroll = ScrollView(this).apply {
                isVerticalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }
            val vaultCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(4), dp(16), dp(36))
            }
            vaultScroll.addView(vaultCol)
            pageCol.addView(vaultScroll)

            lateinit var rebuildVaultList: () -> Unit

            fun openGenerateKeySheet() {
                val (gDlg, gSheet) = createExpressiveDialog(420)
                var selectedAlgo = "ed25519"

                val hero = FrameLayout(this).apply {
                    background = tonalBg(uiAccentContainer, dp(18))
                    layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                        bottomMargin = dp(10)
                    }
                    addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.KEY, uiAccent, 26f, 2.15f))
                }
                gSheet.addView(hero)
                gSheet.addView(TextView(this).apply {
                    text = tr("Создать новый SSH-ключ", "Generate new SSH key")
                    gravity = Gravity.CENTER
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 18.5f)
                    setPadding(0, 0, 0, dp(12))
                })

                val algoRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = tonalBg(uiSurfaceLow, dp(16))
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(10)
                    }
                }

                val nameBox = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = tonalBg(uiSurfaceLow, dp(16))
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(8)
                    }
                }
                nameBox.addView(TextView(this).apply {
                    text = tr("Имя файла ключа в ~/.ssh", "Key filename in ~/.ssh")
                    setTextColor(uiAccent)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                })
                val nameEt = EditText(this).apply {
                    setText("id_ed25519")
                    hint = "id_ed25519"
                    setHintTextColor(COLOR_TEXT_DIM)
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setSingleLine(true)
                    background = null
                    setPadding(0, dp(4), 0, 0)
                }
                nameBox.addView(nameEt)

                val commentBox = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = tonalBg(uiSurfaceLow, dp(16))
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(14)
                    }
                }
                commentBox.addView(TextView(this).apply {
                    text = tr("Комментарий (-C)", "Comment (-C)")
                    setTextColor(uiAccent)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                })
                val commentEt = EditText(this).apply {
                    setText("termux@android")
                    hint = "user@device"
                    setHintTextColor(COLOR_TEXT_DIM)
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setSingleLine(true)
                    background = null
                    setPadding(0, dp(4), 0, 0)
                }
                commentBox.addView(commentEt)

                val algoBtns = ArrayList<TextView>(2)
                val algos = listOf("ed25519" to tr("Ed25519 (Быстрый)", "Ed25519 (Fast)"), "rsa" to "RSA 4096")
                fun syncAlgoTabs() {
                    for ((idx, pair) in algos.withIndex()) {
                        val isSel = (selectedAlgo == pair.first)
                        val tv = algoBtns[idx]
                        tv.background = makeConnectedSegmentDrawable(
                            if (isSel) uiAccentContainer else uiSurfaceHigh,
                            if (idx == 0 || isSel) dpF(12f) else dpF(4f),
                            if (idx == 1 || isSel) dpF(12f) else dpF(4f)
                        )
                        tv.setTextColor(if (isSel) uiOnAccentContainer else COLOR_TEXT_DIM)
                    }
                }
                for ((idx, pair) in algos.withIndex()) {
                    val tv = TextView(this).apply {
                        text = pair.second
                        gravity = Gravity.CENTER
                        setSingleLine(true)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setPadding(dp(10), dp(9), dp(10), dp(9))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (idx == 0) marginEnd = dp(3)
                        }
                        attachSmoothPressAnimation(this, 0.95f)
                        setOnClickListener {
                            triggerHaptic(0.8f)
                            selectedAlgo = pair.first
                            val curName = nameEt.text.toString().trim()
                            if (curName == "id_ed25519" || curName == "id_rsa" || curName.isEmpty()) {
                                nameEt.setText(if (selectedAlgo == "rsa") "id_rsa" else "id_ed25519")
                            }
                            syncAlgoTabs()
                        }
                    }
                    algoBtns.add(tv)
                    algoRow.addView(tv)
                }
                syncAlgoTabs()

                gSheet.addView(algoRow)
                gSheet.addView(nameBox)
                gSheet.addView(commentBox)

                val btnRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.END
                }
                btnRow.addView(makeExpressiveChip(tr("Отмена", "Cancel"), false) { gDlg.dismiss() })
                btnRow.addView(makeExpressiveChip(tr("Создать ключ", "Generate key"), true) {
                    val keyName = nameEt.text.toString().trim().ifEmpty {
                        if (selectedAlgo == "rsa") "id_rsa" else "id_ed25519"
                    }
                    val commentStr = commentEt.text.toString().trim()
                    gDlg.dismiss()
                    Toast.makeText(this, tr("Генерация ключа $keyName…", "Generating $keyName…"), Toast.LENGTH_SHORT).show()
                    generateSshKeyPairInVault(keyName, selectedAlgo, commentStr) { ok, msg, _ ->
                        if (ok) {
                            Toast.makeText(this, tr("Ключ создан: $keyName", "Created key: $keyName"), Toast.LENGTH_SHORT).show()
                            rebuildVaultList()
                        } else {
                            Toast.makeText(this, "Error: $msg", Toast.LENGTH_LONG).show()
                        }
                    }
                })
                gSheet.addView(btnRow)
                gDlg.show()
            }

            fun openImportKeySheet() {
                val (iDlg, iSheet) = createExpressiveDialog(430)
                val hero = FrameLayout(this).apply {
                    background = tonalBg(uiAccentContainer, dp(18))
                    layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                        bottomMargin = dp(10)
                    }
                    addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.UPLOAD, uiAccent, 26f, 2.15f))
                }
                iSheet.addView(hero)
                iSheet.addView(TextView(this).apply {
                    text = tr("Импорт SSH-ключа в хранилище", "Import SSH key into vault")
                    gravity = Gravity.CENTER
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                    setPadding(0, 0, 0, dp(12))
                })

                val pickFileCard = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    background = tonalBg(uiAccentContainer, dp(18))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(10)
                    }
                    attachSmoothPressAnimation(this, 0.97f)
                    setOnClickListener {
                        triggerHaptic(0.85f)
                        iDlg.dismiss()
                        launchSystemFilePickerForImport { uri ->
                            Thread {
                                try {
                                    val rawName = queryUriDisplayName(uri).replace("[^a-zA-Z0-9._-]".toRegex(), "_").ifEmpty { "imported_key" }
                                    val content = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                                    if (content.contains("PRIVATE KEY")) {
                                        val dst = File(sshVaultDir, rawName.removeSuffix(".pem").removeSuffix(".key"))
                                        dst.writeText(if (content.endsWith("\n")) content else "$content\n")
                                        Runtime.getRuntime().exec(arrayOf("/system/bin/chmod", "600", dst.absolutePath)).waitFor()
                                        // Derive public key if possible
                                        try {
                                            val usrPrefix = File(appRootDir, "usr")
                                            val keygenBin = File(usrPrefix, "bin/ssh-keygen")
                                            val env = arrayOf(
                                                "HOME=${File(appRootDir, "home").absolutePath}",
                                                "PREFIX=${usrPrefix.absolutePath}",
                                                "PATH=${usrPrefix.absolutePath}/bin:/system/bin",
                                                "LD_LIBRARY_PATH=${usrPrefix.absolutePath}/lib"
                                            )
                                            val p = Runtime.getRuntime().exec(arrayOf(keygenBin.absolutePath, "-y", "-f", dst.absolutePath), env, sshVaultDir)
                                            val pubOut = p.inputStream.bufferedReader().readText().trim()
                                            if (p.waitFor() == 0 && pubOut.startsWith("ssh-")) {
                                                File(sshVaultDir, "${dst.name}.pub").writeText("$pubOut\n")
                                            }
                                        } catch (_: Throwable) {}
                                        safeRunOnUiThread {
                                            Toast.makeText(this@showWorkspaceHubDialog, tr("Импортирован ключ: ${dst.name}", "Imported key: ${dst.name}"), Toast.LENGTH_SHORT).show()
                                            rebuildVaultList()
                                        }
                                    } else {
                                        val staged = nativeStageKeyOrParseFileZillaXml(content, false)
                                        safeRunOnUiThread {
                                            if (staged.isNotEmpty()) {
                                                Toast.makeText(this@showWorkspaceHubDialog, tr("Ключ добавлен в хранилище", "Key staged in vault"), Toast.LENGTH_SHORT).show()
                                                rebuildVaultList()
                                            } else {
                                                Toast.makeText(this@showWorkspaceHubDialog, tr("Файл не содержит приватного SSH-ключа", "File is not a private SSH key"), Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                } catch (e: Throwable) {
                                    safeRunOnUiThread {
                                        Toast.makeText(this@showWorkspaceHubDialog, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }.start()
                        }
                    }
                }
                pickFileCard.addView(
                    FrameLayout(this).apply {
                        background = tonalBg(blendColor(uiAccentContainer, uiAccent, 0.22f), dp(12))
                        layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                            marginEnd = dp(12)
                        }
                        addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.FOLDER_OPEN, uiOnAccentContainer, 20f, 2.0f))
                    }
                )
                val pfCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                pfCol.addView(TextView(this).apply {
                    text = tr("Выбрать файл ключа через проводник", "Select key file via Android picker")
                    setTextColor(uiOnAccentContainer)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                })
                pfCol.addView(TextView(this).apply {
                    text = tr("Поддерживаются OpenSSH, PEM, id_ed25519, id_rsa", "Supports OpenSSH, PEM, id_ed25519, id_rsa")
                    setTextColor(uiAccent)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                })
                pickFileCard.addView(pfCol)
                iSheet.addView(pickFileCard)

                val nameInputBox = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = tonalBg(uiSurfaceLow, dp(16))
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(8)
                    }
                }
                nameInputBox.addView(TextView(this).apply {
                    text = tr("Имя ключа в хранилище", "Key name in vault")
                    setTextColor(uiAccent)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                })
                val nameEt = EditText(this).apply {
                    setText("imported_ed25519")
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setSingleLine(true)
                    background = null
                    setPadding(0, dp(3), 0, 0)
                }
                nameInputBox.addView(nameEt)
                iSheet.addView(nameInputBox)

                val pemBox = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = tonalBg(uiSurfaceLow, dp(16))
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(12)
                    }
                }
                pemBox.addView(TextView(this).apply {
                    text = tr("Или вставьте приватный ключ (PEM / OpenSSH)", "Or paste private key text (PEM / OpenSSH)")
                    setTextColor(uiAccent)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                })
                val pemEt = EditText(this).apply {
                    hint = "-----BEGIN OPENSSH PRIVATE KEY-----\n..."
                    setHintTextColor(COLOR_TEXT_DIM)
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    minLines = 3
                    maxLines = 6
                    gravity = Gravity.TOP or Gravity.START
                    background = null
                    setPadding(0, dp(4), 0, 0)
                }
                pemBox.addView(pemEt)
                iSheet.addView(pemBox)

                val bRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.END
                }
                bRow.addView(makeExpressiveChip(tr("Отмена", "Cancel"), false) { iDlg.dismiss() })
                bRow.addView(makeExpressiveChip(tr("Сохранить в хранилище", "Save to vault"), true) {
                    val pem = pemEt.text.toString().trim()
                    val kName = nameEt.text.toString().trim().replace("[^a-zA-Z0-9._-]".toRegex(), "_").ifEmpty { "imported_key" }
                    if (!pem.contains("PRIVATE KEY")) {
                        Toast.makeText(this, tr("Вставьте корректный приватный ключ", "Paste a valid private key"), Toast.LENGTH_SHORT).show()
                        return@makeExpressiveChip
                    }
                    val dst = File(sshVaultDir, kName)
                    dst.writeText(if (pem.endsWith("\n")) pem else "$pem\n")
                    try {
                        Runtime.getRuntime().exec(arrayOf("/system/bin/chmod", "600", dst.absolutePath)).waitFor()
                    } catch (_: Throwable) {}
                    iDlg.dismiss()
                    Toast.makeText(this, tr("Ключ сохранён: ${dst.name}", "Saved key: ${dst.name}"), Toast.LENGTH_SHORT).show()
                    rebuildVaultList()
                })
                iSheet.addView(bRow)
                iDlg.show()
            }

            rebuildVaultList = {
                vaultCol.removeAllViews()

                // Connected Material 3 Expressive Top Action Capsule: [ + Создать ключ | Импорт ключа ]
                val topActionsGroup = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = tonalBg(uiSurfaceLow, dp(22))
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(14)
                    }
                }

                val createKeyBtn = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    background = makeConnectedSegmentDrawable(uiAccentContainer, dpF(18f), dpF(5f))
                    setPadding(dp(14), dp(11), dp(14), dp(11))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(3)
                    }
                    attachSmoothPressAnimation(this, 0.95f)
                    setOnClickListener {
                        triggerHaptic(0.85f)
                        openGenerateKeySheet()
                    }
                }
                createKeyBtn.addView(
                    MaterialIconView(this, M3Icon.ADD, uiAccent, 18.5f, 2.15f).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply {
                            marginEnd = dp(6)
                        }
                    }
                )
                createKeyBtn.addView(TextView(this).apply {
                    text = tr("Создать ключ", "Generate key")
                    setSingleLine(true)
                    setTextColor(uiOnAccentContainer)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                })

                val importKeyBtn = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    background = makeConnectedSegmentDrawable(uiSurfaceHigh, dpF(5f), dpF(18f))
                    setPadding(dp(14), dp(11), dp(14), dp(11))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    attachSmoothPressAnimation(this, 0.95f)
                    setOnClickListener {
                        triggerHaptic(0.85f)
                        openImportKeySheet()
                    }
                }
                importKeyBtn.addView(
                    MaterialIconView(this, M3Icon.UPLOAD, uiAccent, 18f, 2.0f).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply {
                            marginEnd = dp(6)
                        }
                    }
                )
                importKeyBtn.addView(TextView(this).apply {
                    text = tr("Импортировать", "Import key")
                    setSingleLine(true)
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                })

                topActionsGroup.addView(createKeyBtn)
                topActionsGroup.addView(importKeyBtn)
                vaultCol.addView(topActionsGroup)

                val keys = listSshVaultPrivateKeys()
                if (keys.isEmpty()) {
                    val emptyCard = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        background = tonalBg(uiSurfaceLow, dp(24))
                        setPadding(dp(24), dp(36), dp(24), dp(36))
                    }
                    emptyCard.addView(
                        FrameLayout(this).apply {
                            background = tonalBg(uiAccentContainer, dp(16))
                            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                                bottomMargin = dp(12)
                            }
                            addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.KEY, uiAccent, 25f, 2.1f))
                        }
                    )
                    emptyCard.addView(TextView(this).apply {
                        text = tr("Хранилище SSH-ключей пусто", "SSH Key Vault is empty")
                        gravity = Gravity.CENTER
                        setTextColor(COLOR_TEXT_BRIGHT)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                    })
                    emptyCard.addView(TextView(this).apply {
                        text = tr(
                            "Создайте новый ключ Ed25519 / RSA 4096 или импортируйте готовый ключ. Все ключи из хранилища доступны при создании SSH-сервера.",
                            "Generate a new Ed25519 / RSA 4096 key or import an existing private key. All vault keys are offered when creating an SSH server."
                        )
                        gravity = Gravity.CENTER
                        setTextColor(COLOR_TEXT_DIM)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setPadding(0, dp(6), 0, 0)
                    })
                    vaultCol.addView(emptyCard)
                } else {
                    vaultCol.addView(makeSectionLabel(tr("Сохранённые ключи (${keys.size})", "Saved keys (${keys.size})")))
                    for ((kIdx, privFile) in keys.withIndex()) {
                        val pubFile = File(sshVaultDir, "${privFile.name}.pub")
                        val pubTxt = try { if (pubFile.exists()) pubFile.readText().trim() else "" } catch (_: Throwable) { "" }
                        val algoBadge = detectSshKeyAlgorithmBadge(privFile)

                        val card = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(dp(16), dp(14), dp(14), dp(14))
                            background = segmentedCardBg(kIdx, keys.size, uiSurfaceLow, 0, 22f, 5f)
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply {
                                bottomMargin = if (kIdx < keys.lastIndex) dp(3) else dp(12)
                            }
                        }

                        val topRow = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        topRow.addView(
                            FrameLayout(this).apply {
                                background = tonalBg(uiAccentContainer, dp(13))
                                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                                    marginEnd = dp(12)
                                }
                                addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.KEY, uiAccent, 20f, 2.05f))
                            }
                        )
                        val metaCol = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        metaCol.addView(TextView(this).apply {
                            text = privFile.name
                            setSingleLine(true)
                            setTextColor(COLOR_TEXT_BRIGHT)
                            typeface = Typeface.DEFAULT_BOLD
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                        })
                        metaCol.addView(TextView(this).apply {
                            text = privFile.absolutePath
                            setSingleLine(true)
                            ellipsize = TextUtils.TruncateAt.START
                            setTextColor(COLOR_TEXT_DIM)
                            typeface = Typeface.MONOSPACE
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        })
                        topRow.addView(metaCol)

                        topRow.addView(TextView(this).apply {
                            text = algoBadge
                            setTextColor(uiAccent)
                            typeface = Typeface.MONOSPACE
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                            background = tonalBg(uiAccentContainer, dp(8))
                            setPadding(dp(9), dp(4), dp(9), dp(4))
                        })
                        card.addView(topRow)

                        if (pubTxt.isNotEmpty()) {
                            card.addView(TextView(this).apply {
                                text = pubTxt
                                maxLines = 2
                                ellipsize = TextUtils.TruncateAt.MIDDLE
                                setTextIsSelectable(true)
                                setTextColor(uiAccent)
                                typeface = Typeface.MONOSPACE
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                                background = tonalBg(uiSurfaceContainer, dp(12))
                                setPadding(dp(11), dp(8), dp(11), dp(8))
                                layoutParams = LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                ).apply {
                                    topMargin = dp(10)
                                }
                            })
                        }

                        // Connected Material 3 segmented action bar so all labels fit cleanly without truncation!
                        val actionsRow = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = tonalBg(uiSurfaceContainer, dp(16))
                            setPadding(dp(3), dp(3), dp(3), dp(3))
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply {
                                topMargin = dp(10)
                            }
                        }
                        fun makeVaultActionSeg(
                            icon: M3Icon,
                            textStr: String,
                            leftR: Float,
                            rightR: Float,
                            fillCol: Int,
                            txtCol: Int,
                            marginEndDp: Int,
                            weightVal: Float,
                            onClick: () -> Unit
                        ): LinearLayout {
                            return LinearLayout(this).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.CENTER
                                background = makeConnectedSegmentDrawable(fillCol, leftR, rightR)
                                setPadding(dp(10), dp(8), dp(10), dp(8))
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weightVal).apply {
                                    if (marginEndDp > 0) marginEnd = dp(marginEndDp)
                                }
                                addView(
                                    MaterialIconView(this@showWorkspaceHubDialog, icon, txtCol, 15.5f, 2.0f).apply {
                                        layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply {
                                            marginEnd = dp(5)
                                        }
                                    }
                                )
                                addView(TextView(this@showWorkspaceHubDialog).apply {
                                    text = textStr
                                    setSingleLine(true)
                                    setTextColor(txtCol)
                                    typeface = Typeface.DEFAULT_BOLD
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                                })
                                attachSmoothPressAnimation(this, 0.94f)
                                setOnClickListener {
                                    triggerHaptic(0.8f)
                                    onClick()
                                }
                            }
                        }
                        if (pubTxt.isNotEmpty()) {
                            actionsRow.addView(
                                makeVaultActionSeg(
                                    icon = M3Icon.COPY,
                                    textStr = ".pub",
                                    leftR = dpF(13f),
                                    rightR = dpF(4f),
                                    fillCol = uiAccentContainer,
                                    txtCol = uiOnAccentContainer,
                                    marginEndDp = 2,
                                    weightVal = 1.05f
                                ) {
                                    copyToClipboard(pubTxt, true)
                                }
                            )
                        }
                        actionsRow.addView(
                            makeVaultActionSeg(
                                icon = M3Icon.COPY,
                                textStr = tr("Путь", "Path"),
                                leftR = if (pubTxt.isNotEmpty()) dpF(4f) else dpF(13f),
                                rightR = dpF(4f),
                                fillCol = uiSurfaceHigh,
                                txtCol = COLOR_TEXT_BRIGHT,
                                marginEndDp = 2,
                                weightVal = 1.0f
                            ) {
                                copyToClipboard(privFile.absolutePath, true)
                            }
                        )
                        actionsRow.addView(
                            makeVaultActionSeg(
                                icon = M3Icon.TRASH,
                                textStr = tr("Удалить", "Delete"),
                                leftR = dpF(4f),
                                rightR = dpF(13f),
                                fillCol = COLOR_ROOT_CONTAINER,
                                txtCol = COLOR_ROOT,
                                marginEndDp = 0,
                                weightVal = 1.05f
                            ) {
                                privFile.delete()
                                if (pubFile.exists()) pubFile.delete()
                                rebuildVaultList()
                            }
                        )
                        card.addView(actionsRow)
                        vaultCol.addView(card)
                    }
                }
            }

            rebuildVaultList()
        }
    }

    // Full-Screen Material Design 3 SSH Server Configuration Page
    // (Replaces floating dialog; default command is strictly `ssh root@ip`!)
    fun openSshServerSubPage(existing: SshServerProfile?, onSaved: () -> Unit) {
        openHubSubPage { pageCol, closeSubPage ->
            val toolbar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(8), dp(16), dp(10))
            }
            val backBtn = FrameLayout(this).apply {
                background = tonalBg(uiSurfaceContainer, dp(20))
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginEnd = dp(14)
                }
                addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
                attachSmoothPressAnimation(this, 0.90f)
                setOnClickListener {
                    triggerHaptic(0.8f)
                    closeSubPage()
                }
            }
            val titleTv = TextView(this).apply {
                text = if (existing == null) tr("Новый SSH-сервер", "New SSH server") else tr("Настройка SSH-сервера", "SSH server settings")
                setTextColor(COLOR_TEXT_BRIGHT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            toolbar.addView(backBtn)
            toolbar.addView(titleTv)

            lateinit var saveProfileAction: () -> Unit
            val saveTopBtn = makeExpressiveChip(tr("Сохранить", "Save"), true) {
                saveProfileAction()
            }
            toolbar.addView(saveTopBtn)
            pageCol.addView(toolbar)

            val scroll = ScrollView(this).apply {
                isVerticalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }
            val form = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(4), dp(16), dp(40))
            }
            scroll.addView(form)
            pageCol.addView(scroll)

            lateinit var updateLivePreview: () -> Unit

            // Live Command Preview Banner (Material 3 Accent Tonal Card)
            val previewCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = tonalBg(uiAccentContainer, dp(22))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(8)
                }
            }
            previewCard.addView(TextView(this).apply {
                text = tr("Итоговая команда подключения", "Generated SSH command")
                setTextColor(uiOnAccentContainer)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            })
            val previewTv = TextView(this).apply {
                setTextColor(uiAccent)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(0, dp(4), 0, 0)
                setTextIsSelectable(true)
            }
            previewCard.addView(previewTv)
            form.addView(previewCard)

            // Helper to create a Material 3 Segmented Input Card (like Settings cards)
            fun makeM3InputCard(
                icon: M3Icon,
                title: String,
                initial: String,
                hintStr: String,
                index: Int,
                total: Int,
                isNumeric: Boolean = false,
                isPassword: Boolean = false
            ): Pair<LinearLayout, EditText> {
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(16), dp(12), dp(16), dp(12))
                    background = segmentedCardBg(index, total, uiSurfaceLow, 0, 20f, 5f)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = if (index < total - 1) dp(2) else dp(8)
                    }
                }
                card.addView(
                    FrameLayout(this).apply {
                        background = tonalBg(uiAccentContainer, dp(12))
                        layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                            marginEnd = dp(14)
                        }
                        addView(MaterialIconView(this@showWorkspaceHubDialog, icon, uiAccent, 20f, 2.0f))
                    }
                )
                val col = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                col.addView(TextView(this).apply {
                    text = title
                    setTextColor(COLOR_TEXT_DIM)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                })
                val et = EditText(this).apply {
                    setText(initial)
                    hint = hintStr
                    setHintTextColor(COLOR_TEXT_DIM)
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setSingleLine(true)
                    background = null
                    setPadding(0, dp(3), 0, 0)
                    if (isNumeric) {
                        inputType = InputType.TYPE_CLASS_NUMBER
                    } else if (isPassword) {
                        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    }
                    addTextChangedListener(object : android.text.TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                        override fun afterTextChanged(s: android.text.Editable?) {
                            updateLivePreview()
                        }
                    })
                }
                col.addView(et)
                card.addView(col)
                return card to et
            }

            // Section 1: Quick Command Import
            form.addView(makeSectionLabel(tr("Быстрый импорт из команды", "Quick import from command")))
            val importCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(10), dp(12), dp(10))
                background = tonalBg(uiSurfaceLow, dp(20))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(8)
                }
            }
            val rawCmdEt = EditText(this).apply {
                hint = "ssh -p 55222 -L 54321:127.0.0.1:54321 root@1.2.3.4"
                setHintTextColor(COLOR_TEXT_DIM)
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setSingleLine(true)
                background = null
                setPadding(dp(4), dp(6), dp(8), dp(6))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            importCard.addView(rawCmdEt)

            // Section 2: Main Connection Parameters
            form.addView(makeSectionLabel(tr("Подключение и авторизация", "Connection & authentication")))
            val (labelCard, labelEt) = makeM3InputCard(M3Icon.SERVER, tr("Название", "Name"), existing?.label ?: "", tr("Мой сервер", "My Server"), 0, 6)
            val (hostCard, hostEt) = makeM3InputCard(M3Icon.PING, tr("Хост (IP или домен)", "Host (IP or domain)"), existing?.host ?: "", "192.168.1.10", 1, 6)
            val (userCard, userEt) = makeM3InputCard(M3Icon.TERMINAL, tr("Пользователь", "Username"), existing?.username ?: "root", "root", 2, 6)
            val (portCard, portEt) = makeM3InputCard(M3Icon.SLIDERS, tr("Порт", "Port"), (existing?.port ?: 22).toString(), "22", 3, 6, isNumeric = true)

            var selectedAuth = existing?.authType ?: 0
            val vaultKeysInitial = listSshVaultPrivateKeys()
            val defaultKeyPath = vaultKeysInitial.firstOrNull()?.absolutePath ?: File(sshVaultDir, "id_ed25519").absolutePath
            val authOptions = listOf(
                tr("Пароль", "Password"),
                tr("SSH-ключ", "SSH key"),
                tr("SSH-агент (-A)", "SSH agent (-A)")
            )
            val authCardHolder = FrameLayout(this)
            val vaultKeySelectorHolder = FrameLayout(this)
            val (secretCard, secretEt) = makeM3InputCard(
                M3Icon.KEY,
                tr("Пароль", "Password"),
                existing?.secretOrKeyPath ?: "",
                tr("Необязательно (для авто-входа)", "Optional (for auto-login)"),
                5,
                6
            )

            var authCardBuiltOnce = false
            lateinit var rebuildAuthCard: () -> Unit
            rebuildAuthCard = {
                val animateAuth = authCardBuiltOnce
                authCardBuiltOnce = true
                val totalAuthCards = if (selectedAuth == 2) 5 else 6
                authCardHolder.removeAllViews()
                authCardHolder.addView(
                    makeBakaSuChooseCard(
                        icon = M3Icon.KEY,
                        title = tr("Способ авторизации", "Authentication"),
                        subtitle = null,
                        items = authOptions,
                        selectedIndex = selectedAuth,
                        index = 4,
                        total = totalAuthCards
                    ) { chosen ->
                        val prevAuth = selectedAuth
                        selectedAuth = chosen
                        if (chosen == 1 && (prevAuth != 1 || secretEt.text.isNullOrBlank())) {
                            val latestVault = listSshVaultPrivateKeys()
                            secretEt.setText(latestVault.firstOrNull()?.absolutePath ?: defaultKeyPath)
                        } else if (chosen == 0 && prevAuth == 1 && secretEt.text.toString().startsWith("/")) {
                            secretEt.setText("")
                        }
                        rebuildAuthCard()
                        updateLivePreview()
                    }
                )

                // When SSH Key is selected (selectedAuth == 1), hide the password input field (`secretCard`)
                // and show only the SSH Key Vault selector card!
                // When Password is selected (selectedAuth == 0), show `secretCard` and hide `vaultKeySelectorHolder`!
                when (selectedAuth) {
                    0 -> {
                        if (animateAuth) {
                            animateSectionExpandCollapse(vaultKeySelectorHolder, expand = false, durationMs = 230L)
                            animateSectionExpandCollapse(secretCard, expand = true, durationMs = 250L)
                        } else {
                            vaultKeySelectorHolder.removeAllViews()
                            vaultKeySelectorHolder.visibility = View.GONE
                            secretCard.visibility = View.VISIBLE
                        }
                        secretCard.background = segmentedCardBg(5, 6, uiSurfaceLow, 0, 20f, 5f)
                    }
                    1 -> {
                        vaultKeySelectorHolder.removeAllViews()
                        if (animateAuth) {
                            animateSectionExpandCollapse(secretCard, expand = false, durationMs = 230L)
                        } else {
                            secretCard.visibility = View.GONE
                            vaultKeySelectorHolder.visibility = View.VISIBLE
                        }
                        val vaultKeys = listSshVaultPrivateKeys()
                        val curPath = secretEt.text.toString().trim()
                        val matchedKey = vaultKeys.firstOrNull { it.absolutePath == curPath }
                        val vaultCard = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(16), dp(12), dp(16), dp(12))
                            background = segmentedCardBg(5, 6, uiSurfaceLow, 0, 20f, 5f)
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply {
                                bottomMargin = dp(8)
                            }
                            attachSmoothPressAnimation(this, 0.98f)
                            setOnClickListener {
                                triggerHaptic(0.85f)
                                val latestKeys = listSshVaultPrivateKeys()
                                if (latestKeys.isEmpty()) {
                                    showBakaSuChooseDialog(
                                        title = tr("Хранилище ключей SSH", "SSH Key Vault"),
                                        items = listOf(
                                            tr("Создать ключ Ed25519 автоматически", "Auto-generate Ed25519 key"),
                                            tr("Открыть хранилище ключей SSH…", "Open SSH Key Vault…")
                                        ),
                                        descriptions = listOf(
                                            File(sshVaultDir, "id_ed25519").absolutePath,
                                            tr("Импортировать или создать ключ вручную", "Import or generate key manually")
                                        ),
                                        selectedIndex = 0
                                    ) { actIdx ->
                                        if (actIdx == 0) {
                                            generateSshKeyPairInVault("id_ed25519", "ed25519", "termux@android") { ok, pathOrErr, _ ->
                                                if (ok) {
                                                    selectedAuth = 1
                                                    secretEt.setText(pathOrErr)
                                                    rebuildAuthCard()
                                                    updateLivePreview()
                                                    Toast.makeText(this@showWorkspaceHubDialog, tr("Ключ id_ed25519 создан и выбран", "Key id_ed25519 generated & selected"), Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Toast.makeText(this@showWorkspaceHubDialog, "Error: $pathOrErr", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        } else {
                                            openSshKeyVaultSubPage {
                                                openSshServerSubPage(existing, onSaved)
                                            }
                                        }
                                    }
                                } else {
                                    val titles = latestKeys.map { "${it.name} (${detectSshKeyAlgorithmBadge(it)})" } +
                                        listOf(tr("Открыть хранилище ключей SSH…", "Open SSH Key Vault…"))
                                    val descs = latestKeys.map { it.absolutePath } +
                                        listOf(tr("Создать новый или импортировать ключ", "Create new or import key"))
                                    val selIdx = latestKeys.indexOfFirst { it.absolutePath == secretEt.text.toString().trim() }.coerceAtLeast(0)
                                    showBakaSuChooseDialog(
                                        title = tr("Выберите SSH-ключ", "Select SSH key"),
                                        items = titles,
                                        descriptions = descs,
                                        selectedIndex = selIdx
                                    ) { chosenIdx ->
                                        if (chosenIdx in latestKeys.indices) {
                                            val chosenKey = latestKeys[chosenIdx]
                                            selectedAuth = 1
                                            secretEt.setText(chosenKey.absolutePath)
                                            rebuildAuthCard()
                                            updateLivePreview()
                                        } else {
                                            openSshKeyVaultSubPage {
                                                openSshServerSubPage(existing, onSaved)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        vaultCard.addView(
                            FrameLayout(this).apply {
                                background = tonalBg(uiAccentContainer, dp(12))
                                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                                    marginEnd = dp(14)
                                }
                                addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.KEY, uiAccent, 20f, 2.0f))
                            }
                        )
                        val vCol = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        vCol.addView(TextView(this).apply {
                            text = tr("SSH-ключ", "SSH key")
                            setTextColor(COLOR_TEXT_DIM)
                            typeface = Typeface.DEFAULT_BOLD
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        })
                        vCol.addView(TextView(this).apply {
                            text = when {
                                matchedKey != null -> "${matchedKey.name} (${detectSshKeyAlgorithmBadge(matchedKey)})"
                                curPath.isNotEmpty() -> curPath.substringAfterLast('/')
                                vaultKeys.isNotEmpty() -> tr("Выбрать из хранилища (${vaultKeys.size})", "Choose from vault (${vaultKeys.size})")
                                else -> tr("Создать или импортировать ключ…", "Generate or import key…")
                            }
                            setTextColor(COLOR_TEXT_BRIGHT)
                            typeface = Typeface.MONOSPACE
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                            setPadding(0, dp(3), 0, 0)
                        })
                        vaultCard.addView(vCol)
                        vaultCard.addView(
                            MaterialIconView(this, M3Icon.CHEVRON_RIGHT, uiAccent, 18f, 2.0f).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
                            }
                        )
                        vaultKeySelectorHolder.addView(vaultCard)
                        if (animateAuth) {
                            animateSectionExpandCollapse(vaultKeySelectorHolder, expand = true, durationMs = 250L)
                        }
                    }
                    else -> {
                        if (animateAuth) {
                            animateSectionExpandCollapse(vaultKeySelectorHolder, expand = false, durationMs = 230L)
                            animateSectionExpandCollapse(secretCard, expand = false, durationMs = 230L)
                        } else {
                            vaultKeySelectorHolder.removeAllViews()
                            vaultKeySelectorHolder.visibility = View.GONE
                            secretCard.visibility = View.GONE
                        }
                    }
                }
            }
            rebuildAuthCard()

            form.addView(labelCard)
            form.addView(hostCard)
            form.addView(userCard)
            form.addView(portCard)
            form.addView(authCardHolder)
            form.addView(vaultKeySelectorHolder)
            form.addView(secretCard)

            // Section 3: Port Forwarding & Tunneling (-L, -R, -D, -J)
            form.addView(makeSectionLabel(tr("Проброс портов и туннелирование", "Port forwarding & tunneling")))

            // Quick -L rule builder card
            val lBuilderCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = segmentedCardBg(0, 5, uiSurfaceLow, 0, 20f, 5f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(2)
                }
            }
            fun makeMiniPortField(hintTxt: String, weightVal: Float): EditText {
                return EditText(this).apply {
                    hint = hintTxt
                    setHintTextColor(COLOR_TEXT_DIM)
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setSingleLine(true)
                    background = tonalBg(uiSurfaceContainer, dp(10))
                    setPadding(dp(10), dp(7), dp(10), dp(7))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weightVal).apply {
                        marginEnd = dp(6)
                    }
                }
            }
            val lLocPortEt = makeMiniPortField(tr("Лок. порт", "Local"), 1f)
            val lRemHostEt = makeMiniPortField("127.0.0.1", 1.25f).apply { setText("127.0.0.1") }
            val lRemPortEt = makeMiniPortField(tr("Удал. порт", "Remote"), 1f)
            val (localFwdsCard, localFwdsEt) = makeM3InputCard(M3Icon.SLIDERS, tr("Локальный проброс портов (-L)", "Local port forwarding (-L)"), existing?.localForwards ?: "", "54321:127.0.0.1:54321", 1, 5)
            lBuilderCard.addView(lLocPortEt)
            lBuilderCard.addView(lRemHostEt)
            lBuilderCard.addView(lRemPortEt)
            lBuilderCard.addView(makeExpressiveChip("+ -L", true) {
                val lp = lLocPortEt.text.toString().trim()
                val rh = lRemHostEt.text.toString().trim().ifEmpty { "127.0.0.1" }
                val rp = lRemPortEt.text.toString().trim().ifEmpty { lp }
                if (lp.isNotEmpty() && rp.isNotEmpty()) {
                    val rule = "$lp:$rh:$rp"
                    val cur = localFwdsEt.text.toString().trim()
                    localFwdsEt.setText(if (cur.isEmpty()) rule else "$cur, $rule")
                    lLocPortEt.setText("")
                    lRemPortEt.setText("")
                    updateLivePreview()
                }
            })

            val (remoteFwdsCard, remoteFwdsEt) = makeM3InputCard(M3Icon.SLIDERS, tr("Удалённый проброс портов (-R)", "Remote port forwarding (-R)"), existing?.remoteForwards ?: "", "9000:127.0.0.1:9000", 2, 5)
            val (dynamicPortCard, dynamicPortEt) = makeM3InputCard(M3Icon.PING, tr("Динамический SOCKS5 прокси (-D)", "Dynamic SOCKS5 proxy (-D)"), existing?.dynamicSocksPort ?: "", "1080", 3, 5, isNumeric = true)
            val (jumpHostCard, jumpHostEt) = makeM3InputCard(M3Icon.SERVER, tr("Промежуточный сервер ProxyJump (-J)", "ProxyJump bastion (-J)"), existing?.jumpHost ?: "", "user@bastion:22", 4, 5)

            form.addView(lBuilderCard)
            form.addView(localFwdsCard)
            form.addView(remoteFwdsCard)
            form.addView(dynamicPortCard)
            form.addView(jumpHostCard)

            // Section 4: Optional OpenSSH Flags
            form.addView(makeSectionLabel(tr("Параметры соединения", "Connection options")))

            var keepAliveSec = existing?.keepAliveSec ?: 0
            var useComp = existing?.useCompression ?: false
            var fwdAgent = existing?.forwardAgent ?: false
            var tunnelOnlyN = existing?.tunnelOnlyN ?: false
            var ipv4Only = existing?.ipv4Only ?: false

            val keepAliveValues = intArrayOf(0, 15, 30, 60, 120)
            val keepAliveLabels = listOf(
                tr("Выключено", "Off"),
                tr("Каждые 15 сек", "Every 15s"),
                tr("Каждые 30 сек", "Every 30s"),
                tr("Каждые 60 сек", "Every 60s"),
                tr("Каждые 120 сек", "Every 120s")
            )
            val optionsContainer = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }
            form.addView(optionsContainer)

            lateinit var rebuildSshOptionCards: () -> Unit
            rebuildSshOptionCards = {
                optionsContainer.removeAllViews()
                val kaIdx = keepAliveValues.indexOfFirst { it == keepAliveSec }.let { if (it >= 0) it else 0 }
                optionsContainer.addView(
                    makeBakaSuChooseCard(
                        icon = M3Icon.REFRESH,
                        title = tr("Поддержка соединения (Keep-Alive)", "Keep-alive interval"),
                        subtitle = null,
                        items = keepAliveLabels,
                        selectedIndex = kaIdx,
                        index = 0,
                        total = 5
                    ) { chosen ->
                        keepAliveSec = keepAliveValues[chosen]
                        rebuildSshOptionCards()
                        updateLivePreview()
                    }
                )
                optionsContainer.addView(
                    makeBakaSuSwitchCard(
                        icon = M3Icon.SLIDERS,
                        title = tr("Сжатие трафика (-C)", "Traffic compression (-C)"),
                        subtitle = tr("Ускоряет передачу текста на медленных сетях", "Speeds up text transfer on slow networks"),
                        checked = useComp,
                        index = 1,
                        total = 5
                    ) { isChecked ->
                        useComp = isChecked
                        updateLivePreview()
                    }
                )
                optionsContainer.addView(
                    makeBakaSuSwitchCard(
                        icon = M3Icon.KEY,
                        title = tr("Проброс SSH-агента (-A)", "Forward SSH agent (-A)"),
                        subtitle = tr("Использовать локальные ключи на удалённом сервере", "Use local keys on remote server"),
                        checked = fwdAgent,
                        index = 2,
                        total = 5
                    ) { isChecked ->
                        fwdAgent = isChecked
                        updateLivePreview()
                    }
                )
                optionsContainer.addView(
                    makeBakaSuSwitchCard(
                        icon = M3Icon.TERMINAL,
                        title = tr("Только туннель портов (-N)", "Port forwarding only (-N)"),
                        subtitle = tr("Подключение для проброса портов без запуска оболочки", "Forward ports without opening remote shell"),
                        checked = tunnelOnlyN,
                        index = 3,
                        total = 5
                    ) { isChecked ->
                        tunnelOnlyN = isChecked
                        updateLivePreview()
                    }
                )
                optionsContainer.addView(
                    makeBakaSuSwitchCard(
                        icon = M3Icon.PING,
                        title = tr("Только IPv4 (-4)", "IPv4 only (-4)"),
                        subtitle = tr("Подключаться строго по протоколу IPv4", "Connect exclusively over IPv4"),
                        checked = ipv4Only,
                        index = 4,
                        total = 5
                    ) { isChecked ->
                        ipv4Only = isChecked
                        updateLivePreview()
                    }
                )
            }
            rebuildSshOptionCards()

            // Section 5: Extra Custom Flags & Startup Command
            form.addView(makeSectionLabel(tr("Дополнительно", "Advanced")))
            val (customFlagsCard, customFlagsEt) = makeM3InputCard(M3Icon.EDIT, tr("Дополнительные флаги SSH", "Extra SSH flags"), existing?.customFlags ?: "", tr("Напр. -X или -o StrictHostKeyChecking=no", "e.g. -X or -o StrictHostKeyChecking=no"), 0, 2)
            val (startupCard, startupEt) = makeM3InputCard(M3Icon.TERMINAL, tr("Автозапуск команды при входе", "Startup command"), existing?.startupCommand ?: "", "tmux attach || tmux", 1, 2)
            form.addView(customFlagsCard)
            form.addView(startupCard)

            importCard.addView(makeExpressiveChip(tr("Файл / Ключ", "File / Key"), false) {
                launchSystemFilePickerForImport { uri ->
                    Thread {
                        try {
                            val fileName = queryUriDisplayName(uri)
                            val text = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                            if (fileName.endsWith(".xml", ignoreCase = true) || text.contains("<FileZilla", ignoreCase = true) || text.contains("<Server>", ignoreCase = true)) {
                                val parsedLines = nativeStageKeyOrParseFileZillaXml(text, true).lines().filter { it.isNotBlank() }
                                val first = parsedLines.firstOrNull()?.split("\t")
                                if (first != null && first.size >= 6) {
                                    safeRunOnUiThread {
                                        labelEt.setText(first[0])
                                        hostEt.setText(first[1])
                                        portEt.setText(first[2])
                                        userEt.setText(first[3])
                                        selectedAuth = first[4].toIntOrNull() ?: 0
                                        secretEt.setText(first[5])
                                        rebuildAuthCard()
                                        updateLivePreview()
                                        Toast.makeText(this@showWorkspaceHubDialog, tr("Импортирован профиль из $fileName", "Imported profile from $fileName"), Toast.LENGTH_SHORT).show()
                                    }
                                }
                            } else {
                                val stagedPath = nativeStageKeyOrParseFileZillaXml(text, false)
                                if (stagedPath.isNotEmpty()) {
                                    safeRunOnUiThread {
                                        selectedAuth = 1
                                        secretEt.setText(stagedPath)
                                        rebuildAuthCard()
                                        updateLivePreview()
                                        Toast.makeText(this@showWorkspaceHubDialog, tr("Ключ сохранён в хранилище: $stagedPath", "Key saved in vault: $stagedPath"), Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    safeRunOnUiThread {
                                        Toast.makeText(this@showWorkspaceHubDialog, tr("Не удалось распознать приватный ключ", "Unrecognized private key format"), Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        } catch (e: Throwable) {
                            safeRunOnUiThread {
                                Toast.makeText(this@showWorkspaceHubDialog, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }.start()
                }
            })
            importCard.addView(makeExpressiveChip(tr("Разобрать", "Parse"), true) {
                val rawCmd = rawCmdEt.text.toString().trim()
                if (rawCmd.isNotEmpty()) {
                    val parsed = nativeParseSshCommand(rawCmd).split("\t")
                    if (parsed.size >= 13) {
                        if (parsed[0].isNotEmpty()) hostEt.setText(parsed[0])
                        if (parsed[1].isNotEmpty()) portEt.setText(parsed[1])
                        if (parsed[2].isNotEmpty()) userEt.setText(parsed[2])
                        if (parsed[3].isNotEmpty()) localFwdsEt.setText(parsed[3])
                        if (parsed[4].isNotEmpty()) remoteFwdsEt.setText(parsed[4])
                        if (parsed[5].isNotEmpty()) dynamicPortEt.setText(parsed[5])
                        if (parsed[6].isNotEmpty()) jumpHostEt.setText(parsed[6])
                        if (parsed[7].isNotEmpty()) {
                            selectedAuth = 1
                            secretEt.setText(parsed[7])
                            rebuildAuthCard()
                        }
                        tunnelOnlyN = parsed[8] == "1"
                        useComp = parsed[9] == "1"
                        fwdAgent = parsed[10] == "1"
                        ipv4Only = parsed[11] == "1"
                        if (parsed[12].isNotEmpty()) customFlagsEt.setText(parsed[12])
                        rebuildSshOptionCards()
                        updateLivePreview()
                    }
                }
            })
            form.addView(importCard, 2)

            fun buildDraftProfile(): SshServerProfile {
                val hostVal = hostEt.text.toString().trim()
                val userVal = userEt.text.toString().trim().ifEmpty { "root" }
                val portVal = portEt.text.toString().trim().toIntOrNull()?.coerceIn(1, 65535) ?: 22
                val labelVal = labelEt.text.toString().trim().ifEmpty {
                    if (hostVal.isNotEmpty()) "$userVal@$hostVal" else tr("SSH-сервер", "SSH Server")
                }
                return SshServerProfile(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    label = labelVal,
                    host = hostVal,
                    port = portVal,
                    username = userVal,
                    authType = selectedAuth,
                    secretOrKeyPath = secretEt.text.toString(),
                    startupCommand = startupEt.text.toString().trim(),
                    useCompression = useComp,
                    forwardAgent = fwdAgent,
                    localForwards = localFwdsEt.text.toString().trim(),
                    remoteForwards = remoteFwdsEt.text.toString().trim(),
                    dynamicSocksPort = dynamicPortEt.text.toString().trim(),
                    jumpHost = jumpHostEt.text.toString().trim(),
                    keepAliveSec = keepAliveSec,
                    tunnelOnlyN = tunnelOnlyN,
                    ipv4Only = ipv4Only,
                    customFlags = customFlagsEt.text.toString().trim()
                )
            }

            updateLivePreview = {
                val draft = buildDraftProfile()
                val shownHost = draft.host.ifEmpty { "ip" }
                previewTv.text = buildSshCommandViaCpp26(draft.copy(host = shownHost), withAskPass = false)
            }
            updateLivePreview()

            saveProfileAction = {
                val profile = buildDraftProfile()
                if (profile.host.isEmpty()) {
                    Toast.makeText(this, tr("Укажите адрес сервера (Host / IP)", "Specify server Host / IP"), Toast.LENGTH_SHORT).show()
                } else {
                    val list = loadSshServers()
                    val idx = list.indexOfFirst { it.id == profile.id }
                    if (idx >= 0) list[idx] = profile else list.add(profile)
                    saveSshServers(list)
                    closeSubPage()
                    onSaved()
                }
            }
        }
    }
    openSshServerSubPageRef = ::openSshServerSubPage

    fun pingServerAsync(srv: SshServerProfile, badgeTv: TextView?) {
        badgeTv?.text = tr("Пинг…", "Ping…")
        badgeTv?.setTextColor(COLOR_TEXT_DIM)
        Thread {
            val rtt = nativePingHostMs(srv.host, srv.port, 2200)
            serverPingCacheMs[srv.id] = rtt
            safeRunOnUiThread {
                if (badgeTv != null) {
                    if (rtt >= 0) {
                        badgeTv.text = "$rtt ${tr("мс", "ms")}"
                        val col = when {
                            rtt < 85 -> COLOR_PING_GOOD
                            rtt < 200 -> COLOR_PING_WARN
                            else -> COLOR_ROOT
                        }
                        badgeTv.setTextColor(col)
                    } else {
                        badgeTv.text = tr("Не в сети", "Offline")
                        badgeTv.setTextColor(COLOR_ROOT)
                    }
                }
            }
        }.start()
    }

    fun renderServersTab() {
        contentFrame.removeAllViews()
        animateAosp17PageTransition(contentFrame, forward = activeTab >= previousTab)

        val servers = loadSshServers()
        val pingBadgeViews = HashMap<String, TextView>()

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val listCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(108))
        }
        scroll.addView(listCol)

        val ptrLayout = BakaSuPullToRefreshLayout(this, scroll) { finishPtr ->
            if (servers.isEmpty()) {
                finishPtr()
            } else {
                var remaining = servers.size
                for (s in servers) {
                    val badgeTv = pingBadgeViews[s.id]
                    badgeTv?.text = tr("Пинг…", "Ping…")
                    badgeTv?.setTextColor(COLOR_TEXT_DIM)
                    Thread {
                        val rtt = nativePingHostMs(s.host, s.port, 2200)
                        serverPingCacheMs[s.id] = rtt
                        safeRunOnUiThread {
                            if (badgeTv != null) {
                                if (rtt >= 0) {
                                    badgeTv.text = "$rtt ${tr("мс", "ms")}"
                                    val col = when {
                                        rtt < 85 -> COLOR_PING_GOOD
                                        rtt < 200 -> COLOR_PING_WARN
                                        else -> COLOR_ROOT
                                    }
                                    badgeTv.setTextColor(col)
                                } else {
                                    badgeTv.text = tr("Не в сети", "Offline")
                                    badgeTv.setTextColor(COLOR_ROOT)
                                }
                            }
                            remaining--
                            if (remaining <= 0) {
                                finishPtr()
                            }
                        }
                    }.start()
                }
            }
        }
        contentFrame.addView(
            ptrLayout,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )

        if (servers.isEmpty()) {
            val emptyBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(24), dp(38), dp(24), dp(38))
                background = tonalBg(uiSurfaceLow, dp(24))
            }
            emptyBox.addView(
                FrameLayout(this).apply {
                    background = tonalBg(uiAccentContainer, dp(16))
                    layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                        bottomMargin = dp(12)
                    }
                    addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.SERVER, uiAccent, 26f, 2.1f))
                }
            )
            emptyBox.addView(TextView(this).apply {
                text = tr("Нет сохранённых SSH-серверов", "No saved SSH servers")
                gravity = Gravity.CENTER
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            })
            emptyBox.addView(TextView(this).apply {
                text = tr(
                    "Используйте нижнюю панель, чтобы открыть хранилище «SSH-ключи» или добавить новый сервер.",
                    "Use the bottom dock to open the 'SSH Keys' vault or add a new SSH server."
                )
                gravity = Gravity.CENTER
                setTextColor(COLOR_TEXT_DIM)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(0, dp(6), 0, 0)
            })
            listCol.addView(emptyBox)
        } else {
            for ((idx, srv) in servers.withIndex()) {
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(16), dp(14), dp(14), dp(14))
                    background = segmentedCardBg(idx, servers.size, uiSurfaceLow, 0, 24f, 5f)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = if (idx < servers.size - 1) dp(3) else dp(12)
                    }
                    attachSmoothPressAnimation(this, 0.985f)
                    setOnClickListener {
                        triggerHaptic(0.9f)
                        connectToSshServerInTerminal(srv, dlg)
                    }
                }

                // Top Row: Server Icon + Full Unclipped Label & Host:Port + More Menu
                val topRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }

                topRow.addView(
                    FrameLayout(this).apply {
                        background = tonalBg(uiAccentContainer, dp(14))
                        layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply {
                            marginEnd = dp(12)
                        }
                        addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.SERVER, uiAccent, 21f, 2.0f))
                    }
                )

                val infoCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(8)
                    }
                }
                infoCol.addView(TextView(this).apply {
                    text = srv.label
                    setSingleLine(true)
                    ellipsize = TextUtils.TruncateAt.END
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                })
                infoCol.addView(TextView(this).apply {
                    text = "${srv.username}@${srv.host}" + (if (srv.port != 22) ":${srv.port}" else "")
                    setSingleLine(true)
                    ellipsize = TextUtils.TruncateAt.MIDDLE
                    setTextColor(COLOR_TEXT_DIM)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f)
                    setPadding(0, dp(2), 0, 0)
                })
                topRow.addView(infoCol)

                val cachedPing = serverPingCacheMs[srv.id]
                val pingTv = TextView(this).apply {
                    setSingleLine(true)
                    maxLines = 1
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    if (cachedPing == null) {
                        text = tr("Пинг", "Ping")
                        setTextColor(COLOR_TEXT_BRIGHT)
                    } else if (cachedPing >= 0) {
                        text = "$cachedPing ${tr("мс", "ms")}"
                        setTextColor(if (cachedPing < 85) COLOR_PING_GOOD else if (cachedPing < 200) COLOR_PING_WARN else COLOR_ROOT)
                    } else {
                        text = tr("Оффлайн", "Offline")
                        setTextColor(COLOR_ROOT)
                    }
                }
                pingBadgeViews[srv.id] = pingTv

                topRow.addView(
                    FrameLayout(this).apply {
                        background = tonalBg(uiSurfaceContainer, dp(12))
                        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                        addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.MORE_VERT, COLOR_TEXT_BRIGHT, 19.5f))
                        attachSmoothPressAnimation(this, 0.90f)
                        setOnClickListener {
                            triggerHaptic(0.85f)
                            val (mDlg, mSheet) = createExpressiveDialog(390)
                            mSheet.addView(TextView(this@showWorkspaceHubDialog).apply {
                                text = srv.label
                                setTextColor(COLOR_TEXT_BRIGHT)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
                                typeface = Typeface.DEFAULT_BOLD
                                setPadding(dp(4), 0, dp(4), dp(2))
                            })
                            mSheet.addView(TextView(this@showWorkspaceHubDialog).apply {
                                text = buildSshCommandViaCpp26(srv, withAskPass = false)
                                setTextColor(uiAccent)
                                typeface = Typeface.MONOSPACE
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                                setPadding(dp(4), 0, dp(4), dp(10))
                            })
                            val actions = listOf(
                                Triple(M3Icon.TERMINAL, tr("Подключиться", "Connect")) {
                                    connectToSshServerInTerminal(srv, dlg)
                                },
                                Triple(M3Icon.FOLDER, tr("Открыть SFTP", "Open SFTP")) {
                                    activeSftpServer = srv
                                    remoteCurrentPath = if (srv.username == "root") "/root" else "/home/${srv.username}"
                                    previousTab = activeTab
                                    activeTab = 1
                                    renderActiveTab()
                                },
                                Triple(M3Icon.EDIT, tr("Изменить", "Edit")) {
                                    openSshServerSubPage(srv) { renderServersTab() }
                                },
                                Triple(M3Icon.PING, tr("Пингануть сервер", "Ping server")) {
                                    pingServerAsync(srv, pingTv)
                                },
                                Triple(M3Icon.COPY, tr("Скопировать команду", "Copy command")) {
                                    copyToClipboard(buildSshCommandViaCpp26(srv, withAskPass = false), true)
                                },
                                Triple(M3Icon.TRASH, tr("Удалить сервер", "Delete server")) {
                                    val updated = loadSshServers().filter { it.id != srv.id }
                                    saveSshServers(updated)
                                    if (activeSftpServer?.id == srv.id) activeSftpServer = null
                                    renderServersTab()
                                }
                            )
                            for ((aIdx, act) in actions.withIndex()) {
                                val isDel = (act.first == M3Icon.TRASH)
                                val row = LinearLayout(this@showWorkspaceHubDialog).apply {
                                    orientation = LinearLayout.HORIZONTAL
                                    gravity = Gravity.CENTER_VERTICAL
                                    setPadding(dp(12), dp(11), dp(12), dp(11))
                                    background = segmentedCardBg(aIdx, actions.size, uiSurfaceLow, 0, 16f, 4f)
                                    layoutParams = LinearLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.WRAP_CONTENT
                                    ).apply {
                                        bottomMargin = dp(2)
                                    }
                                    attachSmoothPressAnimation(this, 0.97f)
                                    setOnClickListener {
                                        triggerHaptic(0.8f)
                                        mDlg.dismiss()
                                        act.third()
                                    }
                                }
                                row.addView(
                                    FrameLayout(this@showWorkspaceHubDialog).apply {
                                        background = tonalBg(
                                            if (isDel) COLOR_ROOT_CONTAINER else uiAccentContainer,
                                            dp(10)
                                        )
                                        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                                            marginEnd = dp(12)
                                        }
                                        addView(
                                            MaterialIconView(
                                                this@showWorkspaceHubDialog,
                                                act.first,
                                                if (isDel) COLOR_ROOT else uiAccent,
                                                18.5f,
                                                2.0f
                                            )
                                        )
                                    }
                                )
                                row.addView(TextView(this@showWorkspaceHubDialog).apply {
                                    text = act.second
                                    setTextColor(if (isDel) COLOR_ROOT else COLOR_TEXT_BRIGHT)
                                    typeface = if (isDel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                                })
                                mSheet.addView(row)
                            }
                            mDlg.show()
                        }
                    }
                )
                card.addView(topRow)

                // Bottom Row: Auth & Port-Forward Badges on Left + Connected Ping & SFTP Buttons on Right
                val bottomRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(10), 0, 0)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }

                val badgeScroll = HorizontalScrollView(this).apply {
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = View.OVER_SCROLL_NEVER
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(8)
                    }
                }
                val badgeRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                fun makeMiniBadge(txt: String) = TextView(this).apply {
                    text = txt
                    setSingleLine(true)
                    maxLines = 1
                    setTextColor(uiAccent)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    background = tonalBg(uiAccentContainer, dp(8))
                    setPadding(dp(9), dp(4), dp(9), dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = dp(5)
                    }
                }
                badgeRow.addView(makeMiniBadge(when (srv.authType) {
                    0 -> tr("Пароль", "Pass")
                    1 -> {
                        val kName = srv.secretOrKeyPath.substringAfterLast('/').ifEmpty { tr("Ключ", "Key") }
                        "🔑 $kName"
                    }
                    else -> "Agent"
                }))
                if (srv.localForwards.isNotBlank()) {
                    badgeRow.addView(makeMiniBadge("-L ${srv.localForwards}"))
                }
                if (srv.remoteForwards.isNotBlank()) {
                    badgeRow.addView(makeMiniBadge("-R ${srv.remoteForwards}"))
                }
                if (srv.dynamicSocksPort.isNotBlank()) {
                    badgeRow.addView(makeMiniBadge("-D ${srv.dynamicSocksPort}"))
                }
                badgeScroll.addView(badgeRow)
                bottomRow.addView(badgeScroll)

                // Connected M3 Expressive Action Group for [Ping | Файлы]
                val actionsGroup = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = tonalBg(uiSurfaceContainer, dp(16))
                    setPadding(dp(3), dp(3), dp(3), dp(3))
                }

                val pingPill = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    minimumWidth = dp(76)
                    background = makeConnectedSegmentDrawable(uiSurfaceHigh, dpF(13f), dpF(4f))
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = dp(2)
                    }
                    attachSmoothPressAnimation(this, 0.93f)
                    setOnClickListener {
                        triggerHaptic(0.85f)
                        pingServerAsync(srv, pingTv)
                    }
                }
                pingPill.addView(
                    MaterialIconView(this, M3Icon.PING, uiAccent, 15f, 1.95f).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply {
                            marginEnd = dp(5)
                        }
                    }
                )
                pingPill.addView(pingTv)
                actionsGroup.addView(pingPill)

                val sftpPill = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    background = makeConnectedSegmentDrawable(uiAccentContainer, dpF(4f), dpF(13f))
                    setPadding(dp(12), dp(6), dp(13), dp(6))
                    attachSmoothPressAnimation(this, 0.93f)
                    setOnClickListener {
                        triggerHaptic(0.9f)
                        activeSftpServer = srv
                        remoteCurrentPath = if (srv.username == "root") "/root" else "/home/${srv.username}"
                        previousTab = activeTab
                        activeTab = 1
                        renderActiveTab()
                    }
                }
                sftpPill.addView(
                    MaterialIconView(this, M3Icon.FOLDER, uiAccent, 14.5f, 2.0f).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply {
                            marginEnd = dp(5)
                        }
                    }
                )
                sftpPill.addView(TextView(this).apply {
                    text = "SFTP"
                    setSingleLine(true)
                    setTextColor(uiOnAccentContainer)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                })
                actionsGroup.addView(sftpPill)

                bottomRow.addView(actionsGroup)
                card.addView(bottomRow)
                listCol.addView(card)
            }
        }

        // Item 6 & Item 7: Unified Material 3 Expressive Floating Bottom Dock
        // Eliminates the empty space at the top of the SSH tab and places
        // [ 📡 Пинг | 🔑 SSH-ключи | ＋ ] in a convenient centered floating capsule!
        val sshBottomDockWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            clipChildren = false
            clipToPadding = false
            setPadding(dp(24), dp(4), dp(24), dp(24))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            )
        }
        val sshFloatingDock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeM3FloatingSurfaceDrawable(dp(32), tintWithAccent = false)
            elevation = dpF(12f)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }

        val dockBtnH = dp(46)
        val dockOuterR = dockBtnH * 0.5f
        val dockInnerR = dpF(8f)
        val dockBaseWidths = floatArrayOf(dpF(50f), dpF(132f), dpF(58f))
        val dockPressProg = FloatArray(3)
        val dockPressAnims = arrayOfNulls<ValueAnimator>(3)
        val dockViews = ArrayList<LinearLayout>(3)
        val dockBgs = ArrayList<GradientDrawable>(3)

        fun updateSshDockGeometry() {
            val delta = FloatArray(3)
            val expMax = dpF(12f)
            for (i in 0 until 3) {
                val p = dockPressProg[i]
                if (p <= 0.001f) continue
                val e = expMax * p
                when (i) {
                    0 -> {
                        delta[0] += e
                        delta[1] -= e
                    }
                    1 -> {
                        delta[1] += e
                        delta[0] -= e * 0.5f
                        delta[2] -= e * 0.5f
                    }
                    2 -> {
                        delta[2] += e
                        delta[1] -= e
                    }
                }
            }
            for (i in 0 until 3) {
                val m = safeClamp(dockPressProg[i], 0f, 1f)
                val restL = if (i == 0) dockOuterR else dockInnerR
                val restR = if (i == 2) dockOuterR else dockInnerR
                val curL = restL + (dockOuterR - restL) * m
                val curR = restR + (dockOuterR - restR) * m
                val baseFill = when (i) {
                    2 -> uiAccent
                    1 -> uiAccentContainer
                    else -> blendColor(uiSurfaceHigh, uiAccentContainer, 0.28f)
                }
                val pressedFill = when (i) {
                    2 -> blendColor(uiAccent, COLOR_TEXT_BRIGHT, 0.16f)
                    else -> uiAccentContainer
                }
                dockBgs[i].setColor(blendColor(baseFill, pressedFill, m))
                dockBgs[i].cornerRadii = floatArrayOf(curL, curL, curR, curR, curR, curR, curL, curL)
                val wPx = (dockBaseWidths[i] + delta[i]).roundToInt().coerceAtLeast(dp(38))
                val lp = dockViews[i].layoutParams as LinearLayout.LayoutParams
                if (lp.width != wPx) {
                    lp.width = wPx
                    dockViews[i].layoutParams = lp
                }
            }
        }

        data class SshDockSpec(val icon: M3Icon, val label: String?, val tint: Int, val onClick: () -> Unit)
        val dockSpecs = listOf(
            SshDockSpec(M3Icon.PING, null, COLOR_TEXT_BRIGHT) {
                if (servers.isEmpty()) {
                    Toast.makeText(this, tr("Нет серверов для пинга", "No servers to ping"), Toast.LENGTH_SHORT).show()
                } else {
                    for (s in servers) {
                        pingServerAsync(s, pingBadgeViews[s.id])
                    }
                }
            },
            SshDockSpec(M3Icon.KEY, tr("SSH-ключи", "SSH Keys"), uiOnAccentContainer) {
                openSshKeyVaultSubPage { renderServersTab() }
            },
            SshDockSpec(M3Icon.ADD, null, uiSurface) {
                openSshServerSubPage(null) { renderServersTab() }
            }
        )

        for ((dIdx, spec) in dockSpecs.withIndex()) {
            val bg = makeConnectedSegmentDrawable(uiSurfaceHigh, dockOuterR, dockOuterR)
            dockBgs.add(bg)
            var downMs = 0L
            fun animateDockHold(holding: Boolean) {
                dockPressAnims[dIdx]?.cancel()
                val startP = dockPressProg[dIdx]
                val targetP = if (holding) 1f else 0f
                dockPressAnims[dIdx] = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = if (holding) 120L else 300L
                    interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                    addUpdateListener { va ->
                        val t = safeClamp(va.animatedValue as Float, 0f, 1f)
                        dockPressProg[dIdx] = startP + (targetP - startP) * t
                        updateSshDockGeometry()
                    }
                    start()
                }
            }
            val relTask = Runnable { animateDockHold(false) }

            val btn = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                background = bg
                layoutParams = LinearLayout.LayoutParams(dockBaseWidths[dIdx].roundToInt(), dockBtnH).apply {
                    if (dIdx < 2) marginEnd = dp(3)
                }
                addView(
                    MaterialIconView(
                        this@showWorkspaceHubDialog,
                        spec.icon,
                        spec.tint,
                        if (dIdx == 2) 23f else 20f,
                        2.15f
                    ).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(21), dp(21)).apply {
                            if (!spec.label.isNullOrEmpty()) marginEnd = dp(7)
                        }
                    }
                )
                if (!spec.label.isNullOrEmpty()) {
                    addView(TextView(this@showWorkspaceHubDialog).apply {
                        text = spec.label
                        setSingleLine(true)
                        setTextColor(spec.tint)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.8f)
                    })
                }
                setOnTouchListener { v, ev ->
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            v.removeCallbacks(relTask)
                            downMs = SystemClock.uptimeMillis()
                            triggerHaptic(0.85f)
                            animateDockHold(true)
                            false
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            val held = SystemClock.uptimeMillis() - downMs
                            if (held < 115L) {
                                v.postDelayed(relTask, (115L - held).coerceIn(35L, 100L))
                            } else {
                                relTask.run()
                            }
                            false
                        }
                        else -> false
                    }
                }
                setOnClickListener {
                    spec.onClick()
                }
            }
            dockViews.add(btn)
            sshFloatingDock.addView(btn)
        }
        updateSshDockGeometry()
        sshBottomDockWrap.addView(sshFloatingDock)
        contentFrame.addView(sshBottomDockWrap)
    }

    // TAB 1: High-Speed Asynchronous SFTP & File Explorer
    fun listLocalEntriesViaCpp26(dir: File, depth: Int = 0): List<SftpItemEntry> {
        val raw = nativeListLocalDir(
            dir.absolutePath,
            sftpShowHidden,
            ""
        )
        if (raw.isEmpty()) return emptyList()
        val out = ArrayList<SftpItemEntry>()
        for (line in raw.lineSequence()) {
            if (line.isEmpty()) continue
            val parts = line.split("\t")
            if (parts.size >= 6) {
                val name = parts[0]
                val fullPath = parts[1]
                val isDir = parts[2] == "1"
                val sizeB = parts[3].toLongOrNull() ?: 0L
                val mtime = parts[4].toLongOrNull() ?: 0L
                val perms = parts[5]
                val isExp = isDir && sftpTreeMode && expandedTreePaths.contains(fullPath)
                out.add(
                    SftpItemEntry(
                        name = name,
                        path = fullPath,
                        isDirectory = isDir,
                        sizeBytes = sizeB,
                        modifiedEpochMs = mtime,
                        permissions = perms,
                        depth = depth,
                        isExpanded = isExp
                    )
                )
                if (isExp && depth < 5) {
                    out.addAll(listLocalEntriesViaCpp26(File(fullPath), depth + 1))
                }
            }
        }
        return out
    }

    // Ultra-fast single-pass remote SFTP directory listing powered by C++26 nativeListRemoteSftpDir
    fun listRemoteSftpEntriesViaCpp26(
        server: SshServerProfile,
        remoteDir: String,
        showHiddenFlag: Boolean,
        searchQueryStr: String
    ): Triple<String?, String, List<SftpItemEntry>> {
        val raw = nativeListRemoteSftpDir(
            server.host,
            server.port,
            server.username,
            server.authType,
            server.secretOrKeyPath,
            server.jumpHost,
            remoteDir,
            showHiddenFlag,
            searchQueryStr
        )
        if (!raw.startsWith("OK\n")) {
            val errTxt = raw.removePrefix("ERR\n").trim()
            return Triple(
                errTxt.ifEmpty { tr("Не удалось подключиться по SFTP/SSH", "Failed to connect via SFTP/SSH") },
                remoteDir,
                emptyList()
            )
        }
        val lines = raw.removePrefix("OK\n").split("\n")
        val resolvedDir = if (lines.isNotEmpty() && lines[0].isNotBlank()) lines[0].trim() else remoteDir
        val items = ArrayList<SftpItemEntry>()
        for (i in 1 until lines.size) {
            val line = lines[i]
            if (line.isBlank()) continue
            val parts = line.split("\t")
            if (parts.size >= 6) {
                items.add(
                    SftpItemEntry(
                        name = parts[0],
                        path = parts[1],
                        isDirectory = parts[2] == "1",
                        sizeBytes = parts[3].toLongOrNull() ?: 0L,
                        modifiedEpochMs = parts[4].toLongOrNull() ?: 0L,
                        permissions = parts[5]
                    )
                )
            }
        }
        return Triple(null, resolvedDir, items)
    }

    fun renderSftpTab(animateTab: Boolean = false, forceRemoteRefresh: Boolean = false) {
        contentFrame.removeAllViews()
        if (animateTab) animateAosp17PageTransition(contentFrame, forward = activeTab >= previousTab)

        val mainSftpCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        contentFrame.addView(mainSftpCol)

        fun computeSftpSourceIdx(): Int = currentSftpSourceCode()

        fun currentActivePathStr(): String =
            if (activeSftpServer == null) localCurrentDir.absolutePath else remoteCurrentPath

        lateinit var rebuildBreadcrumbs: (Boolean) -> Unit
        lateinit var rebuildClipBanner: () -> Unit
        lateinit var populateEntriesIntoRowsCol: (String?, List<SftpItemEntry>) -> Unit
        lateinit var refreshSftpListInPlace: (Boolean, (() -> Unit)?) -> Unit
        lateinit var openMaterialCreateItemSheet: () -> Unit
        lateinit var openMaterialImportSheet: () -> Unit

        fun updateSourceBarSelection(newIdx: Int, animate: Boolean) {
            prevSftpSourceIdx = newIdx
            rebuildUniversalTermPill(animate)
        }

        // Item 8: Clean single breadcrumb path row directly below top navigation
        // (no redundant Home/Usr/Storage source bar sandwich!)
        val bcScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipChildren = false
            clipToPadding = false
            setPadding(dp(14), dp(6), dp(14), dp(6))
        }
        val bcContainer = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }
        val bcSlidingPill = View(this).apply {
            background = makeLiquidGlassPillDrawable(uiAccentContainer, dp(10))
            layoutParams = FrameLayout.LayoutParams(0, 0)
        }
        val bcRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(1), dp(2), dp(1), dp(2))
        }
        bcContainer.addView(bcSlidingPill)
        bcContainer.addView(bcRow)
        bcScroll.addView(bcContainer)
        mainSftpCol.addView(bcScroll)

        var prevBreadcrumbPaths: List<String> = emptyList()

        rebuildBreadcrumbs = { animateChips ->
            val hadPrevPill = bcSlidingPill.width > 0
            bcRow.removeAllViews()
            val activePathStr = currentActivePathStr()
            val parts = activePathStr.split("/").filter { it.isNotEmpty() }
            val segments = ArrayList<Pair<String, String>>()
            segments.add("/" to "/")
            var built = ""
            for (p in parts) {
                built += "/$p"
                segments.add(p to built)
            }

            var commonPrefixCount = 0
            while (
                commonPrefixCount < segments.size &&
                commonPrefixCount < prevBreadcrumbPaths.size &&
                segments[commonPrefixCount].second == prevBreadcrumbPaths[commonPrefixCount]
            ) {
                commonPrefixCount++
            }
            prevBreadcrumbPaths = segments.map { it.second }

            var lastChipView: TextView? = null

            for ((idx, seg) in segments.withIndex()) {
                val isLast = (idx == segments.lastIndex)
                val isNewlyAddedSegment = animateChips && idx >= commonPrefixCount

                if (idx > 0) {
                    val sepTv = TextView(this).apply {
                        text = "›"
                        setTextColor(COLOR_TEXT_DIM)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                        setPadding(dp(4), 0, dp(4), 0)
                    }
                    if (isNewlyAddedSegment) {
                        val relIdx = (idx - commonPrefixCount).coerceAtLeast(0)
                        sepTv.alpha = 0f
                        sepTv.translationX = -dpF(6f)
                        animEngine.morph(sepTv, alpha = 1f, tx = 0f, durationMs = 200L, delayMs = (relIdx * 20L).coerceAtMost(80L), interp = aosp17SpatialInterpolator)
                    }
                    bcRow.addView(sepTv)
                }
                val segChip = TextView(this).apply {
                    text = seg.first
                    setSingleLine(true)
                    typeface = if (isLast) Typeface.DEFAULT_BOLD else Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    if (isLast) {
                        setTextColor(uiOnAccentContainer)
                        background = null
                        setPadding(dp(12), dp(5), dp(12), dp(5))
                    } else {
                        setTextColor(COLOR_TEXT)
                        background = tonalBg(uiSurfaceContainer, dp(10))
                        setPadding(dp(10), dp(5), dp(10), dp(5))
                    }
                    if (isNewlyAddedSegment) {
                        val relIdx = (idx - commonPrefixCount).coerceAtLeast(0)
                        alpha = 0f
                        translationX = -dpF(10f)
                        scaleX = 0.88f
                        scaleY = 0.88f
                        animEngine.morph(this, alpha = 1f, tx = 0f, sx = 1f, sy = 1f, durationMs = 220L, delayMs = (relIdx * 22L).coerceAtMost(90L), interp = aosp17SpatialInterpolator)
                    }
                    attachSmoothPressAnimation(this, 0.94f)
                    setOnClickListener {
                        triggerHaptic(0.75f)
                        if (isLast) {
                            val (pDlg, pSheet) = createExpressiveDialog(390)
                            pSheet.addView(TextView(this@showWorkspaceHubDialog).apply {
                                text = tr("Перейти по пути (поддерживается root /)", "Go to path (supports root /)")
                                setTextColor(COLOR_TEXT_BRIGHT)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                                typeface = Typeface.DEFAULT_BOLD
                                setPadding(0, 0, 0, dp(8))
                            })
                            val pathEt = EditText(this@showWorkspaceHubDialog).apply {
                                setText(activePathStr)
                                setTextColor(COLOR_TEXT_BRIGHT)
                                typeface = Typeface.MONOSPACE
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                                setSingleLine(true)
                                background = tonalBg(uiSurfaceLow, dp(12))
                                setPadding(dp(12), dp(9), dp(12), dp(9))
                            }
                            pSheet.addView(pathEt)
                            val bRow = LinearLayout(this@showWorkspaceHubDialog).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.END
                                setPadding(0, dp(12), 0, 0)
                            }
                            bRow.addView(makeExpressiveChip(tr("Отмена", "Cancel"), false) { pDlg.dismiss() })
                            bRow.addView(makeExpressiveChip(tr("Перейти", "Go"), true) {
                                val target = pathEt.text.toString().trim()
                                if (target.isNotEmpty()) {
                                    sftpTransitionDir = 1
                                    if (activeSftpServer == null) {
                                        localCurrentDir = File(target)
prefs.edit().putString(KEY_SFTP_LAST_SAVED_PATH, localCurrentDir.absolutePath).apply()
                                    } else {
                                        remoteCurrentPath = target
                                    }
                                    updateSourceBarSelection(computeSftpSourceIdx(), animate = true)
                                    rebuildBreadcrumbs(true)
                                    refreshSftpListInPlace(false, null)
                                }
                                pDlg.dismiss()
                            })
                            pSheet.addView(bRow)
                            pDlg.show()
                        } else if (activeSftpServer == null) {
                            sftpTransitionDir = -1
                            localCurrentDir = File(seg.second)
prefs.edit().putString(KEY_SFTP_LAST_SAVED_PATH, localCurrentDir.absolutePath).apply()
                            updateSourceBarSelection(computeSftpSourceIdx(), animate = true)
                            rebuildBreadcrumbs(true)
                            refreshSftpListInPlace(false, null)
                        } else {
                            sftpTransitionDir = -1
                            remoteCurrentPath = seg.second
                            rebuildBreadcrumbs(true)
                            refreshSftpListInPlace(false, null)
                        }
                    }
                }
                if (isLast) lastChipView = segChip
                bcRow.addView(segChip)
            }

            bcRow.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (bcRow.viewTreeObserver.isAlive) {
                        bcRow.viewTreeObserver.removeOnPreDrawListener(this)
                    }
                    val targetChip = lastChipView ?: return true
                    bcSlidingPill.translationY = (bcRow.top + targetChip.top).toFloat()
                    animateLiquidSegmentedPill(
                        pillView = bcSlidingPill,
                        parentOuter = bcContainer,
                        targetTab = targetChip,
                        animate = animateChips && hadPrevPill
                    )
                    val scrollTargetX = (targetChip.left + targetChip.width - bcScroll.width + dp(28)).coerceAtLeast(0)
                    if (animateChips) {
                        bcScroll.smoothScrollTo(scrollTargetX, 0)
                    } else {
                        bcScroll.scrollTo(scrollTargetX, 0)
                    }
                    return true
                }
            })
        }

        // Item 8 & Item 9: Selection & clipboard tools are integrated into the right-expanding "Терминал" capsule!
        rebuildClipBanner = {
            if (selectedSftpPaths.isEmpty()) {
                trashConfirmExpanded = false
            }
            rebuildUniversalTermPill(true)
        }

        val listScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val rowsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(104))
        }
        listScroll.addView(rowsCol)

        val ptrSftp = BakaSuPullToRefreshLayout(this, listScroll) { finishPtr ->
            refreshSftpListInPlace(true, finishPtr)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        mainSftpCol.addView(ptrSftp)

        fun parseOctalFromPermissionsString(perms: String, isDir: Boolean): String =
            nativeConvertChmodInfo(perms, isDir, -1).substringBefore('\t')

        fun octalToSymbolicString(octal: String, isDir: Boolean): String =
            nativeConvertChmodInfo(octal, isDir, -1).split('\t').getOrElse(1) { if (isDir) "drwxr-xr-x" else "-rw-r--r--" }

        fun openItemPropertiesDialog(item: SftpItemEntry) {
            val srv = activeSftpServer
            val (pDlg, pSheet) = createExpressiveDialog(430)

            val hdrRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), 0, dp(2), dp(12))
            }
            val hdrBadge = FrameLayout(this).apply {
                background = tonalBg(if (item.isDirectory) uiAccentContainer else uiSurfaceLow, dp(14))
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply {
                    marginEnd = dp(12)
                }
                addView(
                    MaterialIconView(
                        this@showWorkspaceHubDialog,
                        if (item.isDirectory) M3Icon.FOLDER else M3Icon.FILE,
                        if (item.isDirectory) uiAccent else COLOR_TEXT_BRIGHT,
                        23f,
                        2.05f
                    )
                )
            }
            hdrRow.addView(hdrBadge)
            val hdrCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            hdrCol.addView(TextView(this).apply {
                text = item.name
                setSingleLine(true)
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
            })
            val hdrSubtitleTv = TextView(this).apply {
                text = if (item.isDirectory) {
                    tr("Папка • подсчёт веса…", "Folder • calculating size…")
                } else {
                    "${tr("Файл", "File")} • ${formatSize(item.sizeBytes)}"
                }
                setTextColor(uiAccent)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f)
            }
            hdrCol.addView(hdrSubtitleTv)
            hdrRow.addView(hdrCol)
            pSheet.addView(hdrRow)

            val infoCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = tonalBg(uiSurfaceLow, dp(18))
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(12)
                }
            }
            fun addInfoRow(label: String, value: String): TextView {
                val r = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, dp(3), 0, dp(5))
                }
                r.addView(TextView(this).apply {
                    text = label
                    setTextColor(COLOR_TEXT_DIM)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                })
                val valTv = TextView(this).apply {
                    text = value
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f)
                    setTextIsSelectable(true)
                }
                r.addView(valTv)
                infoCard.addView(r)
                return valTv
            }
            addInfoRow(tr("Полный путь", "Full path"), item.path)
            val weightValueTv = addInfoRow(
                tr("Вес (размер)", "Weight (size)"),
                if (item.isDirectory) {
                    tr("Подсчёт размера папки…", "Calculating folder size…")
                } else {
                    "${formatSize(item.sizeBytes)} (${String.format(java.util.Locale.US, "%,d", item.sizeBytes)} ${tr("байт", "bytes")})"
                }
            )
            if (item.isDirectory) {
                Thread {
                    var totalBytes = 0L
                    var countItems = 0L
                    if (srv == null) {
                        val res = nativeCalculateDirWeight(item.path)
                        totalBytes = res.getOrElse(0) { 0L }
                        countItems = res.getOrElse(1) { 0L }
                    } else {
                        val (ok, duOut) = runRemoteSftpViaCpp26(srv, "du -sb -- ${shellEscapeSingle(item.path)}")
                        if (ok) {
                            totalBytes = duOut.trim().substringBefore('\t').substringBefore(' ').toLongOrNull() ?: 0L
                        }
                    }
                    safeRunOnUiThread {
                        val fmtWeight = "${formatSize(totalBytes)} (${String.format(java.util.Locale.US, "%,d", totalBytes)} ${tr("байт", "bytes")})" +
                            (if (countItems > 0L) " • $countItems ${tr("файл(ов)", "files")}" else "")
                        weightValueTv.text = fmtWeight
                        hdrSubtitleTv.text = "${tr("Папка", "Folder")} • ${formatSize(totalBytes)}"
                    }
                }.start()
            }
            val modStr = formatTimestamp(item.modifiedEpochMs)
            if (modStr.isNotEmpty()) {
                addInfoRow(tr("Изменён", "Modified"), modStr)
            }
            pSheet.addView(infoCard)

            // Detailed Interactive Permissions (chmod) Editor
            var curOctal = parseOctalFromPermissionsString(item.permissions, item.isDirectory)
            // 9 boolean bits: [u_r, u_w, u_x, g_r, g_w, g_x, o_r, o_w, o_x]
            val permBits = BooleanArray(9)
            fun syncBitsFromOctal(oct: String) {
                val c = oct.padStart(3, '0').takeLast(3)
                for (groupIdx in 0..2) {
                    val d = (c[groupIdx] - '0').coerceIn(0, 7)
                    permBits[groupIdx * 3 + 0] = (d and 4) != 0
                    permBits[groupIdx * 3 + 1] = (d and 2) != 0
                    permBits[groupIdx * 3 + 2] = (d and 1) != 0
                }
            }
            fun computeOctalFromBits(): String {
                val sb = StringBuilder(3)
                for (groupIdx in 0..2) {
                    var d = 0
                    if (permBits[groupIdx * 3 + 0]) d += 4
                    if (permBits[groupIdx * 3 + 1]) d += 2
                    if (permBits[groupIdx * 3 + 2]) d += 1
                    sb.append(d)
                }
                return sb.toString()
            }
            syncBitsFromOctal(curOctal)

            val chmodCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = tonalBg(uiSurfaceLow, dp(20))
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(12)
                }
            }

            val chmodHdrRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 0, 0, dp(8))
            }
            chmodHdrRow.addView(TextView(this).apply {
                text = tr("Права доступа (chmod)", "Permissions (chmod)")
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            val livePermBadge = TextView(this).apply {
                text = "$curOctal • ${octalToSymbolicString(curOctal, item.isDirectory)}"
                setTextColor(uiOnAccentContainer)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                background = tonalBg(uiAccentContainer, dp(9))
                setPadding(dp(10), dp(4), dp(10), dp(4))
            }
            chmodHdrRow.addView(livePermBadge)
            chmodCard.addView(chmodHdrRow)

            // Liquid Preset Bar: [ 755 | 644 | 700 | 600 | 777 ]
            val presetModes = listOf("755", "644", "700", "600", "777")
            val presetBarOuter = FrameLayout(this).apply {
                background = tonalBg(uiSurfaceContainer, dp(14))
                setPadding(dp(3), dp(3), dp(3), dp(3))
                clipChildren = true
                clipToPadding = true
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(10)
                }
            }
            val presetSlidingPill = View(this).apply {
                background = makeLiquidGlassPillDrawable(uiAccentContainer, dp(11))
                layoutParams = FrameLayout.LayoutParams(0, 0)
            }
            presetBarOuter.addView(presetSlidingPill)
            val presetBarRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            presetBarOuter.addView(presetBarRow)
            chmodCard.addView(presetBarOuter)

            val presetTabs = ArrayList<TextView>(presetModes.size)
            val bitViews = ArrayList<TextView>(9)
            val bitBgs = ArrayList<GradientDrawable>(9)
            lateinit var applyChmodBtn: TextView

            fun refreshChmodUi(animateLiquid: Boolean) {
                curOctal = computeOctalFromBits()
                val sym = octalToSymbolicString(curOctal, item.isDirectory)
                livePermBadge.text = "$curOctal • $sym"
                applyChmodBtn.text = tr("Применить права (chmod $curOctal)", "Apply permissions (chmod $curOctal)")

                val matchIdx = presetModes.indexOf(curOctal)
                for ((pIdx, tv) in presetTabs.withIndex()) {
                    val isSel = (pIdx == matchIdx)
                    tv.setTextColor(if (isSel) uiOnAccentContainer else COLOR_TEXT_DIM)
                    tv.typeface = if (isSel) Typeface.DEFAULT_BOLD else Typeface.MONOSPACE
                }
                if (matchIdx >= 0) {
                    presetSlidingPill.alpha = 1f
                    val targetTab = presetTabs[matchIdx]
                    if (targetTab.width > 0) {
                        animateLiquidSegmentedPill(presetSlidingPill, presetBarOuter, targetTab, animateLiquid)
                    }
                } else {
                    presetSlidingPill.animate().alpha(0f).setDuration(150L).start()
                }

                for (bIdx in 0 until 9) {
                    val on = permBits[bIdx]
                    val colIdx = bIdx % 3
                    val leftR = if (colIdx == 0 || on) dpF(10f) else dpF(4f)
                    val rightR = if (colIdx == 2 || on) dpF(10f) else dpF(4f)
                    bitBgs[bIdx].setColor(if (on) uiAccentContainer else uiSurfaceContainer)
                    bitBgs[bIdx].cornerRadii = floatArrayOf(leftR, leftR, rightR, rightR, rightR, rightR, leftR, leftR)
                    bitViews[bIdx].setTextColor(if (on) uiOnAccentContainer else COLOR_TEXT_DIM)
                }
            }

            for (mode in presetModes) {
                val tv = TextView(this).apply {
                    text = mode
                    gravity = Gravity.CENTER
                    setSingleLine(true)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    attachSmoothPressAnimation(this, 0.94f)
                    setOnClickListener {
                        triggerHaptic(0.8f)
                        syncBitsFromOctal(mode)
                        refreshChmodUi(animateLiquid = true)
                    }
                }
                presetTabs.add(tv)
                presetBarRow.addView(tv)
            }

            // 3x3 Interactive R / W / X Matrix (Owner, Group, Others)
            val roleNames = listOf(
                tr("Владелец", "Owner"),
                tr("Группа", "Group"),
                tr("Остальные", "Others")
            )
            val bitNames = listOf(
                tr("Чтение (R)", "Read (R)"),
                tr("Запись (W)", "Write (W)"),
                tr("Запуск (X)", "Exec (X)")
            )
            for (gIdx in 0..2) {
                val roleRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = if (gIdx < 2) dp(5) else dp(10)
                    }
                }
                roleRow.addView(TextView(this).apply {
                    text = roleNames[gIdx]
                    setTextColor(COLOR_TEXT_DIM)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f)
                    layoutParams = LinearLayout.LayoutParams(dp(76), ViewGroup.LayoutParams.WRAP_CONTENT)
                })
                val togglesWrap = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                for (cIdx in 0..2) {
                    val bitIdx = gIdx * 3 + cIdx
                    val bg = makeConnectedSegmentDrawable(uiSurfaceContainer, dpF(10f), dpF(10f))
                    bitBgs.add(bg)
                    val bTv = TextView(this).apply {
                        text = bitNames[cIdx]
                        gravity = Gravity.CENTER
                        setSingleLine(true)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.8f)
                        background = bg
                        setPadding(dp(6), dp(7), dp(6), dp(7))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (cIdx < 2) marginEnd = dp(2)
                        }
                        attachSmoothPressAnimation(this, 0.94f)
                        setOnClickListener {
                            triggerHaptic(0.75f)
                            permBits[bitIdx] = !permBits[bitIdx]
                            refreshChmodUi(animateLiquid = true)
                        }
                    }
                    bitViews.add(bTv)
                    togglesWrap.addView(bTv)
                }
                roleRow.addView(togglesWrap)
                chmodCard.addView(roleRow)
            }

            applyChmodBtn = TextView(this).apply {
                text = tr("Применить права (chmod $curOctal)", "Apply permissions (chmod $curOctal)")
                gravity = Gravity.CENTER
                setSingleLine(true)
                setTextColor(uiOnAccentContainer)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.8f)
                background = tonalBg(uiAccentContainer, dp(14))
                setPadding(dp(14), dp(10), dp(14), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                attachSmoothPressAnimation(this, 0.96f)
                setOnClickListener {
                    triggerHaptic(0.9f)
                    val octal = curOctal
                    if (srv == null) {
                        Thread {
                            try {
                                val p = Runtime.getRuntime().exec(arrayOf("/system/bin/chmod", octal, item.path))
                                if (p.waitFor() != 0) {
                                    nativeExecLocalRootCmd("chmod $octal -- ${shellEscapeSingle(item.path)}")
                                }
                            } catch (_: Throwable) {
                                nativeExecLocalRootCmd("chmod $octal -- ${shellEscapeSingle(item.path)}")
                            }
                            safeRunOnUiThread {
                                Toast.makeText(this@showWorkspaceHubDialog, "chmod $octal: ${item.name}", Toast.LENGTH_SHORT).show()
                                refreshSftpListInPlace(false, null)
                            }
                        }.start()
                    } else {
                        Thread {
                            runRemoteSftpViaCpp26(srv, "chmod $octal -- ${shellEscapeSingle(item.path)}")
                            safeRunOnUiThread {
                                Toast.makeText(this@showWorkspaceHubDialog, "chmod $octal: ${item.name}", Toast.LENGTH_SHORT).show()
                                refreshSftpListInPlace(true, null)
                            }
                        }.start()
                    }
                    pDlg.dismiss()
                }
            }
            chmodCard.addView(applyChmodBtn)
            pSheet.addView(chmodCard)

            refreshChmodUi(animateLiquid = false)
            presetBarRow.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (presetBarRow.viewTreeObserver.isAlive) {
                        presetBarRow.viewTreeObserver.removeOnPreDrawListener(this)
                    }
                    val matchIdx = presetModes.indexOf(curOctal)
                    if (matchIdx >= 0) {
                        val targetTab = presetTabs[matchIdx]
                        animateLiquidSegmentedPill(presetSlidingPill, presetBarOuter, targetTab, animate = false)
                    }
                    return true
                }
            })

            val quickToolsCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(10)
                }
            }
            val propActions = ArrayList<Triple<M3Icon, String, () -> Unit>>()
            propActions.add(Triple(M3Icon.COPY, tr("Скопировать путь", "Copy path")) {
                pDlg.dismiss()
                copyToClipboard(item.path, true)
            })
            propActions.add(Triple(M3Icon.TERMINAL, tr("Открыть папку в терминале", "Open folder in terminal")) {
                pDlg.dismiss()
                val targetDir = if (item.isDirectory) item.path else item.path.substringBeforeLast('/').ifEmpty { "/" }
                if (srv == null) {
                    dlg.dismiss()
                    nativeSendText("cd ${shellEscapeSingle(targetDir)}\n", false)
                } else {
                    val cdCmd = "cd ${shellEscapeSingle(targetDir)}"
                    val srvWithCd = if (srv.startupCommand.isBlank()) {
                        srv.copy(startupCommand = "$cdCmd && exec \${'$'}SHELL -l")
                    } else {
                        srv.copy(startupCommand = "$cdCmd && ${srv.startupCommand}")
                    }
                    connectToSshServerInTerminal(srvWithCd, dlg)
                }
            })
            if (!item.isDirectory) {
                propActions.add(Triple(M3Icon.DOWNLOAD, tr("Сохранить в Загрузки (/sdcard/Download)", "Save to /sdcard/Download")) {
                    pDlg.dismiss()
                    val dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    if (!dlDir.exists()) dlDir.mkdirs()
                    val dst = File(dlDir, item.name)
                    if (srv == null) {
                        try {
                            val srcFile = File(item.path)
                            if (srcFile.canRead()) {
                                srcFile.copyTo(dst, overwrite = true)
                                Toast.makeText(this@showWorkspaceHubDialog, tr("Сохранено: ${dst.absolutePath}", "Saved: ${dst.absolutePath}"), Toast.LENGTH_SHORT).show()
                            } else {
                                Thread {
                                    nativeExecLocalRootCmd("cp -f -- ${shellEscapeSingle(item.path)} ${shellEscapeSingle(dst.absolutePath)}")
                                    safeRunOnUiThread {
                                        Toast.makeText(this@showWorkspaceHubDialog, tr("Сохранено: ${dst.absolutePath}", "Saved: ${dst.absolutePath}"), Toast.LENGTH_SHORT).show()
                                    }
                                }.start()
                            }
                        } catch (e: Throwable) {
                            Toast.makeText(this@showWorkspaceHubDialog, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(this@showWorkspaceHubDialog, tr("Скачивание ${item.name}…", "Downloading ${item.name}…"), Toast.LENGTH_SHORT).show()
                        Thread {
                            val (ok, out) = runRemoteSftpViaCpp26(srv, "base64 -- ${shellEscapeSingle(item.path)}")
                            safeRunOnUiThread {
                                if (ok) {
                                    try {
                                        val cleanB64 = out.replace("\\s".toRegex(), "")
                                        val bytes = android.util.Base64.decode(cleanB64, android.util.Base64.DEFAULT)
                                        dst.writeBytes(bytes)
                                        Toast.makeText(this@showWorkspaceHubDialog, tr("Сохранено: ${dst.absolutePath}", "Saved: ${dst.absolutePath}"), Toast.LENGTH_LONG).show()
                                    } catch (e: Throwable) {
                                        Toast.makeText(this@showWorkspaceHubDialog, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    Toast.makeText(this@showWorkspaceHubDialog, "SSH error: ${out.take(120)}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }.start()
                    }
                })
            }
            for ((pIdx, pa) in propActions.withIndex()) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    background = segmentedCardBg(pIdx, propActions.size, uiSurfaceLow, 0, 16f, 4f)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        if (pIdx < propActions.lastIndex) bottomMargin = dp(2)
                    }
                    attachSmoothPressAnimation(this, 0.98f)
                    setOnClickListener {
                        triggerHaptic(0.8f)
                        pa.third()
                    }
                }
                row.addView(
                    FrameLayout(this).apply {
                        background = tonalBg(uiAccentContainer, dp(10))
                        layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                            marginEnd = dp(12)
                        }
                        addView(MaterialIconView(this@showWorkspaceHubDialog, pa.first, uiAccent, 17.5f, 2.0f))
                    }
                )
                row.addView(TextView(this).apply {
                    text = pa.second
                    setTextColor(COLOR_TEXT_BRIGHT)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.8f)
                })
                quickToolsCol.addView(row)
            }
            pSheet.addView(quickToolsCol)

            val closeBtn = TextView(this).apply {
                text = tr("Закрыть", "Close")
                gravity = Gravity.CENTER
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                background = tonalBg(uiSurfaceLow, dp(16))
                setPadding(dp(16), dp(11), dp(16), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                attachSmoothPressAnimation(this, 0.97f)
                setOnClickListener {
                    triggerHaptic(0.75f)
                    pDlg.dismiss()
                }
            }
            pSheet.addView(closeBtn)
            pDlg.show()
        }

        fun openEntryMenu(item: SftpItemEntry) {
            val srv = activeSftpServer
            val (mDlg, mSheet) = createExpressiveDialog(390)
            val hdrRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), 0, dp(2), dp(10))
            }
            val hdrIconBadge = FrameLayout(this).apply {
                background = tonalBg(
                    if (item.isDirectory) uiAccentContainer else uiSurfaceLow,
                    dp(12)
                )
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginEnd = dp(12)
                }
                addView(
                    MaterialIconView(
                        this@showWorkspaceHubDialog,
                        if (item.isDirectory) M3Icon.FOLDER else M3Icon.FILE,
                        if (item.isDirectory) uiAccent else COLOR_TEXT_BRIGHT,
                        21f,
                        2.0f
                    )
                )
            }
            hdrRow.addView(hdrIconBadge)
            hdrIconBadge.post { triggerFolderShakeAnimation(hdrIconBadge, 1) }

            val hdrCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            hdrCol.addView(TextView(this).apply {
                text = item.name
                setSingleLine(true)
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            })
            hdrCol.addView(TextView(this).apply {
                text = item.path
                setSingleLine(true)
                setTextColor(COLOR_TEXT_DIM)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            })
            hdrRow.addView(hdrCol)
            mSheet.addView(hdrRow)

            fun openImageEntryInExplorer(targetItem: SftpItemEntry) {
                val editTextFallback: () -> Unit = {
                    if (srv == null) {
                        val f = File(targetItem.path)
                        val content = try { if (f.canRead() && f.length() <= 512 * 1024) f.readText() else "" } catch (_: Throwable) { "" }
                        openCodeViewerAndEditorSubPage(targetItem.name, targetItem.path, content) { updated ->
                            try {
                                f.writeText(updated)
                                refreshSftpListInPlace(false, null)
                            } catch (_: Throwable) {}
                        }
                    }
                }
                if (srv == null) {
                    val f = File(targetItem.path)
                    if (f.canRead() && f.length() <= 16L * 1024L * 1024L) {
                        val bytes = try { f.readBytes() } catch (_: Throwable) { ByteArray(0) }
                        openImageViewerSubPage(targetItem.name, targetItem.path, bytes, editTextFallback)
                    } else {
                        Thread {
                            val rawB64 = nativeExecLocalRootCmd("head -c 12582912 -- ${shellEscapeSingle(targetItem.path)} | base64")
                                .removePrefix("OK\n").removePrefix("ERR\n").trim()
                            val bytes = try { android.util.Base64.decode(rawB64, android.util.Base64.DEFAULT) } catch (_: Throwable) { ByteArray(0) }
                            safeRunOnUiThread {
                                openImageViewerSubPage(targetItem.name, targetItem.path, bytes, editTextFallback)
                            }
                        }.start()
                    }
                } else {
                    Toast.makeText(this@showWorkspaceHubDialog, tr("Загрузка изображения…", "Loading image…"), Toast.LENGTH_SHORT).show()
                    Thread {
                        val (ok, rawB64) = runRemoteSftpViaCpp26(srv, "head -c 12582912 -- ${shellEscapeSingle(targetItem.path)} | base64")
                        val bytes = if (ok) {
                            try { android.util.Base64.decode(rawB64.trim(), android.util.Base64.DEFAULT) } catch (_: Throwable) { ByteArray(0) }
                        } else ByteArray(0)
                        safeRunOnUiThread {
                            if (ok && bytes.isNotEmpty()) {
                                openImageViewerSubPage(targetItem.name, "${srv.label}:${targetItem.path}", bytes)
                            } else {
                                Toast.makeText(this@showWorkspaceHubDialog, tr("Не удалось загрузить изображение", "Failed to load image"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }.start()
                }
            }

            val actions = ArrayList<Triple<M3Icon, String, () -> Unit>>()
            if (!item.isDirectory && isImageFileName(item.name)) {
                actions.add(Triple(M3Icon.EYE, tr("Просмотр изображения", "View image")) {
                    mDlg.dismiss()
                    openImageEntryInExplorer(item)
                })
            }
            if (!item.isDirectory) {
                actions.add(Triple(M3Icon.EDIT, tr("Изменить текст (C++26 Syntax)", "Edit text (C++26 Syntax)")) {
                    mDlg.dismiss()
                    if (srv == null) {
                        val f = File(item.path)
                        if (f.canRead()) {
                            val content = try {
                                if (f.length() <= 512 * 1024) f.readText() else tr("Файл превышает 512 КБ", "File > 512 KB")
                            } catch (e: Throwable) {
                                e.message ?: ""
                            }
                            openCodeViewerAndEditorSubPage(item.name, item.path, content) { updated ->
                                if (f.canWrite()) {
                                    try {
                                        f.writeText(updated)
                                        refreshSftpListInPlace(false, null)
                                    } catch (e: Throwable) {
                                        Toast.makeText(this@showWorkspaceHubDialog, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    Thread {
                                        val b64 = android.util.Base64.encodeToString(updated.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                                        nativeExecLocalRootCmd("printf '%s' ${shellEscapeSingle(b64)} | base64 -d > ${shellEscapeSingle(item.path)}")
                                        safeRunOnUiThread { refreshSftpListInPlace(false, null) }
                                    }.start()
                                }
                            }
                        } else {
                            Thread {
                                val rawRes = nativeExecLocalRootCmd("head -c 262144 -- ${shellEscapeSingle(item.path)}")
                                val content = rawRes.removePrefix("OK\n").removePrefix("ERR\n")
                                safeRunOnUiThread {
                                    openCodeViewerAndEditorSubPage(item.name, item.path, content) { updated ->
                                        Thread {
                                            val b64 = android.util.Base64.encodeToString(updated.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                                            nativeExecLocalRootCmd("printf '%s' ${shellEscapeSingle(b64)} | base64 -d > ${shellEscapeSingle(item.path)}")
                                            safeRunOnUiThread { refreshSftpListInPlace(false, null) }
                                        }.start()
                                    }
                                }
                            }.start()
                        }
                    } else {
                        Toast.makeText(this@showWorkspaceHubDialog, tr("Загрузка файла…", "Loading file…"), Toast.LENGTH_SHORT).show()
                        Thread {
                            val (ok, content) = runRemoteSftpViaCpp26(srv, "head -c 262144 -- ${shellEscapeSingle(item.path)}")
                            safeRunOnUiThread {
                                if (ok) {
                                    openCodeViewerAndEditorSubPage(item.name, "${srv.label}:${item.path}", content) { updated ->
                                        Toast.makeText(this@showWorkspaceHubDialog, tr("Сохранение…", "Saving…"), Toast.LENGTH_SHORT).show()
                                        Thread {
                                            val b64 = android.util.Base64.encodeToString(updated.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                                            val (sOk, sErr) = runRemoteSftpViaCpp26(
                                                srv,
                                                "printf '%s' ${shellEscapeSingle(b64)} | base64 -d > ${shellEscapeSingle(item.path)}"
                                            )
                                            safeRunOnUiThread {
                                                if (sOk) {
                                                    Toast.makeText(this@showWorkspaceHubDialog, tr("Сохранено на ${srv.label}", "Saved on ${srv.label}"), Toast.LENGTH_SHORT).show()
                                                    refreshSftpListInPlace(true, null)
                                                } else {
                                                    Toast.makeText(this@showWorkspaceHubDialog, "Error: ${sErr.take(120)}", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }.start()
                                    }
                                } else {
                                    Toast.makeText(this@showWorkspaceHubDialog, "SSH error: ${content.take(120)}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }.start()
                    }
                })
            }

            if (srv == null) {
                actions.add(Triple(M3Icon.COPY, tr("Копировать", "Copy")) {
                    batchClipSources.clear()
                    fileClipSource = File(item.path)
                    fileClipIsMove = false
                    mDlg.dismiss()
                    rebuildClipBanner()
                })
                actions.add(Triple(M3Icon.CUT, tr("Вырезать", "Cut")) {
                    batchClipSources.clear()
                    fileClipSource = File(item.path)
                    fileClipIsMove = true
                    mDlg.dismiss()
                    rebuildClipBanner()
                })
            }

            actions.add(Triple(M3Icon.EDIT, tr("Переименовать", "Rename")) {
                mDlg.dismiss()
                val (rDlg, rSheet) = createExpressiveDialog(380)
                rSheet.addView(TextView(this@showWorkspaceHubDialog).apply {
                    text = tr("Переименовать", "Rename")
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
                    setPadding(0, 0, 0, dp(8))
                })
                val rEt = EditText(this@showWorkspaceHubDialog).apply {
                    setText(item.name)
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setSingleLine(true)
                    background = tonalBg(uiSurfaceLow, dp(12))
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                }
                rSheet.addView(rEt)
                val bRow = LinearLayout(this@showWorkspaceHubDialog).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.END
                    setPadding(0, dp(12), 0, 0)
                }
                bRow.addView(makeExpressiveChip(tr("Отмена", "Cancel"), false) { rDlg.dismiss() })
                bRow.addView(makeExpressiveChip(tr("Сохранить", "Save"), true) {
                    val newName = rEt.text.toString().trim()
                    if (newName.isNotEmpty() && newName != item.name && !newName.contains("..") && !newName.contains("/")) {
                        val parentDir = item.path.substringBeforeLast('/').ifEmpty { "/" }
                        val newTarget = if (parentDir == "/") "/$newName" else "$parentDir/$newName"
                        if (srv == null) {
                            val srcFile = File(item.path)
                            val dst = File(newTarget)
                            if (srcFile.renameTo(dst)) {
                                refreshSftpListInPlace(false, null)
                            } else {
                                Thread {
                                    nativeExecLocalRootCmd("mv -f -- ${shellEscapeSingle(item.path)} ${shellEscapeSingle(newTarget)}")
                                    safeRunOnUiThread { refreshSftpListInPlace(false, null) }
                                }.start()
                            }
                        } else {
                            Thread {
                                runRemoteSftpViaCpp26(srv, "mv -- ${shellEscapeSingle(item.path)} ${shellEscapeSingle(newTarget)}")
                                safeRunOnUiThread { refreshSftpListInPlace(true, null) }
                            }.start()
                        }
                    }
                    rDlg.dismiss()
                })
                rSheet.addView(bRow)
                rDlg.show()
            })

            actions.add(Triple(M3Icon.ARCHIVE_ZIP, tr("Упаковать в .zip", "Compress to .zip")) {
                mDlg.dismiss()
                val parentDir = item.path.substringBeforeLast('/').ifEmpty { "/" }
                val outZip = if (parentDir == "/") "/${item.name}.zip" else "$parentDir/${item.name}.zip"
                compressPathsToZipAsync(srv, parentDir, listOf(item.path), outZip) { _, createdName ->
                    Toast.makeText(this@showWorkspaceHubDialog, tr("Архив создан: $createdName", "Archived: $createdName"), Toast.LENGTH_SHORT).show()
                    refreshSftpListInPlace(true, null)
                }
            })

            val lowerFileName = item.name.lowercase()
            if (!item.isDirectory && (lowerFileName.endsWith(".zip") || lowerFileName.endsWith(".tar.gz") || lowerFileName.endsWith(".tgz") || lowerFileName.endsWith(".tar"))) {
                actions.add(Triple(M3Icon.FOLDER_OPEN, tr("Распаковать здесь", "Extract here")) {
                    mDlg.dismiss()
                    val parentDir = item.path.substringBeforeLast('/').ifEmpty { "/" }
                    val extractCmd = if (lowerFileName.endsWith(".zip")) {
                        "cd -- ${shellEscapeSingle(parentDir)} && (unzip -o -- ${shellEscapeSingle(item.path)} || python3 -m zipfile -e ${shellEscapeSingle(item.path)} .)"
                    } else {
                        "cd -- ${shellEscapeSingle(parentDir)} && tar -xf ${shellEscapeSingle(item.path)}"
                    }
                    Thread {
                        if (srv == null) {
                            nativeExecLocalRootCmd(extractCmd)
                        } else {
                            runRemoteSftpViaCpp26(srv, extractCmd)
                        }
                        safeRunOnUiThread {
                            Toast.makeText(this@showWorkspaceHubDialog, tr("Распаковано: ${item.name}", "Extracted: ${item.name}"), Toast.LENGTH_SHORT).show()
                            refreshSftpListInPlace(true, null)
                        }
                    }.start()
                })
            }

            actions.add(Triple(M3Icon.INFO, tr("Свойства", "Properties")) {
                mDlg.dismiss()
                openItemPropertiesDialog(item)
            })

            actions.add(Triple(M3Icon.TRASH, tr("Удалить", "Delete")) {
                mDlg.dismiss()
                if (srv == null) {
                    val f = File(item.path)
                    if (f.deleteRecursively()) {
                        refreshSftpListInPlace(false, null)
                    } else {
                        Thread {
                            nativeExecLocalRootCmd("rm -rf -- ${shellEscapeSingle(item.path)}")
                            safeRunOnUiThread { refreshSftpListInPlace(false, null) }
                        }.start()
                    }
                } else {
                    Thread {
                        runRemoteSftpViaCpp26(srv, "rm -rf -- ${shellEscapeSingle(item.path)}")
                        safeRunOnUiThread { refreshSftpListInPlace(true, null) }
                    }.start()
                }
            })

            for ((aIdx, opt) in actions.withIndex()) {
                val isDel = (opt.first == M3Icon.TRASH)
                val optRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    background = segmentedCardBg(aIdx, actions.size, uiSurfaceLow, 0, 18f, 4f)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = if (aIdx < actions.lastIndex) dp(2) else 0
                    }
                    attachSmoothPressAnimation(this, 0.98f)
                    setOnClickListener {
                        triggerHaptic(0.85f)
                        opt.third()
                    }
                }
                optRow.addView(
                    FrameLayout(this).apply {
                        background = tonalBg(
                            if (isDel) COLOR_ROOT_CONTAINER else uiAccentContainer,
                            dp(10)
                        )
                        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                            marginEnd = dp(12)
                        }
                        addView(
                            MaterialIconView(
                                this@showWorkspaceHubDialog,
                                opt.first,
                                if (isDel) COLOR_ROOT else uiAccent,
                                18.5f,
                                2.0f
                            )
                        )
                    }
                )
                optRow.addView(TextView(this).apply {
                    text = opt.second
                    setTextColor(if (isDel) COLOR_ROOT else COLOR_TEXT_BRIGHT)
                    typeface = if (isDel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                })
                mSheet.addView(optRow)
            }
            mDlg.show()
        }

        val folderChevronViews = ArrayList<MaterialIconView>()
        var treeChevronAnim: ValueAnimator? = null

        fun animateTreeChevronsInPlace(show: Boolean) {
            treeChevronAnim?.cancel()
            if (folderChevronViews.isEmpty()) return
            val targetW = if (show) dpF(20f) else 0f
            val targetMargin = if (show) dpF(4f) else 0f
            val startWidths = FloatArray(folderChevronViews.size) {
                folderChevronViews[it].layoutParams.width.toFloat().coerceAtLeast(0f)
            }
            val startAlphas = FloatArray(folderChevronViews.size) {
                folderChevronViews[it].alpha
            }
            val endAlpha = if (show) 1f else 0f
            treeChevronAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 250L
                interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                addUpdateListener { va ->
                    val t = safeClamp(va.animatedValue as Float, 0f, 1f)
                    for ((i, chv) in folderChevronViews.withIndex()) {
                        val curW = (startWidths[i] + (targetW - startWidths[i]) * t).roundToInt()
                        val curM = (targetMargin * (if (show) t else (1f - t))).roundToInt()
                        val curA = safeClamp(startAlphas[i] + (endAlpha - startAlphas[i]) * t, 0f, 1f)
                        chv.alpha = curA
                        chv.translationX = (1f - curA) * (-dpF(8f))
                        chv.scaleX = 0.65f + 0.35f * curA
                        chv.scaleY = 0.65f + 0.35f * curA
                        val lp = chv.layoutParams as LinearLayout.LayoutParams
                        if (lp.width != curW || lp.marginEnd != curM) {
                            lp.width = curW
                            lp.marginEnd = curM
                            chv.layoutParams = lp
                        }
                    }
                }
                start()
            }
        }

        data class SftpRowRefs(
            val item: SftpItemEntry,
            val cardIdx: Int,
            val totalCards: Int,
            val row: LinearLayout,
            val badge: FrameLayout,
            val iconView: MaterialIconView
        )
        val activeRowRefs = ArrayList<SftpRowRefs>()

        fun syncAllRowsSelectionInPlace(changedPath: String? = null) {
            for (ref in activeRowRefs) {
                val isSel = selectedSftpPaths.contains(ref.item.path)
                val isImgItem = !ref.item.isDirectory && isImageFileName(ref.item.name)
                val iconType = when {
                    isSel -> M3Icon.CHECK
                    isImgItem -> M3Icon.EYE
                    !ref.item.isDirectory -> M3Icon.FILE
                    ref.item.isExpanded -> M3Icon.FOLDER_OPEN
                    else -> M3Icon.FOLDER
                }
                val iconTint = when {
                    isSel -> uiOnAccent
                    ref.item.isDirectory || isImgItem -> uiAccent
                    else -> COLOR_TEXT_BRIGHT
                }
                val badgeFill = when {
                    isSel -> uiAccent
                    ref.item.isDirectory -> uiAccentContainer
                    else -> uiSurfaceContainer
                }
                ref.iconView.icon = iconType
                ref.iconView.tintColor = iconTint
                ref.iconView.invalidate()
                ref.badge.background = tonalBg(badgeFill, dp(11))
                val rowFill = if (isSel) blendColor(uiSurfaceLow, uiAccentContainer, 0.55f) else uiSurfaceLow
                ref.row.background = segmentedCardBg(ref.cardIdx, max(1, ref.totalCards), rowFill, 0, 20f, 5f)
                if (changedPath != null && ref.item.path == changedPath) {
                    animEngine.pulse(ref.badge, 0.80f, 210L)
                }
            }
        }

        populateEntriesIntoRowsCol = { errStr, rawEntries ->
            val entries = if (errStr != null) {
                rawEntries
            } else {
                val q = sftpSearchQuery.trim()
                val filtered = if (q.isEmpty() && sftpSearchFilterType == 0) {
                    rawEntries
                } else {
                    rawEntries.filter { item ->
                        val typeOk = when (sftpSearchFilterType) {
                            1 -> item.isDirectory
                            2 -> !item.isDirectory
                            else -> true
                        }
                        val queryOk = q.isEmpty() || item.name.contains(q, ignoreCase = true)
                        typeOk && queryOk
                    }
                }
                if (sftpSortMode == 0 || sftpTreeMode) {
                    filtered
                } else {
                    filtered.sortedWith { a, b ->
                        if (a.isDirectory != b.isDirectory) {
                            if (a.isDirectory) -1 else 1
                        } else {
                            when (sftpSortMode) {
                                1 -> b.sizeBytes.compareTo(a.sizeBytes)
                                2 -> b.modifiedEpochMs.compareTo(a.modifiedEpochMs)
                                else -> a.name.compareTo(b.name, ignoreCase = true)
                            }
                        }
                    }
                }
            }
            if (errStr == null && entries === lastRenderedEntries && activeRowRefs.isNotEmpty() && activeRowRefs.size == entries.size && sftpTransitionDir == 0 && newlyExpandedTreePath == null && justToggledTreeFolderPath == null && !justRevealedHiddenFiles) {
                syncAllRowsSelectionInPlace(null)
            } else {
                lastRenderedEntries = entries
                val srv = activeSftpServer
                val activePathStr = currentActivePathStr()
                val hasParentRow = (activePathStr != "/" && sftpSearchQuery.isBlank())
                val animateDir = sftpTransitionDir
                val expandedTreePrefix = newlyExpandedTreePath?.let { if (it == "/") "/" else "$it/" }
                newlyExpandedTreePath = null
                val toggledTreeFolder = justToggledTreeFolderPath
                justToggledTreeFolderPath = null
                val animateHiddenReveal = justRevealedHiddenFiles
                justRevealedHiddenFiles = false

                folderChevronViews.clear()
                activeRowRefs.clear()
                rowsCol.removeAllViews()
                if (animateDir != 0) {
                    val forward = animateDir > 0
                    sftpTransitionDir = 0
                    val shiftPx = if (forward) dpF(24f) else -dpF(24f)
                    rowsCol.alpha = 0f
                    rowsCol.translationX = shiftPx
                    rowsCol.scaleX = 0.98f
                    rowsCol.scaleY = 0.98f
                    rowsCol.post { ensureCenteredPivot(rowsCol) }
                    animEngine.morph(rowsCol, alpha = 1f, tx = 0f, sx = 1f, sy = 1f, durationMs = 240L, interp = aosp17SpatialInterpolator)
                }
                val totalCards = entries.size + (if (hasParentRow) 1 else 0)
                var currentCardIdx = 0

                if (hasParentRow) {
                    val upIconBadge = FrameLayout(this).apply {
                        background = tonalBg(uiAccentContainer, dp(11))
                        layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                            marginEnd = dp(12)
                        }
                        addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.FOLDER, uiAccent, 21f, 2.0f))
                    }
                    val upCard = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(14), dp(11), dp(14), dp(11))
                        background = segmentedCardBg(currentCardIdx, max(1, totalCards), uiSurfaceLow, 0, 20f, 5f)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            bottomMargin = dp(2)
                        }
                        attachSmoothPressAnimation(this, 0.98f)
                        setOnClickListener {
                            triggerHaptic(0.75f)
                            triggerFolderShakeAnimation(upIconBadge, -1)
                            selectedSftpPaths.clear()
                            rebuildClipBanner()
                            val parentPath = activePathStr.substringBeforeLast('/').ifEmpty { "/" }
                            sftpTransitionDir = -1
                            if (srv == null) {
                                localCurrentDir = File(parentPath)
prefs.edit().putString(KEY_SFTP_LAST_SAVED_PATH, localCurrentDir.absolutePath).apply()
                                updateSourceBarSelection(computeSftpSourceIdx(), animate = true)
                                rebuildBreadcrumbs(true)
                                refreshSftpListInPlace(false, null)
                            } else {
                                remoteCurrentPath = parentPath
                                rebuildBreadcrumbs(true)
                                refreshSftpListInPlace(false, null)
                            }
                        }
                    }
                    upCard.addView(upIconBadge)
                    val upCol = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    upCol.addView(TextView(this).apply {
                        text = ".."
                        setTextColor(COLOR_TEXT_BRIGHT)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    })
                    upCol.addView(TextView(this).apply {
                        text = tr("Родительская папка", "Parent directory")
                        setTextColor(COLOR_TEXT_DIM)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    })
                    upCard.addView(upCol)
                    rowsCol.addView(upCard)
                    currentCardIdx++
                }

                if (errStr != null) {
                    val errCard = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        background = tonalBg(uiSurfaceLow, dp(24))
                        setPadding(dp(22), dp(24), dp(22), dp(20))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            topMargin = dp(8)
                        }
                    }
                    val errIconBadge = FrameLayout(this).apply {
                        background = tonalBg(COLOR_ROOT_CONTAINER, dp(16))
                        layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply {
                            bottomMargin = dp(12)
                        }
                        addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.SERVER, COLOR_PASTEL_RED, 24f, 2.05f))
                    }
                    errCard.addView(errIconBadge)
                    errCard.addView(TextView(this).apply {
                        text = tr("Ошибка подключения SFTP", "SFTP Connection Error")
                        gravity = Gravity.CENTER
                        setTextColor(COLOR_TEXT_BRIGHT)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    })
                    errCard.addView(TextView(this).apply {
                        text = errStr
                        gravity = Gravity.CENTER
                        setTextColor(COLOR_PASTEL_RED)
                        typeface = Typeface.MONOSPACE
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f)
                        background = tonalBg(COLOR_ROOT_CONTAINER, dp(14))
                        setPadding(dp(14), dp(10), dp(14), dp(10))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            topMargin = dp(10)
                            bottomMargin = dp(14)
                        }
                    })
                    errCard.addView(
                        makeExpressiveChip(
                            title = tr("Повторить попытку", "Retry connection"),
                            selected = true
                        ) {
                            refreshSftpListInPlace(true, null)
                        }
                    )
                    rowsCol.addView(errCard)
                } else if (entries.isEmpty()) {
                    rowsCol.addView(TextView(this).apply {
                        text = if (sftpSearchQuery.isNotBlank()) tr("Нет файлов по запросу «$sftpSearchQuery»", "No files matching '$sftpSearchQuery'") else tr("Папка пуста", "Folder is empty")
                        gravity = Gravity.CENTER
                        setTextColor(COLOR_TEXT_DIM)
                        typeface = Typeface.MONOSPACE
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                        setPadding(dp(20), dp(48), dp(20), dp(48))
                    })
                } else {
                    var animatedFolderCount = 0
                    val newlyExpandedChildRows = ArrayList<LinearLayout>()
                    for (item in entries) {
                        val isItemSelected = selectedSftpPaths.contains(item.path)
                        val isImgItem = !item.isDirectory && isImageFileName(item.name)
                        val iconType = when {
                            isItemSelected -> M3Icon.CHECK
                            isImgItem -> M3Icon.EYE
                            !item.isDirectory -> M3Icon.FILE
                            item.isExpanded -> M3Icon.FOLDER_OPEN
                            else -> M3Icon.FOLDER
                        }
                        val iconTint = when {
                            isItemSelected -> uiOnAccent
                            item.isDirectory || isImgItem -> uiAccent
                            else -> COLOR_TEXT_BRIGHT
                        }
                        val badgeFill = when {
                            isItemSelected -> uiAccent
                            item.isDirectory -> uiAccentContainer
                            else -> uiSurfaceContainer
                        }
                        val itemIconView = MaterialIconView(this@showWorkspaceHubDialog, iconType, iconTint, 20.5f, 2.0f)
                        val itemIconBadge = FrameLayout(this).apply {
                            background = tonalBg(badgeFill, dp(11))
                            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                                marginEnd = dp(12)
                            }
                            addView(itemIconView)
                        }

                        val isJustToggledFolder = (toggledTreeFolder != null && item.path == toggledTreeFolder)
                        val isExpandedChild = expandedTreePrefix != null && item.path.startsWith(expandedTreePrefix)
                        if (isJustToggledFolder) {
                            itemIconBadge.scaleX = 0.72f
                            itemIconBadge.scaleY = 0.72f
                            itemIconBadge.rotation = if (item.isExpanded) -14f else 14f
                            animEngine.morph(itemIconBadge, sx = 1f, sy = 1f, rot = 0f, durationMs = 280L, interp = animEngine.overshootBounceInterp)
                        } else if ((animateDir != 0 || isExpandedChild) && animatedFolderCount < 16) {
                            animatedFolderCount++
                            val delayMs = (animatedFolderCount * 14L).coerceAtMost(130L)
                            val shakeDir = if (animateDir != 0) animateDir else 1
                            itemIconBadge.postDelayed({
                                triggerFolderShakeAnimation(itemIconBadge, shakeDir)
                            }, delayMs)
                        }

                        val cardIdxForThisRow = currentCardIdx
                        val rowFill = if (isItemSelected) blendColor(uiSurfaceLow, uiAccentContainer, 0.55f) else uiSurfaceLow
                        val row = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(14 + item.depth * 14), dp(11), dp(10), dp(11))
                            background = segmentedCardBg(cardIdxForThisRow, max(1, totalCards), rowFill, 0, 20f, 5f)
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply {
                                bottomMargin = dp(2)
                            }
                            attachSmoothPressAnimation(this, 0.968f)
                            setOnClickListener {
                                if (selectedSftpPaths.isNotEmpty()) {
                                    triggerHaptic(0.85f)
                                    if (selectedSftpPaths.contains(item.path)) {
                                        selectedSftpPaths.remove(item.path)
                                    } else {
                                        selectedSftpPaths.add(item.path)
                                    }
                                    trashConfirmExpanded = false
                                    rebuildClipBanner()
                                    syncAllRowsSelectionInPlace(item.path)
                                    return@setOnClickListener
                                }
                                triggerHaptic(0.75f)
                                if (item.isDirectory) {
                                    triggerFolderShakeAnimation(itemIconBadge, 1)
                                    if (srv == null && sftpTreeMode) {
                                        if (expandedTreePaths.contains(item.path)) {
                                            // Smoothly collapse all child rows under this folder upward before removing them!
                                            val collapsePrefix = if (item.path == "/") "/" else "${item.path}/"
                                            val childRefs = activeRowRefs.filter { it.item.path.startsWith(collapsePrefix) }
                                            expandedTreePaths.remove(item.path)
                                            expandedTreePaths.removeAll { it.startsWith(collapsePrefix) }
                                            newlyExpandedTreePath = null
                                            itemIconView.icon = M3Icon.FOLDER
                                            itemIconView.invalidate()
                                            for (chIdx in 0 until this@apply.childCount) {
                                                val ch = this@apply.getChildAt(chIdx)
                                                if (ch is MaterialIconView && ch !== itemIconView) {
                                                    animEngine.morph(ch, rot = -90f, durationMs = 210L)
                                                    break
                                                }
                                            }
                                            if (childRefs.isEmpty()) {
                                                justToggledTreeFolderPath = item.path
                                                refreshSftpListInPlace(false, null)
                                            } else {
                                                val rowW = (rowsCol.width - rowsCol.paddingLeft - rowsCol.paddingRight)
                                                    .takeIf { it > 0 } ?: (resources.displayMetrics.widthPixels - dp(28))
                                                animEngine.animateRowsAccordion(
                                                    rows = childRefs.map { it.row },
                                                    expand = false,
                                                    parentWidthPx = rowW,
                                                    durationMs = 225L
                                                ) {
                                                    justToggledTreeFolderPath = null
                                                    refreshSftpListInPlace(false, null)
                                                }
                                            }
                                        } else {
                                            justToggledTreeFolderPath = item.path
                                            expandedTreePaths.add(item.path)
                                            newlyExpandedTreePath = item.path
                                            refreshSftpListInPlace(false, null)
                                        }
                                    } else if (srv == null) {
                                        sftpTransitionDir = 1
                                        localCurrentDir = File(item.path)
prefs.edit().putString(KEY_SFTP_LAST_SAVED_PATH, localCurrentDir.absolutePath).apply()
                                        updateSourceBarSelection(computeSftpSourceIdx(), animate = true)
                                        rebuildBreadcrumbs(true)
                                        refreshSftpListInPlace(false, null)
                                    } else {
                                        sftpTransitionDir = 1
                                        remoteCurrentPath = item.path
                                        rebuildBreadcrumbs(true)
                                        refreshSftpListInPlace(false, null)
                                    }
                                } else if (isImageFileName(item.name)) {
                                    triggerFolderShakeAnimation(itemIconBadge, 1)
                                    if (srv == null) {
                                        val f = File(item.path)
                                        if (f.canRead() && f.length() <= 16L * 1024L * 1024L) {
                                            val bytes = try { f.readBytes() } catch (_: Throwable) { ByteArray(0) }
                                            openImageViewerSubPage(item.name, item.path, bytes) {
                                                val content = try { f.readText() } catch (_: Throwable) { "" }
                                                openCodeViewerAndEditorSubPage(item.name, item.path, content) { updated ->
                                                    try { f.writeText(updated); refreshSftpListInPlace(false, null) } catch (_: Throwable) {}
                                                }
                                            }
                                        } else {
                                            openEntryMenu(item)
                                        }
                                    } else {
                                        openEntryMenu(item)
                                    }
                                } else {
                                    triggerFolderShakeAnimation(itemIconBadge, 1)
                                    openEntryMenu(item)
                                }
                            }
                            setOnLongClickListener {
                                triggerHaptic(1.25f)
                                if (selectedSftpPaths.contains(item.path)) {
                                    selectedSftpPaths.remove(item.path)
                                } else {
                                    selectedSftpPaths.add(item.path)
                                }
                                trashConfirmExpanded = false
                                rebuildClipBanner()
                                syncAllRowsSelectionInPlace(item.path)
                                true
                            }
                        }
                        activeRowRefs.add(SftpRowRefs(item, cardIdxForThisRow, totalCards, row, itemIconBadge, itemIconView))
                        currentCardIdx++

                        // Always attach chevron view on local folder rows so toggling Tree Mode
                        // smoothly slides the arrow in & out without refreshing the whole explorer!
                        if (srv == null && item.isDirectory) {
                            val chevView = MaterialIconView(
                                this,
                                if (item.isExpanded) M3Icon.CHEVRON_DOWN else M3Icon.CHEVRON_RIGHT,
                                if (item.isExpanded) uiAccent else COLOR_TEXT_DIM,
                                17f,
                                2.0f
                            ).apply {
                                alpha = if (sftpTreeMode) 1f else 0f
                                translationX = if (sftpTreeMode) 0f else -dpF(8f)
                                scaleX = if (sftpTreeMode) 1f else 0.65f
                                scaleY = if (sftpTreeMode) 1f else 0.65f
                                layoutParams = LinearLayout.LayoutParams(
                                    if (sftpTreeMode) dp(20) else 0,
                                    dp(20)
                                ).apply {
                                    marginEnd = if (sftpTreeMode) dp(4) else 0
                                }
                            }
                            if (isJustToggledFolder && sftpTreeMode) {
                                chevView.rotation = if (item.isExpanded) -90f else 90f
                                animEngine.morph(chevView, rot = 0f, durationMs = 240L)
                            }
                            folderChevronViews.add(chevView)
                            row.addView(chevView)
                        }

                        row.addView(itemIconBadge)

                        val metaCol = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        metaCol.addView(TextView(this).apply {
                            text = item.name
                            setSingleLine(true)
                            setTextColor(COLOR_TEXT_BRIGHT)
                            typeface = if (item.isDirectory) Typeface.DEFAULT_BOLD else Typeface.MONOSPACE
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                        })
                        val sub = buildString {
                            if (!item.isDirectory) {
                                append(formatSize(item.sizeBytes))
                            }
                            val dt = formatTimestamp(item.modifiedEpochMs)
                            if (dt.isNotEmpty()) {
                                if (isNotEmpty()) append(" • ")
                                append(dt)
                            }
                            if (item.permissions.isNotEmpty()) {
                                if (isNotEmpty()) append(" • ")
                                append(item.permissions)
                            }
                        }
                        if (sub.isNotEmpty()) {
                            metaCol.addView(TextView(this).apply {
                                text = sub
                                setSingleLine(true)
                                setTextColor(COLOR_TEXT_DIM)
                                typeface = Typeface.MONOSPACE
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                                setPadding(0, dp(2), 0, 0)
                            })
                        }
                        row.addView(metaCol)

                        row.addView(
                            FrameLayout(this).apply {
                                background = tonalBg(uiSurfaceContainer, dp(10))
                                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                                    marginStart = dp(6)
                                }
                                addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.MORE_VERT, COLOR_TEXT_DIM, 19.5f))
                                attachSmoothPressAnimation(this)
                                setOnClickListener {
                                    triggerHaptic(0.8f)
                                    openEntryMenu(item)
                                }
                            }
                        )
                        val isHiddenItem = item.name.startsWith(".") ||
                            item.path.substringAfter(activePathStr.trimEnd('/'), "").contains("/.")
                        if (isExpandedChild || (animateHiddenReveal && isHiddenItem)) {
                            newlyExpandedChildRows.add(row)
                        }
                        rowsCol.addView(row)
                    }
                    if (newlyExpandedChildRows.isNotEmpty()) {
                        val rowW = (rowsCol.width - rowsCol.paddingLeft - rowsCol.paddingRight)
                            .takeIf { it > 0 } ?: (resources.displayMetrics.widthPixels - dp(28))
                        animEngine.animateRowsAccordion(
                            rows = newlyExpandedChildRows,
                            expand = true,
                            parentWidthPx = rowW,
                            durationMs = 260L
                        )
                    }
                }
            }
        }

        var sftpRequestGeneration = 0

        refreshSftpListInPlace = { bypassCache, onDone ->
            val reqGen = ++sftpRequestGeneration
            val srv = activeSftpServer
            if (srv == null) {
                val targetDir = localCurrentDir
                val pathStr = targetDir.absolutePath
                val isRootSystemPath = pathStr == "/" ||
                    (pathStr.startsWith("/data") && !pathStr.startsWith("/data/data/com.mtermux")) ||
                    pathStr.startsWith("/system") ||
                    pathStr.startsWith("/vendor") ||
                    pathStr.startsWith("/product") ||
                    pathStr.startsWith("/apex")
                val directRead = !isRootSystemPath && targetDir.exists() && targetDir.canRead()
                if (directRead) {
                    val list = listLocalEntriesViaCpp26(targetDir, 0)
                    populateEntriesIntoRowsCol(null, list)
                    onDone?.invoke()
                } else {
                    val rootCacheKey = "local_root:$pathStr:$sftpShowHidden:$sftpTreeMode"
                    val cachedRoot = if (!bypassCache) sftpRemoteDirCache[rootCacheKey]?.takeIf { it.isNotEmpty() } else null
                    if (cachedRoot != null) {
                        populateEntriesIntoRowsCol(null, cachedRoot)
                        onDone?.invoke()
                    } else {
                        Thread {
                            val entries = listLocalEntriesViaCpp26(targetDir, 0)
                            if (entries.isNotEmpty()) {
                                sftpRemoteDirCache[rootCacheKey] = entries
                            }
                            safeRunOnUiThread {
                                if (reqGen == sftpRequestGeneration && activeTab == 1 && activeSftpServer == null && localCurrentDir.absolutePath == pathStr) {
                                    populateEntriesIntoRowsCol(null, entries)
                                }
                                onDone?.invoke()
                            }
                        }.start()
                    }
                }
            } else {
                val requestedPath = remoteCurrentPath.ifBlank { "/" }
                val showHiddenSnap = sftpShowHidden
                val searchSnap = ""
                val cacheKey = "${srv.id}:$requestedPath:$showHiddenSnap:$searchSnap"
                val cached = if (!bypassCache) sftpRemoteDirCache[cacheKey]?.takeIf { it.isNotEmpty() } else null
                if (cached != null) {
                    populateEntriesIntoRowsCol(null, cached)
                    onDone?.invoke()
                } else {
                    var loadingAnim: ValueAnimator? = null
                    if (onDone == null) {
                        rowsCol.removeAllViews()
                        val loadingWrap = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER
                            setPadding(dp(20), dp(42), dp(20), dp(42))
                        }
                        val morphBadge = FrameLayout(this).apply {
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(uiAccentContainer)
                            }
                            elevation = dpF(4f)
                            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                                bottomMargin = dp(10)
                            }
                        }
                        val morphView = BakaSuMorphingIndicatorView(this)
                        morphBadge.addView(morphView, FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER))
                        loadingAnim = ValueAnimator.ofFloat(0f, 6f).apply {
                            duration = 3900L
                            repeatCount = ValueAnimator.INFINITE
                            interpolator = LinearInterpolator()
                            addUpdateListener { morphView.morphPhase = it.animatedValue as Float }
                            start()
                        }
                        loadingWrap.addView(morphBadge)
                        rowsCol.addView(loadingWrap)
                    }

                    Thread {
                        val (err, resolvedPath, remoteEntries) = listRemoteSftpEntriesViaCpp26(
                            srv,
                            requestedPath,
                            showHiddenSnap,
                            searchSnap
                        )
                        if (err == null && remoteEntries.isNotEmpty()) {
                            sftpRemoteDirCache[cacheKey] = remoteEntries
                            val resolvedKey = "${srv.id}:$resolvedPath:$showHiddenSnap:$searchSnap"
                            sftpRemoteDirCache[resolvedKey] = remoteEntries
                        }
                        safeRunOnUiThread {
                            loadingAnim?.cancel()
                            if (reqGen == sftpRequestGeneration && activeTab == 1 && activeSftpServer?.id == srv.id) {
                                if (resolvedPath.isNotBlank() && resolvedPath != remoteCurrentPath) {
                                    remoteCurrentPath = resolvedPath
                                    rebuildBreadcrumbs(true)
                                }
                                populateEntriesIntoRowsCol(err, remoteEntries)
                            }
                            onDone?.invoke()
                        }
                    }.start()
                }
            }
        }

        activeSftpRefreshCallback = refreshSftpListInPlace
        activeSftpBreadcrumbsCallback = rebuildBreadcrumbs
        activeSftpPopulateRowsCallback = populateEntriesIntoRowsCol

        rebuildBreadcrumbs(false)
        refreshSftpListInPlace(forceRemoteRefresh, null)

        // Item 10: Streamlined Create Folder / File Dialog
        // - Removed "Скрипт .sh" and removed the mode-switcher bar (`segBarOuter`)
        // - The large top icon (`heroBadge`) itself toggles between Folder and File on tap!
        // - Default permissions are strictly `chmod 755` for both folders and files.
        openMaterialCreateItemSheet = {
            val srv = activeSftpServer
            val activePathStr = currentActivePathStr()
            val (cDlg, cSheet) = createExpressiveDialog(430)
            var createMode = 0 // 0 = Folder, 1 = File
            var selectedChmod = "755"

            // Top 2-Icon Liquid Hotbar [ 📁 Папка | 📄 Файл ] (like chmod hotbar, but for large icons!)
            val heroHotbarOuter = FrameLayout(this).apply {
                background = tonalBg(uiSurfaceLow, dp(22))
                setPadding(dp(4), dp(4), dp(4), dp(4))
                clipChildren = true
                clipToPadding = true
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    bottomMargin = dp(10)
                }
            }
            val heroSlidingPill = View(this).apply {
                background = makeLiquidGlassPillDrawable(uiAccentContainer, dp(18))
                layoutParams = FrameLayout.LayoutParams(0, 0)
            }
            heroHotbarOuter.addView(heroSlidingPill)

            val heroHotbarRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            heroHotbarOuter.addView(heroHotbarRow)

            val heroTabCells = ArrayList<FrameLayout>(2)
            val heroTabIcons = ArrayList<MaterialIconView>(2)
            val heroSpecs = listOf(
                0 to M3Icon.CREATE_FOLDER,
                1 to M3Icon.FILE
            )

            val hdrTitle = TextView(this).apply {
                text = tr("Новая папка", "New folder")
                gravity = Gravity.CENTER
                setTextColor(COLOR_TEXT_BRIGHT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 19.5f)
                typeface = Typeface.DEFAULT_BOLD
            }

            val hdrPathChip = TextView(this).apply {
                text = activePathStr
                gravity = Gravity.CENTER
                setSingleLine(true)
                setTextColor(uiAccent)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                background = tonalBg(uiSurfaceLow, dp(10))
                setPadding(dp(12), dp(5), dp(12), dp(5))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = dp(6)
                    bottomMargin = dp(14)
                }
            }

            val nameBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = tonalBg(uiSurfaceLow, dp(18))
                setPadding(dp(16), dp(11), dp(16), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(8)
                }
            }
            val nameBoxLabel = TextView(this).apply {
                text = tr("Имя папки (поддерживается вложенность a/b)", "Folder name (supports nested a/b)")
                setTextColor(uiAccent)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            }
            val nameEt = EditText(this).apply {
                hint = "scripts"
                setHintTextColor(COLOR_TEXT_DIM)
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setSingleLine(true)
                background = null
                setPadding(0, dp(4), 0, 0)
            }
            nameBox.addView(nameBoxLabel)
            nameBox.addView(nameEt)

            val contentBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = tonalBg(uiSurfaceLow, dp(18))
                setPadding(dp(16), dp(11), dp(16), dp(12))
                visibility = View.GONE
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(8)
                }
            }
            contentBox.addView(TextView(this).apply {
                text = tr("Начальное содержимое", "Initial content")
                setTextColor(uiAccent)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            })
            val contentEt = EditText(this).apply {
                hint = tr("Необязательно…", "Optional…")
                setHintTextColor(COLOR_TEXT_DIM)
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                minLines = 3
                maxLines = 5
                gravity = Gravity.TOP or Gravity.START
                background = null
                setPadding(0, dp(4), 0, 0)
            }
            contentBox.addView(contentEt)

            val chmodBarOuter = FrameLayout(this).apply {
                background = tonalBg(uiSurfaceLow, dp(14))
                setPadding(dp(4), dp(4), dp(4), dp(4))
                clipChildren = true
                clipToPadding = true
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(14)
                }
            }
            val chmodIndicatorPill = View(this).apply {
                background = makeLiquidGlassPillDrawable(uiAccentContainer, dp(10))
                layoutParams = FrameLayout.LayoutParams(0, 0)
            }
            chmodBarOuter.addView(chmodIndicatorPill)

            val chmodBarRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            chmodBarOuter.addView(chmodBarRow)

            val btnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val chmodModes = listOf("755", "644", "700", "600")
            val chmodTabs = ArrayList<TextView>(4)

            fun updateChmodSelection(newChmod: String, animate: Boolean) {
                selectedChmod = newChmod
                val targetIdx = chmodModes.indexOf(newChmod).coerceAtLeast(0)
                for ((idx, tv) in chmodTabs.withIndex()) {
                    val isSel = (idx == targetIdx)
                    tv.typeface = if (isSel) Typeface.DEFAULT_BOLD else Typeface.MONOSPACE
                    tv.setTextColor(if (isSel) uiOnAccentContainer else COLOR_TEXT_DIM)
                    if (animate) {
                        tv.animate()
                            .scaleX(if (isSel) 1.04f else 1.0f)
                            .scaleY(if (isSel) 1.04f else 1.0f)
                            .setDuration(200L)
                            .setInterpolator(aosp17SpatialInterpolator)
                            .start()
                    } else {
                        tv.scaleX = if (isSel) 1.04f else 1.0f
                        tv.scaleY = if (isSel) 1.04f else 1.0f
                    }
                }
                val targetTab = chmodTabs.getOrNull(targetIdx) ?: return
                if (targetTab.width > 0) {
                    animateLiquidSegmentedPill(chmodIndicatorPill, chmodBarOuter, targetTab, animate)
                }
            }

            fun updateModeSelection(newMode: Int, animate: Boolean) {
                val prevMode = createMode
                val dir = if (newMode >= prevMode) 1 else -1
                createMode = newMode

                for ((idx, ic) in heroTabIcons.withIndex()) {
                    val isSel = (idx == newMode)
                    ic.tintColor = if (isSel) uiAccent else COLOR_TEXT_DIM
                    ic.invalidate()
                    if (animate) {
                        heroTabCells[idx].animate()
                            .scaleX(if (isSel) 1.05f else 0.96f)
                            .scaleY(if (isSel) 1.05f else 0.96f)
                            .setDuration(210L)
                            .setInterpolator(aosp17SpatialInterpolator)
                            .start()
                    } else {
                        heroTabCells[idx].scaleX = if (isSel) 1.05f else 0.96f
                        heroTabCells[idx].scaleY = if (isSel) 1.05f else 0.96f
                    }
                }
                val targetHeroCell = heroTabCells.getOrNull(newMode)
                if (targetHeroCell != null && targetHeroCell.width > 0) {
                    animateLiquidSegmentedPill(heroSlidingPill, heroHotbarOuter, targetHeroCell, animate)
                }

                val isFolder = (newMode == 0)
                if (animate && prevMode != newMode) {
                    if (targetHeroCell != null) {
                        triggerFolderShakeAnimation(targetHeroCell, dir)
                    }
                    hdrTitle.alpha = 0.3f
                    hdrTitle.translationX = dir * dpF(14f)
                    animEngine.morph(hdrTitle, alpha = 1f, tx = 0f, durationMs = 210L, interp = aosp17SpatialInterpolator)
                    nameBox.alpha = 0.6f
                    nameBox.translationX = dir * dpF(10f)
                    animEngine.morph(nameBox, alpha = 1f, tx = 0f, durationMs = 210L, interp = aosp17SpatialInterpolator)
                }

                hdrTitle.text = if (isFolder) tr("Новая папка", "New folder") else tr("Новый файл", "New file")
                nameBoxLabel.text = if (isFolder) {
                    tr("Имя папки (поддерживается вложенность a/b)", "Folder name (supports nested a/b)")
                } else {
                    tr("Имя файла", "File name")
                }
                nameEt.hint = if (isFolder) "scripts" else "config.json"

                if (animate) {
                    animateSectionExpandCollapse(contentBox, expand = !isFolder, durationMs = 240L)
                } else {
                    contentBox.visibility = if (isFolder) View.GONE else View.VISIBLE
                }
            }

            for ((mCode, icEnum) in heroSpecs) {
                val isSel = (createMode == mCode)
                val icView = MaterialIconView(
                    this,
                    icEnum,
                    if (isSel) uiAccent else COLOR_TEXT_DIM,
                    27f,
                    2.15f
                )
                val cell = FrameLayout(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(68), dp(50))
                    addView(icView)
                    attachSmoothPressAnimation(this, 0.93f)
                    setOnClickListener {
                        if (createMode == mCode) return@setOnClickListener
                        triggerHaptic(0.85f)
                        updateModeSelection(mCode, animate = true)
                        updateChmodSelection("755", animate = true)
                    }
                }
                heroTabIcons.add(icView)
                heroTabCells.add(cell)
                heroHotbarRow.addView(cell)
            }

            cSheet.addView(heroHotbarOuter)
            cSheet.addView(hdrTitle)
            cSheet.addView(hdrPathChip)
            cSheet.addView(nameBox)
            cSheet.addView(contentBox)
            cSheet.addView(chmodBarOuter)

            for (mode in chmodModes) {
                val isModeSel = (selectedChmod == mode)
                val mBtn = TextView(this).apply {
                    text = "chmod $mode"
                    gravity = Gravity.CENTER
                    setSingleLine(true)
                    typeface = if (isModeSel) Typeface.DEFAULT_BOLD else Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setTextColor(if (isModeSel) uiOnAccentContainer else COLOR_TEXT_DIM)
                    setPadding(dp(6), dp(7), dp(6), dp(7))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    attachSmoothPressAnimation(this, 0.95f)
                    setOnClickListener {
                        if (selectedChmod == mode) return@setOnClickListener
                        triggerHaptic(0.75f)
                        updateChmodSelection(mode, animate = true)
                    }
                }
                chmodTabs.add(mBtn)
                chmodBarRow.addView(mBtn)
            }

            chmodBarRow.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (chmodBarRow.viewTreeObserver.isAlive) {
                        chmodBarRow.viewTreeObserver.removeOnPreDrawListener(this)
                    }
                    val firstHeroCell = heroTabCells.getOrNull(createMode)
                    if (firstHeroCell != null) {
                        animateLiquidSegmentedPill(heroSlidingPill, heroHotbarOuter, firstHeroCell, animate = false)
                    }
                    val chmodIdx = chmodModes.indexOf(selectedChmod).coerceAtLeast(0)
                    val firstChmodTab = chmodTabs.getOrNull(chmodIdx)
                    if (firstChmodTab != null) {
                        animateLiquidSegmentedPill(chmodIndicatorPill, chmodBarOuter, firstChmodTab, animate = false)
                    }
                    return true
                }
            })

            val cancelBtn = TextView(this).apply {
                text = tr("Отмена", "Cancel")
                gravity = Gravity.CENTER
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                background = tonalBg(uiSurfaceLow, dp(16))
                setPadding(dp(16), dp(12), dp(16), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(8)
                }
                attachSmoothPressAnimation(this, 0.96f)
                setOnClickListener {
                    triggerHaptic(0.75f)
                    cDlg.dismiss()
                }
            }
            val createBtn = TextView(this).apply {
                text = tr("Создать", "Create")
                gravity = Gravity.CENTER
                setTextColor(uiOnAccentContainer)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                background = tonalBg(uiAccentContainer, dp(16))
                setPadding(dp(16), dp(12), dp(16), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                attachSmoothPressAnimation(this, 0.96f)
                setOnClickListener {
                    triggerHaptic(0.9f)
                    val n = nameEt.text.toString().trim().trim('/')
                    if (n.isEmpty() || n.contains("..") || n.contains("\\")) {
                        Toast.makeText(this@showWorkspaceHubDialog, tr("Недопустимое имя", "Invalid name"), Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    val isFolder = (createMode == 0)
                    val initTxt = contentEt.text.toString()
                    if (srv == null) {
                        val target = File(localCurrentDir, n)
                        cDlg.dismiss()
                        if (localCurrentDir.canWrite()) {
                            try {
                                if (isFolder) {
                                    target.mkdirs()
                                } else {
                                    target.parentFile?.mkdirs()
                                    target.writeText(initTxt)
                                }
                                Runtime.getRuntime().exec(arrayOf("/system/bin/chmod", selectedChmod, target.absolutePath)).waitFor()
                            } catch (_: Throwable) {}
                            refreshSftpListInPlace(false, null)
                        } else {
                            Thread {
                                val fullLocal = target.absolutePath
                                if (isFolder) {
                                    nativeExecLocalRootCmd("mkdir -p -- ${shellEscapeSingle(fullLocal)} && chmod $selectedChmod -- ${shellEscapeSingle(fullLocal)}")
                                } else if (initTxt.isEmpty()) {
                                    nativeExecLocalRootCmd("touch -- ${shellEscapeSingle(fullLocal)} && chmod $selectedChmod -- ${shellEscapeSingle(fullLocal)}")
                                } else {
                                    val b64 = android.util.Base64.encodeToString(initTxt.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                                    nativeExecLocalRootCmd("printf '%s' ${shellEscapeSingle(b64)} | base64 -d > ${shellEscapeSingle(fullLocal)} && chmod $selectedChmod -- ${shellEscapeSingle(fullLocal)}")
                                }
                                safeRunOnUiThread { refreshSftpListInPlace(false, null) }
                            }.start()
                        }
                    } else {
                        val fullRemote = if (remoteCurrentPath == "/") "/$n" else "$remoteCurrentPath/$n"
                        cDlg.dismiss()
                        Thread {
                            if (isFolder) {
                                runRemoteSftpViaCpp26(srv, "mkdir -p -- ${shellEscapeSingle(fullRemote)} && chmod $selectedChmod -- ${shellEscapeSingle(fullRemote)}")
                            } else if (initTxt.isEmpty()) {
                                runRemoteSftpViaCpp26(srv, "touch -- ${shellEscapeSingle(fullRemote)} && chmod $selectedChmod -- ${shellEscapeSingle(fullRemote)}")
                            } else {
                                val b64 = android.util.Base64.encodeToString(initTxt.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                                runRemoteSftpViaCpp26(srv, "printf '%s' ${shellEscapeSingle(b64)} | base64 -d > ${shellEscapeSingle(fullRemote)} && chmod $selectedChmod -- ${shellEscapeSingle(fullRemote)}")
                            }
                            safeRunOnUiThread { refreshSftpListInPlace(true, null) }
                        }.start()
                    }
                }
            }
            btnRow.addView(cancelBtn)
            btnRow.addView(createBtn)
            cSheet.addView(btnRow)
            cDlg.show()
        }

        fun importBytesToCurrentDestination(rawFileName: String, bytes: ByteArray) {
            val fileName = File(rawFileName).name
                .replace(Regex("[/\\\\\u0000]"), "_")
                .trim()
                .takeUnless { it.isEmpty() || it == "." || it == ".." }
                ?: "imported_file"
            val srv = activeSftpServer
            if (srv == null) {
                val dst = File(localCurrentDir, fileName)
                val baseCanon = try { localCurrentDir.canonicalPath } catch (_: Throwable) { localCurrentDir.absolutePath }
                val dstCanon = try { dst.canonicalPath } catch (_: Throwable) { dst.absolutePath }
                if (dstCanon != baseCanon && !dstCanon.startsWith(baseCanon + File.separator)) {
                    Toast.makeText(this, "Error: invalid filename", Toast.LENGTH_SHORT).show()
                    return
                }
                if (localCurrentDir.canWrite()) {
                    try {
                        dst.writeBytes(bytes)
                        Toast.makeText(this, tr("Импортировано: $fileName", "Imported: $fileName"), Toast.LENGTH_SHORT).show()
                        refreshSftpListInPlace(false, null)
                    } catch (e: Throwable) {
                        Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    if (bytes.size > 90 * 1024) {
                        Toast.makeText(this, tr("Файл слишком большой для root-импорта (>90 КБ)", "File too large for root import (>90 KB)"), Toast.LENGTH_LONG).show()
                        return
                    }
                    Thread {
                        val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                        nativeExecLocalRootCmd("printf '%s' ${shellEscapeSingle(b64)} | base64 -d > ${shellEscapeSingle(dst.absolutePath)}")
                        safeRunOnUiThread {
                            Toast.makeText(this, tr("Импортировано: $fileName", "Imported: $fileName"), Toast.LENGTH_SHORT).show()
                            refreshSftpListInPlace(false, null)
                        }
                    }.start()
                }
            } else {
                if (bytes.size > 90 * 1024) {
                    Toast.makeText(this, tr("Файл слишком большой для SFTP-импорта (>90 КБ)", "File too large for SFTP import (>90 KB)"), Toast.LENGTH_LONG).show()
                    return
                }
                Toast.makeText(this, tr("Загрузка $fileName на ${srv.label}…", "Uploading $fileName to ${srv.label}…"), Toast.LENGTH_SHORT).show()
                Thread {
                    val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    val remoteTarget = if (remoteCurrentPath == "/") "/$fileName" else "$remoteCurrentPath/$fileName"
                    val (ok, err) = runRemoteSftpViaCpp26(
                        srv,
                        "printf '%s' ${shellEscapeSingle(b64)} | base64 -d > ${shellEscapeSingle(remoteTarget)}"
                    )
                    safeRunOnUiThread {
                        if (ok) {
                            Toast.makeText(this, tr("Загружено: $fileName", "Uploaded: $fileName"), Toast.LENGTH_SHORT).show()
                            refreshSftpListInPlace(true, null)
                        } else {
                            Toast.makeText(this, "Error: ${err.take(120)}", Toast.LENGTH_LONG).show()
                        }
                    }
                }.start()
            }
        }

        openMaterialImportSheet = {
            val srv = activeSftpServer
            val activePathStr = currentActivePathStr()
            val (uDlg, uSheet) = createExpressiveDialog(430)

            val heroBadge = FrameLayout(this).apply {
                background = tonalBg(uiAccentContainer, dp(18))
                layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    bottomMargin = dp(10)
                }
                addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.UPLOAD, uiAccent, 26f, 2.15f))
            }
            uSheet.addView(heroBadge)

            uSheet.addView(TextView(this).apply {
                text = if (srv == null) tr("Импорт файла", "Import file") else tr("Выгрузить файл на ${srv.label}", "Upload file to ${srv.label}")
                gravity = Gravity.CENTER
                setTextColor(COLOR_TEXT_BRIGHT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                typeface = Typeface.DEFAULT_BOLD
            })
            uSheet.addView(TextView(this).apply {
                text = activePathStr
                gravity = Gravity.CENTER
                setSingleLine(true)
                setTextColor(uiAccent)
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setPadding(0, dp(4), 0, dp(14))
            })

            val sysPickerCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = tonalBg(uiAccentContainer, dp(20))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(10)
                }
                attachSmoothPressAnimation(this, 0.97f)
                setOnClickListener {
                    triggerHaptic(0.9f)
                    uDlg.dismiss()
                    launchSystemFilePickerForImport { uri ->
                        Thread {
                            try {
                                val name = queryUriDisplayName(uri)
                                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                if (bytes != null) {
                                    safeRunOnUiThread {
                                        importBytesToCurrentDestination(name, bytes)
                                    }
                                }
                            } catch (e: Throwable) {
                                safeRunOnUiThread {
                                    Toast.makeText(this@showWorkspaceHubDialog, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }.start()
                    }
                }
            }
            sysPickerCard.addView(
                FrameLayout(this).apply {
                    background = tonalBg(blendColor(uiAccentContainer, uiAccent, 0.20f), dp(12))
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                        marginEnd = dp(14)
                    }
                    addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.FOLDER_OPEN, uiOnAccentContainer, 21f, 2.1f))
                }
            )
            val spCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            spCol.addView(TextView(this).apply {
                text = tr("Выбрать через проводник Android", "Choose via Android file picker")
                setTextColor(uiOnAccentContainer)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            })
            spCol.addView(TextView(this).apply {
                text = tr("Открыть системное меню выбора любого файла", "Open native system document picker")
                setTextColor(uiAccent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setPadding(0, dp(2), 0, 0)
            })
            sysPickerCard.addView(spCol)
            uSheet.addView(sysPickerCard)

            val dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val recentDlFiles = try {
                dlDir.listFiles()?.filter { it.isFile && it.canRead() }
                    ?.sortedByDescending { it.lastModified() }
                    ?.take(4) ?: emptyList()
            } catch (_: Throwable) {
                emptyList()
            }

            if (recentDlFiles.isNotEmpty()) {
                uSheet.addView(TextView(this).apply {
                    text = tr("Быстрый выбор из Загрузок (Download)", "Recent files in Download")
                    setTextColor(COLOR_TEXT_DIM)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setPadding(dp(4), dp(2), dp(4), dp(6))
                })
                for ((rIdx, rf) in recentDlFiles.withIndex()) {
                    val rCard = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(14), dp(10), dp(14), dp(10))
                        background = segmentedCardBg(rIdx, recentDlFiles.size, uiSurfaceLow, 0, 18f, 4f)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            bottomMargin = if (rIdx < recentDlFiles.lastIndex) dp(2) else dp(10)
                        }
                        attachSmoothPressAnimation(this, 0.98f)
                        setOnClickListener {
                            triggerHaptic(0.85f)
                            uDlg.dismiss()
                            try {
                                importBytesToCurrentDestination(rf.name, rf.readBytes())
                            } catch (e: Throwable) {
                                Toast.makeText(this@showWorkspaceHubDialog, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    rCard.addView(
                        FrameLayout(this).apply {
                            background = tonalBg(uiSurfaceContainer, dp(10))
                            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                                marginEnd = dp(12)
                            }
                            addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.FILE, uiAccent, 18f, 2.0f))
                        }
                    )
                    val rCol = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    rCol.addView(TextView(this).apply {
                        text = rf.name
                        setSingleLine(true)
                        setTextColor(COLOR_TEXT_BRIGHT)
                        typeface = Typeface.MONOSPACE
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    })
                    rCol.addView(TextView(this).apply {
                        text = formatSize(rf.length())
                        setTextColor(COLOR_TEXT_DIM)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    })
                    rCard.addView(rCol)
                    uSheet.addView(rCard)
                }
            }

            val closeBtn = TextView(this).apply {
                text = tr("Закрыть", "Close")
                gravity = Gravity.CENTER
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                background = tonalBg(uiSurfaceLow, dp(16))
                setPadding(dp(16), dp(12), dp(16), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                attachSmoothPressAnimation(this, 0.97f)
                setOnClickListener {
                    triggerHaptic(0.75f)
                    uDlg.dismiss()
                }
            }
            uSheet.addView(closeBtn)
            uDlg.show()
        }

        val bottomBarRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM
            clipChildren = false
            clipToPadding = false
            setPadding(dp(12), dp(4), dp(12), dp(20))
            translationY = -currentHubImeLiftPx
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            )
        }
        activeHubBottomBarUpdater = { liftPx, fromImeAnim ->
            if (fromImeAnim) {
                bottomBarRow.animate().cancel()
                bottomBarRow.translationY = -liftPx
            } else if (abs(bottomBarRow.translationY - (-liftPx)) > 1f) {
                bottomBarRow.animate()
                    .translationY(-liftPx)
                    .setDuration(210L)
                    .setInterpolator(aosp17SpatialInterpolator)
                    .start()
            }
        }

        // Search Filter & Sort Chips Bar (with C++26 liquid sliding segmented pill animation)
        val searchFiltersWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeM3FloatingSurfaceDrawable(dp(20), tintWithAccent = false)
            elevation = dpF(8f)
            clipChildren = false
            clipToPadding = false
            setPadding(dp(5), dp(4), dp(5), dp(4))
            visibility = if (sftpSearchActive) View.VISIBLE else View.GONE
            alpha = if (sftpSearchActive) 1f else 0f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(6)
            }
        }

        val filterTabsOuter = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(28)
            )
        }
        val filterSlidingPill = View(this).apply {
            background = makeLiquidGlassPillDrawable(uiAccentContainer, dp(14))
            layoutParams = FrameLayout.LayoutParams(0, dp(28))
        }
        filterTabsOuter.addView(filterSlidingPill)

        val filterTabsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(28)
            )
        }
        filterTabsOuter.addView(filterTabsRow)
        searchFiltersWrap.addView(filterTabsOuter)

        val filterTabViews = ArrayList<TextView>(3)
        val filterItems = listOf(
            0 to tr("Все", "All"),
            1 to tr("Папки", "Dirs"),
            2 to tr("Файлы", "Files")
        )

        fun updateSearchFilterTabStyles(animate: Boolean) {
            val targetTab = filterTabViews.getOrNull(sftpSearchFilterType) ?: return
            if (filterTabsOuter.width > 0 && targetTab.width > 0) {
                animateLiquidSegmentedPill(filterSlidingPill, filterTabsOuter, targetTab, animate = animate)
            } else {
                filterTabsOuter.post {
                    val t = filterTabViews.getOrNull(sftpSearchFilterType)
                    if (t != null) {
                        animateLiquidSegmentedPill(filterSlidingPill, filterTabsOuter, t, animate = false)
                    }
                }
            }
            for ((idx, tv) in filterTabViews.withIndex()) {
                val sel = (idx == sftpSearchFilterType)
                val targetCol = if (sel) uiOnAccentContainer else COLOR_TEXT_DIM
                if (animate && tv.currentTextColor != targetCol) {
                    val startCol = tv.currentTextColor
                    ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = 240L
                        interpolator = aosp17SpatialInterpolator
                        addUpdateListener { va ->
                            val p = va.animatedValue as Float
                            tv.setTextColor(blendColor(startCol, targetCol, p))
                        }
                        start()
                    }
                } else {
                    tv.setTextColor(targetCol)
                }
            }
        }

        for ((fCode, fTitle) in filterItems) {
            val isSel = (sftpSearchFilterType == fCode)
            val chip = TextView(this).apply {
                text = fTitle
                gravity = Gravity.CENTER
                setSingleLine(true)
                setTextColor(if (isSel) uiOnAccentContainer else COLOR_TEXT_DIM)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                background = null
                setPadding(dp(11), dp(4), dp(11), dp(4))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(28)
                )
                attachSmoothPressAnimation(this, 0.94f)
                setOnClickListener {
                    if (sftpSearchFilterType != fCode) {
                        triggerHaptic(0.85f)
                        sftpSearchFilterType = fCode
                        updateSearchFilterTabStyles(animate = true)
                        refreshSftpListInPlace(false, null)
                    }
                }
            }
            filterTabViews.add(chip)
            filterTabsRow.addView(chip)
        }

        // Subtle vertical separator between liquid filter pill and sort button
        val filterDivider = View(this).apply {
            background = tonalBg(withAlpha(COLOR_TEXT_DIM, 55), dp(1))
            layoutParams = LinearLayout.LayoutParams(dp(1), dp(16)).apply {
                setMargins(dp(3), 0, dp(4), 0)
            }
        }
        searchFiltersWrap.addView(filterDivider)

        fun sortTitleText(): String = when (sftpSortMode) {
            1 -> tr("⇅ Размер", "⇅ Size")
            2 -> tr("⇅ Дата", "⇅ Date")
            else -> tr("⇅ Имя", "⇅ Name")
        }

        val sortChip = TextView(this).apply {
            text = sortTitleText()
            gravity = Gravity.CENTER
            setSingleLine(true)
            setTextColor(if (sftpSortMode != 0) uiAccent else COLOR_TEXT_BRIGHT)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            background = tonalBg(uiSurfaceHigh, dp(14))
            setPadding(dp(10), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(28)
            )
            attachSmoothPressAnimation(this, 0.94f)
            setOnClickListener {
                triggerHaptic(0.9f)
                sftpSortMode = (sftpSortMode + 1) % 3
                text = sortTitleText()
                setTextColor(if (sftpSortMode != 0) uiAccent else COLOR_TEXT_BRIGHT)
                animEngine.pulse(this, 0.90f, 180L)
                refreshSftpListInPlace(false, null)
            }
        }
        searchFiltersWrap.addView(sortChip)

        fun rebuildSearchFilterChips() {
            updateSearchFilterTabStyles(animate = false)
            sortChip.text = sortTitleText()
            sortChip.setTextColor(if (sftpSortMode != 0) uiAccent else COLOR_TEXT_BRIGHT)
        }

        bottomBarRow.addView(searchFiltersWrap)

        val floatingPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeM3FloatingSurfaceDrawable(dp(32), tintWithAccent = false)
            elevation = dpF(12f)
            clipChildren = true
            clipToPadding = true
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutParams = if (sftpSearchActive) {
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
            } else {
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(60))
            }
        }

        val bentoButtons = ArrayList<FrameLayout>()
        val bentoDrawables = ArrayList<GradientDrawable>()
        val bentoIcons = ArrayList<MaterialIconView>()
        val bentoActiveStates = ArrayList<Boolean>()

        val inactiveBentoColor = blendColor(uiSurfaceHigh, uiAccentContainer, 0.28f)
        val activeBentoColor = uiAccentContainer
        val primaryActionBentoColor = uiAccent

        fun baseBentoWidthPx(idx: Int): Int {
            val isAct = bentoActiveStates.getOrNull(idx) == true
            return if (isAct) dp(60) else dp(44)
        }

        fun animateBentoHoldState(
            pressedIdx: Int,
            holding: Boolean,
            newActiveState: Boolean,
            isPrimaryAccent: Boolean = false
        ) {
            val btn = bentoButtons.getOrNull(pressedIdx) ?: return
            val bg = bentoDrawables.getOrNull(pressedIdx) ?: return
            val ic = bentoIcons.getOrNull(pressedIdx) ?: return

            (btn.tag as? ValueAnimator)?.cancel()
            bentoActiveStates[pressedIdx] = newActiveState

            val baseSelfW = baseBentoWidthPx(pressedIdx).toFloat()
            val holdDeltaPx = dpF(12f)
            val curW = btn.layoutParams.width.toFloat().coerceAtLeast(dpF(34f))
            val targetW = if (holding) (baseSelfW + holdDeltaPx) else baseSelfW
            val startRad = bg.cornerRadius.takeIf { it > 0f } ?: dpF(23f)
            val targetRad = if (holding) dpF(11f) else dpF(23f)

            val targetFill = when {
                isPrimaryAccent -> primaryActionBentoColor
                holding || newActiveState -> activeBentoColor
                else -> inactiveBentoColor
            }
            val targetTint = when {
                isPrimaryAccent -> uiSurface
                holding || newActiveState -> uiOnAccentContainer
                else -> COLOR_TEXT_BRIGHT
            }
            bg.setColor(targetFill)
            ic.tintColor = targetTint
            ic.invalidate()

            val leftIdx = pressedIdx - 1
            val rightIdx = pressedIdx + 1
            val hasLeft = leftIdx >= 0
            val hasRight = rightIdx < bentoButtons.size
            val leftShrink = if (!holding) 0f else if (hasLeft && hasRight) holdDeltaPx * 0.5f else if (hasLeft) holdDeltaPx else 0f
            val rightShrink = if (!holding) 0f else if (hasLeft && hasRight) holdDeltaPx * 0.5f else if (hasRight) holdDeltaPx else 0f
            val leftStartW = if (hasLeft) bentoButtons[leftIdx].layoutParams.width.toFloat() else 0f
            val rightStartW = if (hasRight) bentoButtons[rightIdx].layoutParams.width.toFloat() else 0f
            val leftTargetW = if (hasLeft) (baseBentoWidthPx(leftIdx).toFloat() - leftShrink).coerceAtLeast(dpF(32f)) else 0f
            val rightTargetW = if (hasRight) (baseBentoWidthPx(rightIdx).toFloat() - rightShrink).coerceAtLeast(dpF(32f)) else 0f

            val startScaleY = btn.scaleY
            val targetScaleY = if (holding) 0.93f else 1.0f

            val anim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = if (holding) 130L else 380L
                interpolator = LinearInterpolator()
                addUpdateListener { va ->
                    val t = (va.animatedValue as Float).coerceIn(0f, 1f)
                    val prog = if (holding) {
                        1f - (1f - t) * (1f - t)
                    } else {
                        1f - kotlin.math.exp(-3.3f * t) * kotlin.math.cos(6.4f * t)
                    }
                    val radProg = if (holding) {
                        1f - (1f - t) * (1f - t)
                    } else {
                        (1f - kotlin.math.exp(-3.8f * t) * kotlin.math.cos(5.2f * t)).coerceIn(0f, 1.15f)
                    }

                    bg.cornerRadius = (startRad + (targetRad - startRad) * radProg).coerceAtLeast(dpF(8f))
                    btn.scaleY = (startScaleY + (targetScaleY - startScaleY) * prog).coerceIn(0.88f, 1.08f)
                    val lp = btn.layoutParams as LinearLayout.LayoutParams
                    lp.width = (curW + (targetW - curW) * prog).roundToInt().coerceAtLeast(dp(36))
                    btn.layoutParams = lp

                    if (leftIdx >= 0) {
                        val lBtn = bentoButtons[leftIdx]
                        val lLp = lBtn.layoutParams as LinearLayout.LayoutParams
                        lLp.width = (leftStartW + (leftTargetW - leftStartW) * prog).roundToInt().coerceAtLeast(dp(36))
                        lBtn.layoutParams = lLp
                    }
                    if (rightIdx < bentoButtons.size) {
                        val rBtn = bentoButtons[rightIdx]
                        val rLp = rBtn.layoutParams as LinearLayout.LayoutParams
                        rLp.width = (rightStartW + (rightTargetW - rightStartW) * prog).roundToInt().coerceAtLeast(dp(36))
                        rBtn.layoutParams = rLp
                    }
                }
            }
            btn.tag = anim
            anim.start()
        }

        fun makeBentoPillBtn(
            icon: M3Icon,
            initialActive: Boolean = false,
            isPrimaryAccent: Boolean = false,
            onClick: (Int) -> Unit
        ): FrameLayout {
            val idx = bentoButtons.size
            bentoActiveStates.add(initialActive)
            val initFill = when {
                isPrimaryAccent -> primaryActionBentoColor
                initialActive -> activeBentoColor
                else -> inactiveBentoColor
            }
            val initTint = when {
                isPrimaryAccent -> uiSurface
                initialActive -> uiOnAccentContainer
                else -> COLOR_TEXT_BRIGHT
            }
            val bgDrawable = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpF(23f)
                setColor(initFill)
            }
            val icView = MaterialIconView(
                this@showWorkspaceHubDialog,
                icon = icon,
                tintColor = initTint,
                iconSizeDp = 21.5f,
                strokeWidthDp = 2.1f
            )
            var downMs = 0L
            val releaseTask = Runnable {
                if (idx < bentoActiveStates.size) {
                    animateBentoHoldState(
                        idx,
                        holding = false,
                        newActiveState = bentoActiveStates[idx],
                        isPrimaryAccent = isPrimaryAccent
                    )
                }
            }
            val frame = FrameLayout(this).apply {
                background = bgDrawable
                layoutParams = LinearLayout.LayoutParams(
                    if (initialActive) dp(60) else dp(44),
                    dp(46)
                ).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                }
                addView(icView)
                setOnTouchListener { v, ev ->
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            v.removeCallbacks(releaseTask)
                            downMs = SystemClock.uptimeMillis()
                            triggerHaptic(0.85f)
                            animateBentoHoldState(idx, holding = true, newActiveState = bentoActiveStates[idx], isPrimaryAccent = isPrimaryAccent)
                            false
                        }
                        MotionEvent.ACTION_CANCEL -> {
                            v.removeCallbacks(releaseTask)
                            releaseTask.run()
                            false
                        }
                        MotionEvent.ACTION_UP -> {
                            val heldMs = SystemClock.uptimeMillis() - downMs
                            if (heldMs < 130L) {
                                v.postDelayed(releaseTask, (130L - heldMs).coerceIn(45L, 120L))
                            } else {
                                v.postDelayed(releaseTask, 12L)
                            }
                            false
                        }
                        else -> false
                    }
                }
                setOnClickListener {
                    onClick(idx)
                }
            }
            bentoButtons.add(frame)
            bentoDrawables.add(bgDrawable)
            bentoIcons.add(icView)
            return frame
        }

        lateinit var populateBottomFloatingPill: (Boolean) -> Unit
        val closeSftpSearchFn: () -> Unit = {
            if (sftpSearchActive) {
                sftpSearchActive = false
                if (sftpSearchQuery.isNotEmpty() || sftpSearchFilterType != 0) {
                    sftpSearchQuery = ""
                    sftpSearchFilterType = 0
                    rebuildSearchFilterChips()
                    refreshSftpListInPlace(false, null)
                }
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(floatingPill.windowToken, 0)
                populateBottomFloatingPill(true)
            }
        }
        activeCloseSftpSearchCallback = closeSftpSearchFn

        populateBottomFloatingPill = { animateMorph ->
            (floatingPill.tag as? ValueAnimator)?.cancel()
            val oldW = floatingPill.width
            floatingPill.removeAllViews()
            bentoButtons.clear()
            bentoDrawables.clear()
            bentoIcons.clear()
            bentoActiveStates.clear()

            if (sftpSearchActive) {
                rebuildSearchFilterChips()
                searchFiltersWrap.visibility = View.VISIBLE
                if (animateMorph) {
                    searchFiltersWrap.alpha = 0f
                    searchFiltersWrap.translationY = dpF(8f)
                    animEngine.morph(searchFiltersWrap, alpha = 1f, ty = 0f, durationMs = 220L, interp = aosp17SpatialInterpolator)
                } else {
                    searchFiltersWrap.alpha = 1f
                    searchFiltersWrap.translationY = 0f
                }

                floatingPill.addView(makeBentoPillBtn(M3Icon.ARROW_BACK, initialActive = false) { _ ->
                    closeSftpSearchFn()
                })
                val searchEt = EditText(this).apply {
                    setText(sftpSearchQuery)
                    hint = tr("Поиск в папке…", "Search in folder…")
                    setHintTextColor(COLOR_TEXT_DIM)
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setSingleLine(true)
                    minWidth = 0
                    minimumWidth = 0
                    background = null
                    setPadding(dp(8), 0, dp(8), 0)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val clearBtn = FrameLayout(this).apply {
                    visibility = if (sftpSearchQuery.isNotEmpty()) View.VISIBLE else View.GONE
                    layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply {
                        marginEnd = dp(2)
                    }
                    addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.CLOSE, COLOR_TEXT_DIM, 16f, 2.0f))
                    attachSmoothPressAnimation(this, 0.90f)
                    setOnClickListener {
                        triggerHaptic(0.75f)
                        searchEt.setText("")
                    }
                }
                searchEt.addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(s: Editable?) {
                        sftpSearchQuery = s?.toString() ?: ""
                        clearBtn.visibility = if (sftpSearchQuery.isNotEmpty()) View.VISIBLE else View.GONE
                        refreshSftpListInPlace(false, null)
                    }
                })
                floatingPill.addView(searchEt)
                floatingPill.addView(clearBtn)
                floatingPill.addView(makeBentoPillBtn(M3Icon.SEARCH, initialActive = true) { idx ->
                    bentoActiveStates[idx] = true
                    sftpSearchQuery = searchEt.text.toString()
                    refreshSftpListInPlace(false, null)
                })
                searchEt.post {
                    searchEt.requestFocus()
                    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(searchEt, 0)
                }
            } else {
                if (animateMorph && searchFiltersWrap.visibility == View.VISIBLE) {
                    animEngine.morph(searchFiltersWrap, alpha = 0f, ty = dpF(8f), durationMs = 180L, interp = aosp17SpatialInterpolator) {
                        if (!sftpSearchActive) searchFiltersWrap.visibility = View.GONE
                    }
                } else {
                    searchFiltersWrap.visibility = View.GONE
                }

                floatingPill.addView(makeBentoPillBtn(M3Icon.SEARCH, initialActive = false) { _ ->
                    sftpSearchActive = true
                    populateBottomFloatingPill(true)
                })
                floatingPill.addView(makeBentoPillBtn(M3Icon.TREE, initialActive = sftpTreeMode) { idx ->
                    triggerHaptic(1.4f)
                    val nextTree = !sftpTreeMode
                    bentoActiveStates[idx] = nextTree
                    sftpTransitionDir = 0
                    if (!nextTree && expandedTreePaths.isNotEmpty()) {
                        val nestedRefs = activeRowRefs.filter { it.item.depth > 0 }
                        expandedTreePaths.clear()
                        animateTreeChevronsInPlace(false)
                        if (nestedRefs.isEmpty()) {
                            sftpTreeMode = false
                            refreshSftpListInPlace(false, null)
                        } else {
                            val rowW = (rowsCol.width - rowsCol.paddingLeft - rowsCol.paddingRight)
                                .takeIf { it > 0 } ?: (resources.displayMetrics.widthPixels - dp(28))
                            animEngine.animateRowsAccordion(
                                rows = nestedRefs.map { it.row },
                                expand = false,
                                parentWidthPx = rowW,
                                durationMs = 230L
                            ) {
                                sftpTreeMode = false
                                refreshSftpListInPlace(false, null)
                            }
                        }
                    } else {
                        sftpTreeMode = nextTree
                        animateTreeChevronsInPlace(nextTree)
                    }
                })
                floatingPill.addView(makeBentoPillBtn(M3Icon.EYE, initialActive = sftpShowHidden) { idx ->
                    triggerHaptic(1.4f)
                    val nextHidden = !sftpShowHidden
                    bentoActiveStates[idx] = nextHidden
                    sftpTransitionDir = 0
                    if (nextHidden) {
                        sftpShowHidden = true
                        justRevealedHiddenFiles = true
                        refreshSftpListInPlace(false, null)
                    } else {
                        val baseDirTrim = currentActivePathStr().trimEnd('/')
                        val hiddenRefs = activeRowRefs.filter {
                            it.item.name.startsWith(".") ||
                                it.item.path.substringAfter(baseDirTrim, "").contains("/.")
                        }
                        if (hiddenRefs.isEmpty()) {
                            sftpShowHidden = false
                            refreshSftpListInPlace(false, null)
                        } else {
                            val rowW = (rowsCol.width - rowsCol.paddingLeft - rowsCol.paddingRight)
                                .takeIf { it > 0 } ?: (resources.displayMetrics.widthPixels - dp(28))
                            animEngine.animateRowsAccordion(
                                rows = hiddenRefs.map { it.row },
                                expand = false,
                                parentWidthPx = rowW,
                                durationMs = 230L
                            ) {
                                sftpShowHidden = false
                                refreshSftpListInPlace(false, null)
                            }
                        }
                    }
                })
                floatingPill.addView(makeBentoPillBtn(M3Icon.CREATE_FOLDER, initialActive = false) { _ ->
                    openMaterialCreateItemSheet()
                })
                floatingPill.addView(makeBentoPillBtn(M3Icon.UPLOAD, initialActive = true, isPrimaryAccent = true) { _ ->
                    openMaterialImportSheet()
                })
            }

            if (animateMorph && oldW > 0) {
                val targetFullW = (bottomBarRow.width - bottomBarRow.paddingLeft - bottomBarRow.paddingRight)
                    .takeIf { it > 0 } ?: (resources.displayMetrics.widthPixels - dp(24))
                val endW = if (sftpSearchActive) {
                    targetFullW
                } else {
                    floatingPill.measure(
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                        View.MeasureSpec.makeMeasureSpec(dp(60), View.MeasureSpec.EXACTLY)
                    )
                    floatingPill.measuredWidth.coerceAtLeast(dp(260))
                }
                floatingPill.alpha = 0.90f
                val morphAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 250L
                    interpolator = aosp17SpatialInterpolator
                    addUpdateListener { va ->
                        val f = (va.animatedValue as Float).coerceIn(0f, 1f)
                        floatingPill.alpha = 0.90f + 0.10f * f
                        val lp = LinearLayout.LayoutParams(
                            (oldW + (endW - oldW) * f).roundToInt(),
                            dp(60)
                        )
                        floatingPill.layoutParams = lp
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        private var isCancelled = false
                        override fun onAnimationCancel(animation: android.animation.Animator) {
                            isCancelled = true
                        }
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            if (isCancelled) return
                            floatingPill.alpha = 1f
                            floatingPill.layoutParams = if (sftpSearchActive) {
                                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
                            } else {
                                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(60))
                            }
                            floatingPill.requestLayout()
                        }
                    })
                }
                floatingPill.tag = morphAnim
                morphAnim.start()
            } else {
                floatingPill.alpha = 1f
                floatingPill.layoutParams = if (sftpSearchActive) {
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
                } else {
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(60))
                }
            }
        }

        populateBottomFloatingPill(false)
        bottomBarRow.addView(floatingPill)
        contentFrame.addView(bottomBarRow)
    }

    // TAB 2: Packages (Separated User Removable vs Core Protected Packages)
    fun renderPackagesTab() {
        contentFrame.removeAllViews()
        animateAosp17PageTransition(contentFrame, forward = activeTab >= previousTab)

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(6))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        contentFrame.addView(outer)

        val summaryCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = tonalBg(uiSurfaceLow, dp(22))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }

        val allBadge = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = tonalBg(uiAccentContainer, dp(13))
            setPadding(dp(11), dp(7), dp(13), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(8)
            }
        }
        allBadge.addView(
            MaterialIconView(this, M3Icon.ALL_PACKAGES, uiAccent, 18.5f, 2.0f).apply {
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply {
                    marginEnd = dp(6)
                }
            }
        )
        val allBadgeTv = TextView(this).apply {
            setTextColor(COLOR_TEXT_BRIGHT)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        }
        allBadge.addView(allBadgeTv)
        summaryCard.addView(allBadge)

        val sizeBadge = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = tonalBg(uiSurfaceContainer, dp(13))
            setPadding(dp(11), dp(7), dp(13), dp(7))
        }
        sizeBadge.addView(
            MaterialIconView(this, M3Icon.STORAGE, uiAccent, 18.5f, 2.0f).apply {
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply {
                    marginEnd = dp(6)
                }
            }
        )
        val sizeBadgeTv = TextView(this).apply {
            setTextColor(COLOR_TEXT_BRIGHT)
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        sizeBadge.addView(sizeBadgeTv)
        summaryCard.addView(sizeBadge)

        summaryCard.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f)
        })

        val upgradeBtn = FrameLayout(this).apply {
            background = tonalBg(uiAccentContainer, dp(13))
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.REFRESH, uiAccent, 21f, 2.15f))
            attachSmoothPressAnimation(this, 0.90f)
            setOnClickListener {
                triggerHaptic(0.9f)
                dlg.dismiss()
                nativeSendText("pkg upgrade -y -o Dpkg::Options::=\"--force-confdef\" -o Dpkg::Options::=\"--force-confold\"\n", false)
            }
        }
        summaryCard.addView(upgradeBtn)
        outer.addView(summaryCard)

        val pkgScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val pkgCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), 0, dp(24))
        }
        pkgScroll.addView(pkgCol)

        lateinit var populatePackagesInPlace: () -> Unit
        data class PkgCardRef(
            val pkgName: String,
            val idx: Int,
            val total: Int,
            val card: LinearLayout,
            val trashBtn: FrameLayout
        )
        val userPkgCardRefs = ArrayList<PkgCardRef>()

        var prevAnyPkgSelected = selectedPackageNames.isNotEmpty()
        var pkgTrashAnim: ValueAnimator? = null

        fun syncPkgSelectionInPlace(changedPkg: String? = null) {
            val anySelected = selectedPackageNames.isNotEmpty()
            val modeFlipped = (anySelected != prevAnyPkgSelected)
            prevAnyPkgSelected = anySelected
            for (ref in userPkgCardRefs) {
                val isSel = selectedPackageNames.contains(ref.pkgName)
                val rowFill = if (isSel) blendColor(uiSurfaceLow, uiAccentContainer, 0.55f) else uiSurfaceLow
                ref.card.background = segmentedCardBg(ref.idx, ref.total, rowFill, 0, 20f, 5f)
                if (!modeFlipped) {
                    ref.trashBtn.visibility = if (anySelected) View.GONE else View.VISIBLE
                }
                if (changedPkg != null && ref.pkgName == changedPkg) {
                    animEngine.pulse(ref.card, 0.97f, 190L)
                }
            }
            if (modeFlipped && userPkgCardRefs.isNotEmpty()) {
                pkgTrashAnim?.cancel()
                val showTrash = !anySelected
                val startW = if (showTrash) 0f else dpF(38f)
                val endW = if (showTrash) dpF(38f) else 0f
                for (ref in userPkgCardRefs) {
                    ref.trashBtn.visibility = View.VISIBLE
                }
                pkgTrashAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 220L
                    interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                    addUpdateListener { va ->
                        val t = safeClamp(va.animatedValue as Float, 0f, 1f)
                        val curW = (startW + (endW - startW) * t).roundToInt()
                        val curAlpha = if (showTrash) t else (1f - t)
                        val curScale = 0.65f + 0.35f * curAlpha
                        for (ref in userPkgCardRefs) {
                            ref.trashBtn.alpha = curAlpha
                            ref.trashBtn.scaleX = curScale
                            ref.trashBtn.scaleY = curScale
                            val lp = ref.trashBtn.layoutParams as LinearLayout.LayoutParams
                            lp.width = curW
                            ref.trashBtn.layoutParams = lp
                        }
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            for (ref in userPkgCardRefs) {
                                ref.trashBtn.visibility = if (showTrash) View.VISIBLE else View.GONE
                                ref.trashBtn.alpha = 1f
                                ref.trashBtn.scaleX = 1f
                                ref.trashBtn.scaleY = 1f
                                val lp = ref.trashBtn.layoutParams as LinearLayout.LayoutParams
                                lp.width = dp(38)
                                ref.trashBtn.layoutParams = lp
                            }
                        }
                    })
                    start()
                }
            }
        }

        fun makePkgCard(pkg: DpkgPackageInfo, idx: Int, total: Int, allowDelete: Boolean): LinearLayout {
            val isPkgSelected = allowDelete && selectedPackageNames.contains(pkg.name)
            val rowFill = if (isPkgSelected) blendColor(uiSurfaceLow, uiAccentContainer, 0.55f) else uiSurfaceLow
            var trashBtnRef: FrameLayout? = null
            val cardLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(11), dp(12), dp(11))
                background = segmentedCardBg(idx, total, rowFill, 0, 20f, 5f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = if (idx < total - 1) dp(2) else dp(10)
                }

                if (allowDelete) {
                    attachSmoothPressAnimation(this, 0.975f)
                    setOnClickListener {
                        if (selectedPackageNames.isNotEmpty()) {
                            triggerHaptic(0.85f)
                            if (selectedPackageNames.contains(pkg.name)) {
                                selectedPackageNames.remove(pkg.name)
                            } else {
                                selectedPackageNames.add(pkg.name)
                            }
                            trashConfirmExpanded = false
                            rebuildUniversalTermPill(true)
                            syncPkgSelectionInPlace(pkg.name)
                        } else {
                            triggerHaptic(0.75f)
                            copyToClipboard(pkg.name, true)
                        }
                    }
                    setOnLongClickListener {
                        triggerHaptic(1.25f)
                        if (selectedPackageNames.contains(pkg.name)) {
                            selectedPackageNames.remove(pkg.name)
                        } else {
                            selectedPackageNames.add(pkg.name)
                        }
                        trashConfirmExpanded = false
                        rebuildUniversalTermPill(true)
                        syncPkgSelectionInPlace(pkg.name)
                        true
                    }
                }

                val infoCol = LinearLayout(this@showWorkspaceHubDialog).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(10)
                    }
                }
                infoCol.addView(TextView(this@showWorkspaceHubDialog).apply {
                    text = "${pkg.name} (${pkg.version})"
                    setSingleLine(true)
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                })
                infoCol.addView(TextView(this@showWorkspaceHubDialog).apply {
                    text = "${formatSize(pkg.sizeKb * 1024L)} • ${pkg.description}"
                    setSingleLine(true)
                    setTextColor(COLOR_TEXT_DIM)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    setPadding(0, dp(2), 0, 0)
                })
                addView(infoCol)

                if (allowDelete) {
                    val tBtn = FrameLayout(this@showWorkspaceHubDialog).apply {
                        background = tonalBg(COLOR_ROOT_CONTAINER, dp(12))
                        layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
                        visibility = if (selectedPackageNames.isEmpty()) View.VISIBLE else View.GONE
                        addView(MaterialIconView(this@showWorkspaceHubDialog, M3Icon.TRASH, COLOR_PASTEL_RED, 19.5f, 2.0f))
                        attachSmoothPressAnimation(this, 0.90f)
                        setOnClickListener {
                            triggerHaptic(0.9f)
                            dlg.dismiss()
                            if (pkg.name.matches(Regex("^[a-zA-Z0-9][a-zA-Z0-9+._-]*$"))) nativeSendText("apt remove -y -- ${shellEscapeSingle(pkg.name)}\n", false)
                        }
                    }
                    trashBtnRef = tBtn
                    addView(tBtn)
                }
            }
            if (allowDelete && trashBtnRef != null) {
                userPkgCardRefs.add(PkgCardRef(pkg.name, idx, total, cardLayout, trashBtnRef))
            }
            return cardLayout
        }

        populatePackagesInPlace = {
            val installed = parseInstalledDpkgPackagesViaCpp26()
            val totalKb = installed.sumOf { it.sizeKb }
            val userPackages = installed.filter { !it.isCore }
            val corePackages = installed.filter { it.isCore }
            lastUserPackageNames = userPackages.map { it.name }

            allBadgeTv.text = "${tr("Всего", "Total")}: ${installed.size}"
            sizeBadgeTv.text = formatSize(totalKb * 1024L)

            userPkgCardRefs.clear()
            pkgCol.removeAllViews()
            if (userPackages.isNotEmpty()) {
                pkgCol.addView(TextView(this).apply {
                    text = tr("Установленные пакеты (${userPackages.size})", "Installed packages (${userPackages.size})")
                    setTextColor(uiAccent)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setPadding(dp(8), dp(4), dp(8), dp(6))
                })
                for ((idx, pkg) in userPackages.withIndex()) {
                    pkgCol.addView(makePkgCard(pkg, idx, userPackages.size, allowDelete = true))
                }
            }

            pkgCol.addView(TextView(this).apply {
                text = tr("Системные пакеты (${corePackages.size})", "Core system packages (${corePackages.size})")
                setTextColor(COLOR_TEXT_DIM)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setPadding(dp(8), dp(8), dp(8), dp(6))
            })
            for ((idx, pkg) in corePackages.withIndex()) {
                pkgCol.addView(makePkgCard(pkg, idx, corePackages.size, allowDelete = false))
            }
        }
        activePackagesPopulateCallback = {
            if (userPkgCardRefs.isNotEmpty()) {
                syncPkgSelectionInPlace(null)
            } else {
                populatePackagesInPlace()
            }
        }

        val ptrPackages = BakaSuPullToRefreshLayout(this, pkgScroll) { finishPtr ->
            Thread {
                val installed = parseInstalledDpkgPackagesViaCpp26()
                safeRunOnUiThread {
                    populatePackagesInPlace()
                    finishPtr()
                }
            }.start()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        outer.addView(ptrPackages)
        populatePackagesInPlace()
    }

    renderActiveTab = {
        hubTabSwitchAnim?.cancel()
        val startProgs = FloatArray(3) { hubTabSelProg[it] }
        val targetTab = activeTab
        val didChangeTab = (previousTab != activeTab)
        hubTabSwitchAnim = animEngine.drive("hubTabSwitch", 280L, 0, onStep = { t ->
            val p = safeClamp(t, 0f, 1f)
            for (i in 0 until 3) {
                val goal = if (i == targetTab) 1f else 0f
                hubTabSelProg[i] = startProgs[i] + (goal - startProgs[i]) * p
            }
            updateHubTabsBentoGeometry()
        })
        val targetTabBox = hubTabContainers.getOrNull(targetTab)
        if (targetTabBox != null && targetTabBox.width > 0) {
            animateLiquidSegmentedPill(hubSlidingPill, hubTabsOuter, targetTabBox, animate = didChangeTab)
        } else {
            hubTabsRow.post {
                val tb = hubTabContainers.getOrNull(targetTab)
                if (tb != null) {
                    animateLiquidSegmentedPill(hubSlidingPill, hubTabsOuter, tb, animate = didChangeTab)
                }
            }
        }
        rebuildUniversalTermPill(didChangeTab)
        when (activeTab) {
            0 -> renderServersTab()
            1 -> renderSftpTab(animateTab = true)
            else -> renderPackagesTab()
        }
    }

    renderActiveTab()
    dlg.setContentView(root)
    animateCenteredDialogAppear(root)
    dlg.show()
}
