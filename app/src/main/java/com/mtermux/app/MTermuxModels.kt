package com.mtermux.app

import android.content.Context
import android.graphics.Typeface
import android.view.ViewGroup
import android.util.TypedValue
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.style.ReplacementSpan
import kotlin.math.roundToInt

// Basic Seed Swatches (OKLCH)
internal data class SeedColorOption(val name: String, val seedArgb: Int)

internal val ACCENT_SEEDS = arrayOf(
    SeedColorOption("Monochrome", 0xFF8E9199.toInt()),
    SeedColorOption("Ocean Blue", 0xFF5179A9.toInt()),
    SeedColorOption("Emerald Mint", 0xFF34846F.toInt()),
    SeedColorOption("Royal Violet", 0xFF7A6FAB.toInt()),
    SeedColorOption("Warm Amber", 0xFFA76837.toInt()),
    SeedColorOption("Crimson Rose", 0xFFAC6166.toInt()),
    SeedColorOption("Sage Olive", 0xFF608045.toInt()),
    SeedColorOption("Lagoon Cyan", 0xFF2B8193.toInt()),
    SeedColorOption("Golden Ochre", 0xFF8B7526.toInt()),
    SeedColorOption("OrchidPlum", 0xFF9B6593.toInt())
)

// Only the 4 requested Material 3 OKLCH Palette Styles
internal data class MonetStyleOption(val index: Int, val title: String, val description: String)

internal val MONET_STYLES_2026 = arrayOf(
    MonetStyleOption(0, "Tonal Spot", "Сбалансированная палитра с мягкими тональными переходами"),
    MonetStyleOption(1, "Neutral", "Спокойная минималистичная схема с деликатным оттенком"),
    MonetStyleOption(2, "Vibrant", "Насыщенная палитра с высокой хроматичностью акцентов"),
    MonetStyleOption(3, "Контрастный", "Высококонтрастное сочетание оттенков")
)

internal const val KEY_SSH_SERVERS_V2 = "ssh_servers_v2"
internal const val KEY_SSH_SERVERS_V1 = "ssh_servers_v1"
internal const val KEY_LOCAL_STARTUP_CMD = "local_startup_cmd_v1"

internal const val COLOR_PING_GOOD = 0xFF4CAF50.toInt()
internal const val COLOR_PING_WARN = 0xFFFFB74D.toInt()

internal enum class M3Icon {
    ADD,
    ROOT_HASH,
    HUB_GRID,
    SETTINGS,
    CLOSE,
    SEARCH,
    TREE,
    EYE,
    CREATE_FOLDER,
    REFRESH,
    UPLOAD,
    DOWNLOAD,
    FOLDER,
    FOLDER_OPEN,
    FILE,
    MORE_VERT,
    ARROW_BACK,
    CHEVRON_RIGHT,
    CHEVRON_DOWN,
    TERMINAL,
    PING,
    KEY,
    CHECK,
    TRASH,
    ALL_PACKAGES,
    STORAGE,
    CURSOR,
    KEYBOARD,
    VIBRATION,
    PALETTE,
    SLIDERS,
    SERVER,
    EDIT,
    COPY,
    FONT,
    SELECT_ALL,
    CUT,
    ARCHIVE_ZIP,
    INFO,
    SPLIT_SCREEN,
    SWAP_VERT
}

internal data class Quadruple<out A, out B, out C, out D>(val first: A, val second: B, val third: C, val fourth: D)

internal data class DpkgPackageInfo(
    val name: String,
    val version: String,
    val sizeKb: Long,
    val description: String,
    val isCore: Boolean = false
)

