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

// Material 3 Expressive Subdued Dark AMOLED Palette
private const val COLOR_AMOLED_BG = 0xFF000000.toInt()
private const val COLOR_SHEET_BG = 0xFF0B0E14.toInt()
private const val COLOR_CARD_BG = 0xFF11161F.toInt()
private const val COLOR_SURFACE = 0xFF0C0F14.toInt()
private const val COLOR_SURFACE_PRESSED = 0xFF161C26.toInt()
private const val COLOR_BORDER = 0xFF191E28.toInt()
private const val COLOR_TEXT = 0xFFB8C0CC.toInt()
private const val COLOR_TEXT_BRIGHT = 0xFFE2E8F0.toInt()
private const val COLOR_TEXT_DIM = 0xFF6E7785.toInt()
private const val COLOR_ROOT = 0xFFD97B73.toInt()
private const val COLOR_ROOT_CONTAINER = 0xFF2B1212.toInt()

// Native Selection Handle Palette
private const val COLOR_HANDLE_STEM = 0xFFC4C6CC.toInt()
private const val COLOR_HANDLE_RING = 0xFF9EA0A8.toInt()
private const val COLOR_HANDLE_FILL = 0xFFE8EAEF.toInt()

private const val PREFS_NAME = "mtermux_prefs"
private const val KEY_EXTRA_KEYS_SPEC = "extra_keys_spec_v3"
private const val MAX_EXTRA_KEYS_PER_ROW = 8
private const val KEY_UI_THEME_INDEX = "ui_theme_index_v1"
private const val KEY_COLOR_SEED_V2 = "color_seed_v2"
private const val KEY_MONET_STYLE_V2 = "monet_style_v2" // 0: Tonal Spot, 1: Neutral, 2: Vibrant, 3: Expressive (ColorSpec 2026)
private const val KEY_FONT_SCALE = "font_scale_v1"
private const val KEY_USE_SYSTEM_COLOR = "use_system_color_v1"
private const val KEY_FONT_PRESET = "font_preset_v2" // 0: System UI Default, 1: System Monospace, 2: JB Mono Regular, 3: JB Mono Light, 4: JB Mono Medium, 5: JB Mono SemiBold, 6: JB Mono Bold, 7: Custom .ttf/.otf
private const val KEY_CUSTOM_FONT_PATH = "custom_font_path_v1"
private const val KEY_FONT_LIGATURES = "font_ligatures_v1"
private const val KEY_LINE_SPACING_PCT = "line_spacing_pct_v1" // 85..135 (default 100)
private const val KEY_SCROLLBACK_LINES = "scrollback_lines_v1" // default 4000
private const val KEY_KEY_REPEAT_DELAY_MS = "key_repeat_delay_ms_v1" // 150..800 ms (default 450 ms)
private const val KEY_KEY_REPEAT_INTERVAL_MS = "key_repeat_interval_ms_v1" // 30..250 ms (default 90 ms)
private const val KEY_SFTP_LAST_SAVED_PATH = "sftp_last_saved_path_v1"
private const val KEY_COPY_ON_SELECT = "copy_on_select_v1"
private const val KEY_KEEP_SCREEN_ON = "keep_screen_on_v1"
private const val KEY_AUTO_HIDE_EXTRA_KEYS = "auto_hide_extra_keys_v1"
private const val KEY_APP_LANG = "app_lang_v1" // 0: Auto, 1: RU, 2: EN
internal const val ACTION_EXIT_APP = "com.mtermux.ACTION_EXIT_APP"
private const val COLOR_PASTEL_RED = 0xFFF28B82.toInt()

// Precise Cursor & Animation Preference Keys
private const val KEY_CURSOR_SHAPE = "cursor_shape_v2"
private const val KEY_CURSOR_BLINK_STYLE = "cursor_blink_style_v2" // 0: VS Code Smooth, 1: Phase, 2: Expand, 3: Blink, 4: Solid
private const val KEY_CURSOR_ALPHA_PCT = "cursor_alpha_pct_v2" // 15..100 (default 85)
private const val KEY_CURSOR_RADIUS_TENTHS = "cursor_radius_tenths_v2" // 0..60 -> 0.0..6.0 dp (default 30 -> 3.0 dp)
private const val KEY_CURSOR_FADE_MS = "cursor_fade_ms_v2" // 200..1200 ms half-cycle (default 500 ms)
private const val KEY_CURSOR_SMOOTH_MOVE = "cursor_smooth_move_v1"
private const val KEY_CURSOR_GLIDE_MS = "cursor_glide_ms_v2" // 30..220 ms (default 80 ms)

// Tactile Haptics Preference Keys
private const val KEY_HAPTIC_ENABLED = "haptic_enabled_v1"
private const val KEY_HAPTIC_AMPLITUDE = "haptic_amplitude_v1" // 1..255 (default 85)
private const val KEY_HAPTIC_DURATION_MS = "haptic_duration_ms_v1" // 1..40 ms (default 7 ms)

private const val DEFAULT_UI_THEME_INDEX = 0
private const val DEFAULT_CURSOR_SHAPE = 0 // 0: Block, 1: Underline, 2: Bar, 3: Outline Block
private const val DEFAULT_CURSOR_BLINK_STYLE = 0 // VS Code Smooth
private const val DEFAULT_CURSOR_ALPHA_PCT = 85
private const val DEFAULT_CURSOR_RADIUS_TENTHS = 30 // 3.0 dp
private const val DEFAULT_CURSOR_FADE_MS = 500
private const val DEFAULT_CURSOR_SMOOTH_MOVE = true
private const val DEFAULT_CURSOR_GLIDE_MS = 80

private const val DEFAULT_HAPTIC_ENABLED = true
private const val DEFAULT_HAPTIC_AMPLITUDE = 85
private const val DEFAULT_HAPTIC_DURATION_MS = 7

private const val REQ_POST_NOTIFICATIONS = 1001

private const val DEFAULT_EXTRA_KEYS_SPEC =
    "ESC|TAB|CTRL|ALT|▲|▼|◀|▶"

private const val EXTENDED_EXTRA_KEYS_SPEC =
    "ESC|TAB|CTRL|ALT|HOME|▲|END|PGUP\n-|/|\\|_|◀|▼|▶|PGDN"

private const val VIM_TMUX_EXTRA_KEYS_SPEC =
    "ESC|:|CTRL|ALT|h|j|k|l"

private const val ITEM_COPY = 1
private const val ITEM_PASTE = 2
private const val ITEM_SELECT_ALL = 3
private const val ITEM_SHARE = 4

// ColorBlendr Basic Seed Swatches (ColorSpec 2026)
private data class SeedColorOption(
    val name: String,
    val seedArgb: Int
)

private val COLORBLENDR_SEEDS = arrayOf(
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

// Only the 4 requested Material 3 ColorSpec 2026 Palette Styles
private data class MonetStyleOption(
    val index: Int,
    val title: String,
    val description: String
)

private val MONET_STYLES_2026 = arrayOf(
    MonetStyleOption(
        0,
        "Tonal Spot",
        "Сбалансированная палитра с мягкими тональными переходами"
    ),
    MonetStyleOption(
        1,
        "Neutral",
        "Спокойная минималистичная схема с деликатным оттенком"
    ),
    MonetStyleOption(
        2,
        "Vibrant",
        "Насыщенная палитра с высокой хроматичностью акцентов"
    ),
    MonetStyleOption(
        3,
        "Expressive",
        "Выразительное сочетание оттенков с глубоким контрастом"
    )
)

private const val KEY_SSH_SERVERS_V2 = "ssh_servers_v2"
private const val KEY_SSH_SERVERS_V1 = "ssh_servers_v1"
private const val KEY_LOCAL_STARTUP_CMD = "local_startup_cmd_v1"

private const val COLOR_EXPRESSIVE_PILL_BG = 0xFF141821.toInt()
private const val COLOR_PING_GOOD = 0xFF4CAF50.toInt()
private const val COLOR_PING_WARN = 0xFFFFB74D.toInt()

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
    CPU,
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

private data class Quadruple<out A, out B, out C, out D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

private data class DpkgPackageInfo(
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

class TermuxActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var rootLayout: FrameLayout
    private lateinit var headerBar: LinearLayout
    private lateinit var tabOuterContainer: FrameLayout
    private lateinit var tabScroll: HorizontalScrollView
    private lateinit var tabStrip: LinearLayout
    private lateinit var tabSlidingIndicator: View
    private var prevActiveSessionIdx: Int = 0
    private val prevSessionRootStates = HashMap<Int, Boolean>()
    private lateinit var topVignetteView: View
    private lateinit var bottomVignetteView: View
    private lateinit var extraKeysRoot: LinearLayout
    private var isImeCurrentlyOpen: Boolean = false
    internal var isImeTransitionActive: Boolean = false
    private var isExtraKeysScrollHidden: Boolean = false
    internal var autoHideExtraKeysOnScroll: Boolean = true
    private var currentExtraKeysImeLiftPx: Float = 0f
    private var currentExtraKeysScrollHidePx: Float = 0f
    private var extraKeysScrollHideAnimator: ValueAnimator? = null
    internal var currentStatusBarTopPx: Int = 0
    internal var currentSysNavBottomPx: Int = 0
    internal var currentImeBottomPx: Int = 0

    internal fun updateExtraKeysTranslationY() {
        if (!::extraKeysRoot.isInitialized) return
        extraKeysRoot.translationY = -currentExtraKeysImeLiftPx + currentExtraKeysScrollHidePx
    }

    internal fun setExtraKeysScrollHidden(hidden: Boolean) {
        if (!autoHideExtraKeysOnScroll && hidden) return
        if (isExtraKeysScrollHidden == hidden) return
        isExtraKeysScrollHidden = hidden
        extraKeysScrollHideAnimator?.cancel()
        val startOffset = currentExtraKeysScrollHidePx
        val targetOffset = if (hidden) {
            (extraKeysRoot.height + dp(32)).toFloat().coerceAtLeast(dpF(64f))
        } else {
            0f
        }
        val startAlpha = extraKeysRoot.alpha
        val targetAlpha = if (hidden) 0f else 1f
        extraKeysScrollHideAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (hidden) 210L else 240L
            interpolator = if (hidden) aosp17SpatialInterpolator else OvershootInterpolator(1.15f)
            addUpdateListener { va ->
                val t = safeClamp(va.animatedValue as Float, 0f, 1f)
                currentExtraKeysScrollHidePx = startOffset + (targetOffset - startOffset) * t
                val curAlpha = safeClamp(startAlpha + (targetAlpha - startAlpha) * t, 0f, 1f)
                extraKeysRoot.alpha = curAlpha
                if (::bottomVignetteView.isInitialized) {
                    bottomVignetteView.alpha = curAlpha
                }
                updateExtraKeysTranslationY()
            }
            start()
        }
    }
    private var imeOpenFraction: Float = 0f
    private var imeTransitionAnimator: ValueAnimator? = null
    private val extraKeyRowUpdaters = ArrayList<() -> Unit>(2)
    internal lateinit var terminalSurface: TerminalSurface
    private val modifierButtons = ArrayList<TextView>(4)

    internal var useSystemDynamicColor: Boolean = true
    internal var appLangPref: Int = 0 // 0 = Auto, 1 = RU, 2 = UK, 3 = EN, 4..10 = DE/ES/FR/PL/PT/TR/ZH
    internal var copyOnSelect: Boolean = false
    internal var keepScreenOnPref: Boolean = false
    internal var colorSeedArgb: Int = COLORBLENDR_SEEDS[0].seedArgb
    internal var monetStyleIndex: Int = 0 // 0: Tonal Spot, 1: Neutral, 2: Vibrant, 3: Expressive

    internal fun activeLangCode(): String = MTermuxI18n.resolveLangCode(appLangPref)

    internal fun isEnglish(): Boolean {
        val code = activeLangCode()
        return code != "ru" && code != "uk"
    }

    internal fun tr(ru: String, en: String, uk: String? = null): String =
        MTermuxI18n.translate(activeLangCode(), ru, en, uk)

    internal fun getSystemDynamicSeedColor(): Int {
        return try {
            getColor(android.R.color.system_accent1_400)
        } catch (_: Throwable) {
            COLORBLENDR_SEEDS[0].seedArgb
        }
    }
    internal var colorSpecTokens: IntArray = intArrayOf(
        0xFF8AB4F8.toInt(), // [0] primary
        0xFF0A2540.toInt(), // [1] onPrimary
        0xFF172B44.toInt(), // [2] primaryContainer
        0xFFD4E4FF.toInt(), // [3] onPrimaryContainer
        0xFFA8C7FA.toInt(), // [4] secondary
        0xFF1B2638.toInt(), // [5] secondaryContainer
        0xFFD0BCFF.toInt(), // [6] tertiary
        0xFF281E3E.toInt(), // [7] tertiaryContainer
        0xFF0A0D12.toInt(), // [8] surface
        0xFF12161F.toInt(), // [9] surfaceContainerLow
        0xFF171C26.toInt(), // [10] surfaceContainer
        0xFF202634.toInt(), // [11] surfaceContainerHigh
        0xFF2A3242.toInt(), // [12] outlineVariant
        0xFF141923.toInt()  // [13] previewSquare
    )

    internal val uiAccent: Int get() = colorSpecTokens[0]
    internal val uiOnAccent: Int get() = colorSpecTokens[1]
    internal val uiAccentContainer: Int get() = colorSpecTokens[2]
    internal val uiOnAccentContainer: Int get() = colorSpecTokens[3]
    internal val uiSecondary: Int get() = colorSpecTokens[4]
    internal val uiSecondaryContainer: Int get() = colorSpecTokens[5]
    internal val uiTertiary: Int get() = colorSpecTokens[6]
    internal val uiSurface: Int get() = colorSpecTokens[8]
    internal val uiSurfaceLow: Int get() = colorSpecTokens[9]
    internal val uiSurfaceContainer: Int get() = colorSpecTokens[10]
    internal val uiSurfaceHigh: Int get() = colorSpecTokens[11]
    internal val uiOutlineVariant: Int get() = colorSpecTokens[12]
    internal val uiPreviewSquare: Int get() = colorSpecTokens[13]

    internal fun refreshColorSpec2026FromCpp() {
        try {
            val effectiveSeed = if (useSystemDynamicColor) getSystemDynamicSeedColor() else colorSeedArgb
            val generated = nativeGenerateColorSpec2026Palette(effectiveSeed, monetStyleIndex.coerceIn(0, 3))
            if (generated.size >= 14) {
                colorSpecTokens = generated
            }
        } catch (_: Throwable) {
        }
    }

    internal var hapticEnabled = DEFAULT_HAPTIC_ENABLED
    internal var hapticAmplitude = DEFAULT_HAPTIC_AMPLITUDE
    internal var hapticDurationMs = DEFAULT_HAPTIC_DURATION_MS
    internal var keyRepeatDelayMs = 450
    internal var keyRepeatIntervalMs = 90

    // File manager clipboard state (copy / cut)
    private var fileClipSource: File? = null
    private var fileClipIsMove: Boolean = false
    private val serverPingCacheMs = HashMap<String, Int>()

    private var ctrlLocked = false
    private var altLocked = false

    private val backCallback = OnBackInvokedCallback {
        if (terminalSurface.isSelectingText()) {
            terminalSurface.stopTextSelection()
        } else if (isExtraKeysScrollHidden) {
            setExtraKeysScrollHidden(false)
        } else {
            moveTaskToBack(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        activeInstance = this
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        useSystemDynamicColor = prefs.getBoolean(KEY_USE_SYSTEM_COLOR, true)
        appLangPref = prefs.getInt(KEY_APP_LANG, 0).coerceIn(0, MTermuxI18n.SUPPORTED_LANGUAGES.lastIndex)
        copyOnSelect = prefs.getBoolean(KEY_COPY_ON_SELECT, false)
        keepScreenOnPref = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false)
        autoHideExtraKeysOnScroll = prefs.getBoolean(KEY_AUTO_HIDE_EXTRA_KEYS, true)
        colorSeedArgb = prefs.getInt(KEY_COLOR_SEED_V2, getSystemDynamicSeedColor())
        monetStyleIndex = prefs.getInt(KEY_MONET_STYLE_V2, 0).coerceIn(0, 3)
        refreshColorSpec2026FromCpp()
        hapticEnabled = prefs.getBoolean(KEY_HAPTIC_ENABLED, DEFAULT_HAPTIC_ENABLED)
        hapticAmplitude = prefs.getInt(KEY_HAPTIC_AMPLITUDE, DEFAULT_HAPTIC_AMPLITUDE).coerceIn(1, 255)
        hapticDurationMs = prefs.getInt(KEY_HAPTIC_DURATION_MS, DEFAULT_HAPTIC_DURATION_MS).coerceIn(1, 40)
        keyRepeatDelayMs = prefs.getInt(KEY_KEY_REPEAT_DELAY_MS, 450).coerceIn(150, 800)
        keyRepeatIntervalMs = prefs.getInt(KEY_KEY_REPEAT_INTERVAL_MS, 90).coerceIn(30, 250)

        window.apply {
            attributes = attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            setDecorFitsSystemWindows(false)
        }

        requestHighRefreshRate()
        onBackInvokedDispatcher.registerOnBackInvokedCallback(
            OnBackInvokedDispatcher.PRIORITY_DEFAULT,
            backCallback
        )

        rootLayout = FrameLayout(this).apply {
            setBackgroundColor(COLOR_AMOLED_BG)
            clipChildren = false
            clipToPadding = false
        }

        // 1. Full-Screen Terminal Viewport underneath both floating Top Bar and floating Bottom Extra Keys Bar!
        val viewport = FrameLayout(this).apply {
            setBackgroundColor(COLOR_AMOLED_BG)
        }
        terminalSurface = TerminalSurface(this)
        viewport.addView(
            terminalSurface,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        rootLayout.addView(
            viewport,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        // 1.5. Dark Vignette Overlays (Full-bleed dark top gradient & soft bottom gradient)
        topVignetteView = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    0xF8000000.toInt(),
                    0xE0000000.toInt(),
                    0x88000000.toInt(),
                    0x33000000.toInt(),
                    0x00000000
                )
            )
            isClickable = false
            isFocusable = false
        }
        rootLayout.addView(
            topVignetteView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(120),
                Gravity.TOP
            )
        )

        bottomVignetteView = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(
                    0x98000000.toInt(),
                    0x68000000.toInt(),
                    0x38000000.toInt(),
                    0x14000000.toInt(),
                    0x00000000
                )
            )
            isClickable = false
            isFocusable = false
        }
        rootLayout.addView(
            bottomVignetteView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(96),
                Gravity.BOTTOM
            )
        )

        // 2. Top Floating Capsules Row (overlays top of TerminalSurface)
        headerBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0x00000000)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            clipChildren = false
            clipToPadding = false
        }

        tabOuterContainer = FrameLayout(this).apply {
            background = tonalBg(uiSurfaceLow, dp(22))
            setPadding(dp(4), dp(4), dp(4), dp(4))
            clipChildren = true
            clipToPadding = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dpF(22f))
                }
            }
            clipToOutline = true
        }
        tabScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isHorizontalFadingEdgeEnabled = false
            clipChildren = true
            clipToPadding = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dpF(15.5f))
                }
            }
            clipToOutline = true
        }
        tabSlidingIndicator = View(this).apply {
            background = makeLiquidGlassPillDrawable(uiAccentContainer, dp(15))
            visibility = View.GONE
        }
        tabStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        val tabInnerFrame = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }
        tabInnerFrame.addView(tabSlidingIndicator, FrameLayout.LayoutParams(0, 0))
        tabInnerFrame.addView(tabStrip, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        tabScroll.addView(tabInnerFrame, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        tabOuterContainer.addView(tabScroll, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val leftHeaderSlot = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
            addView(
                tabOuterContainer,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.START or Gravity.CENTER_VERTICAL
                )
            )
        }
        headerBar.addView(
            leftHeaderSlot,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        )

        headerBar.addView(makeHeaderConnectedActionsGroup())

        rootLayout.addView(
            headerBar,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )

        // 3. Bottom Floating Extra Keys Bar (overlays bottom of TerminalSurface, zero layout-pass IME glide)
        extraKeysRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0x00000000)
            setPadding(0, dp(4), 0, dp(4))
            clipChildren = false
            clipToPadding = false
        }
        rebuildExtraKeysBar()
        rootLayout.addView(
            extraKeysRoot,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        )

        setContentView(rootLayout)

        applySafeWindowInsets(rootLayout, extraTopDp = 4, extraBottomDp = 0)

        if (keepScreenOnPref) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val initCursorShape = prefs.getInt(KEY_CURSOR_SHAPE, DEFAULT_CURSOR_SHAPE)
        nativeSetDefaultCursorShape(min(2, initCursorShape))
        val initScrollback = prefs.getInt(KEY_SCROLLBACK_LINES, 4000)
        nativeSetMaxScrollback(initScrollback)
        rebuildTabs()
        nativeRegisterSurface(terminalSurface)
        nativeInitAndPollBootstrap(applicationInfo.nativeLibraryDir)

        // Start foreground notification immediately upon opening the app (zero delay!)
        ensureNotificationsAndKeepAlive()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
    }

    internal fun exitAppCompletely() {
        try {
            stopService(Intent(this, KeepAliveService::class.java))
            val nm = getSystemService(NotificationManager::class.java)
            nm?.cancelAll()
        } catch (_: Throwable) {
        }
        try {
            nativeDestroyAll()
        } catch (_: Throwable) {
        }
        try {
            finishAndRemoveTask()
        } catch (_: Throwable) {
            finish()
        }
        kotlin.system.exitProcess(0)
    }

    /**
     * Custom Tactile Haptic Engine (configurable on/off, amplitude 1..255, duration 1..40 ms).
     */
    internal fun triggerHaptic(scale: Float = 1.0f) {
        if (!hapticEnabled) return
        try {
            val vm = getSystemService(VibratorManager::class.java)
            val vib: Vibrator? = vm?.defaultVibrator ?: getSystemService(Vibrator::class.java)
            if (vib == null || !vib.hasVibrator()) return
            val boost = 1.25f
            val baseNorm = ((hapticAmplitude / 255f) * boost).coerceIn(0.25f, 1.0f)
            if (Build.VERSION.SDK_INT >= 31) {
                when {
                    scale <= 0.65f && vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) -> {
                        vib.vibrate(
                            VibrationEffect.startComposition()
                                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (baseNorm * scale * 1.2f).coerceIn(0.3f, 1f), 0)
                                .compose()
                        )
                        return
                    }
                    scale in 0.66f..1.10f && vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) -> {
                        vib.vibrate(
                            VibrationEffect.startComposition()
                                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (baseNorm * scale * 1.15f).coerceIn(0.45f, 1f), 0)
                                .compose()
                        )
                        return
                    }
                    scale > 1.10f -> {
                        if (vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)) {
                            vib.vibrate(
                                VibrationEffect.startComposition()
                                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 0)
                                    .compose()
                            )
                            return
                        } else if (vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
                            vib.vibrate(
                                VibrationEffect.startComposition()
                                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 0)
                                    .compose()
                            )
                            return
                        }
                    }
                }
            }
            val dur = max(8L, (hapticDurationMs * scale * 1.4f).roundToInt().toLong())
            val amp = (hapticAmplitude * scale * boost).roundToInt().coerceIn(1, 255)
            vib.vibrate(VibrationEffect.createOneShot(dur, amp))
        } catch (_: Throwable) {
        }
    }

    private var pendingFileImportCallback: ((android.net.Uri) -> Unit)? = null
    private var pendingPermissionGrantedCallback: (() -> Unit)? = null

    internal fun hasAllFilesAccessPermission(): Boolean {
        return try {
            Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager()
        } catch (_: Throwable) {
            false
        }
    }

    internal fun hasStandardStoragePermission(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= 33) {
                checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                    checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                    checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
            } else {
                checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED ||
                    checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            }
        } catch (_: Throwable) {
            false
        }
    }

    internal fun setupTermuxStorageSymlinks() {
        Thread {
            try {
                val home = File("/data/data/com.mtermux/file/home")
                if (!home.exists()) home.mkdirs()
                val storageDir = File(home, "storage")
                if (!storageDir.exists()) storageDir.mkdirs()
                val sd = Environment.getExternalStorageDirectory()
                val links = listOf(
                    "shared" to sd,
                    "downloads" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "dcim" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                    "documents" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                    "pictures" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "music" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                    "movies" to Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                )
                for ((name, target) in links) {
                    val linkFile = File(storageDir, name)
                    if (!linkFile.exists()) {
                        try {
                            android.system.Os.symlink(target.absolutePath, linkFile.absolutePath)
                        } catch (_: Throwable) {
                        }
                    }
                }
            } catch (_: Throwable) {
            }
        }.start()
    }

    internal fun hasIgnoreBatteryOptimizationsPermission(): Boolean {
        return try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isIgnoringBatteryOptimizations(packageName) == true
        } catch (_: Throwable) {
            false
        }
    }

    internal fun requestIgnoreBatteryOptimizationsPermission() {
        try {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                android.net.Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } catch (_: Throwable) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Throwable) {
            }
        }
    }

    internal fun requestAllFilesSpecialPermission() {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                android.net.Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } catch (_: Throwable) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            } catch (_: Throwable) {
            }
        }
    }

    internal fun requestStandardStoragePermissions(onDone: (() -> Unit)? = null) {
        pendingPermissionGrantedCallback = onDone
        try {
            val perms = mutableListOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
            if (Build.VERSION.SDK_INT >= 33) {
                perms.add(Manifest.permission.READ_MEDIA_IMAGES)
                perms.add(Manifest.permission.READ_MEDIA_VIDEO)
                perms.add(Manifest.permission.READ_MEDIA_AUDIO)
            }
            requestPermissions(perms.toTypedArray(), 1002)
        } catch (_: Throwable) {
        }
    }

    internal fun showStoragePermissionsModal(onCompleted: () -> Unit = {}) {
        val (pDlg, pSheet) = createExpressiveDialog(430)
        val hdrBadge = FrameLayout(this).apply {
            background = tonalBg(uiAccentContainer, dp(16))
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12)
            }
            addView(MaterialIconView(this@TermuxActivity, M3Icon.STORAGE, uiAccent, 26f, 2.15f))
        }
        pSheet.addView(hdrBadge)
        pSheet.addView(TextView(this).apply {
            text = tr("Доступ к файлам устройства", "Device file access")
            gravity = Gravity.CENTER
            setTextColor(COLOR_TEXT_BRIGHT)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18.5f)
        })
        pSheet.addView(TextView(this).apply {
            text = tr(
                "Выберите тип разрешения для работы с внутренней памятью (/sdcard) в терминале и проводнике SFTP.",
                "Choose the permission type to access internal storage (/sdcard) in Terminal and SFTP explorer."
            )
            gravity = Gravity.CENTER
            setTextColor(COLOR_TEXT_DIM)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(8), dp(6), dp(8), dp(16))
        })

        val allFilesGranted = hasAllFilesAccessPermission()
        val stdGranted = hasStandardStoragePermission()
        val bgUnrestricted = hasIgnoreBatteryOptimizationsPermission()

        // Option 1: Special All-Files Access
        val card1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = segmentedCardBg(0, 3, if (allFilesGranted) uiAccentContainer else uiSurfaceLow, 0, 20f, 5f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(3)
            }
            attachSmoothPressAnimation(this, 0.98f)
            setOnClickListener {
                triggerHaptic(0.85f)
                pDlg.dismiss()
                requestAllFilesSpecialPermission()
                setupTermuxStorageSymlinks()
                onCompleted()
            }
        }
        card1.addView(
            FrameLayout(this).apply {
                background = tonalBg(uiSurfaceContainer, dp(12))
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginEnd = dp(14)
                }
                addView(MaterialIconView(this@TermuxActivity, M3Icon.FOLDER, uiAccent, 21f, 2.0f))
            }
        )
        val c1Col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        c1Col.addView(TextView(this).apply {
            text = tr("Спец. разрешение «Доступ ко всем файлам»", "Special 'All files access' permission")
            setTextColor(COLOR_TEXT_BRIGHT)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        })
        c1Col.addView(TextView(this).apply {
            text = if (allFilesGranted) tr("Активно • Полный доступ ко всем папкам /sdcard", "Granted • Full access to all /sdcard folders")
            else tr("Рекомендуется для терминала, SFTP и скриптов", "Recommended for terminal, SFTP, and scripts")
            setTextColor(if (allFilesGranted) uiAccent else COLOR_TEXT_DIM)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setPadding(0, dp(2), 0, 0)
        })
        card1.addView(c1Col)
        pSheet.addView(card1)

        // Option 2: Standard App Storage Permission
        val card2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = segmentedCardBg(1, 3, if (stdGranted) uiAccentContainer else uiSurfaceLow, 0, 20f, 5f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(3)
            }
            attachSmoothPressAnimation(this, 0.98f)
            setOnClickListener {
                triggerHaptic(0.85f)
                pDlg.dismiss()
                requestStandardStoragePermissions {
                    setupTermuxStorageSymlinks()
                    onCompleted()
                }
            }
        }
        card2.addView(
            FrameLayout(this).apply {
                background = tonalBg(uiSurfaceContainer, dp(12))
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginEnd = dp(14)
                }
                addView(MaterialIconView(this@TermuxActivity, M3Icon.STORAGE, uiAccent, 21f, 2.0f))
            }
        )
        val c2Col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        c2Col.addView(TextView(this).apply {
            text = tr("Обычное разрешение приложения", "Standard app storage permission")
            setTextColor(COLOR_TEXT_BRIGHT)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        })
        c2Col.addView(TextView(this).apply {
            text = if (stdGranted) tr("Активно • Стандартный доступ к медиа и файлам", "Granted • Standard media & file access")
            else tr("Запросить системное разрешение приложения", "Request standard runtime app permission")
            setTextColor(if (stdGranted) uiAccent else COLOR_TEXT_DIM)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setPadding(0, dp(2), 0, 0)
        })
        card2.addView(c2Col)
        pSheet.addView(card2)

        // Option 3: Unrestricted Background Activity / Ignore Battery Optimizations
        val card3 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = segmentedCardBg(2, 3, if (bgUnrestricted) uiAccentContainer else uiSurfaceLow, 0, 20f, 5f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            attachSmoothPressAnimation(this, 0.98f)
            setOnClickListener {
                triggerHaptic(0.85f)
                pDlg.dismiss()
                requestIgnoreBatteryOptimizationsPermission()
                onCompleted()
            }
        }
        card3.addView(
            FrameLayout(this).apply {
                background = tonalBg(uiSurfaceContainer, dp(12))
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginEnd = dp(14)
                }
                addView(MaterialIconView(this@TermuxActivity, M3Icon.PING, uiAccent, 21f, 2.0f))
            }
        )
        val c3Col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        c3Col.addView(TextView(this).apply {
            text = tr("Работа в фоне без ограничений", "Unrestricted background execution")
            setTextColor(COLOR_TEXT_BRIGHT)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        })
        c3Col.addView(TextView(this).apply {
            text = if (bgUnrestricted) tr("Активно • Сессии и SSH не закрываются в фоне", "Active • Sessions & SSH stay alive in background")
            else tr("Отключить оптимизацию батареи для фоновой работы", "Disable battery optimization for background sessions")
            setTextColor(if (bgUnrestricted) uiAccent else COLOR_TEXT_DIM)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setPadding(0, dp(2), 0, 0)
        })
        card3.addView(c3Col)
        pSheet.addView(card3)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(14), 0, 0)
        }
        btnRow.addView(makeExpressiveChip(tr("Закрыть", "Close"), false) { pDlg.dismiss() })
        pSheet.addView(btnRow)
        pDlg.show()
    }

    internal fun launchSystemFilePickerForImport(onPicked: (android.net.Uri) -> Unit) {
        pendingFileImportCallback = onPicked
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            startActivityForResult(intent, 1003)
        } catch (_: Throwable) {
            Toast.makeText(this, tr("Системный проводник недоступен", "System file picker unavailable"), Toast.LENGTH_SHORT).show()
        }
    }

    internal fun queryUriDisplayName(uri: android.net.Uri): String {
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = c.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')?.ifBlank { "imported_file" } ?: "imported_file"
    }

    private fun ensureNotificationsAndKeepAlive() {
        startForegroundKeepAlive()
        if (hasAllFilesAccessPermission() || hasStandardStoragePermission()) {
            setupTermuxStorageSymlinks()
        }
        try {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    REQ_POST_NOTIFICATIONS
                )
            }
        } catch (_: Throwable) {
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_POST_NOTIFICATIONS) {
            startForegroundKeepAlive()
            terminalSurface.postInvalidateOnAnimation()
        } else if (requestCode == 1002) {
            setupTermuxStorageSymlinks()
            pendingPermissionGrantedCallback?.invoke()
            pendingPermissionGrantedCallback = null
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1003 && resultCode == RESULT_OK) {
            val uri = data?.data
            if (uri != null) {
                pendingFileImportCallback?.invoke(uri)
            }
            pendingFileImportCallback = null
        }
    }

    override fun onResume() {
        super.onResume()
        nativeRegisterSurface(terminalSurface)
        terminalSurface.onActivityResume()
        terminalSurface.invalidateAllRows()
        terminalSurface.requestFocus()
    }

    override fun onPause() {
        nativeRegisterSurface(null)
        terminalSurface.onActivityPause()
        super.onPause()
    }

    internal fun safeRunOnUiThread(block: () -> Unit) {
        if (isFinishing || isDestroyed) return
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                block()
            }
        }
    }

    override fun onDestroy() {
        if (activeInstance == this) {
            activeInstance = null
        }
        try {
            imeTransitionAnimator?.cancel()
            imeTransitionAnimator = null
            extraKeysScrollHideAnimator?.cancel()
            extraKeysScrollHideAnimator = null
        } catch (_: Throwable) {
        }
        try {
            onBackInvokedDispatcher.unregisterOnBackInvokedCallback(backCallback)
        } catch (_: Throwable) {
        }
        nativeRegisterSurface(null)
        super.onDestroy()
    }

    private fun parseKeyToken(rawToken: String): Pair<String, String> {
        val trimmed = rawToken.trim()
        val sepIdx = trimmed.indexOf("::")
        if (sepIdx > 0 && sepIdx + 2 < trimmed.length) {
            val disp = trimmed.substring(0, sepIdx).trim()
            val act = trimmed.substring(sepIdx + 2).trim()
            return disp to act
        }
        val disp = when (trimmed.uppercase()) {
            "UP" -> "▲"
            "DOWN" -> "▼"
            "LEFT" -> "◀"
            "RIGHT" -> "▶"
            "SPACE" -> "SPC"
            else -> trimmed
        }
        return disp to disp
    }

    private fun restLeftR(baseR: Float, outerR: Float, morphT: Float): Float =
        baseR + (outerR - baseR) * morphT

    internal fun rebuildExtraKeysBar() {
        extraKeysRoot.removeAllViews()
        modifierButtons.clear()
        extraKeyRowUpdaters.clear()

        var rawSpec = prefs.getString(KEY_EXTRA_KEYS_SPEC, DEFAULT_EXTRA_KEYS_SPEC)?.trim().orEmpty()
        if (rawSpec == "ESC|TAB|CTRL|ALT|-|/|▲|▼|◀|▶") {
            rawSpec = DEFAULT_EXTRA_KEYS_SPEC
            prefs.edit().putString(KEY_EXTRA_KEYS_SPEC, rawSpec).apply()
        }
        if (rawSpec.isEmpty()) {
            extraKeysRoot.visibility = View.GONE
            return
        }
        extraKeysRoot.visibility = View.VISIBLE

        for (rawLine in rawSpec.split("\n")) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val delimiter = if (line.contains("|")) "|" else ","
            val tokens = line.split(delimiter)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(MAX_EXTRA_KEYS_PER_ROW)
            if (tokens.isEmpty()) continue

            val n = tokens.size
            val keyHeightPx = dp(33)
            val outerPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = uiSurfaceLow
            }
            val outerPillRect = RectF()
            val subGroupBounds = ArrayList<FloatArray>(3)

            val rowContainer = object : FrameLayout(this) {
                override fun dispatchDraw(canvas: Canvas) {
                    outerPillPaint.color = uiSurfaceLow
                    val padPx = dpF(3.5f)
                    val topY = (height - keyHeightPx) * 0.5f - padPx
                    val botY = (height + keyHeightPx) * 0.5f + padPx
                    val pillRad = (botY - topY) * 0.5f
                    for (bounds in subGroupBounds) {
                        outerPillRect.set(bounds[0] - padPx, topY, bounds[1] + padPx, botY)
                        canvas.drawRoundRect(outerPillRect, pillRad, pillRad, outerPillPaint)
                    }
                    super.dispatchDraw(canvas)
                }
            }.apply {
                setBackgroundColor(0x00000000)
                clipChildren = false
                clipToPadding = false
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(41)
                )
            }

            val buttons = ArrayList<TextView>(n)
            val drawables = ArrayList<GradientDrawable>(n)
            val actionSpecs = ArrayList<String>(n)
            val pressProgress = FloatArray(n)
            val pressAnimators = arrayOfNulls<ValueAnimator>(n)

            lateinit var layoutRowNow: () -> Unit

            for (i in 0 until n) {
                val (displayLabel, actionSpec) = parseKeyToken(tokens[i])
                actionSpecs.add(actionSpec)
                val bg = makeConnectedSegmentDrawable(uiSurfaceContainer, dpF(16.5f), dpF(16.5f))
                drawables.add(bg)

                val btn = createExtraKeyButton(
                    displayLabel = displayLabel,
                    actionSpec = actionSpec,
                    bgDrawable = bg,
                    onPressStateChanged = { holding ->
                        pressAnimators[i]?.cancel()
                        val startP = pressProgress[i]
                        val targetP = if (holding) 1f else 0f
                        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
                            duration = if (holding) 130L else 320L
                            interpolator = LinearInterpolator()
                            addUpdateListener { va ->
                                val t = (va.animatedValue as Float).coerceIn(0f, 1f)
                                val eased = if (holding) {
                                    1f - (1f - t) * (1f - t)
                                } else {
                                    1f - kotlin.math.exp(-3.6f * t) * kotlin.math.cos(5.8f * t)
                                }
                                pressProgress[i] = (startP + (targetP - startP) * eased).coerceIn(0f, 1.25f)
                                layoutRowNow()
                            }
                        }
                        pressAnimators[i] = anim
                        anim.start()
                    }
                )
                if (actionSpec == "CTRL" || actionSpec == "ALT") {
                    modifierButtons.add(btn)
                }
                buttons.add(btn)
                rowContainer.addView(btn, FrameLayout.LayoutParams(dp(44), keyHeightPx, Gravity.CENTER_VERTICAL))
            }

            val restXArr = FloatArray(n)
            val restLeftRArr = FloatArray(n)
            val restRightRArr = FloatArray(n)
            val deltaLeftEdge = FloatArray(n)
            val deltaRightEdge = FloatArray(n)

            layoutRowNow = {
                val totalW = rowContainer.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
                val wF = totalW.toFloat()
                val gap = dpF(2.5f)
                val outerR = keyHeightPx * 0.5f
                val innerR = dpF(5f)
                val maxSingleKeyW = dpF(50f)

                // 1. Closed-IME geometry (shifted further from left & right edges: 22dp)
                val closedSidePad = dpF(22f)
                val usableClosedW = (wF - 2f * closedSidePad).coerceAtLeast(dpF(100f))
                val closedKeyW = min(maxSingleKeyW, (usableClosedW - gap * (n - 1)) / n)
                val closedGroupW = n * closedKeyW + (n - 1) * gap
                val closedStartX = (wF - closedGroupW) * 0.5f

                // 2. Open-IME geometry (flush side padding dp(4); split rule for < 8 keys)
                val openSidePad = dpF(4f)
                val usableOpenW = (wF - 2f * openSidePad).coerceAtLeast(dpF(100f))
                val openKeyW = if (n >= MAX_EXTRA_KEYS_PER_ROW) {
                    (usableOpenW - gap * (n - 1)) / n
                } else {
                    min(maxSingleKeyW, (usableOpenW - gap * (n - 1)) / n)
                }

                val openF = safeClamp(imeOpenFraction, 0f, 1f)
                val curBaseW = closedKeyW + (openKeyW - closedKeyW) * openF

                for (i in 0 until n) {
                    val closedX = closedStartX + i * (closedKeyW + gap)
                    val closedLeftR = if (i == 0) outerR else innerR
                    val closedRightR = if (i == n - 1) outerR else innerR

                    val openX: Float
                    val openLeftR: Float
                    val openRightR: Float

                    when {
                        n == 1 -> {
                            openX = (wF - openKeyW) * 0.5f
                            openLeftR = outerR
                            openRightR = outerR
                        }
                        n >= MAX_EXTRA_KEYS_PER_ROW -> {
                            openX = openSidePad + i * (openKeyW + gap)
                            openLeftR = if (i == 0) outerR else innerR
                            openRightR = if (i == n - 1) outerR else innerR
                        }
                        n % 2 == 0 -> {
                            val half = n / 2
                            if (i < half) {
                                openX = openSidePad + i * (openKeyW + gap)
                                openLeftR = if (i == 0) outerR else innerR
                                openRightR = if (i == half - 1) outerR else innerR
                            } else {
                                val j = i - half
                                val rightGroupW = half * openKeyW + (half - 1) * gap
                                val rightStart = wF - openSidePad - rightGroupW
                                openX = rightStart + j * (openKeyW + gap)
                                openLeftR = if (j == 0) outerR else innerR
                                openRightR = if (j == half - 1) outerR else innerR
                            }
                        }
                        else -> {
                            val sideCount = (n - 1) / 2
                            val midIdx = sideCount
                            when {
                                i < midIdx -> {
                                    openX = openSidePad + i * (openKeyW + gap)
                                    openLeftR = if (i == 0) outerR else innerR
                                    openRightR = if (i == sideCount - 1) outerR else innerR
                                }
                                i == midIdx -> {
                                    openX = (wF - openKeyW) * 0.5f
                                    openLeftR = outerR
                                    openRightR = outerR
                                }
                                else -> {
                                    val j = i - (midIdx + 1)
                                    val rightGroupW = sideCount * openKeyW + (sideCount - 1) * gap
                                    val rightStart = wF - openSidePad - rightGroupW
                                    openX = rightStart + j * (openKeyW + gap)
                                    openLeftR = if (j == 0) outerR else innerR
                                    openRightR = if (j == sideCount - 1) outerR else innerR
                                }
                            }
                        }
                    }

                    restXArr[i] = closedX + (openX - closedX) * openF
                    restLeftRArr[i] = closedLeftR + (openLeftR - closedLeftR) * openF
                    restRightRArr[i] = closedRightR + (openRightR - closedRightR) * openF
                    deltaLeftEdge[i] = 0f
                    deltaRightEdge[i] = 0f
                }

                // Zero-sum neighbor length compression:
                // When key i expands, its immediate connected neighbor(s) shrink in length by the exact same amount
                // so no other keys in the row shift sideways!
                val maxExpand = dpF(11f)
                for (i in 0 until n) {
                    val p = pressProgress[i]
                    if (p <= 0.001f) continue
                    val expPx = maxExpand * p
                    val hasLeft = (i > 0) && abs(restXArr[i] - (restXArr[i - 1] + curBaseW + gap)) < dpF(6f)
                    val hasRight = (i < n - 1) && abs(restXArr[i + 1] - (restXArr[i] + curBaseW + gap)) < dpF(6f)
                    when {
                        hasLeft && hasRight -> {
                            val halfExp = expPx * 0.5f
                            deltaLeftEdge[i] -= halfExp
                            deltaRightEdge[i] += halfExp
                            deltaRightEdge[i - 1] -= halfExp
                            deltaLeftEdge[i + 1] += halfExp
                        }
                        hasRight -> {
                            // Leftmost in group: left edge stays anchored, expands right, right neighbor shrinks from left
                            deltaRightEdge[i] += expPx
                            deltaLeftEdge[i + 1] += expPx
                        }
                        hasLeft -> {
                            // Rightmost in group: right edge stays anchored, expands left, left neighbor shrinks from right
                            deltaLeftEdge[i] -= expPx
                            deltaRightEdge[i - 1] -= expPx
                        }
                        else -> {
                            // Standalone single button
                            val halfExp = expPx * 0.5f
                            deltaLeftEdge[i] -= halfExp
                            deltaRightEdge[i] += halfExp
                        }
                    }
                }

                val modMask = nativeGetModifierMask()
                for (i in 0 until n) {
                    val spec = actionSpecs[i]
                    val isModActive = (spec == "CTRL" && (ctrlLocked || (modMask and 1) != 0)) ||
                        (spec == "ALT" && (altLocked || (modMask and 2) != 0))
                    val pSelf = max(pressProgress[i], if (isModActive) 1f else 0f)

                    val finalLeft = restXArr[i] + deltaLeftEdge[i]
                    val finalRight = restXArr[i] + curBaseW + deltaRightEdge[i]
                    val finalW = (finalRight - finalLeft).roundToInt().coerceAtLeast(dp(24))

                    val morphT = safeClamp(pSelf, 0f, 1f)
                    val curLeftR = restLeftR(restLeftRArr[i], outerR, morphT)
                    val curRightR = restLeftR(restRightRArr[i], outerR, morphT)

                    val d = drawables[i]
                    d.cornerRadii = floatArrayOf(
                        curLeftR, curLeftR,
                        curRightR, curRightR,
                        curRightR, curRightR,
                        curLeftR, curLeftR
                    )

                    val btn = buttons[i]
                    val lPx = finalLeft.roundToInt()
                    val rPx = (lPx + finalW).coerceAtLeast(lPx + dp(24))
                    val rowH = rowContainer.height.takeIf { it > 0 } ?: dp(41)
                    val tPx = (rowH - keyHeightPx) / 2
                    val bPx = tPx + keyHeightPx
                    btn.translationX = 0f
                    if (btn.measuredWidth != finalW || btn.measuredHeight != keyHeightPx) {
                        btn.measure(
                            View.MeasureSpec.makeMeasureSpec(finalW, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(keyHeightPx, View.MeasureSpec.EXACTLY)
                        )
                    }
                    btn.layout(lPx, tPx, rPx, bPx)
                    d.setBounds(0, 0, finalW, keyHeightPx)
                }

                // Compute connected sub-group horizontal bounds for the thin outer capsule background
                subGroupBounds.clear()
                var gStart = buttons[0].left.toFloat()
                var gEnd = buttons[0].right.toFloat()
                for (i in 1 until n) {
                    val bLeft = buttons[i].left.toFloat()
                    val bRight = buttons[i].right.toFloat()
                    if (bLeft - gEnd <= dpF(8f)) {
                        gEnd = bRight
                    } else {
                        subGroupBounds.add(floatArrayOf(gStart, gEnd))
                        gStart = bLeft
                        gEnd = bRight
                    }
                }
                subGroupBounds.add(floatArrayOf(gStart, gEnd))
                rowContainer.invalidate()
            }

            rowContainer.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                layoutRowNow()
            }
            rowContainer.post { layoutRowNow() }
            extraKeyRowUpdaters.add(layoutRowNow)
            extraKeysRoot.addView(rowContainer)
        }
        syncModifierButtons(nativeGetModifierMask())
    }

    internal fun dispatchExtraKeyWithHoldSupport(actionSpec: String) {
        terminalSurface.stopTextSelection()
        if (actionSpec == "PASTE" || actionSpec == "CLIP") {
            pasteFromClipboard()
            return
        }
        if (actionSpec.startsWith("CMD:")) {
            val cmdStr = actionSpec.removePrefix("CMD:").replace("\\n", "\n")
            nativeSendText(if (cmdStr.endsWith("\n")) cmdStr else "$cmdStr\n", false)
            terminalSurface.resetScrollAndBlink()
            return
        }
        if (actionSpec.startsWith("TXT:")) {
            val txtStr = actionSpec.removePrefix("TXT:").replace("\\n", "\n")
            nativeSendText(txtStr, false)
            terminalSurface.resetScrollAndBlink()
            return
        }
        if (actionSpec.contains("\n") || actionSpec.endsWith("\\n")) {
            val cleanCmd = actionSpec.replace("\\n", "\n")
            nativeSendText(cleanCmd, false)
            terminalSurface.resetScrollAndBlink()
            return
        }
        if (ctrlLocked && (nativeGetModifierMask() and 1) == 0) {
            nativeDispatchCustomKey("CTRL")
        }
        if (altLocked && (nativeGetModifierMask() and 2) == 0) {
            nativeDispatchCustomKey("ALT")
        }
        var mask = nativeDispatchCustomKey(actionSpec)
        if (ctrlLocked && (mask and 1) == 0) {
            mask = nativeDispatchCustomKey("CTRL")
        }
        if (altLocked && (mask and 2) == 0) {
            mask = nativeDispatchCustomKey("ALT")
        }
        syncModifierButtons(mask)
        terminalSurface.resetScrollAndBlink()
        terminalSurface.postDelayed({ terminalSurface.syncInputConnectionWithGrid() }, 25L)
    }

    internal fun rearmLockedModifiersIfNeeded() {
        var mask = nativeGetModifierMask()
        if (ctrlLocked && (mask and 1) == 0) {
            mask = nativeDispatchCustomKey("CTRL")
        }
        if (altLocked && (mask and 2) == 0) {
            mask = nativeDispatchCustomKey("ALT")
        }
        syncModifierButtons(mask)
    }

    private fun createExtraKeyButton(
        displayLabel: String,
        actionSpec: String,
        bgDrawable: GradientDrawable,
        onPressStateChanged: (Boolean) -> Unit
    ): TextView {
        val isModifier = (actionSpec == "CTRL" || actionSpec == "ALT")
        return TextView(this).apply {
            text = displayLabel
            tag = actionSpec
            gravity = Gravity.CENTER
            setSingleLine(true)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COLOR_TEXT_BRIGHT)
            background = bgDrawable

            var holdTriggered = false
            var downTimeMs = 0L
            val releaseRunnable = Runnable {
                onPressStateChanged(false)
                if (!isModifier) {
                    bgDrawable.setColor(uiSurfaceContainer)
                    setTextColor(COLOR_TEXT_BRIGHT)
                } else {
                    syncModifierButtons(nativeGetModifierMask())
                }
            }
            val repeatRunnable = object : Runnable {
                override fun run() {
                    if (!isPressed) return
                    holdTriggered = true
                    if (isModifier) {
                        triggerHaptic(1.35f)
                        if (actionSpec == "CTRL") {
                            ctrlLocked = !ctrlLocked
                            if (ctrlLocked && (nativeGetModifierMask() and 1) == 0) {
                                nativeDispatchCustomKey("CTRL")
                            } else if (!ctrlLocked && (nativeGetModifierMask() and 1) != 0) {
                                nativeDispatchCustomKey("CTRL")
                            }
                        } else if (actionSpec == "ALT") {
                            altLocked = !altLocked
                            if (altLocked && (nativeGetModifierMask() and 2) == 0) {
                                nativeDispatchCustomKey("ALT")
                            } else if (!altLocked && (nativeGetModifierMask() and 2) != 0) {
                                nativeDispatchCustomKey("ALT")
                            }
                        }
                        syncModifierButtons(nativeGetModifierMask())
                    } else {
                        triggerHaptic(0.55f)
                        dispatchExtraKeyWithHoldSupport(actionSpec)
                        postDelayed(this, keyRepeatIntervalMs.toLong())
                    }
                }
            }

            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.removeCallbacks(releaseRunnable)
                        v.isPressed = true
                        holdTriggered = false
                        downTimeMs = SystemClock.uptimeMillis()
                        triggerHaptic(1.0f)
                        onPressStateChanged(true)
                        if (!isModifier) {
                            bgDrawable.setColor(uiAccentContainer)
                            (v as TextView).setTextColor(uiOnAccentContainer)
                            dispatchExtraKeyWithHoldSupport(actionSpec)
                            v.postDelayed(repeatRunnable, keyRepeatDelayMs.toLong())
                        } else {
                            v.postDelayed(repeatRunnable, keyRepeatDelayMs.toLong())
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.removeCallbacks(repeatRunnable)
                        val wasPressed = v.isPressed
                        v.isPressed = false
                        if (isModifier && wasPressed && !holdTriggered && event.actionMasked == MotionEvent.ACTION_UP) {
                            if (actionSpec == "CTRL" && ctrlLocked) {
                                ctrlLocked = false
                                if ((nativeGetModifierMask() and 1) != 0) {
                                    nativeDispatchCustomKey("CTRL")
                                }
                            } else if (actionSpec == "ALT" && altLocked) {
                                altLocked = false
                                if ((nativeGetModifierMask() and 2) != 0) {
                                    nativeDispatchCustomKey("ALT")
                                }
                            } else {
                                nativeDispatchCustomKey(actionSpec)
                            }
                        }
                        val elapsed = SystemClock.uptimeMillis() - downTimeMs
                        if (elapsed < 115L) {
                            v.postDelayed(releaseRunnable, (115L - elapsed).coerceIn(35L, 110L))
                        } else {
                            releaseRunnable.run()
                        }
                        true
                    }
                    else -> false
                }
            }
        }
    }

    // Material 3 Expressive / ArchiveTune / BakaSU / ColorBlendr Design Engine
    // (Borderless Surfaces + Predictive Back + BakaSU Morphing Indicator + EN/RU)
    private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val inv = 1f - t
        val a = ((c1 ushr 24) * inv + (c2 ushr 24) * t).roundToInt().coerceIn(0, 255)
        val r = (((c1 shr 16) and 0xFF) * inv + ((c2 shr 16) and 0xFF) * t).roundToInt().coerceIn(0, 255)
        val g = (((c1 shr 8) and 0xFF) * inv + ((c2 shr 8) and 0xFF) * t).roundToInt().coerceIn(0, 255)
        val b = ((c1 and 0xFF) * inv + (c2 and 0xFF) * t).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun blendColors(c1: Int, c2: Int, ratio: Float): Int = blendColor(c1, c2, ratio)

    private fun safeClamp(value: Float, minVal: Float, maxVal: Float): Float {
        val hi = max(minVal, maxVal)
        return value.coerceIn(minVal, hi)
    }

    private fun safeClampInt(value: Int, minVal: Int, maxVal: Int): Int {
        val hi = max(minVal, maxVal)
        return value.coerceIn(minVal, hi)
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return (alpha.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)
    }

    /**
     * Borderless Tonal Surface Drawable (`stroke = 0` — no contour/outline anywhere outside Terminal!).
     */
    private fun tonalBg(fill: Int, radiusPx: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radiusPx.toFloat()
        }
    }

    /**
     * Liquid Glass Capsule Drawable with translucent top specular highlight and subtle glass edge sheen.
     */
    private fun makeLiquidGlassPillDrawable(baseColor: Int, radiusPx: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx.toFloat()
            setColor(baseColor)
            setStroke(0, 0)
        }
    }

    private fun makeConnectedSegmentDrawable(
        fillColor: Int,
        leftRadiusPx: Float,
        rightRadiusPx: Float
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fillColor)
            setStroke(0, 0)
            cornerRadii = floatArrayOf(
                leftRadiusPx, leftRadiusPx,
                rightRadiusPx, rightRadiusPx,
                rightRadiusPx, rightRadiusPx,
                leftRadiusPx, leftRadiusPx
            )
        }
    }

    private fun triggerFolderShakeAnimation(target: View, direction: Int = 1) {
        target.animate().cancel()
        target.scaleX = 0.72f
        target.scaleY = 0.72f
        target.rotation = (if (direction >= 0) -14f else 14f)
        target.animate()
            .scaleX(1.0f)
            .scaleY(1.0f)
            .rotation(0f)
            .setDuration(280L)
            .setInterpolator(OvershootInterpolator(1.85f))
            .start()
    }

    // MTermux Unified C++26 Animation Engine (`MTermuxAnimEngine`)
    // Centralizes all spatial, spring, liquid-pill, accordion & press animations!
    internal inner class MTermuxAnimEngine {
        val spatialInterpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
        val aosp17Interpolator = PathInterpolator(0.2f, 0.0f, 0.0f, 1.0f)
        val predictiveDecelInterpolator = PathInterpolator(0f, 0f, 0f, 1f)
        val predictiveCommitInterp = PathInterpolator(0.1f, 0.1f, 0f, 1f)
        val overshootSoftInterp = OvershootInterpolator(1.9f)
        val overshootBounceInterp = OvershootInterpolator(2.25f)
        private val keyedAnimators = java.util.WeakHashMap<Any, ValueAnimator>()

        fun cancel(key: Any?) {
            if (key != null) {
                keyedAnimators.remove(key)?.cancel()
            }
        }

        fun drive(
            key: Any? = null,
            durationMs: Long = 260L,
            curveType: Int = 0,
            onStep: (Float) -> Unit,
            onEnd: (() -> Unit)? = null
        ): ValueAnimator {
            if (key != null) {
                keyedAnimators.remove(key)?.cancel()
            }
            val anim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = durationMs
                interpolator = LinearInterpolator()
                addUpdateListener { va ->
                    val raw = (va.animatedValue as Float).coerceIn(0f, 1f)
                    val mapped = if (curveType >= 0) nativeEvalAnimCurve(curveType, raw) else raw
                    onStep(mapped)
                }
                if (onEnd != null || key != null) {
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        private var isCancelled = false
                        override fun onAnimationCancel(animation: android.animation.Animator) {
                            isCancelled = true
                        }
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            if (key != null && keyedAnimators[key] === animation) {
                                keyedAnimators.remove(key)
                            }
                            if (!isCancelled) {
                                onEnd?.invoke()
                            }
                        }
                    })
                }
            }
            if (key != null) {
                keyedAnimators[key] = anim
            }
            anim.start()
            return anim
        }

        fun morph(
            view: View,
            alpha: Float? = null,
            tx: Float? = null,
            ty: Float? = null,
            sx: Float? = null,
            sy: Float? = null,
            rot: Float? = null,
            durationMs: Long = 220L,
            delayMs: Long = 0L,
            interp: android.animation.TimeInterpolator = spatialInterpolator,
            onEnd: (() -> Unit)? = null
        ) {
            view.animate().cancel()
            val vpa = view.animate()
                .setDuration(durationMs)
                .setStartDelay(delayMs)
                .setInterpolator(interp)
            if (alpha != null) vpa.alpha(alpha)
            if (tx != null) vpa.translationX(tx)
            if (ty != null) vpa.translationY(ty)
            if (sx != null) vpa.scaleX(sx)
            if (sy != null) vpa.scaleY(sy)
            if (rot != null) vpa.rotation(rot)
            if (onEnd != null) vpa.withEndAction(onEnd)
            vpa.start()
        }

        fun pulse(view: View, fromScale: Float = 0.82f, durationMs: Long = 200L) {
            view.scaleX = fromScale
            view.scaleY = fromScale
            morph(view, sx = 1f, sy = 1f, durationMs = durationMs, interp = overshootBounceInterp)
        }

        fun animateRowsAccordion(
            rows: List<LinearLayout>,
            expand: Boolean,
            parentWidthPx: Int,
            bottomMarginPx: Int = dp(2),
            durationMs: Long = 250L,
            onEnd: (() -> Unit)? = null
        ) {
            if (rows.isEmpty()) {
                onEnd?.invoke()
                return
            }
            if (expand) {
                val wSpec = View.MeasureSpec.makeMeasureSpec(parentWidthPx.coerceAtLeast(dp(120)), View.MeasureSpec.EXACTLY)
                val hSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                val targetHeights = IntArray(rows.size) { idx ->
                    val r = rows[idx]
                    r.measure(wSpec, hSpec)
                    r.measuredHeight.coerceAtLeast(dp(54))
                }
                for (r in rows) {
                    r.pivotY = 0f
                    r.alpha = 0f
                    r.scaleY = 0.82f
                    r.translationY = -dpF(10f)
                    val lp = r.layoutParams as LinearLayout.LayoutParams
                    lp.height = 1
                    lp.bottomMargin = 0
                    r.layoutParams = lp
                }
                drive(rows[0], durationMs, 0, onStep = { t ->
                    val clampedT = safeClamp(t, 0f, 1f)
                    for ((idx, r) in rows.withIndex()) {
                        val stagger = (idx * 0.04f).coerceAtMost(0.26f)
                        val localT = safeClamp((clampedT - stagger) / (1f - stagger).coerceAtLeast(0.4f), 0f, 1f)
                        r.alpha = safeClamp((localT - 0.08f) / 0.92f, 0f, 1f)
                        r.scaleY = 0.82f + 0.18f * localT
                        r.translationY = -dpF(10f) * (1f - localT)
                        val lp = r.layoutParams as LinearLayout.LayoutParams
                        lp.height = (targetHeights[idx] * clampedT).roundToInt().coerceAtLeast(1)
                        lp.bottomMargin = (bottomMarginPx * clampedT).roundToInt()
                        r.layoutParams = lp
                    }
                }, onEnd = {
                    for (r in rows) {
                        r.alpha = 1f
                        r.scaleY = 1f
                        r.translationY = 0f
                        val lp = r.layoutParams as LinearLayout.LayoutParams
                        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                        lp.bottomMargin = bottomMarginPx
                        r.layoutParams = lp
                    }
                    onEnd?.invoke()
                })
            } else {
                val initHeights = IntArray(rows.size) { rows[it].height.coerceAtLeast(dp(50)) }
                drive(rows[0], durationMs, 0, onStep = { t ->
                    val inv = (1f - safeClamp(t, 0f, 1f)).coerceIn(0f, 1f)
                    for ((idx, r) in rows.withIndex()) {
                        r.pivotY = 0f
                        r.alpha = (inv * inv).coerceIn(0f, 1f)
                        r.scaleY = 0.82f + 0.18f * inv
                        r.translationY = -dpF(8f) * (1f - inv)
                        val lp = r.layoutParams as LinearLayout.LayoutParams
                        lp.height = (initHeights[idx] * inv).roundToInt()
                        lp.bottomMargin = (bottomMarginPx * inv).roundToInt()
                        r.layoutParams = lp
                    }
                }, onEnd = {
                    onEnd?.invoke()
                })
            }
        }
    }

    internal val animEngine by lazy { MTermuxAnimEngine() }
    private val aosp17SpatialInterpolator get() = animEngine.aosp17Interpolator
    private val predictiveDecelerateInterpolator get() = animEngine.predictiveDecelInterpolator
    private val predictiveCommitInterpolator get() = animEngine.predictiveCommitInterp

    private fun ensureCenteredPivot(target: View) {
        val w = if (target.width > 0) target.width.toFloat() else resources.displayMetrics.widthPixels.toFloat()
        val h = if (target.height > 0) target.height.toFloat() else resources.displayMetrics.heightPixels.toFloat()
        target.pivotX = w * 0.5f
        target.pivotY = h * 0.5f
    }

    private fun applyRoundedCornersProgress(target: View, radiusPx: Float) {
        if (radiusPx <= 0.5f) {
            target.clipToOutline = false
        } else {
            target.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    val vw = if (view.width > 0) view.width else resources.displayMetrics.widthPixels
                    val vh = if (view.height > 0) view.height else resources.displayMetrics.heightPixels
                    outline.setRoundRect(0, 0, vw, vh, radiusPx)
                }
            }
            target.clipToOutline = true
        }
    }

    /**
     * Official Android 14–17 Material 3 Predictive Back pre-commit surface transform:
     * Shrinks the active page toward 90% around its center with 28dp rounded corners and a subtle
     * edge margin shift (`(screenWidth / 20) - 8dp`), revealing the previous page underneath.
     */
    private fun applyPredictiveBackPreview(
        foregroundView: View,
        backgroundView: View?,
        backEvent: BackEvent
    ) {
        val rawP = backEvent.progress.coerceIn(0f, 1f)
        val ep = predictiveDecelerateInterpolator.getInterpolation(rawP)
        val screenW = max(resources.displayMetrics.widthPixels.toFloat(), dpF(320f))

        ensureCenteredPivot(foregroundView)
        val maxShiftX = max(dpF(10f), (screenW / 20f) - dpF(8f))
        val dir = if (backEvent.swipeEdge == BackEvent.EDGE_RIGHT) -1f else 1f

        val scale = 1f - (0.10f * ep) // 100% -> 90%
        foregroundView.scaleX = scale
        foregroundView.scaleY = scale
        foregroundView.translationX = dir * maxShiftX * ep
        foregroundView.translationY = 0f
        foregroundView.alpha = 1f - (0.50f * ep)
        applyRoundedCornersProgress(foregroundView, dpF(28f) * ep)

        if (backgroundView != null) {
            backgroundView.visibility = View.VISIBLE
            ensureCenteredPivot(backgroundView)
            backgroundView.translationX = 0f
            backgroundView.translationY = 0f
            val bgScale = 0.94f + (0.06f * ep)
            backgroundView.scaleX = bgScale
            backgroundView.scaleY = bgScale
            backgroundView.alpha = 0.50f + (0.50f * ep)
        }
    }

    private fun cancelPredictiveBackPreview(foregroundView: View, backgroundView: View?) {
        ensureCenteredPivot(foregroundView)
        animEngine.morph(foregroundView, alpha = 1f, tx = 0f, ty = 0f, sx = 1f, sy = 1f, durationMs = 200L, interp = aosp17SpatialInterpolator) {
            applyRoundedCornersProgress(foregroundView, 0f)
        }
        if (backgroundView != null) {
            ensureCenteredPivot(backgroundView)
            animEngine.morph(backgroundView, alpha = 0.50f, tx = 0f, ty = 0f, sx = 0.94f, sy = 0.94f, durationMs = 200L, interp = aosp17SpatialInterpolator)
        }
    }

    private fun animateAosp17PageTransition(target: View, forward: Boolean = true) {
        val dist = dpF(24f)
        target.alpha = 0f
        target.translationX = if (forward) dist else -dist
        target.translationY = 0f
        target.scaleX = 1f
        target.scaleY = 1f
        target.post { ensureCenteredPivot(target) }
        animEngine.morph(target, alpha = 1f, tx = 0f, durationMs = 220L, interp = aosp17SpatialInterpolator)
    }

    private fun animateCenteredDialogAppear(sheet: View) {
        sheet.alpha = 0f
        sheet.translationX = 0f
        sheet.translationY = dpF(10f)
        sheet.scaleX = 0.94f
        sheet.scaleY = 0.94f
        sheet.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (sheet.viewTreeObserver.isAlive) {
                    sheet.viewTreeObserver.removeOnPreDrawListener(this)
                }
                sheet.pivotX = sheet.width * 0.5f
                sheet.pivotY = sheet.height * 0.5f
                animEngine.morph(sheet, alpha = 1f, ty = 0f, sx = 1f, sy = 1f, durationMs = 210L, interp = aosp17SpatialInterpolator)
                return true
            }
        })
    }

    /**
     * Borderless Material 3 Expressive Floating Toolbar / FAB Surface (BakaSU / ArchiveTune style).
     */
    private fun makeM3FloatingSurfaceDrawable(
        radiusPx: Int,
        tintWithAccent: Boolean = false
    ): GradientDrawable {
        val fillCol = if (tintWithAccent) {
            uiAccentContainer
        } else {
            withAlpha(blendColor(uiSurfaceContainer, uiSurfaceHigh, 0.65f), 245)
        }
        return GradientDrawable().apply {
            setColor(fillCol)
            cornerRadius = radiusPx.toFloat()
        }
    }

    private fun attachSmoothPressAnimation(target: View, minScale: Float = 0.95f) {
        var downTimeMs = 0L
        val releaseAction = Runnable {
            target.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(240L)
                .setInterpolator(OvershootInterpolator(2.35f))
                .start()
        }
        target.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.removeCallbacks(releaseAction)
                    downTimeMs = SystemClock.uptimeMillis()
                    v.animate()
                        .scaleX(minScale)
                        .scaleY(minScale)
                        .setDuration(85L)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val elapsed = SystemClock.uptimeMillis() - downTimeMs
                    if (elapsed < 85L) {
                        v.postDelayed(releaseAction, (85L - elapsed).coerceIn(25L, 75L))
                    } else {
                        releaseAction.run()
                    }
                }
            }
            false
        }
    }

    private fun createExpressiveDialog(maxWidthDp: Int = 430): Pair<Dialog, LinearLayout> {
        val targetW = min(resources.displayMetrics.widthPixels - dp(28), dp(maxWidthDp))
        val dlg = Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            minimumWidth = targetW
            setPadding(dp(22), dp(20), dp(22), dp(18))
            background = tonalBg(uiSurfaceHigh, dp(28))
            layoutParams = ViewGroup.LayoutParams(targetW, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        dlg.setContentView(sheet, ViewGroup.LayoutParams(targetW, ViewGroup.LayoutParams.WRAP_CONTENT))
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(0))
            setLayout(targetW, ViewGroup.LayoutParams.WRAP_CONTENT)
            attributes = attributes.apply {
                width = targetW
                dimAmount = 0.65f
            }
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        dlg.setOnShowListener {
            dlg.window?.setLayout(targetW, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        animateCenteredDialogAppear(sheet)
        return dlg to sheet
    }

    /**
     * BakaSU-style Material 3 Choose Dialog (`SettingsChooseDialogFrame` + `RadioButton` + `SegmentedColumn`)
     * with zero border outlines.
     */
    private fun showBakaSuChooseDialog(
        title: String,
        items: List<String>,
        descriptions: List<String?> = emptyList(),
        selectedIndex: Int,
        onSelected: (Int) -> Unit
    ) {
        if (items.isEmpty()) return
        val (dlg, sheet) = createExpressiveDialog(430)
        sheet.setPadding(dp(22), dp(22), dp(22), dp(16))

        var currentIndex = safeClampInt(selectedIndex, 0, max(0, items.lastIndex))

        sheet.addView(TextView(this).apply {
            text = title
            gravity = Gravity.CENTER
            setTextColor(COLOR_TEXT_BRIGHT)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18.5f)
            setPadding(dp(8), 0, dp(8), dp(16))
        })

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val segCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(segCol)
        sheet.addView(scroll)

        class ChooseRowRef(
            val index: Int,
            val row: LinearLayout,
            val bgDrawable: GradientDrawable,
            val radioView: M3RadioButtonView,
            val titleTv: TextView,
            val descTv: TextView?
        ) {
            var morphAnim: ValueAnimator? = null

            fun setSelectionAnimated(selected: Boolean) {
                morphAnim?.cancel()
                val startFill = (row.tag as? Int) ?: if (selected) uiSurfaceLow else uiAccentContainer
                val targetFill = if (selected) uiAccentContainer else uiSurfaceLow
                val startTextCol = titleTv.currentTextColor
                val targetTextCol = if (selected) uiOnAccentContainer else COLOR_TEXT_BRIGHT
                val startDescCol = descTv?.currentTextColor ?: COLOR_TEXT_DIM
                val targetDescCol = if (selected) withAlpha(uiOnAccentContainer, 200) else COLOR_TEXT_DIM
                titleTv.typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT

                radioView.setCheckedAnimated(selected)

                val outer = dpF(20f)
                val activeOuter = dpF(22f)
                val inner = dpF(5f)
                val topR = if (index <= 0) outer else inner
                val botR = if (index >= items.size - 1) outer else inner
                val unselectedRadii = floatArrayOf(topR, topR, topR, topR, botR, botR, botR, botR)
                val selectedRadii = floatArrayOf(activeOuter, activeOuter, activeOuter, activeOuter, activeOuter, activeOuter, activeOuter, activeOuter)

                val startRadii = FloatArray(8)
                val curR = bgDrawable.cornerRadii
                if (curR != null && curR.size == 8) {
                    System.arraycopy(curR, 0, startRadii, 0, 8)
                } else {
                    val defaultRad = if (selected) unselectedRadii else selectedRadii
                    System.arraycopy(defaultRad, 0, startRadii, 0, 8)
                }
                val destRadii = if (selected) selectedRadii else unselectedRadii

                morphAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 250L
                    interpolator = aosp17SpatialInterpolator
                    addUpdateListener { va ->
                        val f = (va.animatedValue as Float).coerceIn(0f, 1f)
                        val curColor = blendColor(startFill, targetFill, f)
                        row.tag = curColor
                        val curRadii = FloatArray(8) { rIdx ->
                            startRadii[rIdx] + (destRadii[rIdx] - startRadii[rIdx]) * f
                        }
                        bgDrawable.cornerRadii = curRadii
                        bgDrawable.setColor(curColor)
                        titleTv.setTextColor(blendColor(startTextCol, targetTextCol, f))
                        descTv?.setTextColor(blendColor(startDescCol, targetDescCol, f))
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        private var isCancelled = false
                        override fun onAnimationCancel(animation: android.animation.Animator) {
                            isCancelled = true
                        }
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            if (isCancelled) return
                            row.tag = targetFill
                            bgDrawable.cornerRadii = destRadii
                            bgDrawable.setColor(targetFill)
                            titleTv.setTextColor(targetTextCol)
                            descTv?.setTextColor(targetDescCol)
                        }
                    })
                    start()
                }
            }
        }

        val rowRefs = ArrayList<ChooseRowRef>()
        for (i in items.indices) {
            val isSel = (currentIndex == i)
            val outer = dpF(18f)
            val inner = dpF(5f)
            val topR = if (i <= 0) outer else inner
            val botR = if (i >= items.size - 1) outer else inner
            val initialRadii = if (isSel) {
                floatArrayOf(outer, outer, outer, outer, outer, outer, outer, outer)
            } else {
                floatArrayOf(topR, topR, topR, topR, botR, botR, botR, botR)
            }
            val initialFill = if (isSel) uiAccentContainer else uiSurfaceLow
            val bg = GradientDrawable().apply {
                setColor(initialFill)
                cornerRadii = initialRadii
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = bg
                tag = initialFill
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = if (i < items.lastIndex) dp(2) else 0
                }
                attachSmoothPressAnimation(this, 0.98f)
            }

            val radio = M3RadioButtonView(this, checked = isSel).apply {
                layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply {
                    marginEnd = dp(14)
                }
            }
            row.addView(radio)

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val titleTv = TextView(this).apply {
                text = items[i]
                setTextColor(if (isSel) uiOnAccentContainer else COLOR_TEXT_BRIGHT)
                typeface = if (isSel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            }
            textCol.addView(titleTv)

            var descTv: TextView? = null
            val desc = descriptions.getOrNull(i)
            if (!desc.isNullOrBlank()) {
                descTv = TextView(this).apply {
                    text = desc
                    setTextColor(if (isSel) withAlpha(uiOnAccentContainer, 200) else COLOR_TEXT_DIM)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setPadding(0, dp(2), 0, 0)
                }
                textCol.addView(descTv)
            }
            row.addView(textCol)

            val ref = ChooseRowRef(i, row, bg, radio, titleTv, descTv)
            rowRefs.add(ref)

            row.setOnClickListener {
                if (currentIndex == i) return@setOnClickListener
                triggerHaptic(0.85f)
                val oldIdx = currentIndex
                currentIndex = i
                rowRefs.getOrNull(oldIdx)?.setSelectionAnimated(false)
                rowRefs.getOrNull(i)?.setSelectionAnimated(true)
            }
            segCol.addView(row)
        }

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(14), 0, 0)
        }
        footer.addView(TextView(this).apply {
            text = tr("Отмена", "Cancel")
            setTextColor(uiAccent)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            attachSmoothPressAnimation(this, 0.93f)
            setOnClickListener {
                triggerHaptic(0.75f)
                dlg.dismiss()
            }
        })
        footer.addView(TextView(this).apply {
            text = tr("ОК", "OK")
            setTextColor(uiOnAccent)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            background = tonalBg(uiAccent, dp(18))
            setPadding(dp(20), dp(9), dp(20), dp(9))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(6)
            }
            attachSmoothPressAnimation(this, 0.93f)
            setOnClickListener {
                triggerHaptic(0.9f)
                dlg.dismiss()
                onSelected(currentIndex)
            }
        })
        sheet.addView(footer)
        dlg.show()
    }

    internal inner class M3RadioButtonView(
        context: Context,
        var checked: Boolean
    ) : View(context) {
        var progress: Float = if (checked) 1f else 0f
            set(v) {
                field = v
                invalidate()
            }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        fun setCheckedAnimated(nextChecked: Boolean) {
            if (checked == nextChecked) return
            checked = nextChecked
            (tag as? ValueAnimator)?.cancel()
            val startP = progress
            val targetP = if (nextChecked) 1f else 0f
            val anim = ValueAnimator.ofFloat(startP, targetP).apply {
                duration = 240L
                interpolator = aosp17SpatialInterpolator
                addUpdateListener { va ->
                    progress = va.animatedValue as Float
                }
            }
            tag = anim
            anim.start()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width * 0.5f
            val cy = height * 0.5f
            val r = min(cx, cy) - dpF(2f)
            ringPaint.strokeWidth = dpF(2.1f)
            ringPaint.color = blendColor(COLOR_TEXT_DIM, uiAccent, progress)
            canvas.drawCircle(cx, cy, r, ringPaint)
            if (progress > 0.01f) {
                dotPaint.color = uiAccent
                canvas.drawCircle(cx, cy, r * 0.54f * progress, dotPaint)
            }
        }
    }

    /**
     * Material 3 Expressive Switch (`52dp x 32dp` borderless capsule track, expanding thumb with `✓` / `✕` icons).
     */
    internal inner class M3ExpressiveSwitchView(
        context: Context,
        initialChecked: Boolean,
        private val onCheckedChange: ((Boolean) -> Unit)? = null
    ) : View(context) {
        var isCheckedState: Boolean = initialChecked
            private set

        private var progress: Float = if (initialChecked) 1f else 0f
        private var pressProgress: Float = 0f
        private val trackRect = RectF()
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val iconPath = Path()

        fun setCheckedAnimated(newChecked: Boolean, invokeCallback: Boolean = false) {
            if (isCheckedState == newChecked) return
            isCheckedState = newChecked
            ValueAnimator.ofFloat(progress, if (newChecked) 1f else 0f).apply {
                duration = 320L
                interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                addUpdateListener { anim ->
                    progress = (anim.animatedValue as Float).coerceIn(0f, 1f)
                    invalidate()
                }
                start()
            }
            if (invokeCallback) {
                onCheckedChange?.invoke(newChecked)
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    pressProgress = 1f
                    invalidate()
                    if (onCheckedChange != null) return true
                }
                MotionEvent.ACTION_UP -> {
                    pressProgress = 0f
                    invalidate()
                    if (onCheckedChange != null) {
                        triggerHaptic(0.85f)
                        setCheckedAnimated(!isCheckedState, invokeCallback = true)
                        return true
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    pressProgress = 0f
                    invalidate()
                }
            }
            return super.onTouchEvent(event)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val pad = dpF(1.5f)
            trackRect.set(pad, pad, w - pad, h - pad)
            val corner = trackRect.height() * 0.5f

            val trackCol = blendColor(uiSurfaceHigh, uiAccent, progress)
            trackPaint.color = trackCol
            canvas.drawRoundRect(trackRect, corner, corner, trackPaint)

            val minX = pad + corner
            val maxX = w - pad - corner
            val cx = minX + (maxX - minX) * progress
            val cy = h * 0.5f
            val baseThumbR = dpF(10.5f + 1.5f * progress)
            val thumbR = baseThumbR + dpF(2.0f) * pressProgress

            thumbPaint.color = blendColor(COLOR_TEXT, uiOnAccent, progress)
            canvas.drawCircle(cx, cy, thumbR, thumbPaint)

            iconPaint.strokeWidth = dpF(1.85f)
            iconPath.reset()
            if (progress >= 0.5f) {
                iconPaint.color = uiAccent
                val s = dpF(4.2f)
                iconPath.moveTo(cx - s * 0.85f, cy + s * 0.05f)
                iconPath.lineTo(cx - s * 0.18f, cy + s * 0.72f)
                iconPath.lineTo(cx + s * 0.95f, cy - s * 0.65f)
                canvas.drawPath(iconPath, iconPaint)
            } else {
                iconPaint.color = uiSurfaceHigh
                val s = dpF(3.3f)
                canvas.drawLine(cx - s, cy - s, cx + s, cy + s, iconPaint)
                canvas.drawLine(cx + s, cy - s, cx - s, cy + s, iconPaint)
            }
        }
    }

    /**
     * BakaSU / ArchiveTune Material 3 Expressive Thick Split-Track Slider (`KeyPointSlider.kt`).
     */
    internal inner class M3ExpressiveSliderView(
        context: Context,
        initialProgress: Int,
        private val maxProgress: Int,
        private val onProgressChanged: (Int, Boolean) -> Unit,
        private val onStopTouch: (() -> Unit)? = null
    ) : View(context) {
        var progress: Int = initialProgress.coerceIn(0, max(1, maxProgress))
            set(value) {
                field = value.coerceIn(0, max(1, maxProgress))
                invalidate()
            }

        private var isDragging = false
        private var lastTickBucket = -1
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val path = Path()
        private val rect = RectF()
        private val radii = FloatArray(8)

        private fun drawSegment(
            canvas: Canvas,
            startX: Float,
            endX: Float,
            top: Float,
            height: Float,
            leftCorner: Float,
            rightCorner: Float,
            color: Int
        ) {
            if (endX <= startX + 1f) return
            val segW = endX - startX
            val lc = min(leftCorner, segW * 0.5f)
            val rc = min(rightCorner, segW * 0.5f)
            radii[0] = lc; radii[1] = lc
            radii[2] = rc; radii[3] = rc
            radii[4] = rc; radii[5] = rc
            radii[6] = lc; radii[7] = lc
            path.reset()
            rect.set(startX, top, endX, top + height)
            path.addRoundRect(rect, radii, Path.Direction.CW)
            paint.color = color
            canvas.drawPath(path, paint)
        }

        private fun updateFromTouchX(x: Float) {
            val pad = dpF(8f)
            val usable = max(1f, width - pad * 2f)
            val frac = ((x - pad) / usable).coerceIn(0f, 1f)
            val newProg = (frac * maxProgress).roundToInt().coerceIn(0, maxProgress)
            if (newProg != progress) {
                progress = newProg
                val bucket = (frac * 12f).toInt()
                if (bucket != lastTickBucket) {
                    if (lastTickBucket != -1) triggerHaptic(0.45f)
                    lastTickBucket = bucket
                }
                onProgressChanged(progress, true)
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    isDragging = true
                    lastTickBucket = -1
                    updateFromTouchX(event.x)
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    updateFromTouchX(event.x)
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    isDragging = false
                    triggerHaptic(0.75f)
                    onStopTouch?.invoke()
                    invalidate()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val centerY = h * 0.5f
            val trackH = dpF(16f)
            val trackTop = centerY - trackH * 0.5f
            val outerR = trackH * 0.5f
            val innerR = dpF(2.5f)
            val thumbW = dpF(4.2f)
            val thumbH = if (isDragging) dpF(32f) else dpF(28f)
            val gap = dpF(6f)

            val minX = dpF(6f)
            val maxX = max(minX + 1f, w - dpF(6f))
            val frac = if (maxProgress > 0) progress.toFloat() / maxProgress.toFloat() else 0f
            val thumbX = minX + (maxX - minX) * frac

            val gapStart = safeClamp(thumbX - thumbW * 0.5f - gap, minX, maxX)
            val gapEnd = safeClamp(thumbX + thumbW * 0.5f + gap, minX, maxX)

            drawSegment(canvas, minX, gapStart, trackTop, trackH, outerR, innerR, uiAccent)
            drawSegment(canvas, gapEnd, maxX, trackTop, trackH, innerR, outerR, uiSurfaceHigh)

            val stopX = maxX - outerR
            if (stopX > gapEnd + dpF(4f)) {
                paint.color = uiAccent
                canvas.drawCircle(stopX, centerY, dpF(2.2f), paint)
            }

            paint.color = uiAccent
            rect.set(
                thumbX - thumbW * 0.5f,
                centerY - thumbH * 0.5f,
                thumbX + thumbW * 0.5f,
                centerY + thumbH * 0.5f
            )
            canvas.drawRoundRect(rect, thumbW * 0.5f, thumbW * 0.5f, paint)
        }
    }

    internal inner class ColorPreviewCanvasView(
        context: Context,
        var tokens: IntArray,
        val isSwatchWithCenter: Boolean = false,
        val seedCenterColor: Int = 0,
        var isSwatchSelected: Boolean = false
    ) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val rect = RectF()
        private val tickPath = Path()
        private var selProgress: Float = if (isSwatchSelected) 1f else 0f
        private var selAnim: ValueAnimator? = null
        private var tokenAnim: ValueAnimator? = null
        private var drawColBg: Int = tokens.getOrElse(13) { uiPreviewSquare }
        private var drawCol0: Int = tokens.getOrElse(0) { uiAccent }
        private var drawCol4: Int = tokens.getOrElse(4) { uiSecondary }
        private var drawCol6: Int = tokens.getOrElse(6) { uiTertiary }

        fun updateStateAnimated(newTokens: IntArray, selected: Boolean = isSwatchSelected, animate: Boolean = true) {
            val prevTokens = tokens
            tokens = newTokens
            val targetBg = newTokens.getOrElse(13) { uiPreviewSquare }
            val target0 = newTokens.getOrElse(0) { uiAccent }
            val target4 = newTokens.getOrElse(4) { uiSecondary }
            val target6 = newTokens.getOrElse(6) { uiTertiary }

            if (!animate || !isLaidOut) {
                isSwatchSelected = selected
                selProgress = if (selected) 1f else 0f
                drawColBg = targetBg
                drawCol0 = target0
                drawCol4 = target4
                drawCol6 = target6
                invalidate()
                return
            }

            if (selected != isSwatchSelected) {
                isSwatchSelected = selected
                selAnim?.cancel()
                val startS = selProgress
                val endS = if (selected) 1f else 0f
                selAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 250L
                    interpolator = if (selected) OvershootInterpolator(1.9f) else PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                    addUpdateListener { va ->
                        val t = va.animatedValue as Float
                        selProgress = startS + (endS - startS) * t
                        invalidate()
                    }
                    start()
                }
            }

            if (!prevTokens.contentEquals(newTokens)) {
                tokenAnim?.cancel()
                val sBg = drawColBg
                val s0 = drawCol0
                val s4 = drawCol4
                val s6 = drawCol6
                tokenAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 280L
                    interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                    addUpdateListener { va ->
                        val p = safeClamp(va.animatedValue as Float, 0f, 1f)
                        drawColBg = blendColor(sBg, targetBg, p)
                        drawCol0 = blendColor(s0, target0, p)
                        drawCol4 = blendColor(s4, target4, p)
                        drawCol6 = blendColor(s6, target6, p)
                        invalidate()
                    }
                    start()
                }
            } else {
                invalidate()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val sp = safeClamp(selProgress, 0f, 1.15f)
            val spClamped = safeClamp(selProgress, 0f, 1f)
            val r = dpF(12f + 3.5f * spClamped)
            rect.set(0f, 0f, w, h)
            paint.color = drawColBg
            canvas.drawRoundRect(rect, r, r, paint)

            val pad = if (isSwatchWithCenter) dpF(6f - 0.8f * spClamped) else dpF(9f)
            rect.set(pad, pad, w - pad, h - pad)

            paint.color = drawCol0
            canvas.drawArc(rect, 180f, 180f, true, paint)

            paint.color = drawCol4
            canvas.drawArc(rect, 90f, 90f, true, paint)

            paint.color = drawCol6
            canvas.drawArc(rect, 0f, 90f, true, paint)

            if (isSwatchWithCenter) {
                val cx = w * 0.5f
                val cy = h * 0.5f
                val cr = dpF(9.5f + 1.4f * sp)
                paint.color = seedCenterColor
                canvas.drawCircle(cx, cy, cr, paint)

                if (spClamped > 0.02f) {
                    val tickScale = 0.45f + 0.55f * sp
                    val trRadius = cr * tickScale
                    tickPaint.strokeWidth = dpF(2.2f)
                    tickPaint.color = withAlpha(0xFFFFFFFF.toInt(), (255f * spClamped).roundToInt().coerceIn(0, 255))
                    tickPath.reset()
                    tickPath.moveTo(cx - trRadius * 0.45f, cy)
                    tickPath.lineTo(cx - trRadius * 0.12f, cy + trRadius * 0.34f)
                    tickPath.lineTo(cx + trRadius * 0.48f, cy - trRadius * 0.32f)
                    canvas.drawPath(tickPath, tickPaint)
                }
            }
        }
    }

    private fun animateSectionExpandCollapse(sectionView: View, expand: Boolean, durationMs: Long = 280L) {
        (sectionView.tag as? ValueAnimator)?.cancel()
        sectionView.animate().cancel()
        if (expand) {
            val wasVisible = (sectionView.visibility == View.VISIBLE && sectionView.height > dp(4))
            val startH = if (wasVisible) sectionView.height else 0
            val startAlpha = if (wasVisible) sectionView.alpha.coerceIn(0f, 1f) else 0f
            sectionView.visibility = View.VISIBLE
            val parentView = sectionView.parent as? View
            val availW = if (parentView != null && parentView.width > 0) {
                parentView.width - parentView.paddingLeft - parentView.paddingRight
            } else {
                resources.displayMetrics.widthPixels - dp(36)
            }
            sectionView.measure(
                View.MeasureSpec.makeMeasureSpec(availW.coerceAtLeast(dp(120)), View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val targetH = sectionView.measuredHeight.coerceAtLeast(dp(44))
            sectionView.pivotY = 0f
            if (!wasVisible) {
                sectionView.alpha = 0f
                sectionView.scaleY = 0.88f
                sectionView.translationY = -dpF(10f)
                val initLp = sectionView.layoutParams ?: LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    1
                )
                initLp.height = 1
                sectionView.layoutParams = initLp
            }
            sectionView.tag = animEngine.drive(sectionView, durationMs, 0, onStep = { t ->
                val p = safeClamp(t, 0f, 1f)
                sectionView.layoutParams?.let { lp ->
                    lp.height = (startH + (targetH - startH) * p).roundToInt().coerceAtLeast(1)
                    sectionView.layoutParams = lp
                }
                sectionView.alpha = safeClamp(startAlpha + (1f - startAlpha) * ((p - 0.06f) / 0.94f).coerceIn(0f, 1f), 0f, 1f)
                sectionView.scaleY = 0.88f + 0.12f * p
                sectionView.translationY = -dpF(10f) * (1f - p)
            }, onEnd = {
                sectionView.layoutParams?.let { lp ->
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    sectionView.layoutParams = lp
                }
                sectionView.alpha = 1f
                sectionView.scaleY = 1f
                sectionView.translationY = 0f
                sectionView.tag = null
            })
        } else {
            if (sectionView.visibility != View.VISIBLE) return
            val startH = sectionView.height.takeIf { it > 0 } ?: dp(110)
            val startAlpha = sectionView.alpha.coerceIn(0.08f, 1f)
            sectionView.pivotY = 0f
            sectionView.tag = animEngine.drive(sectionView, (durationMs * 0.88f).toLong().coerceAtLeast(180L), 0, onStep = { t ->
                val inv = 1f - safeClamp(t, 0f, 1f)
                sectionView.layoutParams?.let { lp ->
                    lp.height = (startH * inv).roundToInt()
                    sectionView.layoutParams = lp
                }
                sectionView.alpha = startAlpha * (inv * inv)
                sectionView.scaleY = 0.88f + 0.12f * inv
                sectionView.translationY = -dpF(8f) * (1f - inv)
            }, onEnd = {
                sectionView.visibility = View.GONE
                sectionView.layoutParams?.let { lp ->
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    sectionView.layoutParams = lp
                }
                sectionView.alpha = 1f
                sectionView.scaleY = 1f
                sectionView.translationY = 0f
                sectionView.tag = null
            })
        }
    }

    private fun makeExpressiveChip(
        title: String,
        selected: Boolean,
        accentColor: Int = uiAccent,
        containerColor: Int = uiAccentContainer,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = title
            setSingleLine(true)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setPadding(dp(14), dp(7), dp(14), dp(7))
            setTextColor(if (selected) accentColor else COLOR_TEXT)
            // Zero border outline (borderless tonal capsule)
            background = tonalBg(
                if (selected) containerColor else uiSurfaceLow,
                dp(12)
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, dp(2), dp(6), dp(2))
            }
            attachSmoothPressAnimation(this, 0.94f)
            setOnClickListener {
                triggerHaptic(0.8f)
                onClick()
            }
        }
    }

    private fun makeHorizontalChipRow(): Pair<HorizontalScrollView, LinearLayout> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(1), dp(3), dp(1), dp(3))
        }
        val hsv = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipChildren = false
            clipToPadding = false
            addView(row)
        }
        return hsv to row
    }

    private val mediumTypeface: Typeface by lazy {
        try {
            Typeface.create("sans-serif-medium", Typeface.NORMAL)
        } catch (_: Throwable) {
            Typeface.DEFAULT_BOLD
        }
    }

    private fun makeSectionLabel(textStr: String): TextView {
        return TextView(this).apply {
            text = textStr
            setTextColor(uiAccent)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(dp(16), dp(14), dp(16), dp(6))
        }
    }

    private fun makeSeekBarCard(
        icon: M3Icon,
        labelPrefix: String,
        initialProgress: Int,
        maxProgress: Int,
        index: Int = 0,
        total: Int = 1,
        formatValue: (Int) -> String,
        onChanged: (Int) -> Unit
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(10))
            background = segmentedCardBg(index, total, uiSurfaceLow, 0, 22f, 5f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = if (index < total - 1) dp(2) else dp(8)
            }

            val topRow = LinearLayout(this@TermuxActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val iconBox = FrameLayout(this@TermuxActivity).apply {
                background = tonalBg(uiAccentContainer, dp(12))
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                    marginEnd = dp(14)
                }
                addView(MaterialIconView(this@TermuxActivity, icon, uiAccent, 20f, 2.0f))
            }
            topRow.addView(iconBox)

            val titleTv = TextView(this@TermuxActivity).apply {
                text = labelPrefix
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val valTv = TextView(this@TermuxActivity).apply {
                text = formatValue(initialProgress)
                setTextColor(uiAccent)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                background = tonalBg(uiAccentContainer, dp(99))
                setPadding(dp(12), dp(4), dp(12), dp(4))
            }
            topRow.addView(titleTv)
            topRow.addView(valTv)
            addView(topRow)

            val m3Slider = M3ExpressiveSliderView(
                this@TermuxActivity,
                initialProgress = initialProgress,
                maxProgress = maxProgress,
                onProgressChanged = { p, fromUser ->
                    valTv.text = formatValue(p)
                    if (fromUser) onChanged(p)
                }
            ).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(42)
                ).apply {
                    topMargin = dp(4)
                }
            }
            addView(m3Slider)
        }
    }

    private fun makeBakaSuSwitchCard(
        icon: M3Icon,
        title: String,
        subtitle: String,
        checked: Boolean,
        index: Int = 0,
        total: Int = 1,
        isMasterSwitch: Boolean = false,
        checkedSubtitle: String? = null,
        uncheckedSubtitle: String? = null,
        onToggle: (Boolean) -> Unit
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(15), dp(18), dp(15))
            val cardBgDrawable = if (isMasterSwitch) {
                tonalBg(
                    if (checked) uiAccentContainer else uiSurfaceLow,
                    dp(28)
                )
            } else {
                segmentedCardBg(index, total, uiSurfaceLow, 0, 22f, 5f)
            }
            background = cardBgDrawable
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = if (isMasterSwitch) dp(12) else if (index < total - 1) dp(2) else dp(8)
            }

            val iconBoxBg = tonalBg(
                if (isMasterSwitch && checked) uiAccent else uiAccentContainer,
                dp(12)
            )
            val iconView = MaterialIconView(
                this@TermuxActivity,
                icon,
                if (isMasterSwitch && checked) uiOnAccent else uiAccent,
                20.5f,
                2.05f
            )
            val iconBox = FrameLayout(this@TermuxActivity).apply {
                background = iconBoxBg
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginEnd = dp(14)
                }
                addView(iconView)
            }
            addView(iconBox)

            val col = LinearLayout(this@TermuxActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(12)
                }
            }
            val titleTv = TextView(this@TermuxActivity).apply {
                text = title
                setTextColor(if (isMasterSwitch && checked) uiOnAccentContainer else COLOR_TEXT_BRIGHT)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            }
            val subTv = TextView(this@TermuxActivity).apply {
                text = subtitle
                setTextColor(if (isMasterSwitch && checked) withAlpha(uiOnAccentContainer, 215) else COLOR_TEXT_DIM)
                typeface = mediumTypeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.8f)
                setPadding(0, dp(2), 0, 0)
            }
            col.addView(titleTv)
            col.addView(subTv)
            addView(col)

            var curColorProg = if (checked) 1f else 0f
            var activeCardAnim: ValueAnimator? = null

            fun animateMasterCardColors(toChecked: Boolean) {
                if (checkedSubtitle != null && uncheckedSubtitle != null) {
                    subTv.text = if (toChecked) checkedSubtitle else uncheckedSubtitle
                }
                activeCardAnim?.cancel()
                val startP = curColorProg
                val targetP = if (toChecked) 1f else 0f
                val rotSign = if (toChecked) 1f else -1f
                val startCardCol = if (toChecked) uiSurfaceLow else uiAccentContainer
                val startIconBoxCol = if (toChecked) uiAccentContainer else uiAccent
                val startIconTint = if (toChecked) uiAccent else uiOnAccent
                val startTitleCol = if (toChecked) COLOR_TEXT_BRIGHT else uiOnAccentContainer
                val startSubCol = if (toChecked) COLOR_TEXT_DIM else withAlpha(uiOnAccentContainer, 215)

                activeCardAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 380L
                    interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                    addUpdateListener { va ->
                        val t = safeClamp(va.animatedValue as Float, 0f, 1f)
                        val p = startP + (targetP - startP) * t
                        curColorProg = p
                        // Smooth, gentle single-wave glide on the icon (never fast/jerky!)
                        val wave = kotlin.math.sin(t * Math.PI.toFloat())
                        iconBox.scaleX = 1f + 0.08f * wave
                        iconBox.scaleY = 1f + 0.08f * wave
                        iconView.rotation = rotSign * 14f * wave
                        if (isMasterSwitch) {
                            val endCardCol = if (toChecked) uiAccentContainer else uiSurfaceLow
                            val endIconBoxCol = if (toChecked) uiAccent else uiAccentContainer
                            val endIconTint = if (toChecked) uiOnAccent else uiAccent
                            val endTitleCol = if (toChecked) uiOnAccentContainer else COLOR_TEXT_BRIGHT
                            val endSubCol = if (toChecked) withAlpha(uiOnAccentContainer, 215) else COLOR_TEXT_DIM
                            cardBgDrawable.setColor(blendColor(startCardCol, endCardCol, t))
                            iconBoxBg.setColor(blendColor(startIconBoxCol, endIconBoxCol, t))
                            iconView.tintColor = blendColor(startIconTint, endIconTint, t)
                            iconView.invalidate()
                            titleTv.setTextColor(blendColor(startTitleCol, endTitleCol, t))
                            subTv.setTextColor(blendColor(startSubCol, endSubCol, t))
                        }
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            iconBox.scaleX = 1f
                            iconBox.scaleY = 1f
                            iconView.rotation = 0f
                        }
                    })
                    start()
                }
            }

            val sw = M3ExpressiveSwitchView(this@TermuxActivity, checked) { newVal ->
                animateMasterCardColors(newVal)
                onToggle(newVal)
            }.apply {
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(32))
            }
            addView(sw)

            attachSmoothPressAnimation(this, 0.98f)
            setOnClickListener {
                triggerHaptic(0.85f)
                val next = !sw.isCheckedState
                sw.setCheckedAnimated(next, invokeCallback = true)
            }
        }
    }

    private fun makeBakaSuChooseCard(
        icon: M3Icon,
        title: String,
        subtitle: String?,
        items: List<String>,
        descriptions: List<String?> = emptyList(),
        selectedIndex: Int,
        index: Int = 0,
        total: Int = 1,
        onSelected: (Int) -> Unit
    ): LinearLayout {
        var curSelIdx = selectedIndex
        val currentValText = items.getOrNull(curSelIdx) ?: ""
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(15), dp(18), dp(15))
            background = segmentedCardBg(index, total, uiSurfaceLow, 0, 22f, 5f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = if (index < total - 1) dp(2) else dp(8)
            }

            addView(
                FrameLayout(this@TermuxActivity).apply {
                    background = tonalBg(uiAccentContainer, dp(12))
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                        marginEnd = dp(14)
                    }
                    addView(MaterialIconView(this@TermuxActivity, icon, uiAccent, 20.5f, 2.05f))
                }
            )

            val col = LinearLayout(this@TermuxActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(10)
                }
            }
            col.addView(TextView(this@TermuxActivity).apply {
                text = title
                setTextColor(COLOR_TEXT_BRIGHT)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            })
            if (!subtitle.isNullOrBlank()) {
                col.addView(TextView(this@TermuxActivity).apply {
                    text = subtitle
                    setTextColor(COLOR_TEXT_DIM)
                    typeface = mediumTypeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setPadding(0, dp(2), 0, 0)
                })
            }
            val valLabelTv = TextView(this@TermuxActivity).apply {
                text = currentValText
                setTextColor(uiAccent)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(0, dp(4), 0, 0)
                visibility = if (currentValText.isNotBlank()) View.VISIBLE else View.GONE
            }
            col.addView(valLabelTv)
            addView(col)

            addView(
                MaterialIconView(this@TermuxActivity, M3Icon.CHEVRON_RIGHT, COLOR_TEXT_DIM, 20f, 2.0f).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
                }
            )

            attachSmoothPressAnimation(this, 0.98f)
            setOnClickListener {
                triggerHaptic(0.85f)
                showBakaSuChooseDialog(
                    title = title,
                    items = items,
                    descriptions = descriptions,
                    selectedIndex = curSelIdx,
                    onSelected = { chosen ->
                        curSelIdx = chosen
                        valLabelTv.text = items.getOrNull(chosen) ?: ""
                        onSelected(chosen)
                    }
                )
            }
        }
    }

    // Full-Screen AOSP Material 3 Settings Page with Predictive Back Gesture
    // (Two-layer Stage: Home Menu underneath + Sub-page on top for live preview!)
    private fun showCategorizedSettingsDialog() {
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
            if (Build.VERSION.SDK_INT >= 29) {
                isStatusBarContrastEnforced = false
                isNavigationBarContrastEnforced = false
            }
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

        val pageRoot = FrameLayout(this).apply {
            setBackgroundColor(uiSurface)
        }
        applySafeWindowInsets(pageRoot, extraLeftDp = 0, extraTopDp = 8, extraRightDp = 0, extraBottomDp = 8)

        val mainCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        pageRoot.addView(mainCol)

        // Minimalist Top AppToolbar (No "Material 3 Expressive" subtitle!)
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
            addView(MaterialIconView(this@TermuxActivity, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
            attachSmoothPressAnimation(this, 0.90f)
        }
        val titleTv = TextView(this).apply {
            text = tr("Настройки", "Settings")
            setTextColor(COLOR_TEXT_BRIGHT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        toolbar.addView(backBtn)
        toolbar.addView(titleTv)
        mainCol.addView(toolbar)

        // Two-layer stage for Android 17 Predictive Back Gesture preview!
        val stageFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val homeScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val homeContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(40))
        }
        homeScroll.addView(homeContainer)

        val detailScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            setBackgroundColor(uiSurface)
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val detailContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(40))
        }
        detailScroll.addView(detailContainer)

        stageFrame.addView(homeScroll)
        stageFrame.addView(detailScroll)
        mainCol.addView(stageFrame)

        var inSubPage = false
        lateinit var rebuildHomeMenu: () -> Unit

        fun openSubPageWithTransition(subPageTitle: String, populate: () -> Unit) {
            inSubPage = true
            titleTv.text = subPageTitle
            detailContainer.removeAllViews()
            populate()
            detailScroll.scrollTo(0, 0)
            detailScroll.visibility = View.VISIBLE
            ensureCenteredPivot(detailScroll)
            ensureCenteredPivot(homeScroll)
            applyRoundedCornersProgress(detailScroll, 0f)
            detailScroll.translationX = 0f
            detailScroll.translationY = 0f
            detailScroll.alpha = 0f
            detailScroll.scaleX = 0.92f
            detailScroll.scaleY = 0.92f
            detailScroll.animate()
                .translationX(0f)
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(230L)
                .setInterpolator(aosp17SpatialInterpolator)
                .start()

            homeScroll.animate()
                .translationX(0f)
                .scaleX(0.94f)
                .scaleY(0.94f)
                .alpha(0.50f)
                .setDuration(230L)
                .setInterpolator(aosp17SpatialInterpolator)
                .start()
        }

        fun navigateBackToHomeMenu() {
            if (!inSubPage) {
                ensureCenteredPivot(pageRoot)
                pageRoot.animate()
                    .scaleX(0.88f)
                    .scaleY(0.88f)
                    .alpha(0f)
                    .setDuration(190L)
                    .setInterpolator(predictiveCommitInterpolator)
                    .withEndAction {
                        dlg.dismiss()
                    }
                    .start()
                return
            }
            inSubPage = false
            titleTv.text = tr("Настройки", "Settings")
            rebuildHomeMenu()
            ensureCenteredPivot(homeScroll)
            ensureCenteredPivot(detailScroll)
            homeScroll.visibility = View.VISIBLE
            homeScroll.animate()
                .translationX(0f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(210L)
                .setInterpolator(predictiveCommitInterpolator)
                .start()
            // Scale down & fade out in place (never fly off to the right!)
            detailScroll.animate()
                .scaleX(0.88f)
                .scaleY(0.88f)
                .alpha(0f)
                .setDuration(200L)
                .setInterpolator(predictiveCommitInterpolator)
                .withEndAction {
                    if (!inSubPage) {
                        detailScroll.visibility = View.GONE
                        detailScroll.translationX = 0f
                        detailScroll.translationY = 0f
                        detailScroll.scaleX = 1f
                        detailScroll.scaleY = 1f
                        detailScroll.alpha = 1f
                        applyRoundedCornersProgress(detailScroll, 0f)
                    }
                }
                .start()
        }

        backBtn.setOnClickListener {
            triggerHaptic(0.8f)
            navigateBackToHomeMenu()
        }

        // Official Android 14–17 Material 3 Predictive Back Callback:
        // Shrinks the active page toward 90% with rounded 28dp corners and previews the previous page underneath!
        val predictiveBackCallback = object : OnBackAnimationCallback {
            override fun onBackStarted(backEvent: BackEvent) {
                homeScroll.animate().cancel()
                detailScroll.animate().cancel()
                pageRoot.animate().cancel()
            }

            override fun onBackProgressed(backEvent: BackEvent) {
                if (inSubPage) {
                    applyPredictiveBackPreview(detailScroll, homeScroll, backEvent)
                } else {
                    applyPredictiveBackPreview(pageRoot, null, backEvent)
                }
            }

            override fun onBackCancelled() {
                if (inSubPage) {
                    cancelPredictiveBackPreview(detailScroll, homeScroll)
                } else {
                    cancelPredictiveBackPreview(pageRoot, null)
                }
            }

            override fun onBackInvoked() {
                triggerHaptic(0.75f)
                navigateBackToHomeMenu()
            }
        }

        dlg.onBackInvokedDispatcher.registerOnBackInvokedCallback(
            OnBackInvokedDispatcher.PRIORITY_DEFAULT,
            predictiveBackCallback
        )
        dlg.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                if (inSubPage) {
                    triggerHaptic(0.75f)
                    navigateBackToHomeMenu()
                    true
                } else {
                    false
                }
            } else {
                false
            }
        }

        fun applyNewColorThemeEverywhere(animateSurface: Boolean = true) {
            val prevSurface = uiSurface
            val prevContainer = uiSurfaceContainer
            refreshColorSpec2026FromCpp()
            val nextSurface = uiSurface
            val nextContainer = uiSurfaceContainer
            val backBtnBg = tonalBg(prevContainer, dp(20))
            backBtn.background = backBtnBg
            if (animateSurface && prevSurface != nextSurface) {
                ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 250L
                    interpolator = aosp17SpatialInterpolator
                    addUpdateListener { va ->
                        val p = va.animatedValue as Float
                        val sCol = blendColor(prevSurface, nextSurface, p)
                        pageRoot.setBackgroundColor(sCol)
                        detailScroll.setBackgroundColor(sCol)
                        backBtnBg.setColor(blendColor(prevContainer, nextContainer, p))
                    }
                    start()
                }
            } else {
                pageRoot.setBackgroundColor(nextSurface)
                detailScroll.setBackgroundColor(nextSurface)
                backBtnBg.setColor(nextContainer)
            }
            headerActionsUpdateTheme?.invoke()
            rebuildTabs()
            rebuildExtraKeysBar()
            terminalSurface.postInvalidateOnAnimation()
        }

        // Sub-page 1: Цвета и палитра (System Dynamic Monet by default + ColorBlendr 4 styles + Monochrome)
        fun showColorsAndStylesPage() {
            fun populateColorsPage() {
                detailContainer.removeAllViews()
                detailContainer.addView(makeSectionLabel(tr("Источник цвета", "Color source")))

                val styleCardBgs = ArrayList<GradientDrawable>(MONET_STYLES_2026.size)
                val styleCardTitles = ArrayList<TextView>(MONET_STYLES_2026.size)
                val styleCardSubs = ArrayList<TextView>(MONET_STYLES_2026.size)
                val styleCardCanvases = ArrayList<ColorPreviewCanvasView>(MONET_STYLES_2026.size)
                val styleCardCurFill = IntArray(MONET_STYLES_2026.size)
                val styleCardCurTitleCol = IntArray(MONET_STYLES_2026.size)
                val styleCardCurSubCol = IntArray(MONET_STYLES_2026.size)
                val swatchCanvases = ArrayList<Pair<Int, ColorPreviewCanvasView>>(COLORBLENDR_SEEDS.size)
                val swatchCardBg = segmentedCardBg(0, 1, uiSurfaceLow, 0, 24f, 5f)
                val seedSectionWrap = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    visibility = if (useSystemDynamicColor) View.GONE else View.VISIBLE
                }

                fun animateStyleCardsInPlace() {
                    val effSeed = if (useSystemDynamicColor) getSystemDynamicSeedColor() else colorSeedArgb
                    val startFills = styleCardCurFill.clone()
                    val startTitles = styleCardCurTitleCol.clone()
                    val startSubs = styleCardCurSubCol.clone()
                    val targetFills = IntArray(MONET_STYLES_2026.size)
                    val targetTitles = IntArray(MONET_STYLES_2026.size)
                    val targetSubs = IntArray(MONET_STYLES_2026.size)

                    for ((idx, styleOpt) in MONET_STYLES_2026.withIndex()) {
                        val sel = (monetStyleIndex == styleOpt.index)
                        val toks = nativeGenerateColorSpec2026Palette(effSeed, styleOpt.index)
                        styleCardCanvases.getOrNull(idx)?.updateStateAnimated(toks, animate = true)
                        targetFills[idx] = if (sel) toks[2] else uiSurfaceLow
                        targetTitles[idx] = if (sel) toks[3] else COLOR_TEXT_BRIGHT
                        targetSubs[idx] = if (sel) withAlpha(toks[3], 205) else COLOR_TEXT_DIM
                    }

                    animEngine.drive("styleCards", 320L, 0, onStep = { p ->
                        for (idx in MONET_STYLES_2026.indices) {
                            val fCol = blendColor(startFills[idx], targetFills[idx], p)
                            val tCol = blendColor(startTitles[idx], targetTitles[idx], p)
                            val sCol = blendColor(startSubs[idx], targetSubs[idx], p)
                            styleCardCurFill[idx] = fCol
                            styleCardCurTitleCol[idx] = tCol
                            styleCardCurSubCol[idx] = sCol
                            styleCardBgs.getOrNull(idx)?.setColor(fCol)
                            styleCardTitles.getOrNull(idx)?.setTextColor(tCol)
                            styleCardSubs.getOrNull(idx)?.setTextColor(sCol)
                        }
                    })
                }

                detailContainer.addView(
                    makeBakaSuSwitchCard(
                        icon = M3Icon.PALETTE,
                        title = tr("Системные цвета (По умолчанию)", "System dynamic colors (Default)"),
                        subtitle = tr("Использовать системную палитру обоев Android", "Use Android system wallpaper Monet colors"),
                        checked = useSystemDynamicColor,
                        isMasterSwitch = true
                    ) { enabled ->
                        val prevLow = uiSurfaceLow
                        useSystemDynamicColor = enabled
                        prefs.edit().putBoolean(KEY_USE_SYSTEM_COLOR, enabled).apply()
                        applyNewColorThemeEverywhere(animateSurface = true)
                        val nextLow = uiSurfaceLow
                        swatchCardBg.setColor(nextLow)
                        for ((sArgb, cv) in swatchCanvases) {
                            cv.updateStateAnimated(
                                nativeGenerateColorSpec2026Palette(sArgb, monetStyleIndex),
                                selected = (sArgb == colorSeedArgb),
                                animate = true
                            )
                        }
                        // Smoothly expand or collapse the "Базовый оттенок" section height & alpha
                        // so "Стиль палитры" below glides up/down smoothly with zero jump!
                        animateSectionExpandCollapse(seedSectionWrap, expand = !enabled, durationMs = 290L)
                        animEngine.drive(swatchCardBg, 320L, 0, onStep = { p ->
                            swatchCardBg.setColor(blendColor(prevLow, nextLow, p))
                        })
                        animateStyleCardsInPlace()
                    }
                )

                seedSectionWrap.addView(makeSectionLabel(tr("Базовый оттенок", "Seed color")))
                val swatchCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(18), dp(16), dp(18), dp(16))
                    background = swatchCardBg
                }
                val (swatchScroll, swatchRow) = makeHorizontalChipRow()

                for (seedOpt in COLORBLENDR_SEEDS) {
                    val previewTokens = nativeGenerateColorSpec2026Palette(seedOpt.seedArgb, monetStyleIndex)
                    val isSel = (colorSeedArgb == seedOpt.seedArgb)
                    val swatchCanvas = ColorPreviewCanvasView(
                        this,
                        tokens = previewTokens,
                        isSwatchWithCenter = true,
                        seedCenterColor = seedOpt.seedArgb,
                        isSwatchSelected = isSel
                    ).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(50), dp(50))
                    }
                    swatchCanvases.add(seedOpt.seedArgb to swatchCanvas)

                    val swatchWrap = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        setPadding(dp(6), dp(4), dp(6), dp(4))
                        attachSmoothPressAnimation(this, 0.90f)
                        setOnClickListener {
                            triggerHaptic(0.85f)
                            val prevLow = uiSurfaceLow
                            colorSeedArgb = seedOpt.seedArgb
                            prefs.edit().putInt(KEY_COLOR_SEED_V2, colorSeedArgb).apply()
                            applyNewColorThemeEverywhere(animateSurface = true)
                            val nextLow = uiSurfaceLow
                            animEngine.drive(swatchCardBg, 260L, 0, onStep = { p ->
                                swatchCardBg.setColor(blendColor(prevLow, nextLow, p))
                            })
                            for ((sArgb, cv) in swatchCanvases) {
                                cv.updateStateAnimated(
                                    nativeGenerateColorSpec2026Palette(sArgb, monetStyleIndex),
                                    selected = (sArgb == colorSeedArgb),
                                    animate = true
                                )
                            }
                            animateStyleCardsInPlace()
                        }
                    }
                    swatchWrap.addView(swatchCanvas)
                    swatchRow.addView(swatchWrap)
                }
                swatchCard.addView(swatchScroll)
                seedSectionWrap.addView(swatchCard)
                detailContainer.addView(seedSectionWrap)

                detailContainer.addView(makeSectionLabel(tr("Стиль палитры", "Palette style")))
                val effectiveSeed = if (useSystemDynamicColor) getSystemDynamicSeedColor() else colorSeedArgb
                val enDescriptions = arrayOf(
                    "Balanced palette with soft tonal transitions",
                    "Calm minimalist scheme with a subtle tint",
                    "Energetic palette with high-chroma accents",
                    "Bold hue-shifted triad with deep contrast"
                )
                for ((idx, styleOpt) in MONET_STYLES_2026.withIndex()) {
                    val isSel = (monetStyleIndex == styleOpt.index)
                    val styleTokens = nativeGenerateColorSpec2026Palette(effectiveSeed, styleOpt.index)
                    val fillCol = if (isSel) styleTokens[2] else uiSurfaceLow
                    val titleCol = if (isSel) styleTokens[3] else COLOR_TEXT_BRIGHT
                    val subCol = if (isSel) withAlpha(styleTokens[3], 205) else COLOR_TEXT_DIM

                    styleCardCurFill[idx] = fillCol
                    styleCardCurTitleCol[idx] = titleCol
                    styleCardCurSubCol[idx] = subCol

                    val cardBg = segmentedCardBg(
                        idx,
                        MONET_STYLES_2026.size,
                        fillCol,
                        0,
                        24f,
                        5f
                    )
                    styleCardBgs.add(cardBg)

                    val styleCard = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(18), dp(15), dp(18), dp(15))
                        background = cardBg
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            bottomMargin = if (idx < MONET_STYLES_2026.lastIndex) dp(2) else dp(8)
                        }
                        attachSmoothPressAnimation(this, 0.98f)
                        setOnClickListener {
                            if (monetStyleIndex != styleOpt.index) {
                                triggerHaptic(0.85f)
                                monetStyleIndex = styleOpt.index
                                prefs.edit().putInt(KEY_MONET_STYLE_V2, monetStyleIndex).apply()
                                applyNewColorThemeEverywhere(animateSurface = true)
                                animateStyleCardsInPlace()
                            }
                        }
                    }

                    val previewCv = ColorPreviewCanvasView(this, tokens = styleTokens).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                            marginEnd = dp(16)
                        }
                    }
                    styleCardCanvases.add(previewCv)
                    styleCard.addView(previewCv)

                    val textCol = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val tTv = TextView(this).apply {
                        text = styleOpt.title
                        setTextColor(titleCol)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                    }
                    val sTv = TextView(this).apply {
                        text = tr(styleOpt.description, enDescriptions[idx])
                        setTextColor(subCol)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setPadding(0, dp(3), 0, 0)
                    }
                    styleCardTitles.add(tTv)
                    styleCardSubs.add(sTv)
                    textCol.addView(tTv)
                    textCol.addView(sTv)
                    styleCard.addView(textCol)
                    detailContainer.addView(styleCard)
                }
            }

            openSubPageWithTransition(tr("Цвета и палитра", "Colors & palette")) {
                populateColorsPage()
            }
        }

        // Sub-page 2: Шрифт, язык и терминал (System Font + Expanded Terminal Settings + Full EN/RU)
        fun showFontAndDisplayPage() {
            fun populateFontPage() {
                detailContainer.removeAllViews()

                val discoveredRaw = nativeDiscoverCustomFonts()
                val discoveredFonts = ArrayList<Pair<String, String>>()
                for (line in discoveredRaw.lineSequence()) {
                    if (line.isBlank()) continue
                    val p = line.split("\t")
                    if (p.size >= 2) discoveredFonts.add(p[0] to p[1])
                }

                val fontTitles = mutableListOf(
                    tr("Системный шрифт устройства", "System UI font"),
                    tr("Системный моноширинный", "System Monospace"),
                    "JetBrains Mono Regular",
                    "JetBrains Mono Light",
                    "JetBrains Mono Medium",
                    "JetBrains Mono SemiBold",
                    "JetBrains Mono Bold"
                )
                val fontDescs = mutableListOf<String?>(
                    tr("Шрифт вашей системы Android по умолчанию", "Default Android system-wide font"),
                    tr("Встроенный системный моноширинный шрифт", "Built-in Android system monospace font"),
                    tr("Классическое начертание (400)", "Standard developer weight (400)"),
                    tr("Тонкое начертание (300)", "Light weight (300)"),
                    tr("Средняя насыщенность (500)", "Medium weight (500)"),
                    tr("Полужирное начертание (600)", "SemiBold weight (600)"),
                    tr("Жирное начертание (700)", "Bold weight (700)")
                )
                for ((fName, fPath) in discoveredFonts) {
                    fontTitles.add(tr("Файл: $fName", "File: $fName"))
                    fontDescs.add(fPath)
                }

                val curPreset = prefs.getInt(KEY_FONT_PRESET, 2)
                val curCustomPath = prefs.getString(KEY_CUSTOM_FONT_PATH, "") ?: ""
                val selectedIdx = if (curPreset == 7 && curCustomPath.isNotEmpty()) {
                    val found = discoveredFonts.indexOfFirst { it.second == curCustomPath }
                    if (found >= 0) 7 + found else 2
                } else {
                    curPreset.coerceIn(0, 6)
                }

                detailContainer.addView(makeSectionLabel(tr("Шрифт и язык", "Font & language")))

                detailContainer.addView(
                    makeBakaSuChooseCard(
                        icon = M3Icon.FONT,
                        title = tr("Шрифт терминала", "Terminal font"),
                        subtitle = tr("Системный шрифт Android, JetBrains Mono или свой .ttf/.otf", "System font, JetBrains Mono, or custom .ttf/.otf"),
                        items = fontTitles,
                        descriptions = fontDescs,
                        selectedIndex = selectedIdx,
                        index = 0,
                        total = 3
                    ) { chosen ->
                        if (chosen <= 6) {
                            prefs.edit()
                                .putInt(KEY_FONT_PRESET, chosen)
                                .putString(KEY_CUSTOM_FONT_PATH, "")
                                .apply()
                        } else {
                            val pair = discoveredFonts[chosen - 7]
                            prefs.edit()
                                .putInt(KEY_FONT_PRESET, 7)
                                .putString(KEY_CUSTOM_FONT_PATH, pair.second)
                                .apply()
                        }
                        terminalSurface.reloadTerminalFont()
                        populateFontPage()
                    }
                )

                val ligsOn = prefs.getBoolean(KEY_FONT_LIGATURES, false)
                detailContainer.addView(
                    makeBakaSuSwitchCard(
                        icon = M3Icon.TERMINAL,
                        title = tr("Лигатуры шрифта", "Font ligatures"),
                        subtitle = tr("Объединять операторы !=, ->, =>, :: в единые символы", "Combine operators !=, ->, =>, :: into single glyphs"),
                        checked = ligsOn,
                        index = 1,
                        total = 3
                    ) { enabled ->
                        prefs.edit().putBoolean(KEY_FONT_LIGATURES, enabled).apply()
                        terminalSurface.reloadTerminalFont()
                    }
                )

                detailContainer.addView(
                    makeBakaSuChooseCard(
                        icon = M3Icon.HUB_GRID,
                        title = tr("Язык интерфейса", "App language"),
                        subtitle = tr("Язык всех меню, диалогов и уведомлений", "Language of all menus, dialogs, and notifications"),
                        items = MTermuxI18n.languagePickerLabels(activeLangCode()),
                        selectedIndex = appLangPref.coerceIn(0, MTermuxI18n.SUPPORTED_LANGUAGES.lastIndex),
                        index = 2,
                        total = 3
                    ) { chosen ->
                        appLangPref = chosen.coerceIn(0, MTermuxI18n.SUPPORTED_LANGUAGES.lastIndex)
                        prefs.edit().putInt(KEY_APP_LANG, appLangPref).apply()
                        titleTv.text = tr("Шрифт и терминал", "Font & terminal")
                        rebuildTabs()
                        startForegroundKeepAlive()
                        populateFontPage()
                    }
                )

                detailContainer.addView(makeSectionLabel(tr("Масштаб и интервалы", "Scale & spacing")))

                val curScalePct = (terminalSurface.fontScale * 100f).roundToInt().coerceIn(50, 220)
                detailContainer.addView(
                    makeSeekBarCard(
                        icon = M3Icon.SLIDERS,
                        labelPrefix = tr("Масштаб шрифта", "Font scale"),
                        initialProgress = (curScalePct - 50) / 5,
                        maxProgress = 34,
                        index = 0,
                        total = 2,
                        formatValue = { "${50 + it * 5}%" },
                        onChanged = { p ->
                            val newScale = (50 + p * 5) / 100f
                            terminalSurface.setCustomFontScale(newScale)
                            prefs.edit().putFloat(KEY_FONT_SCALE, newScale).apply()
                        }
                    )
                )

                val curLineSpacing = prefs.getInt(KEY_LINE_SPACING_PCT, 100).coerceIn(85, 135)
                detailContainer.addView(
                    makeSeekBarCard(
                        icon = M3Icon.CURSOR,
                        labelPrefix = tr("Межстрочный интервал", "Line height"),
                        initialProgress = curLineSpacing - 85,
                        maxProgress = 50,
                        index = 1,
                        total = 2,
                        formatValue = { "${85 + it}%" },
                        onChanged = { p ->
                            val pct = (85 + p).coerceIn(85, 135)
                            prefs.edit().putInt(KEY_LINE_SPACING_PCT, pct).apply()
                            terminalSurface.lineSpacingPct = pct
                            terminalSurface.reloadTerminalFont()
                        }
                    )
                )

                detailContainer.addView(makeSectionLabel(tr("Поведение терминала", "Terminal behavior")))

                val sbSteps = listOf(1000, 2000, 3000, 4000, 5000, 8000, 10000, 15000, 20000, 30000, 50000, 100000, 200000, 500000, 0)
                val curSb = prefs.getInt(KEY_SCROLLBACK_LINES, 4000)
                val initSbIdx = if (curSb <= 0 || curSb >= 1000000) sbSteps.lastIndex else sbSteps.indexOf(curSb).let { if (it >= 0) it else 3 }
                detailContainer.addView(
                    makeSeekBarCard(
                        icon = M3Icon.STORAGE,
                        labelPrefix = tr("Буфер истории", "Scrollback buffer"),
                        initialProgress = initSbIdx,
                        maxProgress = sbSteps.lastIndex,
                        index = 0,
                        total = 3,
                        formatValue = { p ->
                            if (p >= sbSteps.lastIndex || sbSteps[p] == 0) {
                                tr("Без ограничений", "Unlimited")
                            } else {
                                "${sbSteps[p]} " + tr("строк", "lines")
                            }
                        }
                    ) { p ->
                        val lines = if (p >= sbSteps.lastIndex) 0 else sbSteps[p]
                        prefs.edit().putInt(KEY_SCROLLBACK_LINES, lines).apply()
                        nativeSetMaxScrollback(lines)
                    }
                )

                detailContainer.addView(
                    makeBakaSuSwitchCard(
                        icon = M3Icon.COPY,
                        title = tr("Автокопирование при выделении", "Copy on select"),
                        subtitle = tr("Автоматически копировать выделенный текст в буфер обмена", "Automatically copy selected text to clipboard"),
                        checked = copyOnSelect,
                        index = 1,
                        total = 3
                    ) { enabled ->
                        copyOnSelect = enabled
                        prefs.edit().putBoolean(KEY_COPY_ON_SELECT, enabled).apply()
                    }
                )

                detailContainer.addView(
                    makeBakaSuSwitchCard(
                        icon = M3Icon.EYE,
                        title = tr("Не выключать экран", "Keep screen on"),
                        subtitle = tr("Удерживать подсветку экрана во время работы терминала", "Prevent screen from sleeping while terminal is active"),
                        checked = keepScreenOnPref,
                        index = 2,
                        total = 3
                    ) { enabled ->
                        keepScreenOnPref = enabled
                        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled).apply()
                        if (enabled) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                )
            }

            openSubPageWithTransition(tr("Шрифт и терминал", "Font & terminal")) {
                populateFontPage()
            }
        }

        // Sub-page 3: Курсор и анимации (VS Code)
        fun showCursorCategory() {
            fun populateCursorPage() {
                detailContainer.removeAllViews()
                detailContainer.addView(makeSectionLabel(tr("Поведение каретки", "Caret behavior")))

                val shapeNames = listOf(
                    tr("Блок (Скруглённый)", "Block (Rounded)"),
                    tr("Нижняя линия (Underline)", "Underline"),
                    tr("Вертикальный луч (Bar)", "Vertical Bar"),
                    tr("Полый контур (Outline)", "Outline Block")
                )
                body@ detailContainer.addView(
                    makeBakaSuChooseCard(
                        icon = M3Icon.CURSOR,
                        title = tr("Форма курсора", "Cursor shape"),
                        subtitle = tr("Геометрия отображения каретки в терминале", "Caret geometry in terminal"),
                        items = shapeNames,
                        selectedIndex = terminalSurface.cursorShapePref.coerceIn(0, 3),
                        index = 0,
                        total = 3
                    ) { chosen ->
                        terminalSurface.cursorShapePref = chosen
                        prefs.edit().putInt(KEY_CURSOR_SHAPE, chosen).apply()
                        nativeSetDefaultCursorShape(min(2, chosen))
                        terminalSurface.resetScrollAndBlink()
                        populateCursorPage()
                    }
                )

                val blinkNames = listOf(
                    "Smooth (VS Code)",
                    "Phase (VS Code)",
                    "Expand (VS Code)",
                    "Blink",
                    "Solid"
                )
                detailContainer.addView(
                    makeBakaSuChooseCard(
                        icon = M3Icon.SLIDERS,
                        title = tr("Анимация мигания", "Cursor blinking style"),
                        subtitle = tr("Кривая затухания и пульсации каретки", "Caret fade and pulse curve"),
                        items = blinkNames,
                        selectedIndex = terminalSurface.cursorBlinkStyle.coerceIn(0, 4),
                        index = 1,
                        total = 3
                    ) { chosen ->
                        terminalSurface.cursorBlinkStyle = chosen
                        prefs.edit().putInt(KEY_CURSOR_BLINK_STYLE, chosen).apply()
                        terminalSurface.resetScrollAndBlink()
                        populateCursorPage()
                    }
                )

                detailContainer.addView(
                    makeBakaSuSwitchCard(
                        icon = M3Icon.PING,
                        title = tr("Плавное скольжение (Smooth Caret)", "Smooth caret animation"),
                        subtitle = tr("Пружинная интерполяция движения каретки как в VS Code", "Spring interpolation between characters like VS Code"),
                        checked = terminalSurface.cursorSmoothMove,
                        index = 2,
                        total = 3
                    ) { next ->
                        terminalSurface.cursorSmoothMove = next
                        prefs.edit().putBoolean(KEY_CURSOR_SMOOTH_MOVE, next).apply()
                    }
                )

                detailContainer.addView(makeSectionLabel(tr("Параметры анимации", "Animation parameters")))

                detailContainer.addView(
                    makeSeekBarCard(
                        icon = M3Icon.EYE,
                        labelPrefix = tr("Непрозрачность курсора", "Cursor opacity"),
                        initialProgress = terminalSurface.cursorAlphaPct - 15,
                        maxProgress = 85,
                        index = 0,
                        total = 4,
                        formatValue = { "${it + 15}%" },
                        onChanged = { p ->
                            val pct = (p + 15).coerceIn(15, 100)
                            terminalSurface.cursorAlphaPct = pct
                            prefs.edit().putInt(KEY_CURSOR_ALPHA_PCT, pct).apply()
                            terminalSurface.postInvalidateOnAnimation()
                        }
                    )
                )

                detailContainer.addView(
                    makeSeekBarCard(
                        icon = M3Icon.CURSOR,
                        labelPrefix = tr("Радиус скругления углов", "Corner radius"),
                        initialProgress = terminalSurface.cursorRadiusTenths,
                        maxProgress = 60,
                        index = 1,
                        total = 4,
                        formatValue = { "${it / 10}.${it % 10} dp" },
                        onChanged = { p ->
                            terminalSurface.cursorRadiusTenths = p
                            prefs.edit().putInt(KEY_CURSOR_RADIUS_TENTHS, p).apply()
                            terminalSurface.postInvalidateOnAnimation()
                        }
                    )
                )

                detailContainer.addView(
                    makeSeekBarCard(
                        icon = M3Icon.SLIDERS,
                        labelPrefix = tr("Скорость затухания", "Fade duration"),
                        initialProgress = (terminalSurface.cursorFadeMs - 200) / 10,
                        maxProgress = 100,
                        index = 2,
                        total = 4,
                        formatValue = { "${200 + it * 10} ms" },
                        onChanged = { p ->
                            val ms = 200 + p * 10
                            terminalSurface.cursorFadeMs = ms
                            prefs.edit().putInt(KEY_CURSOR_FADE_MS, ms).apply()
                            terminalSurface.resetScrollAndBlink()
                        }
                    )
                )

                detailContainer.addView(
                    makeSeekBarCard(
                        icon = M3Icon.PING,
                        labelPrefix = tr("Длительность скольжения", "Glide duration"),
                        initialProgress = (terminalSurface.cursorGlideMs - 30) / 5,
                        maxProgress = 38,
                        index = 3,
                        total = 4,
                        formatValue = { "${30 + it * 5} ms" },
                        onChanged = { p ->
                            val ms = 30 + p * 5
                            terminalSurface.cursorGlideMs = ms
                            prefs.edit().putInt(KEY_CURSOR_GLIDE_MS, ms).apply()
                        }
                    )
                )
            }

            openSubPageWithTransition(tr("Курсор и анимации", "Cursor & animations")) {
                populateCursorPage()
            }
        }

        // Sub-page 4: Клавиатура и бинды
        fun showKeyboardCategory() {
            val currentSpec = prefs.getString(KEY_EXTRA_KEYS_SPEC, DEFAULT_EXTRA_KEYS_SPEC)
                ?: DEFAULT_EXTRA_KEYS_SPEC
            val lines = currentSpec.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            val row1Tokens = ArrayList<String>()
            val row2Tokens = ArrayList<String>()
            if (lines.isNotEmpty()) {
                val d1 = if (lines[0].contains("|")) "|" else ","
                row1Tokens.addAll(lines[0].split(d1).map { it.trim() }.filter { it.isNotEmpty() })
            }
            if (lines.size > 1) {
                val d2 = if (lines[1].contains("|")) "|" else ","
                row2Tokens.addAll(lines[1].split(d2).map { it.trim() }.filter { it.isNotEmpty() })
            }
            var activeEditRow = 0

            fun persistRows() {
                val builtSpec = buildString {
                    if (row1Tokens.isNotEmpty()) append(row1Tokens.joinToString("|"))
                    if (row2Tokens.isNotEmpty()) {
                        if (isNotEmpty()) append("\n")
                        append(row2Tokens.joinToString("|"))
                    }
                }
                prefs.edit().putString(KEY_EXTRA_KEYS_SPEC, builtSpec).apply()
                rebuildExtraKeysBar()
                terminalSurface.post { terminalSurface.syncSize() }
            }

            fun populateKeyboardPage() {
                detailContainer.removeAllViews()
                val targetList = if (activeEditRow == 0) row1Tokens else row2Tokens

                fun loadPreset(specStr: String) {
                    row1Tokens.clear()
                    row2Tokens.clear()
                    val ls = specStr.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                    if (ls.isNotEmpty()) row1Tokens.addAll(ls[0].split("|"))
                    if (ls.size > 1) row2Tokens.addAll(ls[1].split("|"))
                    persistRows()
                    populateKeyboardPage()
                }

                val curPresetIdx = when {
                    row1Tokens.isEmpty() && row2Tokens.isEmpty() -> 3
                    row2Tokens.isNotEmpty() -> 1
                    row1Tokens.joinToString("|") == VIM_TMUX_EXTRA_KEYS_SPEC -> 2
                    else -> 0
                }

                detailContainer.addView(makeSectionLabel(tr("Раскладка панели", "Extra keys layout")))
                detailContainer.addView(
                    makeBakaSuChooseCard(
                        icon = M3Icon.KEYBOARD,
                        title = tr("Готовый профиль раскладки", "Layout preset"),
                        subtitle = tr("Выберите шаблон нижней панели клавиш", "Choose extra keys bar template"),
                        items = listOf(
                            tr("1 ряд (Компактная)", "1 row (Compact)"),
                            tr("2 ряда (Расширенная)", "2 rows (Extended)"),
                            "Vim / Tmux",
                            tr("Скрыть нижнюю панель", "Hide extra keys bar")
                        ),
                        selectedIndex = curPresetIdx,
                        index = 0,
                        total = 3
                    ) { chosen ->
                        when (chosen) {
                            0 -> loadPreset(DEFAULT_EXTRA_KEYS_SPEC)
                            1 -> loadPreset(EXTENDED_EXTRA_KEYS_SPEC)
                            2 -> loadPreset(VIM_TMUX_EXTRA_KEYS_SPEC)
                            else -> loadPreset("")
                        }
                    }
                )

                detailContainer.addView(
                    makeBakaSuChooseCard(
                        icon = M3Icon.SLIDERS,
                        title = tr("Редактируемый ряд", "Edited row"),
                        subtitle = tr("Выберите ряд для настройки кнопок", "Select row to customize"),
                        items = listOf(
                            tr("Ряд 1 (${row1Tokens.size} / $MAX_EXTRA_KEYS_PER_ROW)", "Row 1 (${row1Tokens.size} / $MAX_EXTRA_KEYS_PER_ROW)"),
                            tr("Ряд 2 (${row2Tokens.size} / $MAX_EXTRA_KEYS_PER_ROW)", "Row 2 (${row2Tokens.size} / $MAX_EXTRA_KEYS_PER_ROW)")
                        ),
                        selectedIndex = activeEditRow,
                        index = 1,
                        total = 3
                    ) { chosen ->
                        activeEditRow = chosen
                        populateKeyboardPage()
                    }
                )

                detailContainer.addView(
                    makeBakaSuSwitchCard(
                        icon = M3Icon.EYE,
                        title = tr("Автоскрытие при прокрутке", "Auto-hide on scroll"),
                        subtitle = tr("Плавно скрывать панель клавиш при прокрутке истории вверх", "Smoothly hide extra keys bar when scrolling up into history"),
                        checked = autoHideExtraKeysOnScroll,
                        index = 2,
                        total = 3
                    ) { enabled ->
                        autoHideExtraKeysOnScroll = enabled
                        prefs.edit().putBoolean(KEY_AUTO_HIDE_EXTRA_KEYS, enabled).apply()
                        if (!enabled) setExtraKeysScrollHidden(false)
                    }
                )

                detailContainer.addView(makeSectionLabel(tr("Кнопки ряда ${activeEditRow + 1} (${targetList.size}/$MAX_EXTRA_KEYS_PER_ROW)", "Row ${activeEditRow + 1} buttons (${targetList.size}/$MAX_EXTRA_KEYS_PER_ROW)")))
                val activeKeysCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(16), dp(14), dp(16), dp(16))
                    background = segmentedCardBg(0, 2, uiSurfaceLow, 0, 24f, 5f)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(2)
                    }
                }

                if (targetList.isEmpty()) {
                    activeKeysCard.addView(TextView(this).apply {
                        text = tr("Ряд пуст — выберите клавиши из каталога ниже", "Row is empty — tap keys from the catalog below")
                        gravity = Gravity.CENTER
                        setTextColor(COLOR_TEXT_DIM)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        background = tonalBg(uiSurfaceContainer, dp(14))
                        setPadding(dp(12), dp(16), dp(12), dp(16))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            bottomMargin = dp(10)
                        }
                    })
                } else {
                    activeKeysCard.addView(TextView(this).apply {
                        text = tr(
                            "Удерживайте клавишу для перетаскивания • Нажмите ✕ для удаления",
                            "Hold & drag any key to reorder • Tap ✕ to remove"
                        )
                        setTextColor(COLOR_TEXT_DIM)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        setPadding(dp(2), 0, dp(2), dp(10))
                    })

                    val colsPerRow = 4
                    val rowCountGrid = (targetList.size + colsPerRow - 1) / colsPerRow
                    val cellH = dp(40)
                    val gapPx = dp(6)
                    val gridTotalH = rowCountGrid * cellH + max(0, rowCountGrid - 1) * gapPx

                    val dragGrid = FrameLayout(this).apply {
                        clipChildren = false
                        clipToPadding = false
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            gridTotalH
                        ).apply {
                            bottomMargin = dp(12)
                        }
                    }

                    val slotViews = ArrayList<FrameLayout>(targetList.size)
                    val slotBgs = ArrayList<GradientDrawable>(targetList.size)
                    var cellW = 0

                    fun slotLeftFor(slotIdx: Int): Float {
                        val c = slotIdx % colsPerRow
                        return (c * (cellW + gapPx)).toFloat()
                    }

                    fun slotTopFor(slotIdx: Int): Float {
                        val r = slotIdx / colsPerRow
                        return (r * (cellH + gapPx)).toFloat()
                    }

                    for (initIdx in targetList.indices) {
                        val tokenStr = targetList[initIdx]
                        val (disp, _) = parseKeyToken(tokenStr)
                        val slotBg = tonalBg(uiSurfaceHigh, dp(13))
                        slotBgs.add(slotBg)

                        val slotView = FrameLayout(this).apply {
                            background = slotBg
                            setPadding(dp(8), 0, dp(6), 0)
                        }

                        val lblTv = TextView(this).apply {
                            text = disp
                            gravity = Gravity.CENTER
                            setSingleLine(true)
                            setTextColor(COLOR_TEXT_BRIGHT)
                            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                Gravity.CENTER
                            ).apply {
                                marginEnd = dp(18)
                            }
                        }
                        slotView.addView(lblTv)

                        val delBadge = FrameLayout(this).apply {
                            background = tonalBg(uiSurfaceContainer, dp(10))
                            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.END or Gravity.CENTER_VERTICAL)
                            addView(MaterialIconView(this@TermuxActivity, M3Icon.CLOSE, COLOR_TEXT_DIM, 11.5f, 2.0f))
                            setOnClickListener {
                                val curIdx = slotViews.indexOf(slotView)
                                if (curIdx in targetList.indices) {
                                    triggerHaptic(0.8f)
                                    targetList.removeAt(curIdx)
                                    persistRows()
                                    populateKeyboardPage()
                                }
                            }
                        }
                        slotView.addView(delBadge)

                        var isDragging = false
                        var downRawX = 0f
                        var downRawY = 0f
                        var startViewX = 0f
                        var startViewY = 0f

                        val startDragRunnable = Runnable {
                            val myIdx = slotViews.indexOf(slotView)
                            if (myIdx >= 0) {
                                isDragging = true
                                triggerHaptic(1.3f)
                                detailScroll.requestDisallowInterceptTouchEvent(true)
                                slotView.bringToFront()
                                slotBg.setColor(uiAccentContainer)
                                lblTv.setTextColor(uiOnAccentContainer)
                                slotView.animate()
                                    .scaleX(1.07f)
                                    .scaleY(1.07f)
                                    .translationZ(dpF(10f))
                                    .setDuration(120L)
                                    .start()
                            }
                        }

                        slotView.setOnTouchListener { v, ev ->
                            when (ev.actionMasked) {
                                MotionEvent.ACTION_DOWN -> {
                                    downRawX = ev.rawX
                                    downRawY = ev.rawY
                                    startViewX = v.x
                                    startViewY = v.y
                                    isDragging = false
                                    v.postDelayed(startDragRunnable, 165L)
                                    true
                                }
                                MotionEvent.ACTION_MOVE -> {
                                    val dx = ev.rawX - downRawX
                                    val dy = ev.rawY - downRawY
                                    if (!isDragging) {
                                        if (hypot(dx, dy) > dpF(10f)) {
                                            v.removeCallbacks(startDragRunnable)
                                        }
                                    } else {
                                        val maxX = (dragGrid.width - v.width).toFloat().coerceAtLeast(0f)
                                        val maxY = (dragGrid.height - v.height).toFloat().coerceAtLeast(0f)
                                        val newX = (startViewX + dx).coerceIn(0f, maxX)
                                        val newY = (startViewY + dy).coerceIn(0f, maxY)
                                        v.x = newX
                                        v.y = newY

                                        val centerX = newX + v.width * 0.5f
                                        val centerY = newY + v.height * 0.5f
                                        val hCol = ((centerX / max(1, cellW + gapPx)).toInt()).coerceIn(0, colsPerRow - 1)
                                        val hRow = ((centerY / max(1, cellH + gapPx)).toInt()).coerceIn(0, max(0, rowCountGrid - 1))
                                        val hoverIdx = (hRow * colsPerRow + hCol).coerceIn(0, targetList.lastIndex)
                                        val curIdx = slotViews.indexOf(slotView)
                                        if (curIdx >= 0 && hoverIdx != curIdx) {
                                            val movedTok = targetList.removeAt(curIdx)
                                            targetList.add(hoverIdx, movedTok)
                                            val movedView = slotViews.removeAt(curIdx)
                                            slotViews.add(hoverIdx, movedView)
                                            val movedBg = slotBgs.removeAt(curIdx)
                                            slotBgs.add(hoverIdx, movedBg)
                                            triggerHaptic(0.65f)
                                            persistRows()
                                            for (s in slotViews.indices) {
                                                val sv = slotViews[s]
                                                if (sv !== slotView) {
                                                    sv.animate()
                                                        .x(slotLeftFor(s))
                                                        .y(slotTopFor(s))
                                                        .setDuration(155L)
                                                        .setInterpolator(aosp17SpatialInterpolator)
                                                        .start()
                                                }
                                            }
                                        }
                                    }
                                    true
                                }
                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                    v.removeCallbacks(startDragRunnable)
                                    if (isDragging) {
                                        isDragging = false
                                        detailScroll.requestDisallowInterceptTouchEvent(false)
                                        val finalIdx = slotViews.indexOf(slotView).coerceAtLeast(0)
                                        slotBg.setColor(uiSurfaceHigh)
                                        lblTv.setTextColor(COLOR_TEXT_BRIGHT)
                                        slotView.animate()
                                            .x(slotLeftFor(finalIdx))
                                            .y(slotTopFor(finalIdx))
                                            .scaleX(1f)
                                            .scaleY(1f)
                                            .translationZ(0f)
                                            .setDuration(175L)
                                            .setInterpolator(aosp17SpatialInterpolator)
                                            .start()
                                        persistRows()
                                    }
                                    true
                                }
                                else -> false
                            }
                        }

                        slotViews.add(slotView)
                        dragGrid.addView(slotView, FrameLayout.LayoutParams(dp(72), cellH))
                    }

                    dragGrid.addOnLayoutChangeListener { _, l, _, r, _, _, _, _, _ ->
                        val totalW = (r - l).takeIf { it > 0 } ?: return@addOnLayoutChangeListener
                        cellW = ((totalW - gapPx * (colsPerRow - 1)) / colsPerRow).coerceAtLeast(dp(48))
                        for (s in slotViews.indices) {
                            val sv = slotViews[s]
                            val lp = sv.layoutParams as FrameLayout.LayoutParams
                            if (lp.width != cellW) {
                                lp.width = cellW
                                sv.layoutParams = lp
                            }
                            if (sv.scaleX == 1f) {
                                sv.x = slotLeftFor(s)
                                sv.y = slotTopFor(s)
                            }
                        }
                    }
                    activeKeysCard.addView(dragGrid)
                }

                // Balanced 3-button Material 3 Expressive connected action bar: [+ Своя клавиша | Очистить | Сброс]
                val actBarOuter = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = tonalBg(uiSurfaceContainer, dp(18))
                    setPadding(dp(3), dp(3), dp(3), dp(3))
                }

                fun makeConnectedRowActionBtn(
                    label: String,
                    leftR: Float,
                    rightR: Float,
                    isPrimary: Boolean,
                    weightVal: Float,
                    marginEndDp: Int,
                    onClick: () -> Unit
                ): TextView {
                    return TextView(this).apply {
                        text = label
                        gravity = Gravity.CENTER
                        setSingleLine(true)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f)
                        setTextColor(if (isPrimary) uiOnAccentContainer else COLOR_TEXT_BRIGHT)
                        background = makeConnectedSegmentDrawable(
                            if (isPrimary) uiAccentContainer else uiSurfaceHigh,
                            dpF(leftR),
                            dpF(rightR)
                        )
                        layoutParams = LinearLayout.LayoutParams(0, dp(36), weightVal).apply {
                            if (marginEndDp > 0) marginEnd = dp(marginEndDp)
                        }
                        attachSmoothPressAnimation(this, 0.95f)
                        setOnClickListener {
                            triggerHaptic(0.85f)
                            onClick()
                        }
                    }
                }

                actBarOuter.addView(
                    makeConnectedRowActionBtn(
                        label = tr("+ Своя клавиша", "+ Custom key"),
                        leftR = 15f,
                        rightR = 5f,
                        isPrimary = true,
                        weightVal = 1.35f,
                        marginEndDp = 2
                    ) {
                        val (bindDlg, bindSheet) = createExpressiveDialog(420)
                        bindSheet.addView(TextView(this).apply {
                            text = tr("Конструктор клавиши / макроса", "Custom Key & Macro Builder")
                            setTextColor(COLOR_TEXT_BRIGHT)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                            typeface = Typeface.DEFAULT_BOLD
                            setPadding(0, 0, 0, dp(4))
                        })
                        bindSheet.addView(TextView(this).apply {
                            text = tr("Создайте кнопку для мгновенного ввода команды, текста или сочетания клавиш", "Create a button to send a shell command, text snippet, or key combo")
                            setTextColor(COLOR_TEXT_DIM)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            setPadding(0, 0, 0, dp(10))
                        })

                        var macroMode = 0 // 0 = CMD (with Enter), 1 = TXT (without Enter), 2 = Key / Combo
                        val modeRow = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            setPadding(0, 0, 0, dp(10))
                        }
                        val lblEdit = EditText(this).apply {
                            hint = tr("Надпись на кнопке (напр. top, git, C-c)", "Button label (e.g. top, git, C-c)")
                            setHintTextColor(COLOR_TEXT_DIM)
                            setTextColor(COLOR_TEXT_BRIGHT)
                            typeface = Typeface.MONOSPACE
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                            background = tonalBg(uiSurfaceLow, dp(14))
                            setPadding(dp(14), dp(10), dp(14), dp(10))
                            setSingleLine(true)
                        }
                        val actEdit = EditText(this).apply {
                            hint = tr("Команда с авто-Enter (напр. htop)", "Shell command with Enter (e.g. htop)")
                            setHintTextColor(COLOR_TEXT_DIM)
                            setTextColor(COLOR_TEXT_BRIGHT)
                            typeface = Typeface.MONOSPACE
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                            background = tonalBg(uiSurfaceLow, dp(14))
                            setPadding(dp(14), dp(10), dp(14), dp(10))
                            setSingleLine(true)
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply {
                                topMargin = dp(8)
                            }
                        }

                        fun rebuildModePills() {
                            modeRow.removeAllViews()
                            val modes = listOf(
                                tr("Команда ↵", "Command ↵"),
                                tr("Текст", "Text"),
                                tr("Клавиша", "Key combo")
                            )
                            for ((mIdx, mTitle) in modes.withIndex()) {
                                val sel = (macroMode == mIdx)
                                modeRow.addView(
                                    TextView(this).apply {
                                        text = mTitle
                                        gravity = Gravity.CENTER
                                        setSingleLine(true)
                                        typeface = Typeface.DEFAULT_BOLD
                                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                                        setTextColor(if (sel) uiOnAccentContainer else COLOR_TEXT_BRIGHT)
                                        background = tonalBg(if (sel) uiAccentContainer else uiSurfaceHigh, dp(12))
                                        layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f).apply {
                                            if (mIdx < 2) marginEnd = dp(6)
                                        }
                                        attachSmoothPressAnimation(this, 0.95f)
                                        setOnClickListener {
                                            triggerHaptic(0.8f)
                                            macroMode = mIdx
                                            actEdit.hint = when (macroMode) {
                                                0 -> tr("Команда с авто-Enter (напр. htop)", "Shell command with Enter (e.g. htop)")
                                                1 -> tr("Текст без Enter (напр. ssh root@)", "Text snippet without Enter (e.g. ssh root@)")
                                                else -> tr("Код клавиши (напр. CTRL+C, ALT+B, F5)", "Key spec (e.g. CTRL+C, ALT+B, F5)")
                                            }
                                            rebuildModePills()
                                        }
                                    }
                                )
                            }
                        }
                        rebuildModePills()
                        bindSheet.addView(modeRow)
                        bindSheet.addView(lblEdit)
                        bindSheet.addView(actEdit)

                        bindSheet.addView(TextView(this).apply {
                            text = tr("Готовые шаблоны (нажмите для подстановки):", "Quick templates (tap to fill):")
                            setTextColor(COLOR_TEXT_DIM)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                            setPadding(0, dp(10), 0, dp(6))
                        })
                        val tplGrid = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                        }
                        val templates = listOf(
                            Triple("htop", "htop", 0),
                            Triple("cls", "clear", 0),
                            Triple("su", "su", 0),
                            Triple("git st", "git status", 0),
                            Triple("ssh", "ssh ", 1),
                            Triple("grep", " | grep ", 1),
                            Triple("C-x", "CTRL+X", 2),
                            Triple("A-.", "ALT+.", 2)
                        )
                        for (tChunk in templates.chunked(4)) {
                            val tRow = LinearLayout(this).apply {
                                orientation = LinearLayout.HORIZONTAL
                                layoutParams = LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                ).apply {
                                    bottomMargin = dp(6)
                                }
                            }
                            for ((idxT, itemT) in tChunk.withIndex()) {
                                val (tLbl, tAct, tMode) = itemT
                                tRow.addView(
                                    TextView(this).apply {
                                        text = tLbl
                                        gravity = Gravity.CENTER
                                        setSingleLine(true)
                                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f)
                                        setTextColor(COLOR_TEXT_BRIGHT)
                                        background = tonalBg(uiSurfaceHigh, dp(10))
                                        layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f).apply {
                                            if (idxT < 3) marginEnd = dp(6)
                                        }
                                        attachSmoothPressAnimation(this, 0.94f)
                                        setOnClickListener {
                                            triggerHaptic(0.75f)
                                            macroMode = tMode
                                            rebuildModePills()
                                            lblEdit.setText(tLbl)
                                            actEdit.setText(tAct)
                                        }
                                    }
                                )
                            }
                            tplGrid.addView(tRow)
                        }
                        bindSheet.addView(tplGrid)

                        val btnBar = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.END
                            setPadding(0, dp(12), 0, 0)
                        }
                        btnBar.addView(makeExpressiveChip(tr("Отмена", "Cancel"), false) { bindDlg.dismiss() })
                        btnBar.addView(makeExpressiveChip(tr("Добавить", "Add"), true) {
                            if (targetList.size >= MAX_EXTRA_KEYS_PER_ROW) {
                                Toast.makeText(
                                    this@TermuxActivity,
                                    tr("Максимум $MAX_EXTRA_KEYS_PER_ROW клавиш в одном ряду", "Maximum $MAX_EXTRA_KEYS_PER_ROW keys per row"),
                                    Toast.LENGTH_SHORT
                                ).show()
                                bindDlg.dismiss()
                                return@makeExpressiveChip
                            }
                            val l = lblEdit.text.toString().trim().replace("|", "")
                            val aRaw = actEdit.text.toString().trim().replace("|", "")
                            if (l.isNotEmpty() || aRaw.isNotEmpty()) {
                                val disp = l.ifEmpty { aRaw.take(6) }
                                val body = aRaw.ifEmpty { l }
                                val finalAct = when (macroMode) {
                                    0 -> if (body.startsWith("CMD:")) body else "CMD:$body"
                                    1 -> if (body.startsWith("TXT:")) body else "TXT:$body"
                                    else -> body
                                }
                                val tok = if (disp != finalAct) "$disp::$finalAct" else finalAct
                                targetList.add(tok)
                                persistRows()
                                populateKeyboardPage()
                            }
                            bindDlg.dismiss()
                        })
                        bindSheet.addView(btnBar)
                        bindDlg.show()
                    }
                )
                actBarOuter.addView(
                    makeConnectedRowActionBtn(
                        label = tr("Очистить", "Clear"),
                        leftR = 5f,
                        rightR = 5f,
                        isPrimary = false,
                        weightVal = 0.9f,
                        marginEndDp = 2
                    ) {
                        targetList.clear()
                        persistRows()
                        populateKeyboardPage()
                    }
                )
                actBarOuter.addView(
                    makeConnectedRowActionBtn(
                        label = tr("Сброс", "Reset"),
                        leftR = 5f,
                        rightR = 15f,
                        isPrimary = false,
                        weightVal = 0.9f,
                        marginEndDp = 0
                    ) {
                        loadPreset(DEFAULT_EXTRA_KEYS_SPEC)
                        Toast.makeText(
                            this@TermuxActivity,
                            tr("Клавиши сброшены по умолчанию", "Extra keys reset to default"),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
                activeKeysCard.addView(actBarOuter)
                detailContainer.addView(activeKeysCard)

                val catalogCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(16), dp(14), dp(16), dp(16))
                    background = segmentedCardBg(1, 2, uiSurfaceLow, 0, 24f, 5f)
                }
                catalogCard.addView(TextView(this).apply {
                    text = tr("Каталог специальных клавиш", "Special keys catalog")
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                    setPadding(dp(2), 0, dp(2), dp(2))
                })
                catalogCard.addView(TextView(this).apply {
                    text = tr("Нажмите на любую клавишу, чтобы добавить её в выбранный ряд", "Tap any key to add it to the currently edited row")
                    setTextColor(COLOR_TEXT_DIM)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setPadding(dp(2), 0, dp(2), dp(8))
                })

                // Every category has an exact multiple of 4 keys (8 or 12) so every row of 4 is 100% symmetrical!
                val categorizedKeys = listOf(
                    tr("Модификаторы и ввод", "Modifiers & input") to listOf(
                        "ESC", "TAB", "CTRL", "ALT",
                        "ENTER", "BKSP", "DEL", "PASTE::PASTE"
                    ),
                    tr("Навигация и курсор", "Navigation & cursor") to listOf(
                        "▲", "▼", "◀", "▶",
                        "HOME", "END", "PGUP", "PGDN"
                    ),
                    tr("Символы терминала", "Terminal symbols") to listOf(
                        "-", "/", "|", "\\",
                        "_", "~", ":", ";",
                        "\"", "'", "$", "&"
                    ),
                    tr("Сигналы и функции", "Signals & F-keys") to listOf(
                        "C-c::CTRL+C", "C-z::CTRL+Z", "C-d::CTRL+D", "C-l::CTRL+L",
                        "C-a::CTRL+A", "C-e::CTRL+E", "C-r::CTRL+R", "C-w::CTRL+W",
                        "F1", "F2", "F5", "F10"
                    )
                )

                for ((catName, keyItems) in categorizedKeys) {
                    catalogCard.addView(TextView(this).apply {
                        text = catName
                        setTextColor(uiAccent)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f)
                        setPadding(dp(2), dp(8), dp(2), dp(6))
                    })
                    for (kChunk in keyItems.chunked(4)) {
                        val gridRow = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply {
                                bottomMargin = dp(6)
                            }
                        }
                        for ((colIdx, k) in kChunk.withIndex()) {
                            val (d, _) = parseKeyToken(k)
                            val alreadyInRow = targetList.contains(k)
                            gridRow.addView(
                                TextView(this).apply {
                                    text = if (alreadyInRow) "✓ $d" else "+ $d"
                                    gravity = Gravity.CENTER
                                    setSingleLine(true)
                                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f)
                                    setTextColor(if (alreadyInRow) uiOnAccentContainer else COLOR_TEXT_BRIGHT)
                                    background = tonalBg(
                                        if (alreadyInRow) uiAccentContainer else uiSurfaceHigh,
                                        dp(12)
                                    )
                                    layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply {
                                        if (colIdx < 3) marginEnd = dp(6)
                                    }
                                    attachSmoothPressAnimation(this, 0.94f)
                                    setOnClickListener {
                                        triggerHaptic(0.8f)
                                        if (targetList.size >= MAX_EXTRA_KEYS_PER_ROW) {
                                            Toast.makeText(
                                                this@TermuxActivity,
                                                tr("Максимум $MAX_EXTRA_KEYS_PER_ROW клавиш в одном ряду", "Maximum $MAX_EXTRA_KEYS_PER_ROW keys per row"),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else {
                                            targetList.add(k)
                                            persistRows()
                                            populateKeyboardPage()
                                        }
                                    }
                                }
                            )
                        }
                        catalogCard.addView(gridRow)
                    }
                }
                detailContainer.addView(catalogCard)

                detailContainer.addView(makeSectionLabel(tr("Повтор при зажатии", "Key repeat on hold")))

                detailContainer.addView(
                    makeSeekBarCard(
                        icon = M3Icon.KEYBOARD,
                        labelPrefix = tr("Задержка перед автоповтором", "Key repeat delay"),
                        initialProgress = keyRepeatDelayMs - 150,
                        maxProgress = 650,
                        index = 0,
                        total = 2,
                        formatValue = { p -> "${150 + p} ms" }
                    ) { p ->
                        keyRepeatDelayMs = 150 + p
                        prefs.edit().putInt(KEY_KEY_REPEAT_DELAY_MS, keyRepeatDelayMs).apply()
                    }
                )

                detailContainer.addView(
                    makeSeekBarCard(
                        icon = M3Icon.KEYBOARD,
                        labelPrefix = tr("Интервал автоповтора (скорость)", "Key repeat interval"),
                        initialProgress = keyRepeatIntervalMs - 30,
                        maxProgress = 220,
                        index = 1,
                        total = 2,
                        formatValue = { p -> "${30 + p} ms" }
                    ) { p ->
                        keyRepeatIntervalMs = 30 + p
                        prefs.edit().putInt(KEY_KEY_REPEAT_INTERVAL_MS, keyRepeatIntervalMs).apply()
                    }
                )
            }

            openSubPageWithTransition(tr("Клавиатура и бинды", "Keyboard & bindings")) {
                populateKeyboardPage()
            }
        }

        // Sub-page 5: Тактильный отклик (Вибрация)
        fun showHapticsCategory() {
            fun populateHapticsPage() {
                detailContainer.removeAllViews()

                detailContainer.addView(
                    makeBakaSuSwitchCard(
                        icon = M3Icon.VIBRATION,
                        title = tr("Тактильный отклик", "Haptic feedback"),
                        subtitle = if (hapticEnabled) tr("Вибрация активна", "Haptics enabled") else tr("Вибрация отключена", "Haptics disabled"),
                        checked = hapticEnabled,
                        isMasterSwitch = true,
                        checkedSubtitle = tr("Вибрация активна", "Haptics enabled"),
                        uncheckedSubtitle = tr("Вибрация отключена", "Haptics disabled")
                    ) { next ->
                        hapticEnabled = next
                        prefs.edit().putBoolean(KEY_HAPTIC_ENABLED, next).apply()
                        if (next) triggerHaptic(1.0f)
                    }
                )

                val curProfIdx = when {
                    hapticDurationMs == 6 && hapticAmplitude in 70..85 -> 0
                    hapticDurationMs == 8 && hapticAmplitude in 130..150 -> 1
                    hapticDurationMs == 14 && hapticAmplitude >= 220 -> 2
                    else -> 3
                }
                detailContainer.addView(
                    makeBakaSuChooseCard(
                        icon = M3Icon.PING,
                        title = tr("Профиль вибрации", "Haptic profile"),
                        subtitle = tr("Характер тактильного отклика", "Tactile response preset"),
                        items = listOf(
                            tr("Мягкий (6 мс • 30%)", "Soft (6 ms • 30%)"),
                            tr("Упругий (8 мс • 55%)", "Crisp (8 ms • 55%)"),
                            tr("Мощный (14 мс • 90%)", "Strong (14 ms • 90%)"),
                            tr("Пользовательский", "Custom")
                        ),
                        selectedIndex = curProfIdx,
                        index = 0,
                        total = 3
                    ) { chosen ->
                        when (chosen) {
                            0 -> {
                                hapticEnabled = true
                                hapticDurationMs = 6
                                hapticAmplitude = 76
                            }
                            1 -> {
                                hapticEnabled = true
                                hapticDurationMs = 8
                                hapticAmplitude = 140
                            }
                            2 -> {
                                hapticEnabled = true
                                hapticDurationMs = 14
                                hapticAmplitude = 230
                            }
                        }
                        prefs.edit()
                            .putBoolean(KEY_HAPTIC_ENABLED, hapticEnabled)
                            .putInt(KEY_HAPTIC_DURATION_MS, hapticDurationMs)
                            .putInt(KEY_HAPTIC_AMPLITUDE, hapticAmplitude)
                            .apply()
                        triggerHaptic(1.0f)
                        populateHapticsPage()
                    }
                )

                detailContainer.addView(
                    makeSeekBarCard(
                        icon = M3Icon.VIBRATION,
                        labelPrefix = tr("Мощность импульса", "Impulse strength"),
                        initialProgress = hapticAmplitude - 1,
                        maxProgress = 254,
                        index = 1,
                        total = 3,
                        formatValue = { "${((it + 1) * 100f / 255f).roundToInt()}%" },
                        onChanged = { p ->
                            hapticAmplitude = (p + 1).coerceIn(1, 255)
                            prefs.edit().putInt(KEY_HAPTIC_AMPLITUDE, hapticAmplitude).apply()
                        }
                    )
                )

                detailContainer.addView(
                    makeSeekBarCard(
                        icon = M3Icon.SLIDERS,
                        labelPrefix = tr("Длительность импульса", "Impulse duration"),
                        initialProgress = hapticDurationMs - 1,
                        maxProgress = 39,
                        index = 2,
                        total = 3,
                        formatValue = { "${it + 1} ms" },
                        onChanged = { p ->
                            hapticDurationMs = (p + 1).coerceIn(1, 40)
                            prefs.edit().putInt(KEY_HAPTIC_DURATION_MS, hapticDurationMs).apply()
                        }
                    )
                )
            }

            openSubPageWithTransition(tr("Тактильный отклик", "Haptic feedback")) {
                populateHapticsPage()
            }
        }

        // Clean borderless category card WITHOUT colored current-setting value badges!
        fun makeMainSettingsNavCard(
            title: String,
            subtitle: String,
            icon: M3Icon,
            index: Int,
            total: Int,
            onClick: () -> Unit
        ): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(16), dp(18), dp(16))
                background = segmentedCardBg(index, total, uiSurfaceLow, 0, 24f, 5f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = if (index < total - 1) dp(2) else dp(10)
                }

                addView(
                    FrameLayout(this@TermuxActivity).apply {
                        background = tonalBg(uiAccentContainer, dp(14))
                        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply {
                            marginEnd = dp(16)
                        }
                        addView(MaterialIconView(this@TermuxActivity, icon, uiAccent, 22f, 2.1f))
                    }
                )

                val textCol = LinearLayout(this@TermuxActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(10)
                    }
                }
                textCol.addView(TextView(this@TermuxActivity).apply {
                    text = title
                    setTextColor(COLOR_TEXT_BRIGHT)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
                    typeface = Typeface.DEFAULT_BOLD
                })
                textCol.addView(TextView(this@TermuxActivity).apply {
                    text = subtitle
                    setTextColor(COLOR_TEXT_DIM)
                    typeface = mediumTypeface
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setPadding(0, dp(2), 0, 0)
                })
                addView(textCol)

                addView(
                    MaterialIconView(this@TermuxActivity, M3Icon.CHEVRON_RIGHT, COLOR_TEXT_DIM, 20f, 2.0f).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
                    }
                )

                attachSmoothPressAnimation(this, 0.98f)
                setOnClickListener {
                    triggerHaptic(0.9f)
                    onClick()
                }
            }
        }

        rebuildHomeMenu = {
            homeContainer.removeAllViews()

            homeContainer.addView(makeSectionLabel(tr("Оформление и интерфейс", "Appearance & UI")))

            homeContainer.addView(
                makeMainSettingsNavCard(
                    title = tr("Цвета и палитра", "Colors & palette"),
                    subtitle = tr("Системные цвета и стили палитры", "System colors and palette styles"),
                    icon = M3Icon.PALETTE,
                    index = 0,
                    total = 2
                ) { showColorsAndStylesPage() }
            )

            homeContainer.addView(
                makeMainSettingsNavCard(
                    title = tr("Шрифт и терминал", "Font & terminal"),
                    subtitle = tr("Шрифт, язык, масштаб и параметры терминала", "Font, language, scale, and terminal options"),
                    icon = M3Icon.FONT,
                    index = 1,
                    total = 2
                ) { showFontAndDisplayPage() }
            )

            homeContainer.addView(makeSectionLabel(tr("Ввод и отклик", "Input & feedback")))

            homeContainer.addView(
                makeMainSettingsNavCard(
                    title = tr("Курсор и анимации", "Cursor & animations"),
                    subtitle = tr("Форма каретки, плавное скольжение и затухание", "Caret shape, smooth glide, and fade timing"),
                    icon = M3Icon.CURSOR,
                    index = 0,
                    total = 3
                ) { showCursorCategory() }
            )

            homeContainer.addView(
                makeMainSettingsNavCard(
                    title = tr("Клавиатура и бинды", "Keyboard & bindings"),
                    subtitle = tr("Настройка рядов нижней панели и макросов", "Customize extra keys rows and macros"),
                    icon = M3Icon.KEYBOARD,
                    index = 1,
                    total = 3
                ) { showKeyboardCategory() }
            )

            homeContainer.addView(
                makeMainSettingsNavCard(
                    title = tr("Тактильный отклик", "Haptic feedback"),
                    subtitle = tr("Настройка мощности и длительности вибрации", "Configure vibration strength and duration"),
                    icon = M3Icon.VIBRATION,
                    index = 2,
                    total = 3
                ) { showHapticsCategory() }
            )

            homeContainer.addView(makeSectionLabel(tr("Память и фоновый режим", "Storage & background")))

            homeContainer.addView(
                makeMainSettingsNavCard(
                    title = tr("Доступ к файлам", "File access permissions"),
                    subtitle = tr("Спец. доступ ко всем файлам и обычное разрешение хранилища", "All files special access and standard storage permission"),
                    icon = M3Icon.STORAGE,
                    index = 0,
                    total = 2
                ) { showStoragePermissionsModal { rebuildHomeMenu() } }
            )

            val bgActive = hasIgnoreBatteryOptimizationsPermission()
            homeContainer.addView(
                makeMainSettingsNavCard(
                    title = tr("Работа в фоне без ограничений", "Unrestricted background execution"),
                    subtitle = if (bgActive) tr("Активно • Фоновые сессии и SSH защищены от выгрузки", "Active • Background sessions and SSH are protected")
                    else tr("Разрешить работу в фоне без ограничений батареи", "Allow background activity without battery restrictions"),
                    icon = M3Icon.PING,
                    index = 1,
                    total = 2
                ) {
                    requestIgnoreBatteryOptimizationsPermission()
                }
            )
        }

        rebuildHomeMenu()
        animateCenteredDialogAppear(pageRoot)
        dlg.setContentView(pageRoot)
        dlg.show()
    }

    // Safe WindowInsets, BakaSU Morphing LoadingIndicator & Material 3 Icons
    internal fun applySafeWindowInsets(
        targetView: View,
        extraLeftDp: Int = 0,
        extraTopDp: Int = 6,
        extraRightDp: Int = 0,
        extraBottomDp: Int = 6
    ) {
        val fallbackStatusBarPx = try {
            val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
            if (resId > 0) resources.getDimensionPixelSize(resId) else dp(34)
        } catch (_: Throwable) {
            dp(34)
        }
        val rootInsets = window?.decorView?.rootWindowInsets
        val initSys = rootInsets?.getInsets(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        )
        val initSysTop = max(initSys?.top ?: 0, fallbackStatusBarPx)
        val initSysBot = initSys?.bottom ?: 0
        val initTop = initSysTop + dp(extraTopDp)
        val initBot = initSysBot + dp(extraBottomDp)
        val initLeft = (initSys?.left ?: 0) + dp(extraLeftDp)
        val initRight = (initSys?.right ?: 0) + dp(extraRightDp)

        if (targetView !== rootLayout) {
            targetView.setPadding(initLeft, initTop, initRight, initBot)
        } else {
            // rootLayout is a full-screen FrameLayout: keep padding 0 so TerminalSurface spans 100% of screen!
            targetView.setPadding(0, 0, 0, 0)
            currentStatusBarTopPx = initSysTop
            currentSysNavBottomPx = initSysBot
            headerBar.setPadding(initLeft + dp(10), initTop, initRight + dp(10), dp(4))
            currentExtraKeysImeLiftPx = initSysBot.toFloat() + dpF(14f)
            updateExtraKeysTranslationY()
        }

        if (targetView === rootLayout) {
            var isImeAnimating = false
            var maxObservedImePx = dp(280)
            var lastAppliedBottomPx = initBot
            var lastAppliedFraction = -1f

            fun applyExtraKeysImeState(bottomInsetPx: Float, frac: Float) {
                val clamped = safeClamp(frac, 0f, 1f)
                currentExtraKeysImeLiftPx = bottomInsetPx + dpF(14f) * (1f - clamped)
                updateExtraKeysTranslationY()
                if (::bottomVignetteView.isInitialized) {
                    bottomVignetteView.translationY = -(bottomInsetPx - currentSysNavBottomPx).coerceAtLeast(0f)
                }
                if (abs(clamped - lastAppliedFraction) >= 0.002f) {
                    lastAppliedFraction = clamped
                    imeOpenFraction = clamped
                    for (updater in extraKeyRowUpdaters) {
                        updater()
                    }
                }
            }

            var didExpandForClose = false
            var prevProgressImeBottom = -1

            targetView.setWindowInsetsAnimationCallback(
                object : WindowInsetsAnimation.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
                    override fun onPrepare(animation: WindowInsetsAnimation) {
                        if ((animation.typeMask and WindowInsets.Type.ime()) != 0) {
                            isImeAnimating = true
                            isImeTransitionActive = true
                            didExpandForClose = false
                            prevProgressImeBottom = -1
                            imeTransitionAnimator?.cancel()
                            if (isExtraKeysScrollHidden) {
                                isExtraKeysScrollHidden = false
                                extraKeysScrollHideAnimator?.cancel()
                                currentExtraKeysScrollHidePx = 0f
                                extraKeysRoot.alpha = 1f
                                if (::bottomVignetteView.isInitialized) {
                                    bottomVignetteView.alpha = 1f
                                }
                                updateExtraKeysTranslationY()
                            }
                        }
                    }

                    override fun onStart(
                        animation: WindowInsetsAnimation,
                        bounds: WindowInsetsAnimation.Bounds
                    ): WindowInsetsAnimation.Bounds {
                        if ((animation.typeMask and WindowInsets.Type.ime()) != 0) {
                            val targetImeVisible = targetView.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) ?: isImeCurrentlyOpen
                            if ((!targetImeVisible || isImeCurrentlyOpen) && ::terminalSurface.isInitialized && !targetImeVisible) {
                                didExpandForClose = true
                                terminalSurface.syncSizeForUnoccludedHeight()
                                terminalSurface.invalidate()
                            }
                        }
                        return bounds
                    }

                    override fun onProgress(
                        insets: WindowInsets,
                        runningAnimations: MutableList<WindowInsetsAnimation>
                    ): WindowInsets {
                        var hasImeAnim = false
                        for (a in runningAnimations) {
                            if ((a.typeMask and WindowInsets.Type.ime()) != 0) {
                                hasImeAnim = true
                                break
                            }
                        }
                        if (!hasImeAnim) return insets

                        val sysBars = insets.getInsets(
                            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                        )
                        val ime = insets.getInsets(WindowInsets.Type.ime())
                        if (ime.bottom > maxObservedImePx) {
                            maxObservedImePx = ime.bottom
                        }
                        if (!didExpandForClose && prevProgressImeBottom >= 0 && ime.bottom < prevProgressImeBottom && ::terminalSurface.isInitialized) {
                            didExpandForClose = true
                            terminalSurface.syncSizeForUnoccludedHeight()
                        }
                        prevProgressImeBottom = ime.bottom

                        currentStatusBarTopPx = max(sysBars.top, fallbackStatusBarPx)
                        currentSysNavBottomPx = sysBars.bottom
                        currentImeBottomPx = ime.bottom

                        val curBottom = max(sysBars.bottom, ime.bottom) + dp(extraBottomDp)
                        lastAppliedBottomPx = curBottom

                        val span = max(dp(160), maxObservedImePx - sysBars.bottom).toFloat()
                        val rawFrac = safeClamp((ime.bottom - sysBars.bottom).toFloat() / span, 0f, 1f)
                        applyExtraKeysImeState(curBottom.toFloat(), rawFrac)
                        if (::terminalSurface.isInitialized) {
                            terminalSurface.invalidate()
                        }
                        return insets
                    }

                    override fun onEnd(animation: WindowInsetsAnimation) {
                        if ((animation.typeMask and WindowInsets.Type.ime()) != 0) {
                            isImeAnimating = false
                            isImeTransitionActive = false
                            val curInsets = targetView.rootWindowInsets
                            val sysB = curInsets?.getInsets(
                                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                            )?.bottom ?: currentSysNavBottomPx
                            val imeB = curInsets?.getInsets(WindowInsets.Type.ime())?.bottom ?: currentImeBottomPx
                            currentSysNavBottomPx = sysB
                            currentImeBottomPx = imeB
                            val finalBot = max(sysB, imeB) + dp(extraBottomDp)
                            lastAppliedBottomPx = finalBot
                            val nowOpen = imeB > dp(80)
                            isImeCurrentlyOpen = nowOpen
                            applyExtraKeysImeState(finalBot.toFloat(), if (nowOpen) 1f else 0f)
                            if (::terminalSurface.isInitialized) {
                                terminalSurface.syncSize()
                                terminalSurface.invalidate()
                            }
                        }
                    }
                }
            )

            targetView.setOnApplyWindowInsetsListener { _, insets ->
                val sysBars = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                val ime = insets.getInsets(WindowInsets.Type.ime())
                if (ime.bottom > maxObservedImePx) {
                    maxObservedImePx = ime.bottom
                }
                val safeTop = max(sysBars.top, fallbackStatusBarPx)
                currentStatusBarTopPx = safeTop
                currentSysNavBottomPx = sysBars.bottom
                currentImeBottomPx = ime.bottom
                headerBar.setPadding(
                    sysBars.left + dp(extraLeftDp) + dp(10),
                    safeTop + dp(extraTopDp),
                    sysBars.right + dp(extraRightDp) + dp(10),
                    dp(4)
                )

                val targetBottom = max(sysBars.bottom, ime.bottom) + dp(extraBottomDp)
                val nowOpen = ime.bottom > dp(80)

                if (!isImeAnimating) {
                    if (nowOpen != isImeCurrentlyOpen) {
                        val startBottom = lastAppliedBottomPx.toFloat()
                        val endBottom = targetBottom.toFloat()
                        lastAppliedBottomPx = targetBottom
                        isImeCurrentlyOpen = nowOpen
                        val startF = imeOpenFraction
                        val endF = if (nowOpen) 1f else 0f

                        imeTransitionAnimator?.cancel()
                        isImeTransitionActive = true
                        if (!nowOpen && ::terminalSurface.isInitialized) {
                            terminalSurface.syncSizeForUnoccludedHeight()
                        }
                        imeTransitionAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                            duration = 250L
                            interpolator = aosp17SpatialInterpolator
                            addUpdateListener { va ->
                                val t = safeClamp(va.animatedValue as Float, 0f, 1f)
                                val curBot = startBottom + (endBottom - startBottom) * t
                                applyExtraKeysImeState(curBot, startF + (endF - startF) * t)
                                if (::terminalSurface.isInitialized) {
                                    terminalSurface.invalidate()
                                }
                            }
                            addListener(object : android.animation.AnimatorListenerAdapter() {
                                override fun onAnimationEnd(animation: android.animation.Animator) {
                                    isImeTransitionActive = false
                                    applyExtraKeysImeState(endBottom, endF)
                                    if (::terminalSurface.isInitialized) {
                                        terminalSurface.syncSize()
                                        terminalSurface.invalidate()
                                    }
                                }
                            })
                            start()
                        }
                    } else {
                        val bottomChanged = (lastAppliedBottomPx != targetBottom)
                        lastAppliedBottomPx = targetBottom
                        applyExtraKeysImeState(targetBottom.toFloat(), if (nowOpen) 1f else 0f)
                        if (bottomChanged && ::terminalSurface.isInitialized) {
                            terminalSurface.syncSize()
                        }
                    }
                }
                insets
            }
        } else {
            targetView.setOnApplyWindowInsetsListener { v, insets ->
                val sysBars = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                val ime = insets.getInsets(WindowInsets.Type.ime())
                val safeTop = max(sysBars.top, fallbackStatusBarPx) + dp(extraTopDp)
                val safeBottom = max(sysBars.bottom, ime.bottom) + dp(extraBottomDp)
                v.setPadding(
                    sysBars.left + dp(extraLeftDp),
                    safeTop,
                    sysBars.right + dp(extraRightDp),
                    safeBottom
                )
                insets
            }
        }
        targetView.post { targetView.requestApplyInsets() }
    }

    /**
     * Exact Material 3 Expressive LoadingIndicator morphing shape view
     * matching video #2 & user screenshots (image_89a9a8.png .. image_89a967.png).
     * Morphs between 10-star SoftBurst, 9-wavy Cookie9Sided, flat-edged Pentagon,
     * 4-lobed Cookie4Sided, tilted Oval/Pill, and rotated Sunny star!
     */
    internal inner class BakaSuMorphingIndicatorView(context: Context) : View(context) {
        var morphPhase: Float = 0f
            set(value) {
                field = value
                invalidate()
            }
        var pullProgress: Float = 1f
            set(value) {
                field = value
                invalidate()
            }
        var isIndeterminateRefreshing: Boolean = true
            set(value) {
                field = value
                invalidate()
            }

        private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            isDither = true
        }
        private val morphPath = Path()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width * 0.5f
            val cy = height * 0.5f
            val baseR = min(cx, cy) * 0.94f
            if (baseR <= 1f) return

            // Compute exact C++26 Tangent-Fillet RoundedPolygon vertices matching video #2 (120 vertices):
            // 0: SoftBurst (10-star, image_89a9a8.png) -> 1: Cookie9Sided (9-cookie, image_89a9a2.png)
            // -> 2: Pentagon (5-gon, image_89a988.png) -> 3: Cookie4Sided (4-clover, image_89a984.png)
            // -> 4: Oval/Pill (image_89a981.png) -> 5: Sunny (10-star rotated, image_89a967.png)
            val coords = nativeComputeM3LoadingPolygon(
                morphPhase,
                pullProgress,
                isIndeterminateRefreshing,
                baseR
            )
            val n = coords.size / 2
            if (n < 3) return

            morphPath.reset()
            morphPath.moveTo(cx + coords[0], cy + coords[1])
            for (i in 1 until n) {
                morphPath.lineTo(cx + coords[i * 2], cy + coords[i * 2 + 1])
            }
            morphPath.close()
            shapePaint.color = uiOnAccentContainer
            canvas.drawPath(morphPath, shapePaint)
        }
    }

    internal inner class BakaSuPullToRefreshLayout(
        context: Context,
        val scrollView: ScrollView,
        private val onRefreshTriggered: (() -> Unit) -> Unit
    ) : FrameLayout(context) {

        // Secondary constructor for zero-arg callback callers
        constructor(context: Context, scrollView: ScrollView, simpleRefresh: () -> Unit) :
            this(context, scrollView, { finishPtr ->
                simpleRefresh()
                finishPtr()
            })

        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        private val triggerDistancePx = dpF(64f)
        private val maxPullPx = dpF(126f)

        private var downX = 0f
        private var downY = 0f
        private var pullStartY = 0f
        private var isDragging = false
        private var isRefreshing = false
        private var thresholdCrossed = false
        private var currentPullPx = 0f
        private var refreshStartUptimeMs = 0L
        private var spinAnimator: ValueAnimator? = null

        private val indicatorBadge: FrameLayout
        private val morphIndicator: BakaSuMorphingIndicatorView

        init {
            clipChildren = false
            clipToPadding = false
            addView(
                scrollView,
                LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )

            morphIndicator = BakaSuMorphingIndicatorView(context).apply {
                isIndeterminateRefreshing = false
                pullProgress = 0f
            }
            indicatorBadge = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(uiAccentContainer)
                }
                elevation = dpF(6f)
                layoutParams = LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.CENTER_HORIZONTAL)
                translationY = -dpF(54f)
                scaleX = 0f
                scaleY = 0f
                alpha = 0f
                addView(
                    morphIndicator,
                    LayoutParams(dp(38), dp(38), Gravity.CENTER)
                )
            }
            addView(indicatorBadge)
        }

        fun finishRefresh() {
            if (!isRefreshing) return
            val elapsed = SystemClock.uptimeMillis() - refreshStartUptimeMs
            val remainingMin = (420L - elapsed).coerceAtLeast(0L)
            postDelayed({
                if (!isRefreshing) return@postDelayed
                isRefreshing = false
                indicatorBadge.animate()
                    .translationY(-dpF(54f))
                    .scaleX(0f)
                    .scaleY(0f)
                    .alpha(0f)
                    .setDuration(220L)
                    .setInterpolator(predictiveCommitInterpolator)
                    .withEndAction {
                        spinAnimator?.cancel()
                    }
                    .start()
            }, remainingMin)
        }

        private fun isScrolledToTop(): Boolean {
            return !scrollView.canScrollVertically(-1) && scrollView.scrollY <= 0
        }

        override fun onDetachedFromWindow() {
            spinAnimator?.cancel()
            super.onDetachedFromWindow()
        }

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            if (isRefreshing) return false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    downY = ev.y
                    isDragging = false
                    thresholdCrossed = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isScrolledToTop()) {
                        val dy = ev.y - downY
                        val dx = abs(ev.x - downX)
                        if (dy > touchSlop && dy > dx * 1.15f) {
                            isDragging = true
                            pullStartY = ev.y
                            return true
                        }
                    }
                }
            }
            return super.onInterceptTouchEvent(ev)
        }

        override fun onTouchEvent(ev: MotionEvent): Boolean {
            if (isRefreshing) return false
            when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    if (!isDragging) {
                        if (isScrolledToTop() && ev.y - downY > touchSlop) {
                            isDragging = true
                            pullStartY = ev.y
                        } else {
                            return super.onTouchEvent(ev)
                        }
                    }
                    val rawDelta = max(0f, ev.y - pullStartY)
                    currentPullPx = (rawDelta * 0.52f).coerceAtMost(maxPullPx)
                    val progress = (currentPullPx / triggerDistancePx).coerceIn(0f, 1.25f)

                    (indicatorBadge.background as? GradientDrawable)?.setColor(uiAccentContainer)
                    indicatorBadge.translationY = -dpF(52f) + min(currentPullPx * 0.90f, dpF(72f))
                    val pClamped = progress.coerceIn(0f, 1f)
                    val easedScale = (1f - (1f - pClamped) * (1f - pClamped)).coerceIn(0f, 1f)
                    indicatorBadge.scaleX = easedScale
                    indicatorBadge.scaleY = easedScale
                    indicatorBadge.alpha = (progress * 1.85f).coerceIn(0f, 1f)

                    morphIndicator.isIndeterminateRefreshing = false
                    morphIndicator.pullProgress = progress

                    if (progress >= 1.0f && !thresholdCrossed) {
                        thresholdCrossed = true
                        triggerHaptic(1.05f)
                    } else if (progress < 0.92f && thresholdCrossed) {
                        thresholdCrossed = false
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isDragging) {
                        isDragging = false
                        val triggered = (currentPullPx >= triggerDistancePx) && (ev.actionMasked == MotionEvent.ACTION_UP)
                        currentPullPx = 0f
                        if (triggered) {
                            isRefreshing = true
                            refreshStartUptimeMs = SystemClock.uptimeMillis()
                            morphIndicator.isIndeterminateRefreshing = true
                            morphIndicator.morphPhase = 0f

                            indicatorBadge.animate()
                                .translationY(dpF(16f))
                                .scaleX(1.0f)
                                .scaleY(1.0f)
                                .alpha(1.0f)
                                .setDuration(200L)
                                .setInterpolator(aosp17SpatialInterpolator)
                                .start()

                            spinAnimator?.cancel()
                            spinAnimator = ValueAnimator.ofFloat(0f, 6f).apply {
                                duration = 3900L
                                repeatCount = ValueAnimator.INFINITE
                                interpolator = LinearInterpolator()
                                addUpdateListener { anim ->
                                    morphIndicator.morphPhase = anim.animatedValue as Float
                                }
                                start()
                            }

                            onRefreshTriggered { finishRefresh() }
                        } else {
                            indicatorBadge.animate()
                                .translationY(-dpF(54f))
                                .scaleX(0f)
                                .scaleY(0f)
                                .alpha(0f)
                                .setDuration(200L)
                                .setInterpolator(aosp17SpatialInterpolator)
                                .start()
                        }
                        return true
                    }
                }
            }
            return super.onTouchEvent(ev)
        }
    }
    internal inner class MaterialIconView(
        context: Context,
        var icon: M3Icon,
        var tintColor: Int,
        private val iconSizeDp: Float = 22f,
        private val strokeWidthDp: Float = 2.15f
    ) : View(context) {
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val path = Path()
        private val rect = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val sizePx = min(width.toFloat(), height.toFloat()).coerceAtMost(dpF(iconSizeDp))
            if (sizePx <= 0f) return
            val ox = (width - sizePx) * 0.5f
            val oy = (height - sizePx) * 0.5f
            val u = sizePx / 24f

            strokePaint.color = tintColor
            strokePaint.strokeWidth = max(1.6f, dpF(strokeWidthDp))
            fillPaint.color = tintColor
            path.reset()

            fun x(v: Float) = ox + v * u
            fun y(v: Float) = oy + v * u

            when (icon) {
                M3Icon.ADD -> {
                    canvas.drawLine(x(12f), y(5.5f), x(12f), y(18.5f), strokePaint)
                    canvas.drawLine(x(5.5f), y(12f), x(18.5f), y(12f), strokePaint)
                }
                M3Icon.ROOT_HASH -> {
                    canvas.drawLine(x(9.5f), y(4.5f), x(7.5f), y(19.5f), strokePaint)
                    canvas.drawLine(x(16.5f), y(4.5f), x(14.5f), y(19.5f), strokePaint)
                    canvas.drawLine(x(4.5f), y(9.5f), x(19.5f), y(9.5f), strokePaint)
                    canvas.drawLine(x(4.5f), y(14.5f), x(19.5f), y(14.5f), strokePaint)
                }
                M3Icon.HUB_GRID -> {
                    val r = 2.4f * u
                    rect.set(x(3.8f), y(3.8f), x(10.5f), y(10.5f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    rect.set(x(13.5f), y(3.8f), x(20.2f), y(10.5f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    rect.set(x(3.8f), y(13.5f), x(10.5f), y(20.2f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    rect.set(x(13.5f), y(13.5f), x(20.2f), y(20.2f))
                    fillPaint.color = (0x3A shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawRoundRect(rect, r, r, fillPaint)
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                }
                M3Icon.SETTINGS -> {
                    val cx = x(12f); val cy = y(12f)
                    val rOuter = 8.5f * u
                    val rInner = 6.4f * u
                    val rHole = 3.0f * u
                    path.reset()
                    for (i in 0 until 6) {
                        val a0 = (i * 60f - 13f) * (Math.PI.toFloat() / 180f)
                        val a1 = (i * 60f + 13f) * (Math.PI.toFloat() / 180f)
                        val aValley = (i * 60f + 30f) * (Math.PI.toFloat() / 180f)
                        val x0 = cx + rOuter * cos(a0); val y0 = cy + rOuter * sin(a0)
                        val x1 = cx + rOuter * cos(a1); val y1 = cy + rOuter * sin(a1)
                        val xV = cx + rInner * cos(aValley); val yV = cy + rInner * sin(aValley)
                        if (i == 0) path.moveTo(x0, y0) else path.lineTo(x0, y0)
                        path.lineTo(x1, y1)
                        path.lineTo(xV, yV)
                    }
                    path.close()
                    fillPaint.color = (0x28 shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                    canvas.drawCircle(cx, cy, rHole, strokePaint)
                }
                M3Icon.CLOSE -> {
                    canvas.drawLine(x(6.4f), y(6.4f), x(17.6f), y(17.6f), strokePaint)
                    canvas.drawLine(x(17.6f), y(6.4f), x(6.4f), y(17.6f), strokePaint)
                }
                M3Icon.SEARCH -> {
                    canvas.drawCircle(x(10.5f), y(10.5f), 6.0f * u, strokePaint)
                    canvas.drawLine(x(15.0f), y(15.0f), x(20.0f), y(20.0f), strokePaint)
                }
                M3Icon.TREE -> {
                    val r = 1.8f * u
                    rect.set(x(3.5f), y(3.5f), x(9.5f), y(8.5f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    rect.set(x(14.5f), y(8.5f), x(20.5f), y(13.5f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    rect.set(x(14.5f), y(15.5f), x(20.5f), y(20.5f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    path.moveTo(x(6.5f), y(8.5f))
                    path.lineTo(x(6.5f), y(18f))
                    path.lineTo(x(14.5f), y(18f))
                    path.moveTo(x(6.5f), y(11f))
                    path.lineTo(x(14.5f), y(11f))
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.EYE -> {
                    rect.set(x(2.5f), y(6.5f), x(21.5f), y(17.5f))
                    canvas.drawOval(rect, strokePaint)
                    canvas.drawCircle(x(12f), y(12f), 2.4f * u, fillPaint)
                }
                M3Icon.CREATE_FOLDER -> {
                    path.moveTo(x(3f), y(7f))
                    path.lineTo(x(3f), y(18.5f))
                    path.quadTo(x(3f), y(20f), x(4.5f), y(20f))
                    path.lineTo(x(19.5f), y(20f))
                    path.quadTo(x(21f), y(20f), x(21f), y(18.5f))
                    path.lineTo(x(21f), y(9f))
                    path.quadTo(x(21f), y(7.5f), x(19.5f), y(7.5f))
                    path.lineTo(x(12f), y(7.5f))
                    path.lineTo(x(9.8f), y(5f))
                    path.lineTo(x(4.5f), y(5f))
                    path.quadTo(x(3f), y(5f), x(3f), y(7f))
                    path.close()
                    canvas.drawPath(path, strokePaint)
                    canvas.drawLine(x(14.5f), y(11.2f), x(14.5f), y(16.2f), strokePaint)
                    canvas.drawLine(x(12f), y(13.7f), x(17f), y(13.7f), strokePaint)
                }
                M3Icon.REFRESH -> {
                    rect.set(x(5.0f), y(5.0f), x(19.0f), y(19.0f))
                    canvas.drawArc(rect, 42f, 276f, false, strokePaint)
                    path.moveTo(x(17.6f), y(3.6f))
                    path.lineTo(x(17.6f), y(8.2f))
                    path.lineTo(x(13.0f), y(8.2f))
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.UPLOAD -> {
                    canvas.drawLine(x(12f), y(15.5f), x(12f), y(4.5f), strokePaint)
                    path.moveTo(x(7.2f), y(9.2f))
                    path.lineTo(x(12f), y(4.4f))
                    path.lineTo(x(16.8f), y(9.2f))
                    canvas.drawPath(path, strokePaint)
                    path.moveTo(x(4.5f), y(15.5f))
                    path.lineTo(x(4.5f), y(18.5f))
                    path.quadTo(x(4.5f), y(20f), x(6f), y(20f))
                    path.lineTo(x(18f), y(20f))
                    path.quadTo(x(19.5f), y(20f), x(19.5f), y(18.5f))
                    path.lineTo(x(19.5f), y(15.5f))
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.DOWNLOAD -> {
                    canvas.drawLine(x(12f), y(4.5f), x(12f), y(15.5f), strokePaint)
                    path.moveTo(x(7.2f), y(10.8f))
                    path.lineTo(x(12f), y(15.6f))
                    path.lineTo(x(16.8f), y(10.8f))
                    canvas.drawPath(path, strokePaint)
                    path.moveTo(x(4.5f), y(15.5f))
                    path.lineTo(x(4.5f), y(18.5f))
                    path.quadTo(x(4.5f), y(20f), x(6f), y(20f))
                    path.lineTo(x(18f), y(20f))
                    path.quadTo(x(19.5f), y(20f), x(19.5f), y(18.5f))
                    path.lineTo(x(19.5f), y(15.5f))
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.FOLDER -> {
                    // Crisp Material 3 closed folder with distinct top tab and front pocket line
                    path.moveTo(x(2.8f), y(6.8f))
                    path.quadTo(x(2.8f), y(4.8f), x(4.8f), y(4.8f))
                    path.lineTo(x(9.5f), y(4.8f))
                    path.lineTo(x(11.8f), y(7.4f))
                    path.lineTo(x(19.2f), y(7.4f))
                    path.quadTo(x(21.2f), y(7.4f), x(21.2f), y(9.4f))
                    path.lineTo(x(21.2f), y(17.6f))
                    path.quadTo(x(21.2f), y(19.6f), x(19.2f), y(19.6f))
                    path.lineTo(x(4.8f), y(19.6f))
                    path.quadTo(x(2.8f), y(19.6f), x(2.8f), y(17.6f))
                    path.close()
                    fillPaint.color = (0x30 shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                    canvas.drawLine(x(3.0f), y(9.6f), x(21.0f), y(9.6f), strokePaint)
                }
                M3Icon.FOLDER_OPEN -> {
                    // Back folder tab
                    path.moveTo(x(2.8f), y(18.5f))
                    path.lineTo(x(2.8f), y(6.8f))
                    path.quadTo(x(2.8f), y(4.8f), x(4.8f), y(4.8f))
                    path.lineTo(x(9.4f), y(4.8f))
                    path.lineTo(x(11.6f), y(7.2f))
                    path.lineTo(x(18.5f), y(7.2f))
                    path.quadTo(x(20.2f), y(7.2f), x(20.2f), y(9.0f))
                    path.lineTo(x(20.2f), y(11.0f))
                    canvas.drawPath(path, strokePaint)
                    // Tilted front open flap
                    path.reset()
                    path.moveTo(x(2.8f), y(19.2f))
                    path.lineTo(x(5.4f), y(11.0f))
                    path.lineTo(x(21.6f), y(11.0f))
                    path.lineTo(x(19.2f), y(19.2f))
                    path.close()
                    fillPaint.color = (0x38 shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.FILE -> {
                    path.moveTo(x(5.5f), y(3.5f))
                    path.lineTo(x(14f), y(3.5f))
                    path.lineTo(x(18.5f), y(8f))
                    path.lineTo(x(18.5f), y(19f))
                    path.quadTo(x(18.5f), y(20.5f), x(17f), y(20.5f))
                    path.lineTo(x(5.5f), y(20.5f))
                    path.quadTo(x(4f), y(20.5f), x(4f), y(19f))
                    path.lineTo(x(4f), y(5f))
                    path.quadTo(x(4f), y(3.5f), x(5.5f), y(3.5f))
                    path.close()
                    fillPaint.color = (0x1E shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                    path.reset()
                    path.moveTo(x(13.8f), y(3.8f))
                    path.lineTo(x(13.8f), y(8.2f))
                    path.lineTo(x(18.2f), y(8.2f))
                    canvas.drawPath(path, strokePaint)
                    canvas.drawLine(x(7.5f), y(12.5f), x(15f), y(12.5f), strokePaint)
                    canvas.drawLine(x(7.5f), y(16f), x(12.5f), y(16f), strokePaint)
                }
                M3Icon.MORE_VERT -> {
                    fillPaint.color = tintColor
                    val r = 1.85f * u
                    canvas.drawCircle(x(12f), y(5.5f), r, fillPaint)
                    canvas.drawCircle(x(12f), y(12f), r, fillPaint)
                    canvas.drawCircle(x(12f), y(18.5f), r, fillPaint)
                }
                M3Icon.ARROW_BACK -> {
                    canvas.drawLine(x(19.5f), y(12f), x(5f), y(12f), strokePaint)
                    path.moveTo(x(11f), y(6f))
                    path.lineTo(x(4.8f), y(12f))
                    path.lineTo(x(11f), y(18f))
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.CHEVRON_RIGHT -> {
                    path.moveTo(x(9f), y(6f))
                    path.lineTo(x(15f), y(12f))
                    path.lineTo(x(9f), y(18f))
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.CHEVRON_DOWN -> {
                    path.moveTo(x(6f), y(9f))
                    path.lineTo(x(12f), y(15f))
                    path.lineTo(x(18f), y(9f))
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.TERMINAL -> {
                    rect.set(x(3f), y(4.5f), x(21f), y(19.5f))
                    canvas.drawRoundRect(rect, 3f * u, 3f * u, strokePaint)
                    path.moveTo(x(7f), y(9f))
                    path.lineTo(x(10.5f), y(12f))
                    path.lineTo(x(7f), y(15f))
                    canvas.drawPath(path, strokePaint)
                    canvas.drawLine(x(12.5f), y(15f), x(17f), y(15f), strokePaint)
                }
                M3Icon.PING -> {
                    path.moveTo(x(3f), y(12f))
                    path.lineTo(x(7f), y(12f))
                    path.lineTo(x(9.5f), y(6f))
                    path.lineTo(x(14.5f), y(18f))
                    path.lineTo(x(17f), y(12f))
                    path.lineTo(x(21f), y(12f))
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.KEY -> {
                    canvas.drawCircle(x(7.5f), y(12f), 4.2f * u, strokePaint)
                    canvas.drawLine(x(11.7f), y(12f), x(21f), y(12f), strokePaint)
                    canvas.drawLine(x(17f), y(12f), x(17f), y(15.5f), strokePaint)
                    canvas.drawLine(x(20f), y(12f), x(20f), y(16f), strokePaint)
                }
                M3Icon.CHECK -> {
                    fillPaint.color = (0x2E shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawCircle(x(12f), y(12f), 9f * u, fillPaint)
                    canvas.drawCircle(x(12f), y(12f), 9f * u, strokePaint)
                    path.moveTo(x(8f), y(12.3f))
                    path.lineTo(x(10.8f), y(15.2f))
                    path.lineTo(x(16.2f), y(9.2f))
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.TRASH -> {
                    canvas.drawLine(x(4.5f), y(6.5f), x(19.5f), y(6.5f), strokePaint)
                    path.moveTo(x(9.2f), y(6.5f))
                    path.lineTo(x(9.2f), y(4.6f))
                    path.quadTo(x(9.2f), y(3.8f), x(10.2f), y(3.8f))
                    path.lineTo(x(13.8f), y(3.8f))
                    path.quadTo(x(14.8f), y(3.8f), x(14.8f), y(4.6f))
                    path.lineTo(x(14.8f), y(6.5f))
                    canvas.drawPath(path, strokePaint)
                    path.reset()
                    path.moveTo(x(6.5f), y(6.5f))
                    path.lineTo(x(7.3f), y(18.2f))
                    path.quadTo(x(7.4f), y(20.0f), x(9.2f), y(20.0f))
                    path.lineTo(x(14.8f), y(20.0f))
                    path.quadTo(x(16.6f), y(20.0f), x(16.7f), y(18.2f))
                    path.lineTo(x(17.5f), y(6.5f))
                    canvas.drawPath(path, strokePaint)
                    canvas.drawLine(x(10.2f), y(10.2f), x(10.2f), y(16.2f), strokePaint)
                    canvas.drawLine(x(13.8f), y(10.2f), x(13.8f), y(16.2f), strokePaint)
                }
                M3Icon.ALL_PACKAGES -> {
                    val r = 1.8f * u
                    rect.set(x(3.5f), y(3.5f), x(10.2f), y(10.2f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    rect.set(x(3.5f), y(13.8f), x(10.2f), y(20.5f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    rect.set(x(13.8f), y(13.8f), x(20.5f), y(20.5f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    path.moveTo(x(17.1f), y(2.6f))
                    path.lineTo(x(21.4f), y(6.9f))
                    path.lineTo(x(17.1f), y(11.2f))
                    path.lineTo(x(12.8f), y(6.9f))
                    path.close()
                    fillPaint.color = (0x3A shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.STORAGE -> {
                    // Crisp microSD / Storage Card icon with angled top-right corner and contact pins
                    path.moveTo(x(5.2f), y(5.2f))
                    path.quadTo(x(5.2f), y(3.5f), x(6.9f), y(3.5f))
                    path.lineTo(x(14.8f), y(3.5f))
                    path.lineTo(x(18.8f), y(7.5f))
                    path.lineTo(x(18.8f), y(18.8f))
                    path.quadTo(x(18.8f), y(20.5f), x(17.1f), y(20.5f))
                    path.lineTo(x(6.9f), y(20.5f))
                    path.quadTo(x(5.2f), y(20.5f), x(5.2f), y(18.8f))
                    path.close()
                    fillPaint.color = (0x26 shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                    // SD card contact pins at top
                    canvas.drawLine(x(8.5f), y(6.8f), x(8.5f), y(10.0f), strokePaint)
                    canvas.drawLine(x(11.5f), y(6.8f), x(11.5f), y(10.0f), strokePaint)
                    canvas.drawLine(x(14.5f), y(6.8f), x(14.5f), y(10.0f), strokePaint)
                }
                M3Icon.CURSOR -> {
                    val r = 2.2f * u
                    rect.set(x(4f), y(5f), x(12.5f), y(19f))
                    fillPaint.color = (0x38 shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawRoundRect(rect, r, r, fillPaint)
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    canvas.drawLine(x(17.5f), y(5f), x(17.5f), y(19f), strokePaint)
                    canvas.drawLine(x(15f), y(5f), x(20f), y(5f), strokePaint)
                    canvas.drawLine(x(15f), y(19f), x(20f), y(19f), strokePaint)
                }
                M3Icon.KEYBOARD -> {
                    val r = 2.6f * u
                    rect.set(x(2.5f), y(5.5f), x(21.5f), y(18.5f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    fillPaint.color = tintColor
                    val dotR = 1.05f * u
                    for (cx in floatArrayOf(6.5f, 10.2f, 13.8f, 17.5f)) {
                        canvas.drawCircle(x(cx), y(9.5f), dotR, fillPaint)
                        canvas.drawCircle(x(cx), y(12.5f), dotR, fillPaint)
                    }
                    canvas.drawLine(x(8f), y(15.6f), x(16f), y(15.6f), strokePaint)
                }
                M3Icon.VIBRATION -> {
                    val r = 2.2f * u
                    rect.set(x(7.5f), y(4.5f), x(16.5f), y(19.5f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    canvas.drawLine(x(4.5f), y(8f), x(4.5f), y(16f), strokePaint)
                    canvas.drawLine(x(2f), y(10f), x(2f), y(14f), strokePaint)
                    canvas.drawLine(x(19.5f), y(8f), x(19.5f), y(16f), strokePaint)
                    canvas.drawLine(x(22f), y(10f), x(22f), y(14f), strokePaint)
                }
                M3Icon.PALETTE -> {
                    canvas.drawCircle(x(12f), y(12f), 8.5f * u, strokePaint)
                    fillPaint.color = tintColor
                    canvas.drawCircle(x(8.2f), y(10.2f), 1.4f * u, fillPaint)
                    canvas.drawCircle(x(11.2f), y(7.6f), 1.4f * u, fillPaint)
                    canvas.drawCircle(x(15.0f), y(8.8f), 1.4f * u, fillPaint)
                    canvas.drawCircle(x(14.5f), y(14.2f), 2.1f * u, strokePaint)
                }
                M3Icon.CPU -> {
                    val r = 2.0f * u
                    rect.set(x(6f), y(6f), x(18f), y(18f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    rect.set(x(9.2f), y(9.2f), x(14.8f), y(14.8f))
                    fillPaint.color = (0x38 shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawRoundRect(rect, 1.0f * u, 1.0f * u, fillPaint)
                    canvas.drawRoundRect(rect, 1.0f * u, 1.0f * u, strokePaint)
                    for (p in floatArrayOf(9f, 12f, 15f)) {
                        canvas.drawLine(x(p), y(3f), x(p), y(6f), strokePaint)
                        canvas.drawLine(x(p), y(18f), x(p), y(21f), strokePaint)
                        canvas.drawLine(x(3f), y(p), x(6f), y(p), strokePaint)
                        canvas.drawLine(x(18f), y(p), x(21f), y(p), strokePaint)
                    }
                }
                M3Icon.SLIDERS -> {
                    canvas.drawLine(x(4f), y(6.5f), x(20f), y(6.5f), strokePaint)
                    canvas.drawLine(x(4f), y(12f), x(20f), y(12f), strokePaint)
                    canvas.drawLine(x(4f), y(17.5f), x(20f), y(17.5f), strokePaint)
                    fillPaint.color = uiSurfaceLow
                    canvas.drawCircle(x(9f), y(6.5f), 2.3f * u, fillPaint)
                    canvas.drawCircle(x(15.5f), y(12f), 2.3f * u, fillPaint)
                    canvas.drawCircle(x(11f), y(17.5f), 2.3f * u, fillPaint)
                    canvas.drawCircle(x(9f), y(6.5f), 2.3f * u, strokePaint)
                    canvas.drawCircle(x(15.5f), y(12f), 2.3f * u, strokePaint)
                    canvas.drawCircle(x(11f), y(17.5f), 2.3f * u, strokePaint)
                }
                M3Icon.SERVER -> {
                    val r = 2.0f * u
                    rect.set(x(3.5f), y(4.5f), x(20.5f), y(10.5f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    rect.set(x(3.5f), y(13.5f), x(20.5f), y(19.5f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    fillPaint.color = tintColor
                    canvas.drawCircle(x(7.2f), y(7.5f), 1.2f * u, fillPaint)
                    canvas.drawCircle(x(7.2f), y(16.5f), 1.2f * u, fillPaint)
                    canvas.drawLine(x(11.5f), y(7.5f), x(17.2f), y(7.5f), strokePaint)
                    canvas.drawLine(x(11.5f), y(16.5f), x(17.2f), y(16.5f), strokePaint)
                }
                M3Icon.EDIT -> {
                    path.moveTo(x(4.5f), y(19.5f))
                    path.lineTo(x(8.5f), y(18.5f))
                    path.lineTo(x(18.8f), y(8.2f))
                    path.lineTo(x(15.8f), y(5.2f))
                    path.lineTo(x(5.5f), y(15.5f))
                    path.close()
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.COPY -> {
                    val r = 2.0f * u
                    rect.set(x(8.5f), y(8.5f), x(19.5f), y(20f))
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    path.moveTo(x(15.5f), y(8.5f))
                    path.lineTo(x(15.5f), y(5.8f))
                    path.quadTo(x(15.5f), y(4f), x(13.7f), y(4f))
                    path.lineTo(x(6.3f), y(4f))
                    path.quadTo(x(4.5f), y(4f), x(4.5f), y(5.8f))
                    path.lineTo(x(4.5f), y(14.2f))
                    path.quadTo(x(4.5f), y(16f), x(6.3f), y(16f))
                    path.lineTo(x(8.5f), y(16f))
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.FONT -> {
                    path.moveTo(x(3.8f), y(18.5f))
                    path.lineTo(x(8.8f), y(5.5f))
                    path.lineTo(x(13.8f), y(18.5f))
                    canvas.drawPath(path, strokePaint)
                    canvas.drawLine(x(5.5f), y(14.2f), x(12.1f), y(14.2f), strokePaint)
                    canvas.drawCircle(x(17.8f), y(15.2f), 2.8f * u, strokePaint)
                    canvas.drawLine(x(20.6f), y(12.2f), x(20.6f), y(18.5f), strokePaint)
                }
                M3Icon.SELECT_ALL -> {
                    // Back stacked selection square
                    path.moveTo(x(15.5f), y(7.5f))
                    path.lineTo(x(15.5f), y(5.6f))
                    path.quadTo(x(15.5f), y(3.8f), x(13.7f), y(3.8f))
                    path.lineTo(x(5.6f), y(3.8f))
                    path.quadTo(x(3.8f), y(3.8f), x(3.8f), y(5.6f))
                    path.lineTo(x(3.8f), y(13.7f))
                    path.quadTo(x(3.8f), y(15.5f), x(5.6f), y(15.5f))
                    path.lineTo(x(7.5f), y(15.5f))
                    canvas.drawPath(path, strokePaint)
                    // Front checkbox with bold checkmark
                    val r = 2.4f * u
                    rect.set(x(7.8f), y(7.8f), x(20.2f), y(20.2f))
                    fillPaint.color = (0x2C shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawRoundRect(rect, r, r, fillPaint)
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    path.reset()
                    path.moveTo(x(10.8f), y(14.1f))
                    path.lineTo(x(13.1f), y(16.4f))
                    path.lineTo(x(17.4f), y(11.6f))
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.CUT -> {
                    // Crisp Scissors icon for Cut (Вырезать)
                    canvas.drawCircle(x(6.2f), y(7.0f), 2.5f * u, strokePaint)
                    canvas.drawCircle(x(6.2f), y(17.0f), 2.5f * u, strokePaint)
                    canvas.drawLine(x(8.4f), y(8.4f), x(19.8f), y(17.8f), strokePaint)
                    canvas.drawLine(x(8.4f), y(15.6f), x(19.8f), y(6.2f), strokePaint)
                }
                M3Icon.ARCHIVE_ZIP -> {
                    // Crisp ZIP Archive box with vertical zipper teeth and pull tab
                    val r = 2.6f * u
                    rect.set(x(4.0f), y(4.0f), x(20.0f), y(20.0f))
                    fillPaint.color = (0x24 shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawRoundRect(rect, r, r, fillPaint)
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    canvas.drawLine(x(12.0f), y(4.2f), x(12.0f), y(12.8f), strokePaint)
                    canvas.drawLine(x(9.6f), y(6.8f), x(14.4f), y(6.8f), strokePaint)
                    canvas.drawLine(x(9.6f), y(9.6f), x(14.4f), y(9.6f), strokePaint)
                    rect.set(x(10.0f), y(12.8f), x(14.0f), y(16.8f))
                    canvas.drawRoundRect(rect, 1.2f * u, 1.2f * u, strokePaint)
                }
                M3Icon.INFO -> {
                    canvas.drawCircle(x(12.0f), y(12.0f), 8.6f * u, strokePaint)
                    fillPaint.color = tintColor
                    canvas.drawCircle(x(12.0f), y(8.0f), 1.3f * u, fillPaint)
                    canvas.drawLine(x(12.0f), y(11.4f), x(12.0f), y(16.4f), strokePaint)
                }
                M3Icon.SPLIT_SCREEN -> {
                    val outerR = 3.4f * u
                    val innerR = 1.1f * u
                    val topRadii = floatArrayOf(outerR, outerR, outerR, outerR, innerR, innerR, innerR, innerR)
                    val botRadii = floatArrayOf(innerR, innerR, innerR, innerR, outerR, outerR, outerR, outerR)
                    path.reset()
                    rect.set(x(3.8f), y(3.6f), x(20.2f), y(10.6f))
                    path.addRoundRect(rect, topRadii, Path.Direction.CW)
                    fillPaint.color = (0x55 shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)

                    path.reset()
                    rect.set(x(3.8f), y(13.4f), x(20.2f), y(20.4f))
                    path.addRoundRect(rect, botRadii, Path.Direction.CW)
                    fillPaint.color = (0x1C shl 24) or (tintColor and 0x00FFFFFF)
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                }
                M3Icon.SWAP_VERT -> {
                    val a1X = x(8.5f)
                    canvas.drawLine(a1X, y(18.5f), a1X, y(5.5f), strokePaint)
                    path.reset()
                    path.moveTo(a1X - 3.4f * u, y(9.2f))
                    path.lineTo(a1X, y(5.4f))
                    path.lineTo(a1X + 3.4f * u, y(9.2f))
                    canvas.drawPath(path, strokePaint)

                    val a2X = x(15.5f)
                    canvas.drawLine(a2X, y(5.5f), a2X, y(18.5f), strokePaint)
                    path.reset()
                    path.moveTo(a2X - 3.4f * u, y(14.8f))
                    path.lineTo(a2X, y(18.6f))
                    path.lineTo(a2X + 3.4f * u, y(14.8f))
                    canvas.drawPath(path, strokePaint)
                }
            }
        }
    }

    private var headerActionsUpdateTheme: (() -> Unit)? = null

    private fun makeHeaderConnectedActionsGroup(): LinearLayout {
        val groupLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = tonalBg(uiSurfaceLow, dp(22))
            setPadding(dp(4), dp(4), dp(4), dp(4))
            clipChildren = false
            clipToPadding = false
        }
        data class HeaderActionSpec(
            val icon: M3Icon,
            val isDanger: Boolean,
            val onClick: () -> Unit,
            val onLongClick: (() -> Unit)? = null
        )
        val specs = listOf(
            HeaderActionSpec(
                icon = M3Icon.ADD,
                isDanger = false,
                onClick = { createSession(false) },
                onLongClick = { toggleSplitScreenMode() }
            ),
            HeaderActionSpec(
                icon = M3Icon.HUB_GRID,
                isDanger = false,
                onClick = { showWorkspaceHubDialog(initialTab = 0) },
                onLongClick = { showWorkspaceHubDialog(initialTab = 1) }
            ),
            HeaderActionSpec(
                icon = M3Icon.SETTINGS,
                isDanger = false,
                onClick = { showCategorizedSettingsDialog() }
            ),
            HeaderActionSpec(
                icon = M3Icon.CLOSE,
                isDanger = true,
                onClick = { closeCurrentSession() }
            )
        )
        val n = specs.size
        val btnH = dp(31)
        val baseW = dpF(35f)
        val outerR = btnH * 0.5f
        val innerR = dpF(5f)

        val frames = ArrayList<FrameLayout>(n)
        val bgs = ArrayList<GradientDrawable>(n)
        val icons = ArrayList<MaterialIconView>(n)
        val pressProg = FloatArray(n)
        val anims = arrayOfNulls<ValueAnimator>(n)

        val deltaW = FloatArray(n)
        fun updateHeaderGroupGeometry() {
            for (i in 0 until n) deltaW[i] = 0f
            val expMax = dpF(10f)
            for (i in 0 until n) {
                val p = pressProg[i]
                if (p <= 0.001f) continue
                val e = expMax * p
                when {
                    i > 0 && i < n - 1 -> {
                        deltaW[i] += e
                        deltaW[i - 1] -= e * 0.5f
                        deltaW[i + 1] -= e * 0.5f
                    }
                    i == 0 && n > 1 -> {
                        deltaW[0] += e
                        deltaW[1] -= e
                    }
                    i == n - 1 && n > 1 -> {
                        deltaW[n - 1] += e
                        deltaW[n - 2] -= e
                    }
                }
            }
            for (i in 0 until n) {
                val pSelf = pressProg[i]
                val restL = if (i == 0) outerR else innerR
                val restR = if (i == n - 1) outerR else innerR
                val m = safeClamp(pSelf, 0f, 1f)
                val curL = restL + (outerR - restL) * m
                val curR = restR + (outerR - restR) * m

                bgs[i].cornerRadii = floatArrayOf(curL, curL, curR, curR, curR, curR, curL, curL)
                val isClose = specs[i].isDanger
                val restFill = if (isClose) blendColor(uiSurfaceContainer, COLOR_ROOT_CONTAINER, 0.32f) else uiSurfaceContainer
                val activeFill = if (isClose) COLOR_ROOT_CONTAINER else uiAccentContainer
                bgs[i].setColor(blendColor(restFill, activeFill, m))

                val restTint = if (isClose) COLOR_PASTEL_RED else COLOR_TEXT_BRIGHT
                val activeTint = if (isClose) COLOR_PASTEL_RED else uiOnAccentContainer
                icons[i].tintColor = blendColor(restTint, activeTint, m)
                icons[i].invalidate()

                val wPx = (baseW + deltaW[i]).roundToInt().coerceAtLeast(dp(24))
                val lp = frames[i].layoutParams as LinearLayout.LayoutParams
                if (lp.width != wPx) {
                    lp.width = wPx
                    frames[i].layoutParams = lp
                }
            }
        }

        headerActionsUpdateTheme = {
            groupLayout.background = tonalBg(uiSurfaceLow, dp(22))
            (tabStrip.parent as? View)?.background = tonalBg(uiSurfaceLow, dp(22))
            updateHeaderGroupGeometry()
        }

        for (i in 0 until n) {
            val sp = specs[i]
            val restL = if (i == 0) outerR else innerR
            val restR = if (i == n - 1) outerR else innerR
            val bg = makeConnectedSegmentDrawable(uiSurfaceContainer, restL, restR)
            bgs.add(bg)

            val icView = MaterialIconView(
                this@TermuxActivity,
                icon = sp.icon,
                tintColor = if (sp.isDanger) COLOR_PASTEL_RED else COLOR_TEXT_BRIGHT,
                iconSizeDp = 18.5f,
                strokeWidthDp = 2.0f
            ).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    Gravity.CENTER
                )
            }
            icons.add(icView)

            var downMs = 0L
            fun animatePress(holding: Boolean) {
                anims[i]?.cancel()
                val startP = pressProg[i]
                val targetP = if (holding) 1f else 0f
                val anim = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = if (holding) 125L else 310L
                    interpolator = LinearInterpolator()
                    addUpdateListener { va ->
                        val t = (va.animatedValue as Float).coerceIn(0f, 1f)
                        val eased = if (holding) {
                            1f - (1f - t) * (1f - t)
                        } else {
                            1f - kotlin.math.exp(-3.5f * t) * kotlin.math.cos(5.8f * t)
                        }
                        pressProg[i] = (startP + (targetP - startP) * eased).coerceIn(0f, 1.25f)
                        updateHeaderGroupGeometry()
                    }
                }
                anims[i] = anim
                anim.start()
            }

            val releaseTask = Runnable { animatePress(false) }

            val frame = FrameLayout(this).apply {
                background = bg
                layoutParams = LinearLayout.LayoutParams(baseW.roundToInt(), btnH).apply {
                    setMargins(if (i > 0) dp(1) else 0, 0, if (i < n - 1) dp(1) else 0, 0)
                }
                addView(icView)
                setOnTouchListener { v, ev ->
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            v.removeCallbacks(releaseTask)
                            downMs = SystemClock.uptimeMillis()
                            triggerHaptic(0.85f)
                            animatePress(true)
                            false
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            val held = SystemClock.uptimeMillis() - downMs
                            if (held < 115L) {
                                v.postDelayed(releaseTask, (115L - held).coerceIn(40L, 110L))
                            } else {
                                releaseTask.run()
                            }
                            false
                        }
                        else -> false
                    }
                }
                setOnClickListener {
                    sp.onClick()
                }
                if (sp.onLongClick != null) {
                    setOnLongClickListener {
                        triggerHaptic(1.3f)
                        sp.onLongClick.invoke()
                        true
                    }
                }
            }
            frames.add(frame)
            groupLayout.addView(frame)
        }
        updateHeaderGroupGeometry()
        return groupLayout
    }

    // SSH Server Persistence (Android Keystore AES-256-GCM encryption for secrets) & C++26 Bridge
    private fun getOrCreateSshKeystoreKey(): javax.crypto.SecretKey? {
        return try {
            val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val alias = "mtermux_ssh_secrets_v1"
            (ks.getKey(alias, null) as? javax.crypto.SecretKey) ?: run {
                val kg = javax.crypto.KeyGenerator.getInstance(
                    android.security.keystore.KeyProperties.KEY_ALGORITHM_AES,
                    "AndroidKeyStore"
                )
                val spec = android.security.keystore.KeyGenParameterSpec.Builder(
                    alias,
                    android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                        android.security.keystore.KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                kg.init(spec)
                kg.generateKey()
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun encryptSshSecret(plain: String): String {
        if (plain.isEmpty() || plain.startsWith("encv1:")) return plain
        return try {
            val key = getOrCreateSshKeystoreKey() ?: return plain
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + ct.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ct, 0, combined, iv.size, ct.size)
            "encv1:" + android.util.Base64.encodeToString(combined, android.util.Base64.NO_WRAP)
        } catch (_: Throwable) {
            plain
        }
    }

    private fun decryptSshSecret(stored: String): String {
        if (!stored.startsWith("encv1:")) return stored
        return try {
            val key = getOrCreateSshKeystoreKey() ?: return ""
            val combined = android.util.Base64.decode(stored.removePrefix("encv1:"), android.util.Base64.NO_WRAP)
            if (combined.size <= 12) return ""
            val iv = combined.copyOfRange(0, 12)
            val ct = combined.copyOfRange(12, combined.size)
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, key, javax.crypto.spec.GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (_: Throwable) {
            ""
        }
    }

    private fun loadSshServers(): MutableList<SshServerProfile> {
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

    private fun saveSshServers(servers: List<SshServerProfile>) {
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

    private fun shellEscapeSingle(s: String): String {
        return "'" + s.replace("'", "'\"'\"'") + "'"
    }

    private fun buildSshCommandViaCpp26(server: SshServerProfile, withAskPass: Boolean): String {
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

    private fun connectToSshServerInTerminal(server: SshServerProfile, dlgToDismiss: Dialog? = null) {
        dlgToDismiss?.dismiss()
        createSession(false, runStartupCmd = false)
        val fullCmd = buildSshCommandViaCpp26(server, withAskPass = true) + "\n"
        terminalSurface.postDelayed({
            nativeSendText(fullCmd, false)
        }, 120L)
    }

    private fun runRemoteSftpViaCpp26(server: SshServerProfile, remoteShCommand: String): Pair<Boolean, String> {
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

    private fun formatSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    private fun formatTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return try {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(epochMs))
        } catch (_: Throwable) {
            ""
        }
    }

    private fun parseInstalledDpkgPackagesViaCpp26(): List<DpkgPackageInfo> {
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

    private fun showWorkspaceHubDialog(initialTab: Int = 0) {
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
            object : WindowInsetsAnimation.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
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

        val sessionsOuterPillView: View? = if (::tabOuterContainer.isInitialized) tabOuterContainer else (tabStrip.parent as? View)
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
                return LinearLayout(this@TermuxActivity).apply {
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
                            MaterialIconView(this@TermuxActivity, icon, tintCol, 17.5f, 2.0f).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                                    if (!label.isNullOrEmpty()) marginEnd = dp(5)
                                }
                            }
                        )
                    }
                    if (!label.isNullOrEmpty()) {
                        val tv = TextView(this@TermuxActivity).apply {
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
                val contentRow = LinearLayout(this@TermuxActivity).apply {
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
                                    Toast.makeText(this@TermuxActivity, tr("Скопировано в буфер", "Copied to clipboard"), Toast.LENGTH_SHORT).show()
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
                                    Toast.makeText(this@TermuxActivity, tr("Вырезано в буфер", "Cut to clipboard"), Toast.LENGTH_SHORT).show()
                                    rebuildUniversalTermPill(true)
                                    activeSftpPopulateRowsCallback?.invoke(null, lastRenderedEntries)
                                }
                            )
                        }
                        val trashBtn = LinearLayout(this@TermuxActivity).apply {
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
                                MaterialIconView(this@TermuxActivity, M3Icon.TRASH, COLOR_ROOT, 17.5f, 2.0f).apply {
                                    layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                                        if (trashConfirmExpanded) marginEnd = dp(5)
                                    }
                                }
                            )
                            if (trashConfirmExpanded) {
                                addView(TextView(this@TermuxActivity).apply {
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
                        val pkgTrashBtn = LinearLayout(this@TermuxActivity).apply {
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
                                MaterialIconView(this@TermuxActivity, M3Icon.TRASH, COLOR_ROOT, 17.5f, 2.0f).apply {
                                    layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                                        marginEnd = dp(5)
                                    }
                                }
                            )
                            addView(TextView(this@TermuxActivity).apply {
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
                        val termDrawerChip = LinearLayout(this@TermuxActivity).apply {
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
                                MaterialIconView(this@TermuxActivity, M3Icon.TERMINAL, uiOnAccentContainer, 18f, 2.0f).apply {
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
                        val srcHotbarOuter = FrameLayout(this@TermuxActivity).apply {
                            clipChildren = true
                            clipToPadding = true
                            layoutParams = LinearLayout.LayoutParams(0, pillInnerH, 1f).apply {
                                marginEnd = dp(3)
                            }
                        }
                        val srcSlidingPill = View(this@TermuxActivity).apply {
                            background = makeLiquidGlassPillDrawable(activePillColor, pillOuterR.roundToInt())
                            layoutParams = FrameLayout.LayoutParams(0, pillInnerH)
                        }
                        srcHotbarOuter.addView(srcSlidingPill)

                        val srcHotbarRow = LinearLayout(this@TermuxActivity).apply {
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
                            val ic = MaterialIconView(this@TermuxActivity, sIcon, uiOnAccentContainer, 15f, 2.0f).apply {
                                layoutParams = LinearLayout.LayoutParams(if (isSel) dp(15) else 0, dp(15)).apply {
                                    marginEnd = if (isSel) dp(4) else 0
                                }
                                alpha = if (isSel) 1f else 0f
                            }
                            val tv = TextView(this@TermuxActivity).apply {
                                text = sLbl
                                setSingleLine(true)
                                setTextColor(if (isSel) COLOR_TEXT_BRIGHT else COLOR_TEXT_DIM)
                                typeface = Typeface.DEFAULT_BOLD
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f)
                            }
                            val box = LinearLayout(this@TermuxActivity).apply {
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
                                                Toast.makeText(this@TermuxActivity, tr("Сначала добавьте SSH-сервер во вкладке SSH", "Add an SSH server in the SSH tab first"), Toast.LENGTH_SHORT).show()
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

                        val termBackIcon = MaterialIconView(this@TermuxActivity, M3Icon.TERMINAL, uiOnAccentContainer, 18f, 2.0f).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply {
                                marginEnd = dp(5)
                            }
                        }
                        val termBackLabel = TextView(this@TermuxActivity).apply {
                            text = tr("Терминал", "Terminal")
                            setSingleLine(true)
                            setTextColor(uiOnAccentContainer)
                            typeface = Typeface.DEFAULT_BOLD
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        }
                        var swipeStartX = 0f
                        var swipeTriggered = false
                        val termBackChip = LinearLayout(this@TermuxActivity).apply {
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
                        addView(MaterialIconView(this@TermuxActivity, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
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
                        addView(MaterialIconView(this@TermuxActivity, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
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
                    addView(MaterialIconView(this@TermuxActivity, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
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
                        addView(MaterialIconView(this@TermuxActivity, M3Icon.KEY, uiAccent, 26f, 2.15f))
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
                        addView(MaterialIconView(this@TermuxActivity, M3Icon.UPLOAD, uiAccent, 26f, 2.15f))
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
                                                Toast.makeText(this@TermuxActivity, tr("Импортирован ключ: ${dst.name}", "Imported key: ${dst.name}"), Toast.LENGTH_SHORT).show()
                                                rebuildVaultList()
                                            }
                                        } else {
                                            val staged = nativeStageKeyOrParseFileZillaXml(content, false)
                                            safeRunOnUiThread {
                                                if (staged.isNotEmpty()) {
                                                    Toast.makeText(this@TermuxActivity, tr("Ключ добавлен в хранилище", "Key staged in vault"), Toast.LENGTH_SHORT).show()
                                                    rebuildVaultList()
                                                } else {
                                                    Toast.makeText(this@TermuxActivity, tr("Файл не содержит приватного SSH-ключа", "File is not a private SSH key"), Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }
                                    } catch (e: Throwable) {
                                        safeRunOnUiThread {
                                            Toast.makeText(this@TermuxActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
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
                            addView(MaterialIconView(this@TermuxActivity, M3Icon.FOLDER_OPEN, uiOnAccentContainer, 20f, 2.0f))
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
                                addView(MaterialIconView(this@TermuxActivity, M3Icon.KEY, uiAccent, 25f, 2.1f))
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
                                    addView(MaterialIconView(this@TermuxActivity, M3Icon.KEY, uiAccent, 20f, 2.05f))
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
                                        MaterialIconView(this@TermuxActivity, icon, txtCol, 15.5f, 2.0f).apply {
                                            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply {
                                                marginEnd = dp(5)
                                            }
                                        }
                                    )
                                    addView(TextView(this@TermuxActivity).apply {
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
                    addView(MaterialIconView(this@TermuxActivity, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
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
                            addView(MaterialIconView(this@TermuxActivity, icon, uiAccent, 20f, 2.0f))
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
                                                        Toast.makeText(this@TermuxActivity, tr("Ключ id_ed25519 создан и выбран", "Key id_ed25519 generated & selected"), Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(this@TermuxActivity, "Error: $pathOrErr", Toast.LENGTH_LONG).show()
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
                                    addView(MaterialIconView(this@TermuxActivity, M3Icon.KEY, uiAccent, 20f, 2.0f))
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
                                            Toast.makeText(this@TermuxActivity, tr("Импортирован профиль из $fileName", "Imported profile from $fileName"), Toast.LENGTH_SHORT).show()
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
                                            Toast.makeText(this@TermuxActivity, tr("Ключ сохранён в хранилище: $stagedPath", "Key saved in vault: $stagedPath"), Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        safeRunOnUiThread {
                                            Toast.makeText(this@TermuxActivity, tr("Не удалось распознать приватный ключ", "Unrecognized private key format"), Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            } catch (e: Throwable) {
                                safeRunOnUiThread {
                                    Toast.makeText(this@TermuxActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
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
                        addView(MaterialIconView(this@TermuxActivity, M3Icon.SERVER, uiAccent, 26f, 2.1f))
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
                            addView(MaterialIconView(this@TermuxActivity, M3Icon.SERVER, uiAccent, 21f, 2.0f))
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
                            addView(MaterialIconView(this@TermuxActivity, M3Icon.MORE_VERT, COLOR_TEXT_BRIGHT, 19.5f))
                            attachSmoothPressAnimation(this, 0.90f)
                            setOnClickListener {
                                triggerHaptic(0.85f)
                                val (mDlg, mSheet) = createExpressiveDialog(390)
                                mSheet.addView(TextView(this@TermuxActivity).apply {
                                    text = srv.label
                                    setTextColor(COLOR_TEXT_BRIGHT)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
                                    typeface = Typeface.DEFAULT_BOLD
                                    setPadding(dp(4), 0, dp(4), dp(2))
                                })
                                mSheet.addView(TextView(this@TermuxActivity).apply {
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
                                    val row = LinearLayout(this@TermuxActivity).apply {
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
                                        FrameLayout(this@TermuxActivity).apply {
                                            background = tonalBg(
                                                if (isDel) COLOR_ROOT_CONTAINER else uiAccentContainer,
                                                dp(10)
                                            )
                                            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                                                marginEnd = dp(12)
                                            }
                                            addView(
                                                MaterialIconView(
                                                    this@TermuxActivity,
                                                    act.first,
                                                    if (isDel) COLOR_ROOT else uiAccent,
                                                    18.5f,
                                                    2.0f
                                                )
                                            )
                                        }
                                    )
                                    row.addView(TextView(this@TermuxActivity).apply {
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
                            this@TermuxActivity,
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
                        addView(TextView(this@TermuxActivity).apply {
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
                                pSheet.addView(TextView(this@TermuxActivity).apply {
                                    text = tr("Перейти по пути (поддерживается root /)", "Go to path (supports root /)")
                                    setTextColor(COLOR_TEXT_BRIGHT)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                                    typeface = Typeface.DEFAULT_BOLD
                                    setPadding(0, 0, 0, dp(8))
                                })
                                val pathEt = EditText(this@TermuxActivity).apply {
                                    setText(activePathStr)
                                    setTextColor(COLOR_TEXT_BRIGHT)
                                    typeface = Typeface.MONOSPACE
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                                    setSingleLine(true)
                                    background = tonalBg(uiSurfaceLow, dp(12))
                                    setPadding(dp(12), dp(9), dp(12), dp(9))
                                }
                                pSheet.addView(pathEt)
                                val bRow = LinearLayout(this@TermuxActivity).apply {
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
                            this@TermuxActivity,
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
                                    Toast.makeText(this@TermuxActivity, "chmod $octal: ${item.name}", Toast.LENGTH_SHORT).show()
                                    refreshSftpListInPlace(false, null)
                                }
                            }.start()
                        } else {
                            Thread {
                                runRemoteSftpViaCpp26(srv, "chmod $octal -- ${shellEscapeSingle(item.path)}")
                                safeRunOnUiThread {
                                    Toast.makeText(this@TermuxActivity, "chmod $octal: ${item.name}", Toast.LENGTH_SHORT).show()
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
                                    Toast.makeText(this@TermuxActivity, tr("Сохранено: ${dst.absolutePath}", "Saved: ${dst.absolutePath}"), Toast.LENGTH_SHORT).show()
                                } else {
                                    Thread {
                                        nativeExecLocalRootCmd("cp -f -- ${shellEscapeSingle(item.path)} ${shellEscapeSingle(dst.absolutePath)}")
                                        safeRunOnUiThread {
                                            Toast.makeText(this@TermuxActivity, tr("Сохранено: ${dst.absolutePath}", "Saved: ${dst.absolutePath}"), Toast.LENGTH_SHORT).show()
                                        }
                                    }.start()
                                }
                            } catch (e: Throwable) {
                                Toast.makeText(this@TermuxActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(this@TermuxActivity, tr("Скачивание ${item.name}…", "Downloading ${item.name}…"), Toast.LENGTH_SHORT).show()
                            Thread {
                                val (ok, out) = runRemoteSftpViaCpp26(srv, "base64 -- ${shellEscapeSingle(item.path)}")
                                safeRunOnUiThread {
                                    if (ok) {
                                        try {
                                            val cleanB64 = out.replace("\\s".toRegex(), "")
                                            val bytes = android.util.Base64.decode(cleanB64, android.util.Base64.DEFAULT)
                                            dst.writeBytes(bytes)
                                            Toast.makeText(this@TermuxActivity, tr("Сохранено: ${dst.absolutePath}", "Saved: ${dst.absolutePath}"), Toast.LENGTH_LONG).show()
                                        } catch (e: Throwable) {
                                            Toast.makeText(this@TermuxActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        Toast.makeText(this@TermuxActivity, "SSH error: ${out.take(120)}", Toast.LENGTH_LONG).show()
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
                            addView(MaterialIconView(this@TermuxActivity, pa.first, uiAccent, 17.5f, 2.0f))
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
                            this@TermuxActivity,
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
                        Toast.makeText(this@TermuxActivity, tr("Загрузка изображения…", "Loading image…"), Toast.LENGTH_SHORT).show()
                        Thread {
                            val (ok, rawB64) = runRemoteSftpViaCpp26(srv, "head -c 12582912 -- ${shellEscapeSingle(targetItem.path)} | base64")
                            val bytes = if (ok) {
                                try { android.util.Base64.decode(rawB64.trim(), android.util.Base64.DEFAULT) } catch (_: Throwable) { ByteArray(0) }
                            } else ByteArray(0)
                            safeRunOnUiThread {
                                if (ok && bytes.isNotEmpty()) {
                                    openImageViewerSubPage(targetItem.name, "${srv.label}:${targetItem.path}", bytes)
                                } else {
                                    Toast.makeText(this@TermuxActivity, tr("Не удалось загрузить изображение", "Failed to load image"), Toast.LENGTH_SHORT).show()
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
                                            Toast.makeText(this@TermuxActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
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
                            Toast.makeText(this@TermuxActivity, tr("Загрузка файла…", "Loading file…"), Toast.LENGTH_SHORT).show()
                            Thread {
                                val (ok, content) = runRemoteSftpViaCpp26(srv, "head -c 262144 -- ${shellEscapeSingle(item.path)}")
                                safeRunOnUiThread {
                                    if (ok) {
                                        openCodeViewerAndEditorSubPage(item.name, "${srv.label}:${item.path}", content) { updated ->
                                            Toast.makeText(this@TermuxActivity, tr("Сохранение…", "Saving…"), Toast.LENGTH_SHORT).show()
                                            Thread {
                                                val b64 = android.util.Base64.encodeToString(updated.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                                                val (sOk, sErr) = runRemoteSftpViaCpp26(
                                                    srv,
                                                    "printf '%s' ${shellEscapeSingle(b64)} | base64 -d > ${shellEscapeSingle(item.path)}"
                                                )
                                                safeRunOnUiThread {
                                                    if (sOk) {
                                                        Toast.makeText(this@TermuxActivity, tr("Сохранено на ${srv.label}", "Saved on ${srv.label}"), Toast.LENGTH_SHORT).show()
                                                        refreshSftpListInPlace(true, null)
                                                    } else {
                                                        Toast.makeText(this@TermuxActivity, "Error: ${sErr.take(120)}", Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            }.start()
                                        }
                                    } else {
                                        Toast.makeText(this@TermuxActivity, "SSH error: ${content.take(120)}", Toast.LENGTH_LONG).show()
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
                    rSheet.addView(TextView(this@TermuxActivity).apply {
                        text = tr("Переименовать", "Rename")
                        setTextColor(COLOR_TEXT_BRIGHT)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
                        setPadding(0, 0, 0, dp(8))
                    })
                    val rEt = EditText(this@TermuxActivity).apply {
                        setText(item.name)
                        setTextColor(COLOR_TEXT_BRIGHT)
                        typeface = Typeface.MONOSPACE
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                        setSingleLine(true)
                        background = tonalBg(uiSurfaceLow, dp(12))
                        setPadding(dp(12), dp(9), dp(12), dp(9))
                    }
                    rSheet.addView(rEt)
                    val bRow = LinearLayout(this@TermuxActivity).apply {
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
                        Toast.makeText(this@TermuxActivity, tr("Архив создан: $createdName", "Archived: $createdName"), Toast.LENGTH_SHORT).show()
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
                                Toast.makeText(this@TermuxActivity, tr("Распаковано: ${item.name}", "Extracted: ${item.name}"), Toast.LENGTH_SHORT).show()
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
                                    this@TermuxActivity,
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
                            addView(MaterialIconView(this@TermuxActivity, M3Icon.FOLDER, uiAccent, 21f, 2.0f))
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
                            addView(MaterialIconView(this@TermuxActivity, M3Icon.SERVER, COLOR_PASTEL_RED, 24f, 2.05f))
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
                            val itemIconView = MaterialIconView(this@TermuxActivity, iconType, iconTint, 20.5f, 2.0f)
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
                                    addView(MaterialIconView(this@TermuxActivity, M3Icon.MORE_VERT, COLOR_TEXT_DIM, 19.5f))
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
                            Toast.makeText(this@TermuxActivity, tr("Недопустимое имя", "Invalid name"), Toast.LENGTH_SHORT).show()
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
                    addView(MaterialIconView(this@TermuxActivity, M3Icon.UPLOAD, uiAccent, 26f, 2.15f))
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
                                        Toast.makeText(this@TermuxActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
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
                        addView(MaterialIconView(this@TermuxActivity, M3Icon.FOLDER_OPEN, uiOnAccentContainer, 21f, 2.1f))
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
                                    Toast.makeText(this@TermuxActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        rCard.addView(
                            FrameLayout(this).apply {
                                background = tonalBg(uiSurfaceContainer, dp(10))
                                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                                    marginEnd = dp(12)
                                }
                                addView(MaterialIconView(this@TermuxActivity, M3Icon.FILE, uiAccent, 18f, 2.0f))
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
                    this@TermuxActivity,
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
                    val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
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
                        addView(MaterialIconView(this@TermuxActivity, M3Icon.CLOSE, COLOR_TEXT_DIM, 16f, 2.0f))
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
                        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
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
                addView(MaterialIconView(this@TermuxActivity, M3Icon.REFRESH, uiAccent, 21f, 2.15f))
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

                    val infoCol = LinearLayout(this@TermuxActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = dp(10)
                        }
                    }
                    infoCol.addView(TextView(this@TermuxActivity).apply {
                        text = "${pkg.name} (${pkg.version})"
                        setSingleLine(true)
                        setTextColor(COLOR_TEXT_BRIGHT)
                        typeface = Typeface.DEFAULT_BOLD
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    })
                    infoCol.addView(TextView(this@TermuxActivity).apply {
                        text = "${formatSize(pkg.sizeKb * 1024L)} • ${pkg.description}"
                        setSingleLine(true)
                        setTextColor(COLOR_TEXT_DIM)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        setPadding(0, dp(2), 0, 0)
                    })
                    addView(infoCol)

                    if (allowDelete) {
                        val tBtn = FrameLayout(this@TermuxActivity).apply {
                            background = tonalBg(COLOR_ROOT_CONTAINER, dp(12))
                            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
                            visibility = if (selectedPackageNames.isEmpty()) View.VISIBLE else View.GONE
                            addView(MaterialIconView(this@TermuxActivity, M3Icon.TRASH, COLOR_PASTEL_RED, 19.5f, 2.0f))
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

    internal fun syncModifierButtons(mask: Int) {
        val ctrl = ctrlLocked || (mask and 1) != 0
        val alt = altLocked || (mask and 2) != 0
        for (btn in modifierButtons) {
            val tag = btn.tag as? String ?: continue
            val isLocked = (tag == "CTRL" && ctrlLocked) || (tag == "ALT" && altLocked)
            val isActive = (tag == "CTRL" && ctrl) || (tag == "ALT" && alt)
            val bg = btn.background as? GradientDrawable
            when {
                isLocked -> {
                    btn.setTextColor(uiOnAccent)
                    bg?.setColor(uiAccent)
                }
                isActive -> {
                    btn.setTextColor(uiOnAccentContainer)
                    bg?.setColor(uiAccentContainer)
                }
                else -> {
                    btn.setTextColor(COLOR_TEXT_BRIGHT)
                    bg?.setColor(uiSurfaceContainer)
                }
            }
        }
        for (updater in extraKeyRowUpdaters) {
            updater()
        }
    }

    internal fun createSession(asRoot: Boolean, runStartupCmd: Boolean = true) {
        if (nativeInitAndPollBootstrap(applicationInfo.nativeLibraryDir) != 2) return
        terminalSurface.stopTextSelection()
        val rows = max(5, terminalSurface.rows)
        val cols = max(10, terminalSurface.cols)
        nativeNewSession(
            asRoot,
            rows,
            cols,
            terminalSurface.cellWidth.roundToInt(),
            terminalSurface.cellHeight.roundToInt()
        )
        rebuildTabs()
        terminalSurface.resetScrollAndBlink()
        terminalSurface.invalidateAllRows()
        if (!asRoot && runStartupCmd) {
            val startup = prefs.getString(KEY_LOCAL_STARTUP_CMD, "")?.trim().orEmpty()
            if (startup.isNotEmpty()) {
                terminalSurface.postDelayed({
                    nativeSendText("$startup\n", false)
                }, 140L)
            }
        }
    }

    private var prevSessionCountForTabs: Int = 1
    internal var splitScreenEnabled: Boolean = false
    internal var splitTopSessionIdx: Int = 0
    internal var splitBottomSessionIdx: Int = 1
    internal var splitVerticalRatio: Float = 0.50f

    internal fun toggleSplitScreenMode(preferredSecondIdx: Int = -1) {
        terminalSurface.stopTextSelection()
        if (splitScreenEnabled) {
            splitScreenEnabled = false
            terminalSurface.syncSize(forceResize = true)
            rebuildTabs()
            terminalSurface.invalidateAllRows()
            Toast.makeText(
                this,
                tr("Двухоконный терминал выключен", "Split-screen terminal disabled"),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        if (nativeGetSessionCount() < 2) {
            createSession(false, runStartupCmd = true)
        }
        val cnt = nativeGetSessionCount()
        if (cnt < 2) return
        val curActive = nativeGetActiveIndex().coerceIn(0, cnt - 1)
        if (preferredSecondIdx in 0 until cnt && preferredSecondIdx != curActive) {
            splitTopSessionIdx = curActive
            splitBottomSessionIdx = preferredSecondIdx
        } else if (curActive == 0) {
            splitTopSessionIdx = 0
            splitBottomSessionIdx = 1
        } else {
            splitTopSessionIdx = 0
            splitBottomSessionIdx = curActive
        }
        splitScreenEnabled = true
        terminalSurface.syncSize(forceResize = true)
        rebuildTabs()
        terminalSurface.invalidateAllRows()
        Toast.makeText(
            this,
            tr("Двухоконный терминал: Сессия ${splitTopSessionIdx + 1} (Верх) и Сессия ${splitBottomSessionIdx + 1} (Низ)", "Split-screen: Session ${splitTopSessionIdx + 1} (Top) & Session ${splitBottomSessionIdx + 1} (Bottom)"),
            Toast.LENGTH_SHORT
        ).show()
    }

    internal fun swapSplitScreenPanes() {
        if (!splitScreenEnabled || nativeGetSessionCount() < 2) return
        val tmp = splitTopSessionIdx
        splitTopSessionIdx = splitBottomSessionIdx
        splitBottomSessionIdx = tmp
        terminalSurface.syncSize(forceResize = true)
        rebuildTabs()
        terminalSurface.invalidateAllRows()
    }

    internal fun closeCurrentSession() {
        val active = nativeGetActiveIndex()
        if (active < 0) {
            finish()
            return
        }
        terminalSurface.stopTextSelection()
        val countBefore = nativeGetSessionCount()
        if (countBefore <= 1) {
            val rem = nativeCloseSession(active)
            if (rem <= 0) finish()
            return
        }

        val closedIdx = active
        val closedWasRoot = nativeIsSessionRoot(closedIdx)
        val closedLabel = (if (closedWasRoot) "# " else "$ ") + (closedIdx + 1)

        val rem = nativeCloseSession(active)
        if (rem <= 0) {
            finish()
        } else {
            if (rem < 2 && splitScreenEnabled) {
                splitScreenEnabled = false
            }
            val newActive = nativeGetActiveIndex()
            if (newActive >= 0) {
                terminalSurface.lastObservedRootState = nativeIsSessionRoot(newActive)
            }
            terminalSurface.triggerSessionSwitchAnim()
            terminalSurface.syncSize(forceResize = true)
            rebuildTabs(
                closedTabIndex = closedIdx,
                closedTabWasRoot = closedWasRoot,
                closedTabText = closedLabel
            )
            terminalSurface.invalidateAllRows()
        }
    }

    private fun showTabContextMenu(tabIndex: Int) {
        if (nativeGetSessionCount() > tabIndex && nativeGetActiveIndex() != tabIndex) {
            nativeSwitchSession(tabIndex)
            terminalSurface.lastObservedRootState = nativeIsSessionRoot(tabIndex)
            terminalSurface.triggerSessionSwitchAnim()
            terminalSurface.syncSize()
            rebuildTabs()
            terminalSurface.invalidateAllRows()
        }
        val (mDlg, mSheet) = createExpressiveDialog(360)
        mSheet.addView(TextView(this).apply {
            text = tr("Сессия ${tabIndex + 1}", "Session ${tabIndex + 1}")
            setTextColor(COLOR_TEXT_BRIGHT)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setPadding(dp(4), 0, dp(4), dp(12))
        })
        val actions = ArrayList<Triple<M3Icon, String, () -> Unit>>()
        actions.add(
            Triple(
                M3Icon.SPLIT_SCREEN,
                if (splitScreenEnabled) tr("Выключить двухоконный режим", "Disable split-screen")
                else tr("Двухоконный терминал (Split)", "Split-screen terminal")
            ) {
                toggleSplitScreenMode()
            }
        )
        if (splitScreenEnabled && nativeGetSessionCount() >= 2) {
            actions.add(
                Triple(M3Icon.SWAP_VERT, tr("Поменять окна местами", "Swap split panes")) {
                    swapSplitScreenPanes()
                }
            )
        }
        actions.add(Triple(M3Icon.COPY, tr("Вставить из буфера", "Paste from clipboard")) { pasteFromClipboard() })
        actions.add(Triple(M3Icon.FILE, tr("История вывода", "Transcript history")) { terminalSurface.showTranscriptCopyDialog() })
        actions.add(Triple(M3Icon.REFRESH, tr("Очистить экран (Ctrl+L)", "Clear screen (Ctrl+L)")) { dispatchExtraKeyWithHoldSupport("CTRL+L") })
        actions.add(Triple(M3Icon.TRASH, tr("Закрыть сессию", "Close session")) { closeCurrentSession() })
        for ((idx, act) in actions.withIndex()) {
            val isDel = (act.first == M3Icon.TRASH)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = segmentedCardBg(idx, actions.size, uiSurfaceLow, 0, 18f, 4f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = if (idx < actions.lastIndex) dp(2) else 0
                }
                attachSmoothPressAnimation(this, 0.98f)
                setOnClickListener {
                    triggerHaptic(0.85f)
                    mDlg.dismiss()
                    act.third()
                }
            }
            row.addView(
                FrameLayout(this).apply {
                    background = tonalBg(if (isDel) COLOR_ROOT_CONTAINER else uiAccentContainer, dp(10))
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                        marginEnd = dp(12)
                    }
                    addView(MaterialIconView(this@TermuxActivity, act.first, if (isDel) COLOR_ROOT else uiAccent, 18.5f, 2.0f))
                }
            )
            row.addView(TextView(this).apply {
                text = act.second
                setTextColor(if (isDel) COLOR_ROOT else COLOR_TEXT_BRIGHT)
                typeface = if (isDel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            })
            mSheet.addView(row)
        }
        mDlg.show()
    }

    internal fun rebuildTabs(
        closedTabIndex: Int = -1,
        closedTabWasRoot: Boolean = false,
        closedTabText: String = ""
    ) {
        if (!::tabSlidingIndicator.isInitialized) return
        (tabStrip.tag as? ValueAnimator)?.cancel()
        tabSlidingIndicator.visibility = View.GONE

        if (closedTabIndex >= 0) {
            prevSessionRootStates.clear()
        }
        val rawCount = nativeGetSessionCount()
        val count = max(1, rawCount)
        val active = safeClampInt(if (rawCount > 0) nativeGetActiveIndex() else 0, 0, count - 1)
        val fromIdx = safeClampInt(prevActiveSessionIdx, 0, count - 1)
        val countChanged = (count != prevSessionCountForTabs)
        val switchedSession = (fromIdx != active) || (closedTabIndex >= 0) || countChanged
        prevActiveSessionIdx = active
        prevSessionCountForTabs = count

        tabStrip.removeAllViews()
        val tabViews = ArrayList<TextView>(count)
        val tabBgs = ArrayList<GradientDrawable>(count)
        val tabIsRootArr = BooleanArray(count)
        val rootColorProg = FloatArray(count)
        val rootChangedIndices = ArrayList<Int>()
        val pressProg = FloatArray(count)
        val pressAnims = arrayOfNulls<ValueAnimator>(count)
        val switchProg = FloatArray(count) { idx -> if (idx == active) 1f else 0f }

        val isSplit = splitScreenEnabled && count >= 2
        val tabH = dp(31)
        val outerR = tabH * 0.5f
        val innerR = dpF(5f)
        val inactiveTabW = if (isSplit) dpF(56f) else dpF(46f)
        val activeTabW = if (isSplit) dpF(70f) else dpF(60f)
        val deltaW = FloatArray(count)

        var ghostClosingTab: TextView? = null
        var ghostClosingProg: Float = if (closedTabIndex >= 0) 1f else 0f

        fun updateSessionTabsBentoGeometry() {
            for (i in 0 until count) deltaW[i] = 0f
            val holdExpMax = dpF(12f)
            for (i in 0 until count) {
                val p = pressProg[i]
                if (p <= 0.001f) continue
                val e = holdExpMax * p
                when {
                    i > 0 && i < count - 1 -> {
                        deltaW[i] += e
                        deltaW[i - 1] -= e * 0.5f
                        deltaW[i + 1] -= e * 0.5f
                    }
                    i == 0 && count > 1 -> {
                        deltaW[0] += e
                        deltaW[1] -= e
                    }
                    i == count - 1 && count > 1 -> {
                        deltaW[count - 1] += e
                        deltaW[count - 2] -= e
                    }
                    else -> {
                        deltaW[i] += e
                    }
                }
            }

            for (i in 0 until count) {
                val selF = safeClamp(switchProg[i], 0f, 1f)
                val pSelf = pressProg[i]
                val rProg = safeClamp(rootColorProg[i], 0f, 1f)

                val baseW = inactiveTabW + (activeTabW - inactiveTabW) * selF
                val wPx = (baseW + deltaW[i]).roundToInt().coerceAtLeast(dp(32))

                val scrollX = if (::tabScroll.isInitialized) tabScroll.scrollX else 0
                val viewportW = if (::tabScroll.isInitialized && tabScroll.width > 0) tabScroll.width else 99999
                val tvCur = tabViews[i]
                val isLeftmostVisible = (i == 0 && (ghostClosingTab == null || closedTabIndex > 0 || ghostClosingProg < 0.1f)) ||
                    (count > 4 && tvCur.width > 0 && tvCur.left <= scrollX + dp(6) && tvCur.right > scrollX + dp(4))
                val isRightmostVisible = (i == count - 1 && (ghostClosingTab == null || closedTabIndex <= count - 1 || ghostClosingProg < 0.1f)) ||
                    (count > 4 && tvCur.width > 0 && tvCur.right >= scrollX + viewportW - dp(6) && tvCur.left < scrollX + viewportW - dp(4))

                val restL = if (isLeftmostVisible) outerR else innerR
                val restR = if (isRightmostVisible) outerR else innerR
                val pillMorph = safeClamp(max(selF, pSelf), 0f, 1f)
                val curL = restL + (outerR - restL) * pillMorph
                val curR = restR + (outerR - restR) * pillMorph

                val activeFill = blendColor(uiAccentContainer, COLOR_ROOT_CONTAINER, rProg)
                val inactiveFill = blendColor(uiSurfaceHigh, blendColor(uiSurfaceHigh, COLOR_ROOT_CONTAINER, 0.42f), rProg)
                val colorT = safeClamp(max(selF, pSelf * 0.85f), 0f, 1f)
                val fillCol = blendColor(inactiveFill, activeFill, colorT)
                val activeTxtCol = blendColor(uiOnAccentContainer, COLOR_ROOT, rProg)
                val inactiveTxtCol = blendColor(COLOR_TEXT_BRIGHT, COLOR_ROOT, rProg * 0.75f)
                val txtCol = blendColor(inactiveTxtCol, activeTxtCol, safeClamp(max(selF, pSelf), 0f, 1f))

                val bg = tabBgs[i]
                bg.setColor(fillCol)
                bg.cornerRadii = floatArrayOf(curL, curL, curR, curR, curR, curR, curL, curL)

                val tv = tabViews[i]
                tv.setTextColor(txtCol)
                val splitSpan = tv.tag as? M3SplitPaneIconSpan
                if (splitSpan != null) {
                    splitSpan.accentColor = txtCol
                    splitSpan.isFocusedPane = (selF > 0.45f)
                    tv.invalidate()
                }
                val pressSquash = safeClamp(pSelf, 0f, 1f)
                tv.scaleY = (1f - 0.05f * pressSquash).coerceIn(0.90f, 1.04f)
                val lp = tv.layoutParams as LinearLayout.LayoutParams
                if (lp.width != wPx) {
                    lp.width = wPx
                    tv.layoutParams = lp
                }
            }

            val ghost = ghostClosingTab
            if (ghost != null) {
                val gF = safeClamp(ghostClosingProg, 0f, 1f)
                val gW = (activeTabW * gF).roundToInt().coerceAtLeast(0)
                val gMargin = (dpF(1f) * gF).roundToInt()
                ghost.alpha = safeClamp(gF * 1.15f - 0.15f, 0f, 1f)
                ghost.scaleX = 0.75f + 0.25f * gF
                ghost.scaleY = 0.75f + 0.25f * gF
                val glp = ghost.layoutParams as LinearLayout.LayoutParams
                glp.width = gW
                glp.marginStart = gMargin
                glp.marginEnd = gMargin
                ghost.layoutParams = glp
            }
        }

        for (i in 0 until count) {
            val idx = i
            val isRoot = if (rawCount > 0) nativeIsSessionRoot(i) else false
            tabIsRootArr[i] = isRoot
            val prevRoot = prevSessionRootStates[i]
            prevSessionRootStates[i] = isRoot
            if (prevRoot != null && prevRoot != isRoot && !countChanged && closedTabIndex < 0) {
                rootColorProg[i] = if (isRoot) 0f else 1f
                rootChangedIndices.add(i)
            } else {
                rootColorProg[i] = if (isRoot) 1f else 0f
            }
            val bg = makeConnectedSegmentDrawable(uiSurfaceContainer, outerR, outerR)
            tabBgs.add(bg)

            var downMs = 0L
            fun animateTabHold(holding: Boolean) {
                pressAnims[idx]?.cancel()
                val startP = pressProg[idx]
                val targetP = if (holding) 1f else 0f
                val anim = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = if (holding) 125L else 360L
                    interpolator = LinearInterpolator()
                    addUpdateListener { va ->
                        val t = safeClamp(va.animatedValue as Float, 0f, 1f)
                        val eased = if (holding) {
                            1f - (1f - t) * (1f - t)
                        } else {
                            1f - kotlin.math.exp(-3.3f * t) * kotlin.math.cos(6.2f * t)
                        }
                        pressProg[idx] = safeClamp(startP + (targetP - startP) * eased, 0f, 1.25f)
                        updateSessionTabsBentoGeometry()
                    }
                }
                pressAnims[idx] = anim
                anim.start()
            }

            val releaseTask = Runnable { animateTabHold(false) }

            val isSplitTop = splitScreenEnabled && count >= 2 && (i == splitTopSessionIdx)
            val isSplitBot = splitScreenEnabled && count >= 2 && (i == splitBottomSessionIdx)
            val isSplitTab = isSplitTop || isSplitBot

            val tabText = (if (isRoot) "# " else "$ ") + (i + 1)
            val tab = TextView(this).apply {
                gravity = Gravity.CENTER
                setSingleLine(true)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setPadding(dp(6), 0, dp(6), 0)
                background = bg
                if (isSplitTab) {
                    val density = resources.displayMetrics.density
                    val iconSpan = M3SplitPaneIconSpan(
                        isTopPane = isSplitTop,
                        accentColor = if (i == active) uiOnAccentContainer else COLOR_TEXT_BRIGHT,
                        isFocusedPane = (i == active),
                        density = density
                    )
                    val sb = SpannableStringBuilder("￼$tabText")
                    sb.setSpan(iconSpan, 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    text = sb
                    tag = iconSpan
                } else {
                    text = tabText
                    tag = null
                }
                layoutParams = LinearLayout.LayoutParams(
                    if (i == active) activeTabW.roundToInt() else inactiveTabW.roundToInt(),
                    tabH
                ).apply {
                    setMargins(dp(1), 0, dp(1), 0)
                }

                setOnTouchListener { v, ev ->
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            v.removeCallbacks(releaseTask)
                            downMs = SystemClock.uptimeMillis()
                            triggerHaptic(0.85f)
                            animateTabHold(true)
                            false
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            val held = SystemClock.uptimeMillis() - downMs
                            if (held < 120L) {
                                v.postDelayed(releaseTask, safeClamp((120L - held).toFloat(), 40f, 110f).toLong())
                            } else {
                                releaseTask.run()
                            }
                            false
                        }
                        else -> false
                    }
                }

                setOnClickListener {
                    if (nativeGetSessionCount() > idx) {
                        terminalSurface.stopTextSelection()
                        if (splitScreenEnabled && nativeGetSessionCount() >= 2 && idx != splitTopSessionIdx && idx != splitBottomSessionIdx) {
                            if (nativeGetActiveIndex() == splitTopSessionIdx) {
                                splitTopSessionIdx = idx
                            } else {
                                splitBottomSessionIdx = idx
                            }
                        }
                        if (nativeGetActiveIndex() == idx) {
                            terminalSurface.resetScrollAndBlink()
                        } else {
                            nativeSwitchSession(idx)
                            terminalSurface.lastObservedRootState = nativeIsSessionRoot(idx)
                            terminalSurface.triggerSessionSwitchAnim()
                            terminalSurface.syncSize(forceResize = true)
                            rebuildTabs()
                            terminalSurface.invalidateAllRows()
                        }
                    }
                }
                setOnLongClickListener {
                    if (nativeGetSessionCount() > idx) {
                        triggerHaptic(1.3f)
                        showTabContextMenu(idx)
                    }
                    true
                }
            }
            tabViews.add(tab)
            tabStrip.addView(tab)
        }

        // If a session was just closed, insert a collapsing ghost tab at closedTabIndex so it shrinks
        // simultaneously while the newly active tab expands in a single smooth animation!
        if (closedTabIndex >= 0) {
            val ghostFill = if (closedTabWasRoot) COLOR_ROOT_CONTAINER else uiAccentContainer
            val ghostTxt = if (closedTabWasRoot) COLOR_ROOT else uiOnAccentContainer
            val ghostBg = makeConnectedSegmentDrawable(ghostFill, outerR, outerR)
            val ghostTv = TextView(this).apply {
                text = closedTabText
                gravity = Gravity.CENTER
                setSingleLine(true)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTextColor(ghostTxt)
                setPadding(dp(6), 0, dp(6), 0)
                background = ghostBg
                layoutParams = LinearLayout.LayoutParams(activeTabW.roundToInt(), tabH).apply {
                    setMargins(dp(1), 0, dp(1), 0)
                }
            }
            ghostClosingTab = ghostTv
            val insertIdx = safeClampInt(closedTabIndex, 0, tabStrip.childCount)
            tabStrip.addView(ghostTv, insertIdx)
        }

        if (switchedSession && active in 0 until count) {
            val animateOldActive = (closedTabIndex < 0 && fromIdx in 0 until count && fromIdx != active)
            if (animateOldActive) {
                switchProg[fromIdx] = 1f
            }
            switchProg[active] = 0f
            updateSessionTabsBentoGeometry()
            // Monotonic cubic deceleration (no overshoot/inertia on neighboring sessions!)
            val switchAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 250L
                interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                addUpdateListener { va ->
                    val t = safeClamp(va.animatedValue as Float, 0f, 1f)
                    val smoothCollapse = 1f - t
                    switchProg[active] = t
                    if (animateOldActive) {
                        switchProg[fromIdx] = 1f - t
                    }
                    if (closedTabIndex >= 0) {
                        ghostClosingProg = smoothCollapse
                    }
                    updateSessionTabsBentoGeometry()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        val g = ghostClosingTab
                        if (g != null) {
                            tabStrip.removeView(g)
                            ghostClosingTab = null
                            ghostClosingProg = 0f
                            updateSessionTabsBentoGeometry()
                        }
                        tabStrip.tag = null
                    }
                })
            }
            tabStrip.tag = switchAnim
            switchAnim.start()
        } else if (rootChangedIndices.isNotEmpty()) {
            updateSessionTabsBentoGeometry()
            val rootAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 380L
                interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                addUpdateListener { va ->
                    val t = safeClamp(va.animatedValue as Float, 0f, 1f)
                    for (rIdx in rootChangedIndices) {
                        val targetRoot = tabIsRootArr[rIdx]
                        rootColorProg[rIdx] = if (targetRoot) t else (1f - t)
                    }
                    updateSessionTabsBentoGeometry()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        tabStrip.tag = null
                    }
                })
            }
            tabStrip.tag = rootAnim
            rootAnim.start()
        } else {
            updateSessionTabsBentoGeometry()
        }

        // Enforce 4-session maximum width on the outer capsule frame!
        if (::tabOuterContainer.isInitialized && ::tabScroll.isInitialized) {
            tabOuterContainer.background = tonalBg(uiSurfaceLow, dp(22))
            val fourSessionsInnerW = (3f * (inactiveTabW + dpF(2f)) + (activeTabW + dpF(2f))).roundToInt()
            val scrollLp = tabScroll.layoutParams as FrameLayout.LayoutParams
            val desiredScrollW = if (count > 4) fourSessionsInnerW else ViewGroup.LayoutParams.WRAP_CONTENT
            if (scrollLp.width != desiredScrollW) {
                scrollLp.width = desiredScrollW
                tabScroll.layoutParams = scrollLp
            }
            tabScroll.setOnScrollChangeListener { _, _, _, _, _ ->
                updateSessionTabsBentoGeometry()
            }
            // Smoothly snap to nearest tab boundary when user finishes scrolling > 4 sessions
            tabScroll.setOnTouchListener { _, ev ->
                if (count > 4 && (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL)) {
                    tabScroll.postDelayed({
                        val sx = tabScroll.scrollX
                        var bestLeft = 0
                        var bestDist = Int.MAX_VALUE
                        for (tv in tabViews) {
                            val d = abs(tv.left - dp(1) - sx)
                            if (d < bestDist) {
                                bestDist = d
                                bestLeft = (tv.left - dp(1)).coerceAtLeast(0)
                            }
                        }
                        tabScroll.smoothScrollTo(bestLeft, 0)
                    }, 45L)
                }
                false
            }
        }

        tabStrip.post {
            val targetView = tabViews.getOrNull(active) ?: return@post
            if (::tabScroll.isInitialized && count > 4) {
                val startIdx = (active - 2).coerceIn(0, max(0, count - 4))
                val snapTarget = tabViews.getOrNull(startIdx)
                val targetScrollX = ((snapTarget?.left ?: targetView.left) - dp(1)).coerceAtLeast(0)
                tabScroll.smoothScrollTo(targetScrollX, 0)
                tabScroll.postDelayed({ updateSessionTabsBentoGeometry() }, 60L)
            } else if (::tabScroll.isInitialized) {
                tabScroll.scrollTo(0, 0)
                updateSessionTabsBentoGeometry()
            }
        }
    }

    internal fun copyToClipboard(text: String?, showToast: Boolean, isSensitive: Boolean = false) {
        if (text.isNullOrEmpty()) return
        val cm = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText("Termux", text)
        if (isSensitive) {
            clip.description.extras = android.os.PersistableBundle().apply {
                putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        cm.setPrimaryClip(clip)
        if (showToast) {
            Toast.makeText(this, tr("Скопировано", "Copied"), Toast.LENGTH_SHORT).show()
        }
    }

    internal fun pasteFromClipboard() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = cm.primaryClip ?: return
        if (clip.itemCount == 0) return
        val text = clip.getItemAt(0).coerceToText(this)
        if (!text.isNullOrEmpty()) {
            terminalSurface.pasteTextNatively(text.toString())
            rearmLockedModifiersIfNeeded()
            terminalSurface.resetScrollAndBlink()
        }
    }

    internal fun hasClipboardText(): Boolean {
        val cm = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        if (!cm.hasPrimaryClip()) return false
        val desc = cm.primaryClipDescription ?: return true
        return desc.hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_PLAIN) ||
            desc.hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_HTML) ||
            desc.mimeTypeCount > 0
    }

    private fun pillBg(fill: Int, stroke: Int, radiusPx: Int, strokeWidthPx: Int = -1): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radiusPx.toFloat()
            val w = if (strokeWidthPx > 0) strokeWidthPx else max(1, dp(1))
            setStroke(w, stroke)
        }
    }

    /**
     * Material 3 Expressive Segmented Shape (ListItemDefaults.segmentedShapes):
     * Top item: 22dp top corners, 4dp bottom corners.
     * Middle item: 4dp all corners.
     * Bottom item: 4dp top corners, 22dp bottom corners.
     * Single item: 22dp all corners.
     */
    private fun segmentedCardBg(
        index: Int,
        total: Int,
        fill: Int = COLOR_CARD_BG,
        stroke: Int = 0,
        outerRadiusDp: Float = 22f,
        innerRadiusDp: Float = 4f
    ): GradientDrawable {
        val outer = dpF(outerRadiusDp)
        val inner = dpF(innerRadiusDp)
        val topR = if (index <= 0) outer else inner
        val botR = if (index >= total - 1) outer else inner
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadii = floatArrayOf(topR, topR, topR, topR, botR, botR, botR, botR)
            if (stroke != 0) {
                setStroke(max(1, dp(1)), stroke)
            }
        }
    }

    internal fun dp(v: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            v.toFloat(),
            resources.displayMetrics
        ).roundToInt()
    }

    internal fun dpF(v: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            v,
            resources.displayMetrics
        )
    }

    private fun requestHighRefreshRate() {
        val d = display ?: return
        val best = d.supportedModes.maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply {
            preferredDisplayModeId = best.modeId
        }
    }

    private fun startForegroundKeepAlive() {
        try {
            startForegroundService(Intent(this, KeepAliveService::class.java))
        } catch (_: Throwable) {
        }
    }

    // Terminal Surface (VS Code Cursor Animations + Gboard Pre-Delete & Paste)
    inner class TerminalSurface(context: Context) : View(context) {

        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val graphicPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val wavePath = Path()
        private val cursorRectF = RectF()

        private var baseTypeface: Typeface
        private var boldTypeface: Typeface
        private var italicTypeface: Typeface
        private var boldItalicTypeface: Typeface

        internal var cellWidth = 18f
        internal var cellHeight = 36f
        private var cellBaseline = 28f
        internal var fontScale = prefs.getFloat(KEY_FONT_SCALE, 1.0f).coerceIn(0.45f, 3.0f)
        internal var lineSpacingPct = prefs.getInt(KEY_LINE_SPACING_PCT, 100).coerceIn(85, 135)

        internal var rows = 24
        internal var cols = 80
        internal var scrollOffset = 0
        private var scrollAccum = 0f

        private var activityResumed = true
        internal var cursorShapePref = prefs.getInt(KEY_CURSOR_SHAPE, DEFAULT_CURSOR_SHAPE)
        internal var cursorBlinkStyle = prefs.getInt(KEY_CURSOR_BLINK_STYLE, DEFAULT_CURSOR_BLINK_STYLE)
        internal var cursorAlphaPct = prefs.getInt(KEY_CURSOR_ALPHA_PCT, DEFAULT_CURSOR_ALPHA_PCT).coerceIn(15, 100)
        internal var cursorRadiusTenths = prefs.getInt(KEY_CURSOR_RADIUS_TENTHS, DEFAULT_CURSOR_RADIUS_TENTHS).coerceIn(0, 60)
        internal var cursorFadeMs = prefs.getInt(KEY_CURSOR_FADE_MS, DEFAULT_CURSOR_FADE_MS).coerceIn(200, 1200)
        internal var cursorSmoothMove = prefs.getBoolean(KEY_CURSOR_SMOOTH_MOVE, DEFAULT_CURSOR_SMOOTH_MOVE)
        internal var cursorGlideMs = prefs.getInt(KEY_CURSOR_GLIDE_MS, DEFAULT_CURSOR_GLIDE_MS).coerceIn(30, 220)

        private var cursorBlinkOn = true
        private var lastInputTimeMs = SystemClock.uptimeMillis()
        internal var lastObservedRootState: Boolean = false
        private var sessionSwitchAnimProg: Float = 1f
        private var sessionSwitchAnimator: ValueAnimator? = null

        internal fun triggerSessionSwitchAnim() {
            sessionSwitchAnimator?.cancel()
            sessionSwitchAnimProg = 0f
            sessionSwitchAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 200L
                interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                addUpdateListener { va ->
                    sessionSwitchAnimProg = va.animatedValue as Float
                    postInvalidateOnAnimation()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        sessionSwitchAnimProg = 1f
                        postInvalidateOnAnimation()
                    }
                })
                start()
            }
        }

        // VS Code Smooth Caret Interpolation State
        private var animCursorX = 0f
        private var animCursorY = 0f
        private var cursorPosInitialized = false
        private var lastCursorFrameNs = 0L

        // Selection Handle Auto-Scroll State (never cancelled by ACTION_MOVE jitter!)
        private var isDraggingSelectionHandle = false
        private var isAutoScrollRunning = false
        private var lastDragTouchX = 0f
        private var lastDragTouchY = 0f

        private val bgRunsBuf = IntArray(512 * 3)
        private val glyphRunsBuf = IntArray(1024 * 4)
        private val charBuf = CharArray(2)
        private val selGeomBuf = FloatArray(14)

        private var rowNodes: Array<RenderNode?>? = null
        private var rowNodesValid: BooleanArray? = null
        private var cachedScrollOffset = Int.MIN_VALUE

        private var actionMode: ActionMode? = null
        private val handleRadiusPx = dpF(6.5f)
        private val handleInnerRadiusPx = dpF(4.7f)
        private val handleStemWidthPx = dpF(2.2f)

        private val gestureDetector: GestureDetector
        private val scaleDetector: ScaleGestureDetector

        private val stepBlinkRunnable = object : Runnable {
            override fun run() {
                if (!activityResumed || cursorBlinkStyle != 3) return
                if (scrollOffset == 0 && !nativeIsSelectingText()) {
                    cursorBlinkOn = !cursorBlinkOn
                    postInvalidateOnAnimation()
                }
                postDelayed(this, cursorFadeMs.toLong())
            }
        }

        private val flingScroller = OverScroller(context)
        private val flingRunnable = object : Runnable {
            override fun run() {
                if (!flingScroller.computeScrollOffset()) return
                val maxSb = nativeGetActiveScrollback()
                val minSb = -max(0, rows - 2)
                val targetOffset = safeClampInt((flingScroller.currY / max(1f, cellHeight)).roundToInt(), minSb, max(0, maxSb))
                if (targetOffset != scrollOffset) {
                    val prevOffset = scrollOffset
                    scrollOffset = targetOffset
                    if (scrollOffset > 1 && scrollOffset > prevOffset) {
                        setExtraKeysScrollHidden(true)
                    } else if (scrollOffset < prevOffset || scrollOffset <= 0) {
                        setExtraKeysScrollHidden(false)
                    }
                    actionMode?.invalidateContentRect()
                    invalidateAllRows()
                }
                if (!flingScroller.isFinished) {
                    postOnAnimation(this)
                }
            }
        }

        private val selectionAutoScrollRunnable = object : Runnable {
            override fun run() {
                if (!isDraggingSelectionHandle || !nativeIsSelectingText()) {
                    isAutoScrollRunning = false
                    return
                }
                val topEdgeTrigger = computeGridTopOffsetPx() + cellHeight * 1.6f
                val botEdgeTrigger = height.toFloat() - computeTotalBottomOcclusionPx() - cellHeight * 1.6f
                var delta = 0
                if (lastDragTouchY < topEdgeTrigger) {
                    val overRatio = ((topEdgeTrigger - lastDragTouchY) / max(1f, cellHeight)).coerceAtLeast(0f)
                    delta = (2 + (overRatio * 1.25f).toInt()).coerceIn(2, 6)
                } else if (lastDragTouchY > botEdgeTrigger) {
                    val overRatio = ((lastDragTouchY - botEdgeTrigger) / max(1f, cellHeight)).coerceAtLeast(0f)
                    delta = -(2 + (overRatio * 1.25f).toInt()).coerceIn(2, 6)
                }
                if (delta != 0) {
                    val maxSb = nativeGetActiveScrollback()
                    val newOffset = safeClampInt(scrollOffset + delta, 0, max(0, maxSb))
                    scrollOffset = newOffset
                    val effTopY = computeEffectiveRow0Y()
                    nativeOnSelectionTouchPx(
                        MotionEvent.ACTION_MOVE,
                        scrollOffset,
                        lastDragTouchX,
                        lastDragTouchY.coerceIn(0f, max(1f, height.toFloat() - 1f)) - effTopY,
                        cellWidth,
                        cellHeight,
                        width.toFloat(),
                        (height.toFloat() - effTopY).coerceAtLeast(cellHeight * 2f),
                        handleRadiusPx
                    )
                    invalidateAllRows()
                    postDelayed(this, 20L)
                } else {
                    isAutoScrollRunning = false
                }
            }
        }

        init {
            isFocusable = true
            isFocusableInTouchMode = true
            defaultFocusHighlightEnabled = false
            setBackgroundColor(COLOR_AMOLED_BG)

            baseTypeface = Typeface.MONOSPACE
            boldTypeface = Typeface.MONOSPACE
            italicTypeface = Typeface.MONOSPACE
            boldItalicTypeface = Typeface.MONOSPACE
            reloadTerminalFont()
            graphicPaint.style = Paint.Style.FILL

            updateMetrics(false)
            scheduleBlinkLoop()

            gestureDetector = GestureDetector(
                context,
                object : GestureDetector.SimpleOnGestureListener() {
                    override fun onDown(e: MotionEvent): Boolean {
                        if (!flingScroller.isFinished) {
                            flingScroller.abortAnimation()
                            removeCallbacks(flingRunnable)
                        }
                        return true
                    }

                    override fun onSingleTapUp(e: MotionEvent): Boolean {
                        if (nativeIsSelectingText()) {
                            stopTextSelection()
                            return true
                        }
                        requestFocus()
                        val imm = context.getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.showSoftInput(this@TerminalSurface, 0)

                        val modes = nativeGetModesMask()
                        if ((modes and 8) != 0) {
                            val col = (e.x / cellWidth).toInt() + 1
                            val row = (e.y / cellHeight).toInt() + 1
                            nativeSendMouse(0, col, row, true)
                            nativeSendMouse(0, col, row, false)
                        }
                        return true
                    }

                    override fun onLongPress(e: MotionEvent) {
                        if (scaleDetector.isInProgress) return
                        triggerHaptic(1.35f)
                        val effTopY = computeEffectiveRow0Y()
                        val col = (e.x / cellWidth).toInt().coerceIn(0, max(0, cols - 1))
                        val row = kotlin.math.floor(((e.y - effTopY) / cellHeight).toDouble()).toInt()
                        nativeStartTextSelection(scrollOffset, col, row)
                        if (copyOnSelect) {
                            val selTxt = nativeGetSelectedText()
                            if (selTxt.isNotEmpty()) copyToClipboard(selTxt, false)
                        }
                        showColorOsFloatingActionMode()
                        invalidateAllRows()
                    }

                    override fun onScroll(
                        e1: MotionEvent?,
                        e2: MotionEvent,
                        distanceX: Float,
                        distanceY: Float
                    ): Boolean {
                        if (scaleDetector.isInProgress) return false
                        scrollAccum += distanceY
                        val deltaRows = (scrollAccum / cellHeight).toInt()
                        if (deltaRows != 0) {
                            scrollAccum -= deltaRows * cellHeight
                            val maxSb = nativeGetActiveScrollback()
                            // Allow negative scrollOffset down to -(rows - 2) so the last line can be scrolled all the way to the top!
                            val minSb = -max(0, rows - 2)
                            scrollOffset = safeClampInt(scrollOffset - deltaRows, minSb, max(0, maxSb))
                            // Auto-hide extra keys bar when scrolling up into history, restore when scrolling back down
                            if (deltaRows < 0 && scrollOffset > 1) {
                                setExtraKeysScrollHidden(true)
                            } else if (deltaRows > 0 || scrollOffset <= 0) {
                                setExtraKeysScrollHidden(false)
                            }
                            actionMode?.invalidateContentRect()
                            invalidateAllRows()
                        }
                        return true
                    }

                    override fun onFling(
                        e1: MotionEvent?,
                        e2: MotionEvent,
                        velocityX: Float,
                        velocityY: Float
                    ): Boolean {
                        if (scaleDetector.isInProgress || nativeIsSelectingText()) return false
                        if (abs(velocityY) < 120f) return false
                        val maxSb = nativeGetActiveScrollback()
                        val minSb = -max(0, rows - 2)
                        val startY = (scrollOffset * cellHeight).roundToInt()
                        val minY = (minSb * cellHeight).roundToInt()
                        val maxY = (max(0, maxSb) * cellHeight).roundToInt()
                        flingScroller.abortAnimation()
                        removeCallbacks(flingRunnable)
                        flingScroller.fling(0, startY, 0, velocityY.roundToInt(), 0, 0, minY, maxY)
                        postOnAnimation(flingRunnable)
                        return true
                    }
                }
            )

            scaleDetector = ScaleGestureDetector(
                context,
                object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                        stopTextSelection()
                        return true
                    }

                    override fun onScale(detector: ScaleGestureDetector): Boolean {
                        val prevScale = fontScale
                        fontScale = (fontScale * detector.scaleFactor).coerceIn(0.45f, 3.0f)
                        if (abs(fontScale - prevScale) > 0.004f) {
                            updateMetrics(false)
                            cursorPosInitialized = false
                            syncSize()
                        }
                        return true
                    }

                    override fun onScaleEnd(detector: ScaleGestureDetector) {
                        prefs.edit().putFloat(KEY_FONT_SCALE, fontScale).apply()
                        updateMetrics(true)
                        cursorPosInitialized = false
                        syncSize()
                    }
                }
            )
        }

        internal fun reloadTerminalFont() {
            val preset = prefs.getInt(KEY_FONT_PRESET, 2)
            val customPath = prefs.getString(KEY_CUSTOM_FONT_PATH, "") ?: ""
            val ligs = prefs.getBoolean(KEY_FONT_LIGATURES, false)

            baseTypeface = try {
                when (preset) {
                    0 -> Typeface.DEFAULT // Android System UI Default Font
                    1 -> Typeface.MONOSPACE // Android System Monospace Font
                    2 -> Typeface.Builder(context.assets, "fonts/JetBrainsMono.ttf")
                        .setFontVariationSettings("'wght' 400")
                        .build() ?: Typeface.createFromAsset(context.assets, "fonts/JetBrainsMono.ttf")
                    3 -> Typeface.Builder(context.assets, "fonts/JetBrainsMono.ttf")
                        .setFontVariationSettings("'wght' 300")
                        .build() ?: Typeface.createFromAsset(context.assets, "fonts/JetBrainsMono.ttf")
                    4 -> Typeface.Builder(context.assets, "fonts/JetBrainsMono.ttf")
                        .setFontVariationSettings("'wght' 500")
                        .build() ?: Typeface.createFromAsset(context.assets, "fonts/JetBrainsMono.ttf")
                    5 -> Typeface.Builder(context.assets, "fonts/JetBrainsMono.ttf")
                        .setFontVariationSettings("'wght' 600")
                        .build() ?: Typeface.createFromAsset(context.assets, "fonts/JetBrainsMono.ttf")
                    6 -> Typeface.Builder(context.assets, "fonts/JetBrainsMono.ttf")
                        .setFontVariationSettings("'wght' 700")
                        .build() ?: Typeface.create(Typeface.createFromAsset(context.assets, "fonts/JetBrainsMono.ttf"), Typeface.BOLD)
                    7 -> {
                        val f = File(customPath)
                        if (f.exists() && f.isFile && f.length() > 4096) {
                            Typeface.createFromFile(f)
                        } else {
                            Typeface.createFromAsset(context.assets, "fonts/JetBrainsMono.ttf")
                        }
                    }
                    else -> Typeface.createFromAsset(context.assets, "fonts/JetBrainsMono.ttf")
                }
            } catch (_: Throwable) {
                Typeface.MONOSPACE
            }
            boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
            italicTypeface = Typeface.create(baseTypeface, Typeface.ITALIC)
            boldItalicTypeface = Typeface.create(baseTypeface, Typeface.BOLD_ITALIC)
            textPaint.typeface = baseTypeface
            textPaint.fontFeatureSettings = if (ligs) "'liga' 1, 'calt' 1" else "'liga' 0, 'calt' 0"
            if (width > 0 && height > 0) {
                updateMetrics(true)
                syncSize()
            }
        }

        internal fun setCustomFontScale(newScale: Float) {
            fontScale = newScale.coerceIn(0.45f, 3.0f)
            updateMetrics(true)
            syncSize()
        }

        private fun scheduleBlinkLoop() {
            removeCallbacks(stepBlinkRunnable)
            cursorBlinkOn = true
            lastInputTimeMs = SystemClock.uptimeMillis()
            if (activityResumed && cursorBlinkStyle == 3) {
                postDelayed(stepBlinkRunnable, cursorFadeMs.toLong())
            }
            postInvalidateOnAnimation()
        }

        internal fun onActivityResume() {
            activityResumed = true
            scheduleBlinkLoop()
            postDelayed({ syncInputConnectionWithGrid() }, 30L)
        }

        internal fun onActivityPause() {
            activityResumed = false
            removeCallbacks(stepBlinkRunnable)
            removeCallbacks(selectionAutoScrollRunnable)
            isDraggingSelectionHandle = false
            isAutoScrollRunning = false
            stopTextSelection()
        }

        internal fun showTranscriptCopyDialog() {
            val fullText = nativeGetTranscriptText()
            val tv = TextView(context).apply {
                text = fullText.ifEmpty { tr("Буфер пуст.", "Buffer is empty.") }
                setTextIsSelectable(true)
                typeface = Typeface.MONOSPACE
                setTextColor(COLOR_TEXT_BRIGHT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(dp(16), dp(12), dp(16), dp(12))
            }
            val scroll = ScrollView(context).apply {
                addView(tv)
            }
            AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(tr("История сессии", "Session history"))
                .setView(scroll)
                .setPositiveButton(tr("Копировать всё", "Copy all")) { _, _ ->
                    copyToClipboard(fullText, true)
                }
                .setNeutralButton(tr("Вставить", "Paste")) { _, _ ->
                    pasteFromClipboard()
                }
                .setNegativeButton(tr("Закрыть", "Close"), null)
                .show()
        }

        private fun showColorOsFloatingActionMode() {
            actionMode?.finish()
            val callback = object : ActionMode.Callback2() {
                override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
                    val show = MenuItem.SHOW_AS_ACTION_IF_ROOM or MenuItem.SHOW_AS_ACTION_WITH_TEXT
                    menu.add(Menu.NONE, ITEM_COPY, Menu.NONE, tr("Копировать", "Copy")).setShowAsAction(show)
                    menu.add(Menu.NONE, ITEM_PASTE, Menu.NONE, tr("Вставить", "Paste"))
                        .setEnabled(hasClipboardText())
                        .setShowAsAction(show)
                    menu.add(Menu.NONE, ITEM_SELECT_ALL, Menu.NONE, tr("Выбрать всё", "Select all")).setShowAsAction(show)
                    menu.add(Menu.NONE, ITEM_SHARE, Menu.NONE, tr("Поделиться", "Share"))
                        .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
                    return true
                }

                override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean {
                    menu.findItem(ITEM_PASTE)?.isEnabled = hasClipboardText()
                    return true
                }

                override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
                    when (item.itemId) {
                        ITEM_COPY -> {
                            copyToClipboard(nativeGetSelectedText(), true)
                            stopTextSelection()
                        }
                        ITEM_PASTE -> {
                            stopTextSelection()
                            pasteFromClipboard()
                        }
                        ITEM_SELECT_ALL -> {
                            nativeSelectAll(scrollOffset)
                            invalidateAllRows()
                            actionMode?.invalidateContentRect()
                        }
                        ITEM_SHARE -> {
                            val selected = nativeGetSelectedText()
                            stopTextSelection()
                            if (selected.isNotEmpty()) {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, selected)
                                }
                                startActivity(Intent.createChooser(sendIntent, tr("Поделиться", "Share")))
                            }
                        }
                    }
                    return true
                }

                override fun onDestroyActionMode(mode: ActionMode) {}

                override fun onGetContentRect(mode: ActionMode, view: View, outRect: Rect) {
                    val effTopY = computeEffectiveRow0Y()
                    if (nativeGetSelectionGeometryPx(
                            scrollOffset,
                            cellWidth,
                            cellHeight,
                            width.toFloat(),
                            (height.toFloat() - effTopY).coerceAtLeast(cellHeight * 2f),
                            handleRadiusPx,
                            selGeomBuf
                        )
                    ) {
                        outRect.set(
                            selGeomBuf[10].roundToInt(),
                            (selGeomBuf[11] + effTopY).roundToInt().coerceIn(0, max(1, height)),
                            selGeomBuf[12].roundToInt(),
                            (selGeomBuf[13] + effTopY).roundToInt().coerceIn(1, max(1, height))
                        )
                    } else {
                        outRect.set(0, 0, width, height)
                    }
                }
            }
            actionMode = startActionMode(callback, ActionMode.TYPE_FLOATING)
        }

        internal fun stopTextSelection(): Boolean {
            removeCallbacks(selectionAutoScrollRunnable)
            isDraggingSelectionHandle = false
            isAutoScrollRunning = false
            actionMode?.finish()
            actionMode = null
            if (!nativeIsSelectingText()) return false
            val stopped = nativeStopTextSelection()
            invalidateAllRows()
            return stopped
        }

        internal fun isSelectingText(): Boolean = nativeIsSelectingText()

        private fun updateMetrics(forceRebuildCache: Boolean) {
            val px = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                13.5f * fontScale,
                resources.displayMetrics
            )
            textPaint.textSize = px
            textPaint.typeface = baseTypeface
            val fm = textPaint.fontMetrics
            cellWidth = max(6f, textPaint.measureText("M"))
            val rawHeight = ceil((fm.descent - fm.ascent + fm.leading).toDouble()).toFloat()
            cellHeight = max(12f, rawHeight * (lineSpacingPct / 100f))
            val extraPad = (cellHeight - rawHeight) * 0.5f
            cellBaseline = -fm.ascent + extraPad
            if (forceRebuildCache) {
                rowNodes = null
                rowNodesValid = null
            }
        }

        internal fun computeTotalBottomOcclusionPx(): Float {
            val baseLift = if (currentExtraKeysImeLiftPx > 0f) {
                currentExtraKeysImeLiftPx
            } else {
                max(currentSysNavBottomPx, currentImeBottomPx).toFloat() + (if (!isImeCurrentlyOpen) dpF(14f) else 0f)
            }
            val extraH = if (::extraKeysRoot.isInitialized && extraKeysRoot.visibility == View.VISIBLE) {
                (extraKeysRoot.height.takeIf { it > 0 } ?: dp(41)).toFloat()
            } else 0f
            return baseLift + extraH
        }

        internal fun resetScrollAndBlink() {
            if (!flingScroller.isFinished) {
                flingScroller.abortAnimation()
                removeCallbacks(flingRunnable)
            }
            scrollOffset = 0
            if (isExtraKeysScrollHidden) {
                setExtraKeysScrollHidden(false)
            }
            scheduleBlinkLoop()
            invalidateAllRows()
        }

        internal fun invalidateAllRows() {
            rowNodesValid?.fill(false)
            cachedMaxScrollback = nativeGetActiveScrollback()
            postInvalidateOnAnimation()
        }

        internal fun computeGridTopOffsetPx(): Float {
            val statusTop = currentStatusBarTopPx.takeIf { it > 0 } ?: dp(32)
            val hdrBottom = if (::headerBar.isInitialized && headerBar.bottom > 0) {
                headerBar.bottom
            } else {
                statusTop + dp(46)
            }
            return hdrBottom.toFloat()
        }

        internal fun computeEffectiveRow0Y(): Float {
            val gridTopOffPx = computeGridTopOffsetPx()
            val overscrollUpPx = if (scrollOffset < 0) (-scrollOffset) * cellHeight else 0f
            val cursorStateForPan = nativeGetCursorState()
            val curCursorRow = if (cursorStateForPan >= 0) (cursorStateForPan ushr 16) and 0x1FFF else 0
            val cursorBottomY = gridTopOffPx + (curCursorRow + 1) * cellHeight
            val activeBottomLimitY = (height.toFloat() - computeTotalBottomOcclusionPx()).coerceAtLeast(gridTopOffPx + cellHeight)
            val imeGlidePanPx = if (scrollOffset == 0 && height > 0 && cursorBottomY > activeBottomLimitY) {
                cursorBottomY - activeBottomLimitY
            } else {
                0f
            }
            return gridTopOffPx - (overscrollUpPx + imeGlidePanPx)
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            syncSize()
        }

        internal var splitTopRows: Int = 12
        internal var splitBotRows: Int = 12
        private var isDraggingSplitDivider: Boolean = false
        private var splitDividerDownAction: Int = 0 // 0 = drag, 1 = swap, 2 = close, 3 = top chip, 4 = bot chip
        private var splitFocusAnimProg: Float = 1f // 0f = Top pane focused, 1f = Bottom pane focused
        private var lastObservedSplitFocusTop: Boolean? = null
        private var splitFocusAnimator: ValueAnimator? = null
        private val splitCornerPath = Path()

        internal fun isDualPaneActive(): Boolean {
            val cnt = nativeGetSessionCount()
            if (cnt < 2) {
                if (splitScreenEnabled) splitScreenEnabled = false
                return false
            }
            return splitScreenEnabled
        }

        private fun normalizeSplitSessionIndices() {
            val cnt = nativeGetSessionCount()
            if (cnt < 2) return
            splitTopSessionIdx = splitTopSessionIdx.coerceIn(0, cnt - 1)
            splitBottomSessionIdx = splitBottomSessionIdx.coerceIn(0, cnt - 1)
            if (splitTopSessionIdx == splitBottomSessionIdx) {
                splitBottomSessionIdx = (splitTopSessionIdx + 1) % cnt
            }
            val active = nativeGetActiveIndex()
            if (active in 0 until cnt && active != splitTopSessionIdx && active != splitBottomSessionIdx) {
                splitBottomSessionIdx = active
            }
            val nowTopFocused = (nativeGetActiveIndex() == splitTopSessionIdx)
            val prevTop = lastObservedSplitFocusTop
            if (prevTop == null) {
                lastObservedSplitFocusTop = nowTopFocused
                splitFocusAnimProg = if (nowTopFocused) 0f else 1f
            } else if (prevTop != nowTopFocused) {
                lastObservedSplitFocusTop = nowTopFocused
                splitFocusAnimator?.cancel()
                val startP = splitFocusAnimProg
                val targetP = if (nowTopFocused) 0f else 1f
                splitFocusAnimator = ValueAnimator.ofFloat(startP, targetP).apply {
                    duration = 280L
                    interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
                    addUpdateListener { va ->
                        splitFocusAnimProg = (va.animatedValue as Float).coerceIn(0f, 1f)
                        postInvalidateOnAnimation()
                    }
                    start()
                }
            }
        }

        internal fun computeSplitBounds(): FloatArray {
            val topOff = computeGridTopOffsetPx()
            val activeBotY = (height - computeTotalBottomOcclusionPx())
                .coerceAtLeast(topOff + cellHeight * 4f + dpF(36f))
            val divH = dpF(34f)
            val usableH = (activeBotY - topOff - divH).coerceAtLeast(cellHeight * 4f)
            val ratio = splitVerticalRatio.coerceIn(0.25f, 0.75f)
            val topPaneH = (usableH * ratio).coerceAtLeast(cellHeight * 2f)
            val divTopY = topOff + topPaneH
            val divBotY = divTopY + divH
            return floatArrayOf(topOff, divTopY, divTopY, divBotY, divBotY, activeBotY)
        }

        internal fun syncSizeForUnoccludedHeight() {
            val w = width
            val h = height
            if (w <= 0 || h <= 0 || isDualPaneActive()) return
            val topOff = computeGridTopOffsetPx()
            val extraH = if (::extraKeysRoot.isInitialized && extraKeysRoot.visibility == View.VISIBLE) {
                (extraKeysRoot.height.takeIf { it > 0 } ?: dp(41)).toFloat()
            } else 0f
            val closedBottom = currentSysNavBottomPx.toFloat() + dpF(14f) + extraH
            val usableGridH = (h.toFloat() - topOff - closedBottom).coerceAtLeast(cellHeight * 2f)
            val newCols = max(4, (w / cellWidth).toInt())
            val newRows = max(2, (usableGridH / cellHeight).toInt())
            if (newCols != cols || newRows != rows || rowNodes == null || rowNodes?.size != newRows) {
                cols = newCols
                rows = newRows
                rowNodes = arrayOfNulls(rows)
                rowNodesValid = BooleanArray(rows)
                nativeResizeActive(rows, cols, cellWidth.roundToInt(), cellHeight.roundToInt())
            }
        }

        internal fun syncSize(forceResize: Boolean = false) {
            val w = width
            val h = height
            if (w <= 0 || h <= 0) return
            val totalBottomOcclusion = computeTotalBottomOcclusionPx()
            val topOff = computeGridTopOffsetPx()

            if (isDualPaneActive()) {
                normalizeSplitSessionIndices()
                val splitLeftInset = dpF(10f)
                val newCols = max(4, ((w - splitLeftInset) / cellWidth).toInt())
                val b = computeSplitBounds()
                val newTopRows = max(2, ((b[1] - b[0]) / cellHeight).toInt())
                val newBotRows = max(2, ((b[5] - b[4]) / cellHeight).toInt())
                val changed = (newCols != cols || newTopRows != splitTopRows || newBotRows != splitBotRows)
                cols = newCols
                splitTopRows = newTopRows
                splitBotRows = newBotRows
                rows = if (nativeGetActiveIndex() == splitTopSessionIdx) newTopRows else newBotRows
                if (changed || forceResize) {
                    rowNodesValid?.fill(false)
                    nativeResizeSessionAt(
                        splitTopSessionIdx,
                        newTopRows,
                        cols,
                        cellWidth.roundToInt(),
                        cellHeight.roundToInt()
                    )
                    nativeResizeSessionAt(
                        splitBottomSessionIdx,
                        newBotRows,
                        cols,
                        cellWidth.roundToInt(),
                        cellHeight.roundToInt()
                    )
                }
                postInvalidateOnAnimation()
                return
            }
            val newCols = max(4, (w / cellWidth).toInt())
            val usableGridH = (h.toFloat() - topOff - totalBottomOcclusion).coerceAtLeast(cellHeight * 2f)
            val newRows = max(2, (usableGridH / cellHeight).toInt())
            val changed = (newCols != cols || newRows != rows)
            cols = newCols
            rows = newRows
            if (changed || rowNodes == null || rowNodes?.size != rows) {
                rowNodes = arrayOfNulls(rows)
                rowNodesValid = BooleanArray(rows)
                nativeResizeActive(rows, cols, cellWidth.roundToInt(), cellHeight.roundToInt())
            } else if (forceResize) {
                rowNodesValid?.fill(false)
                nativeResizeActive(rows, cols, cellWidth.roundToInt(), cellHeight.roundToInt())
            }
            postInvalidateOnAnimation()
        }

        private var bootstrapReady = false
        private var cachedMaxScrollback = 0
        private val bootPolyPath = Path()

        override fun onDraw(canvas: Canvas) {
            bgPaint.color = COLOR_AMOLED_BG
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

            if (!bootstrapReady) {
                val bootState = nativeInitAndPollBootstrap(applicationInfo.nativeLibraryDir)
                if (bootState != 2) {
                    val w = width.toFloat()
                    val h = height.toFloat()
                    val cx = w * 0.5f
                    val cy = h * 0.46f
                    val cardW = min(w - dpF(40f), dpF(330f)).coerceAtLeast(dpF(240f))
                    val cardH = dpF(216f)
                    val cardLeft = cx - cardW * 0.5f
                    val cardTop = cy - cardH * 0.5f

                    // Material 3 Expressive Elevated Card
                    bgPaint.style = Paint.Style.FILL
                    bgPaint.color = uiSurfaceLow
                    cursorRectF.set(cardLeft, cardTop, cardLeft + cardW, cardTop + cardH)
                    canvas.drawRoundRect(cursorRectF, dpF(32f), dpF(32f), bgPaint)

                    bgPaint.style = Paint.Style.STROKE
                    bgPaint.strokeWidth = dpF(1.2f)
                    bgPaint.color = withAlpha(uiAccent, 48)
                    canvas.drawRoundRect(cursorRectF, dpF(32f), dpF(32f), bgPaint)
                    bgPaint.style = Paint.Style.FILL

                    // Animated C++26 Material 3 Morphing Polygon Emblem
                    val nowMs = SystemClock.uptimeMillis()
                    val morphPhase = ((nowMs % 3900L).toFloat() / 650f)
                    val badgeCy = cardTop + dpF(58f)
                    bgPaint.color = uiAccentContainer
                    canvas.drawCircle(cx, badgeCy, dpF(32f), bgPaint)

                    val pts = nativeComputeM3LoadingPolygon(
                        phase = morphPhase,
                        pullProgress = 1.0f,
                        isRefreshing = true,
                        radiusPx = dpF(24f)
                    )
                    val nPts = pts.size / 2
                    if (nPts >= 3) {
                        bootPolyPath.reset()
                        val rotRad = ((nowMs % 7200L).toFloat() / 7200f) * (2f * Math.PI.toFloat())
                        val cosA = cos(rotRad)
                        val sinA = kotlin.math.sin(rotRad)
                        for (i in 0 until nPts) {
                            val px = pts[i * 2]
                            val py = pts[i * 2 + 1]
                            val rx = cx + (px * cosA - py * sinA)
                            val ry = badgeCy + (px * sinA + py * cosA)
                            if (i == 0) bootPolyPath.moveTo(rx, ry) else bootPolyPath.lineTo(rx, ry)
                        }
                        bootPolyPath.close()
                        bgPaint.color = uiAccent
                        canvas.drawPath(bootPolyPath, bgPaint)
                    }

                    // ">_" emblem inside polygon
                    val prevSize = textPaint.textSize
                    val prevAlign = textPaint.textAlign
                    textPaint.textAlign = Paint.Align.CENTER
                    textPaint.typeface = Typeface.DEFAULT_BOLD
                    textPaint.textSize = dpF(15f)
                    textPaint.color = uiSurface
                    canvas.drawText(">_", cx, badgeCy + dpF(5.5f), textPaint)

                    // Expressive Title & Subtitle
                    textPaint.textSize = dpF(16.5f)
                    textPaint.color = COLOR_TEXT_BRIGHT
                    canvas.drawText(
                        tr("Подготовка среды MTermux", "Preparing MTermux"),
                        cx,
                        cardTop + dpF(122f),
                        textPaint
                    )

                    textPaint.typeface = Typeface.DEFAULT
                    textPaint.textSize = dpF(12f)
                    textPaint.color = COLOR_TEXT_DIM
                    canvas.drawText(
                        tr("Распаковка окружения Linux (C++26)…", "Extracting Linux environment (C++26)…"),
                        cx,
                        cardTop + dpF(146f),
                        textPaint
                    )

                    // Material 3 Expressive Liquid Pill Progress Track
                    val trackW = cardW - dpF(56f)
                    val trackH = dpF(6f)
                    val trackLeft = cx - trackW * 0.5f
                    val trackTop = cardTop + dpF(172f)
                    bgPaint.color = uiSurfaceHigh
                    cursorRectF.set(trackLeft, trackTop, trackLeft + trackW, trackTop + trackH)
                    canvas.drawRoundRect(cursorRectF, trackH * 0.5f, trackH * 0.5f, bgPaint)

                    val waveT = ((nowMs % 1400L).toFloat() / 1400f)
                    val pillSegW = trackW * (0.28f + 0.18f * kotlin.math.sin(Math.PI.toFloat() * waveT))
                    val pillPos = (trackW - pillSegW) * (0.5f - 0.5f * cos(2f * Math.PI.toFloat() * waveT))
                    bgPaint.color = uiAccent
                    cursorRectF.set(trackLeft + pillPos, trackTop, trackLeft + pillPos + pillSegW, trackTop + trackH)
                    canvas.drawRoundRect(cursorRectF, trackH * 0.5f, trackH * 0.5f, bgPaint)

                    textPaint.textAlign = prevAlign
                    textPaint.textSize = prevSize
                    textPaint.typeface = baseTypeface
                    postInvalidateDelayed(16L)
                    return
                }
                bootstrapReady = true
            }

            val engineDirty = nativeConsumeFrameDirty()
            if (engineDirty || nativeGetSessionCount() == 0) {
                if (nativeGetSessionCount() == 0) {
                    nativeNewSession(
                        false,
                        max(5, rows),
                        max(10, cols),
                        cellWidth.roundToInt(),
                        cellHeight.roundToInt()
                    )
                    post { rebuildTabs() }
                    rowNodesValid?.fill(false)
                }
                val oscClip = nativeConsumeOsc52Clipboard()
                if (!oscClip.isNullOrEmpty()) {
                    if (oscClip.startsWith("__MTERMUX_OPEN_URL__:")) {
                        val rawUrl = oscClip.removePrefix("__MTERMUX_OPEN_URL__:").trim()
                        val lowerUrl = rawUrl.lowercase(java.util.Locale.ROOT)
                        if (rawUrl.length <= 8192 && (lowerUrl.startsWith("https://") || lowerUrl.startsWith("http://"))) {
                            post {
                                try {
                                    val uri = android.net.Uri.parse(rawUrl)
                                    val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT)
                                    if (scheme == "https" || scheme == "http") {
                                        val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        startActivity(viewIntent)
                                    }
                                } catch (_: Throwable) {}
                            }
                        }
                    } else {
                        copyToClipboard(oscClip, false)
                    }
                }
            }

            if (engineDirty) {
                lastInputTimeMs = SystemClock.uptimeMillis()
                cachedMaxScrollback = nativeGetActiveScrollback()
                val curIdx = nativeGetActiveIndex()
                if (curIdx >= 0) {
                    val nowRoot = nativeIsSessionRoot(curIdx)
                    if (nowRoot != lastObservedRootState) {
                        lastObservedRootState = nowRoot
                        if (tabStrip.tag == null) {
                            post { rebuildTabs() }
                        }
                    }
                }
            }

            if (isDualPaneActive()) {
                normalizeSplitSessionIndices()
                val topDirty = nativeConsumeSessionFrameDirty(splitTopSessionIdx)
                val botDirty = nativeConsumeSessionFrameDirty(splitBottomSessionIdx)
                if (topDirty || botDirty) {
                    lastInputTimeMs = SystemClock.uptimeMillis()
                }
                val b = computeSplitBounds()
                val topPaneTop = b[0]
                val topPaneBot = b[1]
                val divTop = b[2]
                val divBot = b[3]
                val botPaneTop = b[4]
                val botPaneBot = b[5]

                val splitLeftInset = dpF(10f)
                val curTopRows = max(2, ((topPaneBot - topPaneTop) / cellHeight).toInt())
                val curBotRows = max(2, ((botPaneBot - botPaneTop) / cellHeight).toInt())
                if (curTopRows != splitTopRows || curBotRows != splitBotRows) {
                    splitTopRows = curTopRows
                    splitBotRows = curBotRows
                    nativeResizeSessionAt(splitTopSessionIdx, curTopRows, cols, cellWidth.roundToInt(), cellHeight.roundToInt())
                    nativeResizeSessionAt(splitBottomSessionIdx, curBotRows, cols, cellWidth.roundToInt(), cellHeight.roundToInt())
                }

                val activeIdx = nativeGetActiveIndex()
                val topFocused = (activeIdx == splitTopSessionIdx)
                val botFocused = (activeIdx == splitBottomSessionIdx)
                val focusP = splitFocusAnimProg.coerceIn(0f, 1f) // 0f = Top, 1f = Bottom

                // 1. Render Top Pane (indented by splitLeftInset so prompt never collides with M3 indicator)
                canvas.save()
                canvas.clipRect(0f, topPaneTop, width.toFloat(), topPaneBot)
                canvas.translate(splitLeftInset, 0f)
                val topOffScroll = if (topFocused) max(0, scrollOffset) else 0
                for (r in 0 until splitTopRows) {
                    val yTop = topPaneTop + r * cellHeight
                    if (yTop < topPaneBot) {
                        drawSessionRow(canvas, splitTopSessionIdx, topOffScroll, r, yTop)
                    }
                }
                drawPaneCursorSimple(canvas, splitTopSessionIdx, topPaneTop, splitTopRows, topFocused)
                canvas.restore()

                // 2. Render Bottom Pane (indented by splitLeftInset so prompt never collides with M3 indicator)
                canvas.save()
                canvas.clipRect(0f, botPaneTop, width.toFloat(), botPaneBot)
                canvas.translate(splitLeftInset, 0f)
                val botOffScroll = if (botFocused) max(0, scrollOffset) else 0
                for (r in 0 until splitBotRows) {
                    val yTop = botPaneTop + r * cellHeight
                    if (yTop < botPaneBot) {
                        drawSessionRow(canvas, splitBottomSessionIdx, botOffScroll, r, yTop)
                    }
                }
                drawPaneCursorSimple(canvas, splitBottomSessionIdx, botPaneTop, splitBotRows, botFocused)
                canvas.restore()

                // 2.5. Material 3 Expressive Left Active Pane Indicator Pill (with liquid glide & ambient halo)
                val topCurState = nativeGetSessionCursorState(splitTopSessionIdx)
                val botCurState = nativeGetSessionCursorState(splitBottomSessionIdx)
                val topCurRow = if (topCurState >= 0) ((topCurState ushr 16) and 0x1FFF).coerceIn(0, max(0, splitTopRows - 1)) else 0
                val botCurRow = if (botCurState >= 0) ((botCurState ushr 16) and 0x1FFF).coerceIn(0, max(0, splitBotRows - 1)) else 0

                val topPillH = min((topPaneBot - topPaneTop) * 0.45f, max(cellHeight * 1.6f, dpF(36f))).coerceAtLeast(dpF(20f))
                val botPillH = min((botPaneBot - botPaneTop) * 0.45f, max(cellHeight * 1.6f, dpF(36f))).coerceAtLeast(dpF(20f))

                val topAnchorCy = (topPaneTop + (topCurRow + 0.5f) * cellHeight)
                    .coerceIn(topPaneTop + topPillH * 0.5f + dpF(4f), max(topPaneTop + topPillH * 0.5f + dpF(4f), topPaneBot - topPillH * 0.5f - dpF(4f)))
                val botAnchorCy = (botPaneTop + (botCurRow + 0.5f) * cellHeight)
                    .coerceIn(botPaneTop + botPillH * 0.5f + dpF(4f), max(botPaneTop + botPillH * 0.5f + dpF(4f), botPaneBot - botPillH * 0.5f - dpF(4f)))

                // Subtle inactive anchor dot in the unfocused pane
                bgPaint.style = Paint.Style.FILL
                val inactiveCy = if (topFocused) botAnchorCy else topAnchorCy
                val inactiveAlpha = (75f * (1f - abs(focusP - (if (topFocused) 0f else 1f)))).roundToInt().coerceIn(0, 85)
                if (inactiveAlpha > 8) {
                    bgPaint.color = withAlpha(COLOR_TEXT_DIM, inactiveAlpha)
                    cursorRectF.set(dpF(2.8f), inactiveCy - dpF(5f), dpF(5.2f), inactiveCy + dpF(5f))
                    canvas.drawRoundRect(cursorRectF, dpF(99f), dpF(99f), bgPaint)
                }

                // Liquid morphing M3 active indicator pill gliding between topAnchorCy and botAnchorCy
                val leadT = nativeEvalAnimCurve(4, if (botFocused) focusP else (1f - focusP))
                val trailT = nativeEvalAnimCurve(5, if (botFocused) focusP else (1f - focusP))
                val topStart = topAnchorCy - topPillH * 0.5f
                val topEnd = topAnchorCy + topPillH * 0.5f
                val botStart = botAnchorCy - botPillH * 0.5f
                val botEnd = botAnchorCy + botPillH * 0.5f

                val curPillTop = if (botFocused) {
                    topStart + (botStart - topStart) * trailT
                } else {
                    botStart + (topStart - botStart) * leadT
                }
                val curPillBot = if (botFocused) {
                    topEnd + (botEnd - topEnd) * leadT
                } else {
                    botEnd + (topEnd - botEnd) * trailT
                }

                val topIsRoot = nativeIsSessionRoot(splitTopSessionIdx)
                val botIsRoot = nativeIsSessionRoot(splitBottomSessionIdx)
                val topIndCol = if (topIsRoot) COLOR_ROOT else uiAccent
                val botIndCol = if (botIsRoot) COLOR_ROOT else uiAccent
                val activeIndCol = blendColor(topIndCol, botIndCol, focusP)

                // Soft ambient M3 glow halo behind the active pill
                bgPaint.color = withAlpha(activeIndCol, 42)
                cursorRectF.set(dpF(1.0f), curPillTop - dpF(2.5f), dpF(7.2f), curPillBot + dpF(2.5f))
                canvas.drawRoundRect(cursorRectF, dpF(99f), dpF(99f), bgPaint)

                // Crisp M3 Expressive active capsule
                bgPaint.color = activeIndCol
                cursorRectF.set(dpF(2.3f), curPillTop, dpF(5.9f), curPillBot)
                canvas.drawRoundRect(cursorRectF, dpF(99f), dpF(99f), bgPaint)

                // 3. Render Material 3 Expressive Split Divider Bar & Connected Segmented Capsules
                val divCy = (divTop + divBot) * 0.5f

                // Helper to draw a rounded rectangle with asymmetric left & right corner radii
                fun drawSegmentedRect(l: Float, t: Float, r: Float, bRect: Float, leftRad: Float, rightRad: Float, fillColor: Int) {
                    splitCornerPath.reset()
                    cursorRectF.set(l, t, r, bRect)
                    splitCornerPath.addRoundRect(
                        cursorRectF,
                        floatArrayOf(leftRad, leftRad, rightRad, rightRad, rightRad, rightRad, leftRad, leftRad),
                        Path.Direction.CW
                    )
                    bgPaint.style = Paint.Style.FILL
                    bgPaint.color = fillColor
                    canvas.drawPath(splitCornerPath, bgPaint)
                }

                // Helper to draw authentic Material Design asymmetric splitscreen glyph inside a divider segment
                fun drawM3SplitScreenGlyph(cx: Float, cy: Float, isTop: Boolean, tintCol: Int, isFocused: Boolean) {
                    val gw = dpF(11.2f)
                    val gh = dpF(11.2f)
                    val gap = dpF(1.6f)
                    val paneH = (gh - gap) * 0.5f
                    val left = cx - gw * 0.5f
                    val topY = cy - gh * 0.5f
                    val botY = topY + paneH + gap

                    val outR = dpF(2.8f)
                    val inR = dpF(0.9f)
                    val topRadii = floatArrayOf(outR, outR, outR, outR, inR, inR, inR, inR)
                    val botRadii = floatArrayOf(inR, inR, inR, inR, outR, outR, outR, outR)

                    val baseRgb = tintCol and 0x00FFFFFF
                    val fillAlpha = if (isFocused) 255 else 210
                    val strokeAlpha = if (isFocused) 185 else 135
                    val subFillAlpha = if (isFocused) 42 else 24

                    handlePaint.style = Paint.Style.STROKE
                    handlePaint.strokeWidth = dpF(1.15f)

                    // Top window pane
                    val tIn = if (isTop) 0f else dpF(0.45f)
                    cursorRectF.set(left + tIn, topY + tIn, left + gw - tIn, topY + paneH - tIn)
                    splitCornerPath.reset()
                    splitCornerPath.addRoundRect(cursorRectF, topRadii, Path.Direction.CW)
                    if (isTop) {
                        bgPaint.style = Paint.Style.FILL
                        bgPaint.color = (fillAlpha shl 24) or baseRgb
                        canvas.drawPath(splitCornerPath, bgPaint)
                    } else {
                        bgPaint.style = Paint.Style.FILL
                        bgPaint.color = (subFillAlpha shl 24) or baseRgb
                        canvas.drawPath(splitCornerPath, bgPaint)
                        handlePaint.color = (strokeAlpha shl 24) or baseRgb
                        canvas.drawPath(splitCornerPath, handlePaint)
                    }

                    // Bottom window pane
                    val bIn = if (!isTop) 0f else dpF(0.45f)
                    cursorRectF.set(left + bIn, botY + bIn, left + gw - bIn, botY + paneH - bIn)
                    splitCornerPath.reset()
                    splitCornerPath.addRoundRect(cursorRectF, botRadii, Path.Direction.CW)
                    if (!isTop) {
                        bgPaint.style = Paint.Style.FILL
                        bgPaint.color = (fillAlpha shl 24) or baseRgb
                        canvas.drawPath(splitCornerPath, bgPaint)
                    } else {
                        bgPaint.style = Paint.Style.FILL
                        bgPaint.color = (subFillAlpha shl 24) or baseRgb
                        canvas.drawPath(splitCornerPath, bgPaint)
                        handlePaint.color = (strokeAlpha shl 24) or baseRgb
                        canvas.drawPath(splitCornerPath, handlePaint)
                    }
                }

                // Subtle horizontal divider track line spanning the background
                bgPaint.style = Paint.Style.FILL
                bgPaint.color = withAlpha(uiSurfaceHigh, 185)
                cursorRectF.set(dpF(10f), divCy - dpF(0.7f), width - dpF(10f), divCy + dpF(0.7f))
                canvas.drawRoundRect(cursorRectF, dpF(1f), dpF(1f), bgPaint)

                // A) Left Connected Segmented Session Switcher Capsule: [ ⬒ $ 1 | ⬓ $ 2 ]
                val prevSize = textPaint.textSize
                val prevType = textPaint.typeface
                val prevAlign = textPaint.textAlign
                textPaint.typeface = Typeface.DEFAULT_BOLD
                textPaint.textSize = dpF(11.4f)
                textPaint.textAlign = Paint.Align.LEFT

                val topSym = if (topIsRoot) "# " else "$ "
                val botSym = if (botIsRoot) "# " else "$ "
                val topTxt = "$topSym${splitTopSessionIdx + 1}"
                val botTxt = "$botSym${splitBottomSessionIdx + 1}"

                val segPadH = dpF(2.5f)
                val segGap = dpF(2f)
                val outerCapH = dpF(28f)
                val innerSegH = outerCapH - segPadH * 2f
                val segOuterR = innerSegH * 0.5f
                val segInnerR = dpF(4.2f)

                val topSelF = (1f - focusP).coerceIn(0f, 1f)
                val botSelF = focusP.coerceIn(0f, 1f)

                val seg1W = dpF(46f) + dpF(6f) * topSelF
                val seg2W = dpF(46f) + dpF(6f) * botSelF
                val leftCapLeft = dpF(10f)
                val leftCapWidth = segPadH * 2f + seg1W + segGap + seg2W

                // Outer tonal frame for session switcher
                bgPaint.color = uiSurfaceLow
                cursorRectF.set(leftCapLeft, divCy - outerCapH * 0.5f, leftCapLeft + leftCapWidth, divCy + outerCapH * 0.5f)
                canvas.drawRoundRect(cursorRectF, outerCapH * 0.5f, outerCapH * 0.5f, bgPaint)

                // Segment 1 (Top Session)
                val seg1Left = leftCapLeft + segPadH
                val seg1Right = seg1Left + seg1W
                val segTopY = divCy - innerSegH * 0.5f
                val segBotY = divCy + innerSegH * 0.5f
                val seg1RightR = segInnerR + (segOuterR - segInnerR) * topSelF
                val seg1ActiveFill = if (topIsRoot) COLOR_ROOT_CONTAINER else uiAccentContainer
                val seg1Fill = blendColor(uiSurfaceContainer, seg1ActiveFill, topSelF)
                drawSegmentedRect(seg1Left, segTopY, seg1Right, segBotY, segOuterR, seg1RightR, seg1Fill)

                val seg1TxtCol = blendColor(
                    if (topIsRoot) COLOR_ROOT else COLOR_TEXT_BRIGHT,
                    if (topIsRoot) COLOR_ROOT else uiOnAccentContainer,
                    topSelF
                )
                val seg1TxtW = textPaint.measureText(topTxt)
                val seg1ContentW = dpF(11.2f) + dpF(4.5f) + seg1TxtW
                val seg1StartX = (seg1Left + seg1Right - seg1ContentW) * 0.5f
                drawM3SplitScreenGlyph(seg1StartX + dpF(5.6f), divCy, isTop = true, tintCol = seg1TxtCol, isFocused = topSelF > 0.45f)
                textPaint.color = seg1TxtCol
                val fm = textPaint.fontMetrics
                val txtBaseY = divCy - (fm.ascent + fm.descent) * 0.5f
                canvas.drawText(topTxt, seg1StartX + dpF(15.7f), txtBaseY, textPaint)

                // Segment 2 (Bottom Session)
                val seg2Left = seg1Right + segGap
                val seg2Right = seg2Left + seg2W
                val seg2LeftR = segInnerR + (segOuterR - segInnerR) * botSelF
                val seg2ActiveFill = if (botIsRoot) COLOR_ROOT_CONTAINER else uiAccentContainer
                val seg2Fill = blendColor(uiSurfaceContainer, seg2ActiveFill, botSelF)
                drawSegmentedRect(seg2Left, segTopY, seg2Right, segBotY, seg2LeftR, segOuterR, seg2Fill)

                val seg2TxtCol = blendColor(
                    if (botIsRoot) COLOR_ROOT else COLOR_TEXT_BRIGHT,
                    if (botIsRoot) COLOR_ROOT else uiOnAccentContainer,
                    botSelF
                )
                val seg2TxtW = textPaint.measureText(botTxt)
                val seg2ContentW = dpF(11.2f) + dpF(4.5f) + seg2TxtW
                val seg2StartX = (seg2Left + seg2Right - seg2ContentW) * 0.5f
                drawM3SplitScreenGlyph(seg2StartX + dpF(5.6f), divCy, isTop = false, tintCol = seg2TxtCol, isFocused = botSelF > 0.45f)
                textPaint.color = seg2TxtCol
                canvas.drawText(botTxt, seg2StartX + dpF(15.7f), txtBaseY, textPaint)

                // B) Center Material 3 Expressive Drag Handle Capsule
                val draggingHandle = isDraggingSplitDivider && splitDividerDownAction == 0
                val handleOuterW = if (draggingHandle) dpF(62f) else dpF(50f)
                val handleOuterH = dpF(22f)
                bgPaint.style = Paint.Style.FILL
                bgPaint.color = if (draggingHandle) blendColor(uiSurfaceLow, uiAccentContainer, 0.45f) else uiSurfaceLow
                cursorRectF.set(
                    width * 0.5f - handleOuterW * 0.5f,
                    divCy - handleOuterH * 0.5f,
                    width * 0.5f + handleOuterW * 0.5f,
                    divCy + handleOuterH * 0.5f
                )
                canvas.drawRoundRect(cursorRectF, handleOuterH * 0.5f, handleOuterH * 0.5f, bgPaint)

                val barW = if (draggingHandle) dpF(34f) else dpF(24f)
                val barH = if (draggingHandle) dpF(4.4f) else dpF(3.8f)
                bgPaint.color = if (draggingHandle) uiAccent else blendColor(COLOR_TEXT_DIM, COLOR_TEXT_BRIGHT, 0.55f)
                cursorRectF.set(
                    width * 0.5f - barW * 0.5f,
                    divCy - barH * 0.5f,
                    width * 0.5f + barW * 0.5f,
                    divCy + barH * 0.5f
                )
                canvas.drawRoundRect(cursorRectF, barH * 0.5f, barH * 0.5f, bgPaint)

                // C) Right Connected Segmented Action Capsule: [ ⇅ | ✕ ] (matches top-right Header Actions!)
                val actSegW = dpF(32f)
                val rightCapWidth = segPadH * 2f + actSegW * 2f + segGap
                val rightCapRight = width - dpF(10f)
                val rightCapLeft = rightCapRight - rightCapWidth

                bgPaint.color = uiSurfaceLow
                cursorRectF.set(rightCapLeft, divCy - outerCapH * 0.5f, rightCapRight, divCy + outerCapH * 0.5f)
                canvas.drawRoundRect(cursorRectF, outerCapH * 0.5f, outerCapH * 0.5f, bgPaint)

                val pressingSwap = isDraggingSplitDivider && splitDividerDownAction == 1
                val pressingClose = isDraggingSplitDivider && splitDividerDownAction == 2

                // Swap Segment [⇅]
                val swLeft = rightCapLeft + segPadH
                val swRight = swLeft + actSegW
                val swRightR = if (pressingSwap) segOuterR else segInnerR
                val swFill = if (pressingSwap) uiAccentContainer else uiSurfaceContainer
                drawSegmentedRect(swLeft, segTopY, swRight, segBotY, segOuterR, swRightR, swFill)

                val swCenterX = (swLeft + swRight) * 0.5f
                handlePaint.style = Paint.Style.STROKE
                handlePaint.strokeWidth = dpF(1.75f)
                handlePaint.strokeCap = Paint.Cap.ROUND
                handlePaint.strokeJoin = Paint.Join.ROUND
                handlePaint.color = if (pressingSwap) uiOnAccentContainer else uiAccent

                val a1X = swCenterX - dpF(2.9f)
                val aTop = divCy - dpF(4.5f)
                val aBot = divCy + dpF(4.5f)
                canvas.drawLine(a1X, aBot, a1X, aTop, handlePaint)
                wavePath.reset()
                wavePath.moveTo(a1X - dpF(2.4f), aTop + dpF(2.5f))
                wavePath.lineTo(a1X, aTop)
                wavePath.lineTo(a1X + dpF(2.4f), aTop + dpF(2.5f))
                canvas.drawPath(wavePath, handlePaint)

                val a2X = swCenterX + dpF(2.9f)
                canvas.drawLine(a2X, aTop, a2X, aBot, handlePaint)
                wavePath.reset()
                wavePath.moveTo(a2X - dpF(2.4f), aBot - dpF(2.5f))
                wavePath.lineTo(a2X, aBot)
                wavePath.lineTo(a2X + dpF(2.4f), aBot - dpF(2.5f))
                canvas.drawPath(wavePath, handlePaint)

                // Close Segment [✕]
                val clLeft = swRight + segGap
                val clRight = clLeft + actSegW
                val clLeftR = if (pressingClose) segOuterR else segInnerR
                val clFill = if (pressingClose) COLOR_ROOT_CONTAINER else blendColor(uiSurfaceContainer, COLOR_ROOT_CONTAINER, 0.34f)
                drawSegmentedRect(clLeft, segTopY, clRight, segBotY, clLeftR, segOuterR, clFill)

                val clCenterX = (clLeft + clRight) * 0.5f
                handlePaint.color = COLOR_PASTEL_RED
                handlePaint.strokeWidth = dpF(1.85f)
                val s = dpF(3.8f)
                canvas.drawLine(clCenterX - s, divCy - s, clCenterX + s, divCy + s, handlePaint)
                canvas.drawLine(clCenterX + s, divCy - s, clCenterX - s, divCy + s, handlePaint)

                textPaint.textAlign = prevAlign
                textPaint.textSize = prevSize
                textPaint.typeface = prevType
                return
            }

            val nodes = rowNodes ?: arrayOfNulls<RenderNode>(rows).also { rowNodes = it }
            val valid = rowNodesValid ?: BooleanArray(rows).also { rowNodesValid = it }

            if (scrollOffset != cachedScrollOffset) {
                valid.fill(false)
                cachedScrollOffset = scrollOffset
                cachedMaxScrollback = nativeGetActiveScrollback()
            } else if (engineDirty) {
                for (r in 0 until min(rows, valid.size)) {
                    if (nativeIsRowDirty(r)) {
                        valid[r] = false
                    }
                }
                nativeClearDirtyFlags()
            }

            val gridTopOffPx = computeGridTopOffsetPx()
            val effectiveRow0Y = computeEffectiveRow0Y()
            val imeTopY = (height - currentImeBottomPx).toFloat().coerceAtLeast(gridTopOffPx + cellHeight)
            val switchSlideY = dpF(4f) * (1f - sessionSwitchAnimProg)

            canvas.save()
            canvas.clipRect(0f, 0f, width.toFloat(), imeTopY)

            // 1. Draw scrollback rows ABOVE row 0 only when scrollback rows actually exist above row 0!
            if (scrollOffset < cachedMaxScrollback && effectiveRow0Y > 0f) {
                val availAbove = (cachedMaxScrollback - max(0, scrollOffset)).coerceIn(0, 8)
                val topExtraCount = min(availAbove, ceil((effectiveRow0Y / cellHeight).toDouble()).toInt().coerceIn(0, 8))
                for (k in topExtraCount downTo 1) {
                    val rNeg = -k
                    val yTop = effectiveRow0Y + rNeg * cellHeight
                    if (yTop + cellHeight > 0f && yTop < imeTopY) {
                        drawSingleRow(canvas, rNeg, yTop)
                    }
                }
            }

            // 2. Draw primary viewport rows (0 until rows)
            canvas.save()
            canvas.translate(0f, effectiveRow0Y + switchSlideY)
            if (canvas.isHardwareAccelerated) {
                val rowHeightPx = ceil(cellHeight.toDouble()).toInt()
                for (r in 0 until rows) {
                    val top = r * cellHeight
                    val screenY = effectiveRow0Y + top
                    if (screenY + cellHeight < 0f || screenY > height) continue
                    var node = nodes[r]
                    if (node == null) {
                        node = RenderNode("row_$r")
                        nodes[r] = node
                        valid[r] = false
                    }
                    if (!valid[r] || !node.hasDisplayList()) {
                        node.setPosition(0, 0, width, rowHeightPx)
                        val rc = node.beginRecording()
                        drawSingleRow(rc, r, 0f)
                        node.endRecording()
                        valid[r] = true
                    }
                    canvas.save()
                    canvas.translate(0f, top)
                    canvas.drawRenderNode(node)
                    canvas.restore()
                }
            } else {
                for (r in 0 until rows) {
                    drawSingleRow(canvas, r, r * cellHeight)
                }
            }
            canvas.restore()

            // 3. Draw rows BELOW row (rows - 1) only when scrolled up into history (scrollOffset > 0)!
            if (scrollOffset > 0) {
                val bottomRowEndY = effectiveRow0Y + rows * cellHeight
                if (bottomRowEndY < imeTopY) {
                    val botExtraCount = min(scrollOffset, ceil(((imeTopY - bottomRowEndY) / cellHeight).toDouble()).toInt().coerceIn(0, 8))
                    for (k in 0 until botExtraCount) {
                        val rAfter = rows + k
                        val yTop = effectiveRow0Y + rAfter * cellHeight
                        if (yTop < imeTopY) {
                            drawSingleRow(canvas, rAfter, yTop)
                        }
                    }
                }
            }

            val selecting = nativeIsSelectingText()

            // Minimalist right-edge scrollbar indicator when viewing scrollback history
            if (scrollOffset > 0 && height > 0) {
                val maxSb = cachedMaxScrollback
                if (maxSb > 0) {
                    val totalRows = maxSb + rows
                    val thumbH = max(dpF(20f), height.toFloat() * (rows.toFloat() / totalRows.toFloat()))
                    val fractionFromTop = 1f - (scrollOffset.toFloat() / maxSb.toFloat()).coerceIn(0f, 1f)
                    val thumbTop = fractionFromTop * (height - thumbH)
                    bgPaint.style = Paint.Style.FILL
                    bgPaint.color = (0x55 shl 24) or (uiAccent and 0x00FFFFFF)
                    cursorRectF.set(width - dpF(2.5f), thumbTop, width - dpF(0.5f), thumbTop + thumbH)
                    canvas.drawRoundRect(cursorRectF, dpF(1f), dpF(1f), bgPaint)
                }
            }

            // Draw Cursor (True VSYNC VS Code Smooth / Phase / Expand / Blink / Solid)
            if (scrollOffset <= 0 && !selecting) {
                val cursorState = nativeGetCursorState()
                if (cursorState >= 0) {
                    val rawShape = (cursorState ushr 29) and 3
                    val shape = if (cursorShapePref == 3 && rawShape == 0) 3 else if (rawShape in 1..2) rawShape else cursorShapePref
                    val cRow = (cursorState ushr 16) and 0x1FFF
                    val cCol = cursorState and 0xFFFF
                    if (cRow in 0 until rows && cCol in 0 until cols) {
                        val targetX = cCol * cellWidth
                        val targetY = effectiveRow0Y + switchSlideY + cRow * cellHeight
                        val nowNs = System.nanoTime()

                        var stillMoving = false
                        if (!cursorPosInitialized || !cursorSmoothMove || isImeTransitionActive) {
                            animCursorX = targetX
                            animCursorY = targetY
                            cursorPosInitialized = true
                        } else {
                            val distCells = hypot(
                                (targetX - animCursorX) / max(1f, cellWidth),
                                (targetY - animCursorY) / max(1f, cellHeight)
                            )
                            if (distCells > 18f) {
                                animCursorX = targetX
                                animCursorY = targetY
                            } else {
                                val dtSec = if (lastCursorFrameNs > 0L) {
                                    ((nowNs - lastCursorFrameNs) * 1e-9f).coerceIn(0.001f, 0.05f)
                                } else {
                                    0.008f
                                }
                                val tauSec = max(0.015f, cursorGlideMs / 1000f * 0.45f)
                                val factor = (1f - exp(-dtSec / tauSec)).coerceIn(0.12f, 1f)
                                animCursorX += (targetX - animCursorX) * factor
                                animCursorY += (targetY - animCursorY) * factor
                                if (abs(targetX - animCursorX) > 0.3f || abs(targetY - animCursorY) > 0.3f) {
                                    stillMoving = true
                                } else {
                                    animCursorX = targetX
                                    animCursorY = targetY
                                }
                            }
                        }
                        lastCursorFrameNs = nowNs

                        val baseMaxAlpha = (cursorAlphaPct.coerceIn(15, 100) / 100f)
                        val elapsedMs = SystemClock.uptimeMillis() - lastInputTimeMs
                        val isIdleSleep = (elapsedMs > 4_000L) // 4s idle freeze for 0% battery & CPU drain

                        var alphaMul = 1f
                        var scaleYMul = 1f
                        var keepVSyncAnimating = stillMoving

                        if (!isIdleSleep) {
                            val holdSolidMs = 300L
                            when (cursorBlinkStyle) {
                                0 -> {
                                    // VS Code Smooth: symmetric alternate ease-in-out with 18% plateau at 1.0 and 0.0
                                    keepVSyncAnimating = true
                                    if (elapsedMs >= holdSolidMs) {
                                        val halfMs = max(200L, cursorFadeMs.toLong())
                                        val elapsedBlink = elapsedMs - holdSolidMs
                                        val halfIdx = elapsedBlink / halfMs
                                        val rawU = (elapsedBlink % halfMs).toFloat() / halfMs.toFloat()
                                        val u = if (halfIdx % 2L == 0L) rawU else (1f - rawU)
                                        alphaMul = when {
                                            u <= 0.18f -> 1f
                                            u >= 0.82f -> 0f
                                            else -> {
                                                val t = (u - 0.18f) / 0.64f
                                                0.5f * (1f + cos(Math.PI.toFloat() * t))
                                            }
                                        }
                                    }
                                }
                                1 -> {
                                    // VS Code Phase: pure continuous cosine breathing wave
                                    keepVSyncAnimating = true
                                    if (elapsedMs >= holdSolidMs) {
                                        val fullMs = max(400f, cursorFadeMs * 2f)
                                        val phase = ((elapsedMs - holdSolidMs).toFloat() / fullMs) * (2f * Math.PI.toFloat())
                                        alphaMul = 0.5f + 0.5f * cos(phase)
                                    }
                                }
                                2 -> {
                                    // VS Code Expand: vertical scaleY collapse/expand towards center
                                    keepVSyncAnimating = true
                                    if (elapsedMs >= holdSolidMs) {
                                        val halfMs = max(200L, cursorFadeMs.toLong())
                                        val elapsedBlink = elapsedMs - holdSolidMs
                                        val halfIdx = elapsedBlink / halfMs
                                        val rawU = (elapsedBlink % halfMs).toFloat() / halfMs.toFloat()
                                        val u = if (halfIdx % 2L == 0L) rawU else (1f - rawU)
                                        scaleYMul = when {
                                            u <= 0.15f -> 1f
                                            u >= 0.85f -> 0.05f
                                            else -> {
                                                val t = (u - 0.15f) / 0.70f
                                                0.05f + 0.95f * (0.5f * (1f + cos(Math.PI.toFloat() * t)))
                                            }
                                        }
                                    }
                                }
                                3 -> {
                                    // Classic step Blink
                                    alphaMul = if (cursorBlinkOn) 1f else 0f
                                }
                                else -> {
                                    // Solid
                                    alphaMul = 1f
                                }
                            }
                        }

                        val finalAlpha = baseMaxAlpha * alphaMul
                        if (finalAlpha > 0.01f && scaleYMul > 0.02f) {
                            val aInt = (finalAlpha * 255f).roundToInt().coerceIn(0, 255)
                            bgPaint.color = (aInt shl 24) or (uiAccent and 0x00FFFFFF)
                            val cx = animCursorX
                            val cy = animCursorY
                            val cornerPx = dpF(cursorRadiusTenths / 10f)
                            val centerY = cy + cellHeight * 0.5f
                            val halfH = (cellHeight * 0.5f - dpF(0.6f)) * scaleYMul

                            when (shape) {
                                1 -> { // Underline
                                    bgPaint.style = Paint.Style.FILL
                                    val h = dpF(2.4f)
                                    val r = min(cornerPx, h * 0.5f)
                                    cursorRectF.set(cx, cy + cellHeight - h, cx + cellWidth, cy + cellHeight)
                                    canvas.drawRoundRect(cursorRectF, r, r, bgPaint)
                                }
                                2 -> { // Beam / Bar
                                    bgPaint.style = Paint.Style.FILL
                                    val w = dpF(2.2f)
                                    val r = min(cornerPx, w * 0.5f)
                                    cursorRectF.set(cx, centerY - halfH, cx + w, centerY + halfH)
                                    canvas.drawRoundRect(cursorRectF, r, r, bgPaint)
                                }
                                3 -> { // Outline Block
                                    bgPaint.style = Paint.Style.STROKE
                                    bgPaint.strokeWidth = dpF(1.6f)
                                    cursorRectF.set(cx + dpF(0.8f), centerY - halfH, cx + cellWidth - dpF(0.8f), centerY + halfH)
                                    canvas.drawRoundRect(cursorRectF, cornerPx, cornerPx, bgPaint)
                                    bgPaint.style = Paint.Style.FILL
                                }
                                else -> { // Rounded Block (default 3.0dp radius, 85% alpha)
                                    bgPaint.style = Paint.Style.FILL
                                    cursorRectF.set(cx, centerY - halfH, cx + cellWidth, centerY + halfH)
                                    canvas.drawRoundRect(cursorRectF, cornerPx, cornerPx, bgPaint)
                                }
                            }
                        }

                        if (activityResumed && keepVSyncAnimating) {
                            if (stillMoving) {
                                postInvalidateOnAnimation()
                            } else {
                                postInvalidateDelayed(34L)
                            }
                        }
                    }
                }
            }

            // Draw Selection Handles (aligned with effectiveRow0Y viewport offset!)
            if (selecting && nativeGetSelectionGeometryPx(
                    scrollOffset,
                    cellWidth,
                    cellHeight,
                    width.toFloat(),
                    (height.toFloat() - effectiveRow0Y).coerceAtLeast(cellHeight * 2f),
                    handleRadiusPx,
                    selGeomBuf
                )
            ) {
                drawColorOs17Handle(
                    canvas,
                    selGeomBuf[0],
                    selGeomBuf[1] + effectiveRow0Y,
                    selGeomBuf[2] + effectiveRow0Y,
                    selGeomBuf[3],
                    selGeomBuf[4] + effectiveRow0Y
                )
                drawColorOs17Handle(
                    canvas,
                    selGeomBuf[5],
                    selGeomBuf[6] + effectiveRow0Y,
                    selGeomBuf[7] + effectiveRow0Y,
                    selGeomBuf[8],
                    selGeomBuf[9] + effectiveRow0Y
                )
            }
            canvas.restore()
        }

        private fun drawColorOs17Handle(
            canvas: Canvas,
            stemX: Float,
            stemTopY: Float,
            stemBotY: Float,
            circleX: Float,
            circleY: Float
        ) {
            if (stemBotY < -handleRadiusPx * 2f || stemTopY > height + handleRadiusPx * 2f) return

            handlePaint.style = Paint.Style.STROKE
            handlePaint.strokeWidth = handleStemWidthPx
            handlePaint.color = COLOR_HANDLE_STEM
            canvas.drawLine(stemX, stemTopY, stemX, stemBotY, handlePaint)

            handlePaint.style = Paint.Style.FILL
            handlePaint.color = COLOR_HANDLE_RING
            canvas.drawCircle(circleX, circleY, handleRadiusPx, handlePaint)

            handlePaint.color = COLOR_HANDLE_FILL
            canvas.drawCircle(circleX, circleY, handleInnerRadiusPx, handlePaint)
        }

        private fun drawPaneCursorSimple(
            canvas: Canvas,
            sessionIdx: Int,
            paneTopY: Float,
            paneRows: Int,
            isFocusedPane: Boolean
        ) {
            val cursorState = nativeGetSessionCursorState(sessionIdx)
            if (cursorState < 0) return
            val cRow = (cursorState ushr 16) and 0x1FFF
            val cCol = cursorState and 0xFFFF
            if (cRow !in 0 until paneRows || cCol !in 0 until cols) return

            val cx = cCol * cellWidth
            val cy = paneTopY + cRow * cellHeight
            val cornerPx = dpF(cursorRadiusTenths / 10f)
            val centerY = cy + cellHeight * 0.5f
            val halfH = cellHeight * 0.5f - dpF(0.6f)

            if (isFocusedPane) {
                val aInt = (cursorAlphaPct.coerceIn(15, 100) * 2.55f).roundToInt().coerceIn(40, 255)
                bgPaint.color = (aInt shl 24) or (uiAccent and 0x00FFFFFF)
                bgPaint.style = Paint.Style.FILL
                cursorRectF.set(cx, centerY - halfH, cx + cellWidth, centerY + halfH)
                canvas.drawRoundRect(cursorRectF, cornerPx, cornerPx, bgPaint)
            } else {
                bgPaint.color = withAlpha(uiAccent, 140)
                bgPaint.style = Paint.Style.STROKE
                bgPaint.strokeWidth = dpF(1.5f)
                cursorRectF.set(cx + dpF(0.8f), centerY - halfH, cx + cellWidth - dpF(0.8f), centerY + halfH)
                canvas.drawRoundRect(cursorRectF, cornerPx, cornerPx, bgPaint)
                bgPaint.style = Paint.Style.FILL
            }
        }

        private fun drawSessionRow(rc: Canvas, sessionIdx: Int, paneScrollOffset: Int, r: Int, top: Float) {
            val bottom = top + cellHeight
            val baseY = top + cellBaseline

            val packed = nativePackSessionRowRender(sessionIdx, max(0, paneScrollOffset), r, bgRunsBuf, glyphRunsBuf)
            val bgCount = (packed ushr 16) and 0xFFFF
            val glCount = packed and 0xFFFF

            bgPaint.style = Paint.Style.FILL
            for (i in 0 until bgCount) {
                val base = i * 3
                val startCol = bgRunsBuf[base]
                val endCol = bgRunsBuf[base + 1]
                bgPaint.color = bgRunsBuf[base + 2]
                rc.drawRect(startCol * cellWidth, top, endCol * cellWidth, bottom, bgPaint)
            }

            var lastFlags = -1
            for (i in 0 until glCount) {
                val base = i * 4
                val cp = glyphRunsBuf[base]
                val col = glyphRunsBuf[base + 1]
                val fg = glyphRunsBuf[base + 2]
                val flags = glyphRunsBuf[base + 3]
                val x = col * cellWidth

                if (cp == -1) {
                    val x0 = (flags ushr 24) and 0xFF
                    val y0 = (flags ushr 16) and 0xFF
                    val x1 = (flags ushr 8) and 0xFF
                    val y1 = flags and 0xFF
                    graphicPaint.color = fg
                    graphicPaint.style = Paint.Style.FILL
                    rc.drawRect(
                        x + cellWidth * (x0 * 0.0625f),
                        top + cellHeight * (y0 * 0.0625f),
                        x + cellWidth * (x1 * 0.0625f),
                        top + cellHeight * (y1 * 0.0625f),
                        graphicPaint
                    )
                    continue
                }

                val styleBits = flags and 5
                if (styleBits != lastFlags) {
                    lastFlags = styleBits
                    textPaint.typeface = when {
                        (styleBits and 5) == 5 -> boldItalicTypeface
                        (styleBits and 1) != 0 -> boldTypeface
                        (styleBits and 4) != 0 -> italicTypeface
                        else -> baseTypeface
                    }
                }
                textPaint.color = fg
                val charCount = Character.toChars(cp, charBuf, 0)
                rc.drawText(charBuf, 0, charCount, x, baseY, textPaint)
            }
        }

        private fun drawSingleRow(rc: Canvas, r: Int, top: Float) {
            val bottom = top + cellHeight
            val baseY = top + cellBaseline

            val packed = nativePackRowRender(max(0, scrollOffset), r, bgRunsBuf, glyphRunsBuf)
            val bgCount = (packed ushr 16) and 0xFFFF
            val glCount = packed and 0xFFFF

            bgPaint.style = Paint.Style.FILL
            for (i in 0 until bgCount) {
                val base = i * 3
                val startCol = bgRunsBuf[base]
                val endCol = bgRunsBuf[base + 1]
                bgPaint.color = bgRunsBuf[base + 2]
                rc.drawRect(startCol * cellWidth, top, endCol * cellWidth, bottom, bgPaint)
            }

            var lastFlags = -1
            for (i in 0 until glCount) {
                val base = i * 4
                val cp = glyphRunsBuf[base]
                val col = glyphRunsBuf[base + 1]
                val fg = glyphRunsBuf[base + 2]
                val flags = glyphRunsBuf[base + 3]
                val x = col * cellWidth

                if (cp == -1) {
                    val x0 = (flags ushr 24) and 0xFF
                    val y0 = (flags ushr 16) and 0xFF
                    val x1 = (flags ushr 8) and 0xFF
                    val y1 = flags and 0xFF
                    graphicPaint.color = fg
                    graphicPaint.style = Paint.Style.FILL
                    rc.drawRect(
                        x + cellWidth * (x0 * 0.0625f),
                        top + cellHeight * (y0 * 0.0625f),
                        x + cellWidth * (x1 * 0.0625f),
                        top + cellHeight * (y1 * 0.0625f),
                        graphicPaint
                    )
                    continue
                }

                val styleBits = flags and 5
                if (styleBits != lastFlags) {
                    lastFlags = styleBits
                    textPaint.typeface = when {
                        (styleBits and 5) == 5 -> boldItalicTypeface
                        (styleBits and 1) != 0 -> boldTypeface
                        (styleBits and 4) != 0 -> italicTypeface
                        else -> baseTypeface
                    }
                }
                textPaint.color = fg
                val charCount = Character.toChars(cp, charBuf, 0)
                rc.drawText(charBuf, 0, charCount, x, baseY, textPaint)

                if ((flags and (8 or 1024 or 2048)) != 0) {
                    graphicPaint.color = fg
                    graphicPaint.strokeWidth = max(1.5f, cellHeight * 0.05f)
                    if ((flags and 1024) != 0) {
                        graphicPaint.style = Paint.Style.STROKE
                        wavePath.reset()
                        val wy = bottom - graphicPaint.strokeWidth * 1.5f
                        val amp = max(1.5f, cellHeight * 0.06f)
                        wavePath.moveTo(x, wy)
                        wavePath.quadTo(x + cellWidth * 0.25f, wy - amp, x + cellWidth * 0.5f, wy)
                        wavePath.quadTo(x + cellWidth * 0.75f, wy + amp, x + cellWidth, wy)
                        rc.drawPath(wavePath, graphicPaint)
                        graphicPaint.style = Paint.Style.FILL
                    } else if ((flags and 2048) != 0) {
                        val u1 = bottom - graphicPaint.strokeWidth * 3f
                        val u2 = bottom - graphicPaint.strokeWidth
                        rc.drawLine(x, u1, x + cellWidth, u1, graphicPaint)
                        rc.drawLine(x, u2, x + cellWidth, u2, graphicPaint)
                    } else {
                        val u = bottom - graphicPaint.strokeWidth
                        rc.drawLine(x, u, x + cellWidth, u, graphicPaint)
                    }
                }

                if ((flags and 128) != 0) {
                    graphicPaint.color = fg
                    graphicPaint.strokeWidth = max(1.5f, cellHeight * 0.05f)
                    val sy = top + cellHeight * 0.52f
                    rc.drawLine(x, sy, x + cellWidth, sy, graphicPaint)
                }
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (isDualPaneActive() && event.pointerCount == 1) {
                val b = computeSplitBounds()
                val topOff = b[0]
                val divTop = b[2]
                val divBot = b[3]
                val activeBotY = b[5]

                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        if (event.y in (divTop - dpF(8f))..(divBot + dpF(8f))) {
                            stopTextSelection()
                            triggerHaptic(0.8f)
                            isDraggingSplitDivider = true
                            splitDividerDownAction = when {
                                event.x >= width - dpF(44f) -> 2 // Close split segment
                                event.x >= width - dpF(82f) -> 1 // Swap panes segment
                                event.x in dpF(8f)..dpF(62f) -> 3 // Top session segment tap
                                event.x in dpF(62f)..dpF(120f) -> 4 // Bottom session segment tap
                                else -> 0 // Drag ratio handle
                            }
                            invalidate()
                            return true
                        } else if (event.y < divTop) {
                            if (nativeGetActiveIndex() != splitTopSessionIdx) {
                                stopTextSelection()
                                triggerHaptic(0.65f)
                                nativeSwitchSession(splitTopSessionIdx)
                                rows = splitTopRows
                                scrollOffset = 0
                                rebuildTabs()
                                syncInputConnectionWithGrid()
                                invalidateAllRows()
                            }
                        } else if (event.y > divBot) {
                            if (nativeGetActiveIndex() != splitBottomSessionIdx) {
                                stopTextSelection()
                                triggerHaptic(0.65f)
                                nativeSwitchSession(splitBottomSessionIdx)
                                rows = splitBotRows
                                scrollOffset = 0
                                rebuildTabs()
                                syncInputConnectionWithGrid()
                                invalidateAllRows()
                            }
                        }
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (isDraggingSplitDivider) {
                            if (splitDividerDownAction == 0) {
                                val span = (activeBotY - topOff - dpF(28f)).coerceAtLeast(cellHeight * 4f)
                                val newRatio = ((event.y - topOff - dpF(14f)) / span).coerceIn(0.25f, 0.75f)
                                if (abs(newRatio - splitVerticalRatio) > 0.008f) {
                                    splitVerticalRatio = newRatio
                                    syncSize(forceResize = false)
                                }
                            }
                            return true
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (isDraggingSplitDivider) {
                            val act = splitDividerDownAction
                            isDraggingSplitDivider = false
                            splitDividerDownAction = 0
                            if (event.actionMasked == MotionEvent.ACTION_UP) {
                                when (act) {
                                    2 -> toggleSplitScreenMode()
                                    1 -> swapSplitScreenPanes()
                                    3 -> {
                                        if (nativeGetActiveIndex() != splitTopSessionIdx) {
                                            nativeSwitchSession(splitTopSessionIdx)
                                            rows = splitTopRows
                                            scrollOffset = 0
                                            rebuildTabs()
                                            syncInputConnectionWithGrid()
                                            invalidateAllRows()
                                            triggerHaptic(0.7f)
                                        }
                                    }
                                    4 -> {
                                        if (nativeGetActiveIndex() != splitBottomSessionIdx) {
                                            nativeSwitchSession(splitBottomSessionIdx)
                                            rows = splitBotRows
                                            scrollOffset = 0
                                            rebuildTabs()
                                            syncInputConnectionWithGrid()
                                            invalidateAllRows()
                                            triggerHaptic(0.7f)
                                        }
                                    }
                                    else -> syncSize(forceResize = true)
                                }
                            } else {
                                invalidate()
                            }
                            return true
                        }
                    }
                }
            }

            if (nativeIsSelectingText() && event.pointerCount == 1) {
                lastDragTouchX = event.x
                lastDragTouchY = event.y
                val effTopY = computeEffectiveRow0Y()
                val dragRes = nativeOnSelectionTouchPx(
                    event.actionMasked,
                    scrollOffset,
                    event.x,
                    event.y - effTopY,
                    cellWidth,
                    cellHeight,
                    width.toFloat(),
                    (height.toFloat() - effTopY).coerceAtLeast(cellHeight * 2f),
                    handleRadiusPx
                )
                if (dragRes == 1) {
                    isDraggingSelectionHandle = true
                    actionMode?.hide(-1)
                    val topEdgeTrigger = computeGridTopOffsetPx() + cellHeight * 1.6f
                    val botEdgeTrigger = height.toFloat() - computeTotalBottomOcclusionPx() - cellHeight * 1.6f
                    if (event.y < topEdgeTrigger || event.y > botEdgeTrigger) {
                        if (!isAutoScrollRunning) {
                            isAutoScrollRunning = true
                            postDelayed(selectionAutoScrollRunnable, 20L)
                        }
                    } else {
                        isAutoScrollRunning = false
                        removeCallbacks(selectionAutoScrollRunnable)
                    }
                    invalidateAllRows()
                    return true
                } else if (dragRes == 2) {
                    isDraggingSelectionHandle = false
                    isAutoScrollRunning = false
                    removeCallbacks(selectionAutoScrollRunnable)
                    if (copyOnSelect) {
                        val selTxt = nativeGetSelectedText()
                        if (selTxt.isNotEmpty()) copyToClipboard(selTxt, false)
                    }
                    actionMode?.hide(0)
                    actionMode?.invalidateContentRect()
                    invalidateAllRows()
                    return true
                }
            }

            scaleDetector.onTouchEvent(event)
            if (!scaleDetector.isInProgress) {
                gestureDetector.onTouchEvent(event)
            }
            return true
        }

        override fun onCheckIsTextEditor(): Boolean = true

        /**
         * Gboard-Compatible InputConnection:
         * 1. Uses `InputType.TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or TYPE_TEXT_FLAG_NO_SUGGESTIONS`
         *    so Gboard ALWAYS displays its top suggestion bar & inline clipboard paste chip!
         * 2. Mirrors the current terminal command line before the cursor into `mirrorEditable`
         *    so when you swipe left on Gboard's Backspace key (`⌫`), Gboard selects words via
         *    `setSelection(start, end)` and we highlight those exact words in the terminal via
         *    `nativeSetPreDeleteCount(end - start)` before deleting them on release!
         */
        private var currentInputConnection: TerminalInputConnection? = null

        internal fun syncInputConnectionWithGrid() {
            currentInputConnection?.syncWithTerminalGrid(true)
        }

        internal fun pasteTextNatively(text: String) {
            if (text.isEmpty()) return
            stopTextSelection()
            nativeSendText(text, true)
            currentInputConnection?.onNativeTextPasted(text)
        }

        /**
         * Native Gboard-Compatible InputConnection:
         * - Uses `InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS` (WITHOUT
         *   `TYPE_TEXT_VARIATION_VISIBLE_PASSWORD`, because password mode forces Gboard to treat the
         *   entire line as a single password token instead of separate words!).
         * - Tracks `terminalSentLine` vs `localBuffer` and sends only the exact character/backspace delta
         *   to the PTY (`applyLocalBufferDiffToPty()`), so Gboard's native word-by-word Backspace swipe
         *   (`1 word -> 2 words -> 3 words -> N words` proportional to swipe distance!) works 100% natively!
         */
        override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
            outAttrs.inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_FILTER or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN or
                EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                EditorInfo.IME_ACTION_NONE

            val initialText = nativeGetInputLineBeforeCursor()
            outAttrs.initialSelStart = initialText.length
            outAttrs.initialSelEnd = initialText.length

            val conn = TerminalInputConnection(initialText)
            currentInputConnection = conn
            return conn
        }

        inner class TerminalInputConnection(initialText: String) : BaseInputConnection(this@TerminalSurface, true) {
            private val localBuffer = SpannableStringBuilder(initialText)
            private var terminalSentLine = initialText
            private var preDeleteCount = 0
            private var lastPreDeleteCount = 0
            private var lastPreDeleteUptimeMs = 0L
            private var batchDepth = 0
            private var lastLocalEditUptimeMs = 0L
            private var extractedTextRequest: ExtractedTextRequest? = null
            private var extractedTextToken = 0

            init {
                Selection.setSelection(localBuffer, initialText.length)
            }

            override fun getEditable(): Editable = localBuffer

            private fun notifySelectionUpdate() {
                if (batchDepth > 0) return
                val curLen = localBuffer.length
                val s = safeClampInt(Selection.getSelectionStart(localBuffer), 0, max(0, curLen))
                val e = safeClampInt(Selection.getSelectionEnd(localBuffer), 0, max(0, curLen))
                val imm = context.getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.updateSelection(this@TerminalSurface, s, e, -1, -1)
                if (extractedTextRequest != null) {
                    imm?.updateExtractedText(this@TerminalSurface, extractedTextToken, buildExtractedText())
                }
            }

            private fun buildExtractedText(): ExtractedText {
                val curLen = localBuffer.length
                val s = safeClampInt(Selection.getSelectionStart(localBuffer), 0, max(0, curLen))
                val e = safeClampInt(Selection.getSelectionEnd(localBuffer), 0, max(0, curLen))
                return ExtractedText().apply {
                    text = localBuffer.toString()
                    startOffset = 0
                    partialStartOffset = -1
                    partialEndOffset = -1
                    selectionStart = s
                    selectionEnd = e
                    flags = 0
                }
            }

            internal fun syncWithTerminalGrid(notifyIme: Boolean) {
                if (preDeleteCount > 0 || batchDepth > 0 || nativeIsSelectingText()) return
                val now = SystemClock.uptimeMillis()
                val gridLine = nativeGetInputLineBeforeCursor()
                if (gridLine.length >= localBuffer.length || (now - lastLocalEditUptimeMs) > 45L) {
                    if (localBuffer.toString() != gridLine) {
                        localBuffer.clear()
                        localBuffer.append(gridLine)
                        terminalSentLine = gridLine
                        Selection.setSelection(localBuffer, localBuffer.length)
                        if (notifyIme) {
                            notifySelectionUpdate()
                        }
                    }
                }
            }

            /**
             * Diffs `terminalSentLine` (what is currently on the PTY command line) with `localBuffer`
             * (what Gboard has edited/composed/deleted) and sends the minimal KEYCODE_DEL + text delta.
             */
            private fun applyLocalBufferDiffToPty() {
                if (batchDepth > 0) return
                if (nativeIsSelectingText()) {
                    val gridLine = nativeGetInputLineBeforeCursor()
                    localBuffer.clear()
                    localBuffer.append(gridLine)
                    terminalSentLine = gridLine
                    Selection.setSelection(localBuffer, localBuffer.length)
                    return
                }
                val currentStr = localBuffer.toString()
                val lastNl = max(currentStr.lastIndexOf('\n'), currentStr.lastIndexOf('\r'))
                if (lastNl >= 0) {
                    // Contains newline: send everything added after terminalSentLine
                    val common = commonPrefixLength(terminalSentLine, currentStr)
                    val delCount = (terminalSentLine.length - common).coerceAtLeast(0)
                    for (i in 0 until delCount) {
                        nativeSendKeyEvent(KeyEvent.KEYCODE_DEL, 0, 0)
                    }
                    val toAdd = currentStr.substring(common)
                    if (toAdd.isNotEmpty()) {
                        nativeSendText(toAdd, toAdd.length > 1)
                    }
                    val tail = if (lastNl + 1 < currentStr.length) currentStr.substring(lastNl + 1) else ""
                    localBuffer.clear()
                    localBuffer.append(tail)
                    Selection.setSelection(localBuffer, localBuffer.length)
                    terminalSentLine = tail
                    lastLocalEditUptimeMs = SystemClock.uptimeMillis()
                    notifySelectionUpdate()
                    return
                }

                val common = commonPrefixLength(terminalSentLine, currentStr)
                val gridLine = nativeGetInputLineBeforeCursor()
                val maxSafeDel = max(terminalSentLine.length, gridLine.length)
                val delCount = safeClampInt(terminalSentLine.length - common, 0, max(0, maxSafeDel))
                for (i in 0 until delCount) {
                    nativeSendKeyEvent(KeyEvent.KEYCODE_DEL, 0, 0)
                }
                val toAdd = currentStr.substring(common)
                if (toAdd.isNotEmpty()) {
                    nativeSendText(toAdd, toAdd.length > 1)
                }
                terminalSentLine = currentStr
                lastLocalEditUptimeMs = SystemClock.uptimeMillis()
                notifySelectionUpdate()
            }

            private fun commonPrefixLength(a: String, b: String): Int {
                val n = min(a.length, b.length)
                var i = 0
                while (i < n && a[i] == b[i]) {
                    i++
                }
                return i
            }

            private fun activeOrRecentPreDeleteCount(): Int {
                if (preDeleteCount > 0) return preDeleteCount
                val now = SystemClock.uptimeMillis()
                if (lastPreDeleteCount > 0 && (now - lastPreDeleteUptimeMs) <= 75L) {
                    return lastPreDeleteCount
                }
                return 0
            }

            private fun consumeActivePreDeleteIntoLocalBuffer(): Boolean {
                val del = activeOrRecentPreDeleteCount()
                if (del <= 0) return false
                preDeleteCount = 0
                lastPreDeleteCount = 0
                nativeSetPreDeleteCount(0)
                BaseInputConnection.removeComposingSpans(localBuffer)
                val curLen = localBuffer.length
                val newLen = max(0, curLen - del)
                localBuffer.delete(newLen, curLen)
                Selection.setSelection(localBuffer, newLen)
                return true
            }

            internal fun onNativeTextPasted(pasted: String) {
                if (preDeleteCount > 0) {
                    preDeleteCount = 0
                    nativeSetPreDeleteCount(0)
                }
                val lastNl = max(pasted.lastIndexOf('\n'), pasted.lastIndexOf('\r'))
                if (lastNl >= 0) {
                    val tail = if (lastNl + 1 < pasted.length) pasted.substring(lastNl + 1) else ""
                    localBuffer.clear()
                    localBuffer.append(tail)
                } else {
                    localBuffer.append(pasted)
                }
                terminalSentLine = localBuffer.toString()
                Selection.setSelection(localBuffer, localBuffer.length)
                lastLocalEditUptimeMs = SystemClock.uptimeMillis()
                notifySelectionUpdate()
            }

            override fun beginBatchEdit(): Boolean {
                batchDepth++
                return super.beginBatchEdit()
            }

            override fun endBatchEdit(): Boolean {
                if (batchDepth > 0) batchDepth--
                val res = super.endBatchEdit()
                if (batchDepth == 0) {
                    if (preDeleteCount == 0) {
                        applyLocalBufferDiffToPty()
                    } else {
                        notifySelectionUpdate()
                    }
                }
                return res
            }

            override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText {
                syncWithTerminalGrid(false)
                if ((flags and InputConnection.GET_EXTRACTED_TEXT_MONITOR) != 0 && request != null) {
                    extractedTextRequest = request
                    extractedTextToken = request.token
                }
                return buildExtractedText()
            }

            override fun getSurroundingText(beforeLength: Int, afterLength: Int, flags: Int): SurroundingText {
                syncWithTerminalGrid(false)
                val curLen = localBuffer.length
                val s = safeClampInt(Selection.getSelectionStart(localBuffer), 0, max(0, curLen))
                val e = safeClampInt(Selection.getSelectionEnd(localBuffer), 0, max(0, curLen))
                val minSel = min(s, e)
                val maxSel = max(s, e)
                val start = max(0, minSel - max(0, beforeLength))
                val end = min(curLen, maxSel + max(0, afterLength))
                val sub = localBuffer.subSequence(start, end)
                return SurroundingText(sub, minSel - start, maxSel - start, start)
            }

            override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence {
                syncWithTerminalGrid(false)
                return super.getTextBeforeCursor(n, flags) ?: ""
            }

            override fun getTextAfterCursor(n: Int, flags: Int): CharSequence {
                syncWithTerminalGrid(false)
                return super.getTextAfterCursor(n, flags) ?: ""
            }

            override fun getSelectedText(flags: Int): CharSequence {
                return super.getSelectedText(flags) ?: ""
            }

            override fun setSelection(start: Int, end: Int): Boolean {
                if (nativeIsSelectingText()) return true
                if (preDeleteCount == 0 && batchDepth == 0) {
                    syncWithTerminalGrid(false)
                }
                val curLen = localBuffer.length
                val s = safeClampInt(start, 0, max(0, curLen))
                val e = safeClampInt(end, 0, max(0, curLen))
                if (s != e) {
                    BaseInputConnection.removeComposingSpans(localBuffer)
                }
                super.setSelection(s, e)
                val newCount = max(0, max(s, e) - min(s, e))
                val now = SystemClock.uptimeMillis()
                if (newCount == 0 && preDeleteCount > 0) {
                    lastPreDeleteCount = preDeleteCount
                    lastPreDeleteUptimeMs = now
                } else if (newCount > 0) {
                    lastPreDeleteCount = newCount
                    lastPreDeleteUptimeMs = now
                }
                if (newCount != preDeleteCount) {
                    preDeleteCount = newCount
                    nativeSetPreDeleteCount(newCount)
                    if (newCount > 0) {
                        triggerHaptic(0.5f)
                    }
                }
                notifySelectionUpdate()
                return true
            }

            override fun deleteSurroundingText(leftLength: Int, rightLength: Int): Boolean {
                stopTextSelection()
                if (activeOrRecentPreDeleteCount() > 0) {
                    consumeActivePreDeleteIntoLocalBuffer()
                    applyLocalBufferDiffToPty()
                } else if (localBuffer.isEmpty() && leftLength > 0) {
                    // Fallback for alt-screen TUI apps (vim / nano) when localBuffer is empty
                    if (nativeGetInputLineBeforeCursor().isEmpty() && (nativeGetModesMask() and 1) != 0) {
                        for (i in 0 until leftLength) {
                            nativeSendKeyEvent(KeyEvent.KEYCODE_DEL, 0, 0)
                        }
                    }
                } else {
                    super.deleteSurroundingText(leftLength, rightLength)
                    applyLocalBufferDiffToPty()
                }
                if (rightLength > 0) {
                    for (i in 0 until rightLength) {
                        nativeSendKeyEvent(KeyEvent.KEYCODE_FORWARD_DEL, 0, 0)
                    }
                }
                rearmLockedModifiersIfNeeded()
                resetScrollAndBlink()
                return true
            }

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
                return deleteSurroundingText(beforeLength, afterLength)
            }

            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                val str = text?.toString() ?: ""
                stopTextSelection()
                val shouldConsumePreDel = if (str.isEmpty()) activeOrRecentPreDeleteCount() > 0 else preDeleteCount > 0
                if (shouldConsumePreDel) {
                    consumeActivePreDeleteIntoLocalBuffer()
                    if (str.isNotEmpty()) {
                        localBuffer.append(str)
                        Selection.setSelection(localBuffer, localBuffer.length)
                    }
                    applyLocalBufferDiffToPty()
                } else {
                    lastPreDeleteCount = 0
                    super.commitText(str, newCursorPosition)
                    applyLocalBufferDiffToPty()
                }
                rearmLockedModifiersIfNeeded()
                resetScrollAndBlink()
                return true
            }

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
                val str = text?.toString() ?: ""
                stopTextSelection()
                val shouldConsumePreDel = if (str.isEmpty()) activeOrRecentPreDeleteCount() > 0 else preDeleteCount > 0
                if (shouldConsumePreDel) {
                    consumeActivePreDeleteIntoLocalBuffer()
                    if (str.isNotEmpty()) {
                        localBuffer.append(str)
                        Selection.setSelection(localBuffer, localBuffer.length)
                    }
                    applyLocalBufferDiffToPty()
                } else {
                    lastPreDeleteCount = 0
                    super.setComposingText(str, newCursorPosition)
                    BaseInputConnection.removeComposingSpans(localBuffer)
                    applyLocalBufferDiffToPty()
                }
                rearmLockedModifiersIfNeeded()
                resetScrollAndBlink()
                return true
            }

            override fun setComposingRegion(start: Int, end: Int): Boolean {
                val curLen = localBuffer.length
                return super.setComposingRegion(safeClampInt(start, 0, max(0, curLen)), safeClampInt(end, 0, max(0, curLen)))
            }

            override fun finishComposingText(): Boolean {
                return super.finishComposingText()
            }

            override fun commitCorrection(correctionInfo: CorrectionInfo?): Boolean = true

            override fun replaceText(
                start: Int,
                end: Int,
                text: CharSequence,
                newCursorPosition: Int,
                textAttribute: TextAttribute?
            ): Boolean {
                stopTextSelection()
                if (activeOrRecentPreDeleteCount() > 0) {
                    consumeActivePreDeleteIntoLocalBuffer()
                } else {
                    val curLen = localBuffer.length
                    val s = safeClampInt(min(start, end), 0, max(0, curLen))
                    val e = safeClampInt(max(start, end), 0, max(0, curLen))
                    if (e > s) {
                        localBuffer.delete(s, e)
                    }
                }
                val sText = text.toString()
                if (sText.isNotEmpty()) {
                    localBuffer.append(sText)
                }
                Selection.setSelection(localBuffer, localBuffer.length)
                applyLocalBufferDiffToPty()
                rearmLockedModifiersIfNeeded()
                resetScrollAndBlink()
                return true
            }

            override fun performContextMenuAction(id: Int): Boolean {
                when (id) {
                    android.R.id.paste, android.R.id.pasteAsPlainText -> {
                        stopTextSelection()
                        pasteFromClipboard()
                        return true
                    }
                    android.R.id.copy -> {
                        copyToClipboard(nativeGetSelectedText(), true)
                        stopTextSelection()
                        return true
                    }
                    android.R.id.selectAll -> {
                        nativeSelectAll(scrollOffset)
                        showColorOsFloatingActionMode()
                        invalidateAllRows()
                        return true
                    }
                }
                return super.performContextMenuAction(id)
            }

            override fun sendKeyEvent(event: KeyEvent): Boolean {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    if (event.keyCode == KeyEvent.KEYCODE_DEL) {
                        if (preDeleteCount > 0) {
                            consumeActivePreDeleteIntoLocalBuffer()
                            applyLocalBufferDiffToPty()
                        } else if (localBuffer.isNotEmpty()) {
                            BaseInputConnection.removeComposingSpans(localBuffer)
                            val newLen = max(0, localBuffer.length - 1)
                            localBuffer.delete(newLen, localBuffer.length)
                            Selection.setSelection(localBuffer, newLen)
                            applyLocalBufferDiffToPty()
                        } else {
                            nativeSendKeyEvent(KeyEvent.KEYCODE_DEL, 0, 0)
                        }
                        resetScrollAndBlink()
                        return true
                    }
                    if (event.keyCode == KeyEvent.KEYCODE_ENTER || event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                        BaseInputConnection.removeComposingSpans(localBuffer)
                        localBuffer.clear()
                        terminalSentLine = ""
                        Selection.setSelection(localBuffer, 0)
                        preDeleteCount = 0
                        nativeSetPreDeleteCount(0)
                        lastLocalEditUptimeMs = SystemClock.uptimeMillis()
                        this@TerminalSurface.onKeyDown(event.keyCode, event)
                        notifySelectionUpdate()
                        return true
                    }
                    if (preDeleteCount > 0) {
                        consumeActivePreDeleteIntoLocalBuffer()
                        applyLocalBufferDiffToPty()
                    }
                    val unicode = event.getUnicodeChar(event.metaState and KeyEvent.META_CTRL_MASK.inv())
                    val isModActive = (event.metaState and (KeyEvent.META_CTRL_ON or KeyEvent.META_ALT_ON)) != 0 ||
                        (nativeGetModifierMask() != 0)
                    if (!isModActive) {
                        if (event.keyCode == KeyEvent.KEYCODE_SPACE) {
                            BaseInputConnection.removeComposingSpans(localBuffer)
                            localBuffer.append(' ')
                            terminalSentLine += " "
                            Selection.setSelection(localBuffer, localBuffer.length)
                            lastLocalEditUptimeMs = SystemClock.uptimeMillis()
                        } else if (unicode >= 0x20 && unicode != 0x7F) {
                            BaseInputConnection.removeComposingSpans(localBuffer)
                            val ch = unicode.toChar()
                            localBuffer.append(ch)
                            terminalSentLine += ch
                            Selection.setSelection(localBuffer, localBuffer.length)
                            lastLocalEditUptimeMs = SystemClock.uptimeMillis()
                        }
                    }
                    this@TerminalSurface.onKeyDown(event.keyCode, event)
                    notifySelectionUpdate()
                }
                return true
            }
        }

        override fun onKeyPreIme(keyCode: Int, event: KeyEvent): Boolean {
            if (keyCode == KeyEvent.KEYCODE_BACK && nativeIsSelectingText()) {
                if (event.action == KeyEvent.ACTION_UP) {
                    stopTextSelection()
                }
                return true
            }
            return super.onKeyPreIme(keyCode, event)
        }

        private var lastKeyRepeatDispatchUptimeMs = 0L

        override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
            if (nativeIsSelectingText()) {
                if (keyCode == KeyEvent.KEYCODE_BACK) {
                    stopTextSelection()
                    return true
                }
                stopTextSelection()
            }

            if (keyCode == KeyEvent.KEYCODE_PASTE) {
                pasteFromClipboard()
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                if (event.repeatCount == 0) {
                    val mask = nativeDispatchCustomKey("CTRL")
                    syncModifierButtons(mask)
                }
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                if (event.repeatCount == 0) {
                    val mask = nativeDispatchCustomKey("ALT")
                    syncModifierButtons(mask)
                }
                return true
            }

            if (event.repeatCount > 0) {
                val heldMs = event.eventTime - event.downTime
                if (heldMs < keyRepeatDelayMs) {
                    return true
                }
                val nowMs = SystemClock.uptimeMillis()
                if (nowMs - lastKeyRepeatDispatchUptimeMs < keyRepeatIntervalMs) {
                    return true
                }
                lastKeyRepeatDispatchUptimeMs = nowMs
            } else {
                lastKeyRepeatDispatchUptimeMs = SystemClock.uptimeMillis()
            }

            val unicode = event.getUnicodeChar(event.metaState and KeyEvent.META_CTRL_MASK.inv())
            val res = nativeSendKeyEvent(keyCode, unicode, event.metaState)
            rearmLockedModifiersIfNeeded()
            resetScrollAndBlink()

            if (res == 2) {
                closeCurrentSession()
                return true
            }
            return res != 0 || super.onKeyDown(keyCode, event)
        }
    }

    companion object {
        init {
            System.loadLibrary("mtermux-core")
        }

        @JvmStatic external fun nativeRegisterSurface(surface: View?)
        @JvmStatic external fun nativeInitAndPollBootstrap(nativeLibDir: String): Int
        @JvmStatic external fun nativeNewSession(asRoot: Boolean, rows: Int, cols: Int, cellW: Int, cellH: Int): Int
        @JvmStatic external fun nativeSwitchSession(index: Int)
        @JvmStatic external fun nativeCloseSession(index: Int): Int
        @JvmStatic external fun nativeDestroyAll()
        @JvmStatic external fun nativeGetSessionCount(): Int
        @JvmStatic external fun nativeGetActiveIndex(): Int
        @JvmStatic external fun nativeIsSessionRoot(index: Int): Boolean
        @JvmStatic external fun nativeResizeActive(rows: Int, cols: Int, cellW: Int, cellH: Int)
        @JvmStatic external fun nativeConsumeFrameDirty(): Boolean
        @JvmStatic external fun nativeConsumeOsc52Clipboard(): String?
        @JvmStatic external fun nativeDispatchCustomKey(keyLabel: String): Int
        @JvmStatic external fun nativeGetModifierMask(): Int
        @JvmStatic external fun nativeSendText(text: String, isPaste: Boolean)
        @JvmStatic external fun nativeSendKeyEvent(keyCode: Int, unicodeChar: Int, metaState: Int): Int
        @JvmStatic external fun nativeSendMouse(button: Int, col: Int, row: Int, pressed: Boolean)
        @JvmStatic external fun nativeGetActiveScrollback(): Int
        @JvmStatic external fun nativeIsRowDirty(screenRow: Int): Boolean
        @JvmStatic external fun nativeClearDirtyFlags()
        @JvmStatic external fun nativePackRowRender(
            scrollOffset: Int,
            screenRow: Int,
            outBgRuns: IntArray,
            outGlyphs: IntArray
        ): Int
        @JvmStatic external fun nativeSetPreDeleteCount(count: Int)
        @JvmStatic external fun nativeGetInputLineBeforeCursor(): String
        @JvmStatic external fun nativePingHostMs(host: String, port: Int, timeoutMs: Int): Int
        @JvmStatic external fun nativeBuildSshCommand(
            host: String,
            port: Int,
            user: String,
            authType: Int,
            secret: String,
            localFwds: String,
            remoteFwds: String,
            dynamicPort: String,
            jumpHost: String,
            keepAliveSec: Int,
            tunnelOnlyN: Boolean,
            compression: Boolean,
            forwardAgent: Boolean,
            ipv4Only: Boolean,
            customFlags: String,
            startupCmd: String,
            withAskPass: Boolean
        ): String
        @JvmStatic external fun nativeParseSshCommand(rawCmd: String): String
        @JvmStatic external fun nativeExecLocalRootCmd(shellCmd: String): String
        @JvmStatic external fun nativeListLocalDir(dirPath: String, showHidden: Boolean, searchQuery: String): String
        @JvmStatic external fun nativeListRemoteSftpDir(
            host: String,
            port: Int,
            user: String,
            authType: Int,
            secret: String,
            jumpHost: String,
            remoteDir: String,
            showHidden: Boolean,
            searchQuery: String
        ): String
        @JvmStatic external fun nativeExecRemoteSftp(
            host: String,
            port: Int,
            user: String,
            authType: Int,
            secret: String,
            jumpHost: String,
            remoteShCmd: String
        ): String
        @JvmStatic external fun nativeGetInstalledPackages(): String
        @JvmStatic external fun nativeGetCursorState(): Int
        @JvmStatic external fun nativeGetModesMask(): Int
        @JvmStatic external fun nativeGetTranscriptText(): String
        @JvmStatic external fun nativeStartTextSelection(scrollOffset: Int, screenCol: Int, screenRow: Int)
        @JvmStatic external fun nativeOnSelectionTouchPx(
            action: Int,
            scrollOffset: Int,
            touchX: Float,
            touchY: Float,
            cellW: Float,
            cellH: Float,
            viewW: Float,
            viewH: Float,
            radiusPx: Float
        ): Int
        @JvmStatic external fun nativeGetSelectionGeometryPx(
            scrollOffset: Int,
            cellW: Float,
            cellH: Float,
            viewW: Float,
            viewH: Float,
            radiusPx: Float,
            outGeom: FloatArray
        ): Boolean
        @JvmStatic external fun nativeStopTextSelection(): Boolean
        @JvmStatic external fun nativeIsSelectingText(): Boolean
        @JvmStatic external fun nativeSelectAll(scrollOffset: Int)
        @JvmStatic var activeInstance: TermuxActivity? = null
        @JvmStatic external fun nativeSetDefaultCursorShape(shape: Int)
        @JvmStatic external fun nativeSetMaxScrollback(maxLines: Int)
        @JvmStatic external fun nativeGetSelectedText(): String
        @JvmStatic external fun nativeGenerateColorSpec2026Palette(seedArgb: Int, styleIndex: Int): IntArray
        @JvmStatic
        external fun nativeDiscoverCustomFonts(): String

        @JvmStatic
        external fun nativeComputeM3LoadingPolygon(
            phase: Float,
            pullProgress: Float,
            isRefreshing: Boolean,
            radiusPx: Float
        ): FloatArray

        @JvmStatic
        external fun nativeStageKeyOrParseFileZillaXml(
            input: String,
            isFileZillaXml: Boolean
        ): String

        @JvmStatic
        external fun nativeEvalAnimCurve(curveType: Int, t: Float): Float

        @JvmStatic
        external fun nativeComputeLiquidPillStep(
            rawT: Float,
            movingRight: Boolean,
            startLeft: Float,
            startRight: Float,
            endLeft: Float,
            endRight: Float,
            liveOuterW: Float,
            liveTabW: Float,
            minPillW: Float
        ): FloatArray

        @JvmStatic
        external fun nativeCalculateDirWeight(dirPath: String): LongArray

        @JvmStatic
        external fun nativeConvertChmodInfo(
            input: String,
            isDir: Boolean,
            bitMaskOverride: Int
        ): String

        @JvmStatic
        external fun nativeResizeSessionAt(
            index: Int,
            rows: Int,
            cols: Int,
            cellW: Int,
            cellH: Int
        )

        @JvmStatic
        external fun nativeConsumeSessionFrameDirty(index: Int): Boolean

        @JvmStatic
        external fun nativeGetSessionCursorState(index: Int): Int

        @JvmStatic
        external fun nativePackSessionRowRender(
            index: Int,
            scrollOffset: Int,
            screenRow: Int,
            outBgRuns: IntArray,
            outGlyphs: IntArray
        ): Int

        @JvmStatic
        external fun nativeTokenizeCodeSyntax(
            codeStr: String,
            fileNameStr: String
        ): IntArray
    }
}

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

    override fun onDestroy() {
        super.onDestroy()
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