internal data class SshServerProfile(
    val id: String,
    val label: String,
    val host: String,
    val port: Int = 22,
    val username: String = "root",
    val authType: Int = 0, // 0 = Password / Default, 1 = Private Key (-i), 2 = SSH Agent (-A)
    val secretOrKeyPath: String = "",
    val startupCommand: String = "",
    val useCompression: Boolean = false,
    val forwardAgent: Boolean = false,
    val localForwards: String = "", // e.g. "8080:127.0.0.1:80"
    val remoteForwards: String = "", // e.g. "8080:127.0.0.1:8080"
    val dynamicSocksPort: String = "", // e.g. "1080"
    val jumpHost: String = "", // e.g. "user@bastion:22"
    val keepAliveSec: Int = 0,
    val tunnelOnlyN: Boolean = false,
    val ipv4Only: Boolean = false,
    val customFlags: String = ""
)

internal data class SftpItemEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val modifiedEpochMs: Long,
    val permissions: String = "",
    val depth: Int = 0,
    val isExpanded: Boolean = false
)

/**
 * Authentic Material Design 3 `splitscreen` / `vertical_split` Segmented Window Icon:
 * - Uses Material 3 asymmetric segmented corners:
 *   Top pane has large outer top corners (3.2dp) and subtle inner bottom corners (1.0dp).
 *   Bottom pane has subtle inner top corners (1.0dp) and large outer bottom corners (3.2dp).
 * - Embedded via `ReplacementSpan` so `TextView` with `Gravity.CENTER` measures and centers
 *   `[icon + gap + "$ 1"]` together as one cohesive unit without pinning the icon to the far left!
 */
internal class M3SplitPaneIconSpan(
    val isTopPane: Boolean,
    var accentColor: Int,
    var isFocusedPane: Boolean,
    private val density: Float
) : android.text.style.ReplacementSpan() {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val rectF = RectF()

    override fun getSize(
        paint: Paint,
        text: CharSequence?,
        start: Int,
        end: Int,
        fm: Paint.FontMetricsInt?
    ): Int {
        return (17.5f * density).roundToInt()
    }

    override fun draw(
        canvas: Canvas,
        text: CharSequence?,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint
    ) {
        val fm = paint.fontMetrics
        val textCenterY = y + (fm.ascent + fm.descent) * 0.5f
        val iconW = 13.0f * density
        val iconH = 13.0f * density
        val left = x + 0.5f * density
        val topY = textCenterY - iconH * 0.5f
        val gap = 1.8f * density
        val paneH = (iconH - gap) * 0.5f
        val botY = topY + paneH + gap

        val outerR = 3.2f * density
        val innerR = 1.0f * density
        val topRadii = floatArrayOf(outerR, outerR, outerR, outerR, innerR, innerR, innerR, innerR)
        val botRadii = floatArrayOf(innerR, innerR, innerR, innerR, outerR, outerR, outerR, outerR)

        strokePaint.strokeWidth = 1.25f * density
        val baseColor = accentColor and 0x00FFFFFF
        val activeAlpha = if (isFocusedPane) 255 else 215
        val inactiveStrokeAlpha = if (isFocusedPane) 185 else 130
        val inactiveFillAlpha = if (isFocusedPane) 42 else 24

        // 1. Top Window Pane
        val topInset = if (isTopPane) 0f else 0.55f * density
        rectF.set(left + topInset, topY + topInset, left + iconW - topInset, topY + paneH - topInset)
        path.reset()
        path.addRoundRect(rectF, topRadii, Path.Direction.CW)
        if (isTopPane) {
            fillPaint.color = (activeAlpha shl 24) or baseColor
            canvas.drawPath(path, fillPaint)
        } else {
            fillPaint.color = (inactiveFillAlpha shl 24) or baseColor
            canvas.drawPath(path, fillPaint)
            strokePaint.color = (inactiveStrokeAlpha shl 24) or baseColor
            canvas.drawPath(path, strokePaint)
        }

        // 2. Bottom Window Pane
        val botInset = if (!isTopPane) 0f else 0.55f * density
        rectF.set(left + botInset, botY + botInset, left + iconW - botInset, botY + paneH - botInset)
        path.reset()
        path.addRoundRect(rectF, botRadii, Path.Direction.CW)
        if (!isTopPane) {
            fillPaint.color = (activeAlpha shl 24) or baseColor
            canvas.drawPath(path, fillPaint)
        } else {
            fillPaint.color = (inactiveFillAlpha shl 24) or baseColor
            canvas.drawPath(path, fillPaint)
            strokePaint.color = (inactiveStrokeAlpha shl 24) or baseColor
            canvas.drawPath(path, strokePaint)
        }
    }
}

internal const val MP = ViewGroup.LayoutParams.MATCH_PARENT
internal const val WC = ViewGroup.LayoutParams.WRAP_CONTENT

internal fun Context.toast(msg: String, long: Boolean = false) =
    Toast.makeText(this, msg, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()

internal fun TextView.sp(size: Float) = setTextSize(TypedValue.COMPLEX_UNIT_SP, size)

@PublishedApi
internal val bgExecutor: java.util.concurrent.ThreadPoolExecutor by lazy {
    java.util.concurrent.ThreadPoolExecutor(
        2,
        8,
        20L,
        java.util.concurrent.TimeUnit.SECONDS,
        java.util.concurrent.LinkedBlockingQueue(),
        java.util.concurrent.ThreadFactory { r ->
            Thread({
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
                r.run()
            }, "mtermux-bg").apply { isDaemon = true }
        }
    ).apply { allowCoreThreadTimeOut(true) }
}

internal inline fun bg(crossinline block: () -> Unit) {
    bgExecutor.execute { block() }
}

internal inline fun Context.row(gravity: Int = -1, block: LinearLayout.() -> Unit = {}): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        if (gravity != -1) this.gravity = gravity
        block()
    }

internal inline fun Context.col(gravity: Int = -1, block: LinearLayout.() -> Unit = {}): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        if (gravity != -1) this.gravity = gravity
        block()
    }

internal fun llp(
    w: Int = MP, h: Int = WC, weight: Float = 0f,
    l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0,
    s: Int = 0, e: Int = 0, gravity: Int = -1
): LinearLayout.LayoutParams =
    (if (weight != 0f) LinearLayout.LayoutParams(w, h, weight) else LinearLayout.LayoutParams(w, h)).apply {
        if (l != 0 || t != 0 || r != 0 || b != 0) setMargins(l, t, r, b)
        if (s != 0) marginStart = s
        if (e != 0) marginEnd = e
        if (gravity != -1) this.gravity = gravity
    }

internal fun flp(
    w: Int = MP, h: Int = WC, gravity: Int = -1,
    l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0,
    s: Int = 0, e: Int = 0
): FrameLayout.LayoutParams =
    (if (gravity != -1) FrameLayout.LayoutParams(w, h, gravity) else FrameLayout.LayoutParams(w, h)).apply {
        if (l != 0 || t != 0 || r != 0 || b != 0) setMargins(l, t, r, b)
        if (s != 0) marginStart = s
        if (e != 0) marginEnd = e
    }

internal inline fun Context.tv(
    text: CharSequence = "", sp: Float = 0f, color: Int = 0,
    bold: Boolean = false, mono: Boolean = false, singleLine: Boolean = false,
    gravity: Int = -1, block: TextView.() -> Unit = {}
): TextView = TextView(this).apply {
    if (text.isNotEmpty()) this.text = text
    if (sp > 0f) sp(sp)
    if (color != 0) setTextColor(color)
    if (bold) typeface = Typeface.DEFAULT_BOLD
    if (mono) typeface = Typeface.MONOSPACE
    if (singleLine) setSingleLine(true)
    if (gravity != -1) this.gravity = gravity
    block()
}

internal inline fun ignoreErr(block: () -> Unit) { try { block() } catch (_: Throwable) {} }

internal val EASE_OUT_CUBIC = android.view.animation.PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
internal val LINEAR_INTERP = android.view.animation.LinearInterpolator()

internal inline fun android.animation.Animator.onEnd(crossinline block: () -> Unit) {
    addListener(object : android.animation.AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: android.animation.Animator) {
            block()
        }
    })
}
