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
internal const val COLOR_AMOLED_BG = 0xFF000000.toInt()
internal const val COLOR_SHEET_BG = 0xFF0B0E14.toInt()
internal const val COLOR_CARD_BG = 0xFF11161F.toInt()
internal const val COLOR_SURFACE = 0xFF0C0F14.toInt()
internal const val COLOR_SURFACE_PRESSED = 0xFF161C26.toInt()
internal const val COLOR_BORDER = 0xFF191E28.toInt()
internal const val COLOR_TEXT = 0xFFB8C0CC.toInt()
internal const val COLOR_TEXT_BRIGHT = 0xFFE2E8F0.toInt()
internal const val COLOR_TEXT_DIM = 0xFF6E7785.toInt()
internal const val COLOR_ROOT = 0xFFD97B73.toInt()
internal const val COLOR_ROOT_CONTAINER = 0xFF2B1212.toInt()

// Native Selection Handle Palette
internal const val COLOR_HANDLE_STEM = 0xFFC4C6CC.toInt()
internal const val COLOR_HANDLE_RING = 0xFF9EA0A8.toInt()
internal const val COLOR_HANDLE_FILL = 0xFFE8EAEF.toInt()

internal const val PREFS_NAME = "mtermux_prefs"
internal const val KEY_EXTRA_KEYS_SPEC = "extra_keys_spec_v3"
internal const val MAX_EXTRA_KEYS_PER_ROW = 8
internal const val KEY_UI_THEME_INDEX = "ui_theme_index_v1"
internal const val KEY_COLOR_SEED_V2 = "color_seed_v2"
internal const val KEY_MONET_STYLE_V2 = "monet_style_v2" // 0: Tonal Spot, 1: Neutral, 2: Vibrant, 3: Expressive (ColorSpec 2026)
internal const val KEY_FONT_SCALE = "font_scale_v1"
internal const val KEY_USE_SYSTEM_COLOR = "use_system_color_v1"
internal const val KEY_FONT_PRESET = "font_preset_v2" // 0: System UI Default, 1: System Monospace, 2: JB Mono Regular, 3: JB Mono Light, 4: JB Mono Medium, 5: JB Mono SemiBold, 6: JB Mono Bold, 7: Custom .ttf/.otf
internal const val KEY_CUSTOM_FONT_PATH = "custom_font_path_v1"
internal const val KEY_FONT_LIGATURES = "font_ligatures_v1"
internal const val KEY_LINE_SPACING_PCT = "line_spacing_pct_v1" // 85..135 (default 100)
internal const val KEY_SCROLLBACK_LINES = "scrollback_lines_v1" // default 4000
internal const val KEY_KEY_REPEAT_DELAY_MS = "key_repeat_delay_ms_v1" // 150..800 ms (default 450 ms)
internal const val KEY_KEY_REPEAT_INTERVAL_MS = "key_repeat_interval_ms_v1" // 30..250 ms (default 90 ms)
internal const val KEY_SFTP_LAST_SAVED_PATH = "sftp_last_saved_path_v1"
internal const val KEY_COPY_ON_SELECT = "copy_on_select_v1"
internal const val KEY_KEEP_SCREEN_ON = "keep_screen_on_v1"
internal const val KEY_AUTO_HIDE_EXTRA_KEYS = "auto_hide_extra_keys_v1"
internal const val KEY_APP_LANG = "app_lang_v1" // 0: Auto, 1: RU, 2: EN
internal const val ACTION_EXIT_APP = "com.mtermux.ACTION_EXIT_APP"
internal const val COLOR_PASTEL_RED = 0xFFF28B82.toInt()

// Precise Cursor & Animation Preference Keys
internal const val KEY_CURSOR_SHAPE = "cursor_shape_v2"
internal const val KEY_CURSOR_BLINK_STYLE = "cursor_blink_style_v2" // 0: VS Code Smooth, 1: Phase, 2: Expand, 3: Blink, 4: Solid
internal const val KEY_CURSOR_ALPHA_PCT = "cursor_alpha_pct_v2" // 15..100 (default 85)
internal const val KEY_CURSOR_RADIUS_TENTHS = "cursor_radius_tenths_v2" // 0..60 -> 0.0..6.0 dp (default 30 -> 3.0 dp)
internal const val KEY_CURSOR_FADE_MS = "cursor_fade_ms_v2" // 200..1200 ms half-cycle (default 500 ms)
internal const val KEY_CURSOR_SMOOTH_MOVE = "cursor_smooth_move_v1"
internal const val KEY_CURSOR_GLIDE_MS = "cursor_glide_ms_v2" // 30..220 ms (default 80 ms)

// Tactile Haptics Preference Keys
internal const val KEY_HAPTIC_ENABLED = "haptic_enabled_v1"
internal const val KEY_HAPTIC_AMPLITUDE = "haptic_amplitude_v1" // 1..255 (default 85)
internal const val KEY_HAPTIC_DURATION_MS = "haptic_duration_ms_v1" // 1..40 ms (default 7 ms)

internal const val DEFAULT_UI_THEME_INDEX = 0
internal const val DEFAULT_CURSOR_SHAPE = 0 // 0: Block, 1: Underline, 2: Bar, 3: Outline Block
internal const val DEFAULT_CURSOR_BLINK_STYLE = 0 // VS Code Smooth
internal const val DEFAULT_CURSOR_ALPHA_PCT = 85
internal const val DEFAULT_CURSOR_RADIUS_TENTHS = 30 // 3.0 dp
internal const val DEFAULT_CURSOR_FADE_MS = 500
internal const val DEFAULT_CURSOR_SMOOTH_MOVE = true
internal const val DEFAULT_CURSOR_GLIDE_MS = 80

internal const val DEFAULT_HAPTIC_ENABLED = true
internal const val DEFAULT_HAPTIC_AMPLITUDE = 85
internal const val DEFAULT_HAPTIC_DURATION_MS = 7

internal const val REQ_POST_NOTIFICATIONS = 1001

internal const val DEFAULT_EXTRA_KEYS_SPEC =
    "ESC|TAB|CTRL|ALT|▲|▼|◀|▶"

internal const val EXTENDED_EXTRA_KEYS_SPEC =
    "ESC|TAB|CTRL|ALT|HOME|▲|END|PGUP\n-|/|\\|_|◀|▼|▶|PGDN"

internal const val VIM_TMUX_EXTRA_KEYS_SPEC =
    "ESC|:|CTRL|ALT|h|j|k|l"

internal const val ITEM_COPY = 1
internal const val ITEM_PASTE = 2
internal const val ITEM_SELECT_ALL = 3
internal const val ITEM_SHARE = 4

class TermuxActivity : Activity() {

    internal lateinit var prefs: SharedPreferences
    internal lateinit var rootLayout: FrameLayout
    internal lateinit var headerBar: LinearLayout
    internal lateinit var tabOuterContainer: FrameLayout
    internal lateinit var tabScroll: HorizontalScrollView
    internal lateinit var tabStrip: LinearLayout
    internal lateinit var tabSlidingIndicator: View
    internal val isTabSlidingIndicatorReady: Boolean get() = ::tabSlidingIndicator.isInitialized
    internal val isTabScrollReady: Boolean get() = ::tabScroll.isInitialized
    internal val isTabOuterContainerReady: Boolean get() = ::tabOuterContainer.isInitialized
    internal var prevActiveSessionIdx: Int = 0
    internal val prevSessionRootStates = HashMap<Int, Boolean>()
    internal lateinit var topVignetteView: View
    internal lateinit var bottomVignetteView: View
    internal lateinit var extraKeysRoot: LinearLayout
    internal var isImeCurrentlyOpen: Boolean = false
    internal var isImeTransitionActive: Boolean = false
    internal var isExtraKeysScrollHidden: Boolean = false
    internal var autoHideExtraKeysOnScroll: Boolean = true
    internal var currentExtraKeysImeLiftPx: Float = 0f
    internal var currentExtraKeysScrollHidePx: Float = 0f
    internal var extraKeysScrollHideAnimator: ValueAnimator? = null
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
    internal var imeOpenFraction: Float = 0f
    internal var imeTransitionAnimator: ValueAnimator? = null
    internal val extraKeyRowUpdaters = ArrayList<() -> Unit>(2)
    internal lateinit var terminalSurface: TerminalSurface
    internal val modifierButtons = ArrayList<TextView>(4)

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
    internal var fileClipSource: File? = null
    internal var fileClipIsMove: Boolean = false
    internal val serverPingCacheMs = HashMap<String, Int>()

    internal var ctrlLocked = false
    internal var altLocked = false

    internal val backCallback = OnBackInvokedCallback {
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
        KeepAliveService.stopCompletely(this)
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

    internal var pendingFileImportCallback: ((android.net.Uri) -> Unit)? = null
    internal var pendingPermissionGrantedCallback: (() -> Unit)? = null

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

    internal fun ensureNotificationsAndKeepAlive() {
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
        nativeSetBackgroundMode(false)
        requestHighRefreshRate()
        nativeRegisterSurface(terminalSurface)
        terminalSurface.onActivityResume()
        terminalSurface.invalidateAllRows()
        terminalSurface.requestFocus()
        KeepAliveService.refreshStatus(this)
    }

    override fun onPause() {
        nativeSetBackgroundMode(true)
        // Release 120 Hz lock so LTPO panels immediately drop to 1-10 Hz / 60 Hz in background
        try {
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = 0
            }
        } catch (_: Throwable) {
        }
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


    // Material 3 Expressive / ArchiveTune / BakaSU / ColorBlendr Design Engine
    // (Borderless Surfaces + Predictive Back + BakaSU Morphing Indicator + EN/RU)
    internal fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val inv = 1f - t
        val a = ((c1 ushr 24) * inv + (c2 ushr 24) * t).roundToInt().coerceIn(0, 255)
        val r = (((c1 shr 16) and 0xFF) * inv + ((c2 shr 16) and 0xFF) * t).roundToInt().coerceIn(0, 255)
        val g = (((c1 shr 8) and 0xFF) * inv + ((c2 shr 8) and 0xFF) * t).roundToInt().coerceIn(0, 255)
        val b = ((c1 and 0xFF) * inv + (c2 and 0xFF) * t).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    internal fun blendColors(c1: Int, c2: Int, ratio: Float): Int = blendColor(c1, c2, ratio)

    internal fun safeClamp(value: Float, minVal: Float, maxVal: Float): Float {
        val hi = max(minVal, maxVal)
        return value.coerceIn(minVal, hi)
    }

    internal fun safeClampInt(value: Int, minVal: Int, maxVal: Int): Int {
        val hi = max(minVal, maxVal)
        return value.coerceIn(minVal, hi)
    }

    internal fun withAlpha(color: Int, alpha: Int): Int {
        return (alpha.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)
    }

    /**
     * Borderless Tonal Surface Drawable (`stroke = 0` — no contour/outline anywhere outside Terminal!).
     */
    internal fun tonalBg(fill: Int, radiusPx: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radiusPx.toFloat()
        }
    }

    /**
     * Liquid Glass Capsule Drawable with translucent top specular highlight and subtle glass edge sheen.
     */
    internal fun makeLiquidGlassPillDrawable(baseColor: Int, radiusPx: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx.toFloat()
            setColor(baseColor)
            setStroke(0, 0)
        }
    }

    internal fun makeConnectedSegmentDrawable(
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

    internal fun triggerFolderShakeAnimation(target: View, direction: Int = 1) {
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
    internal val aosp17SpatialInterpolator get() = animEngine.aosp17Interpolator
    internal val predictiveDecelerateInterpolator get() = animEngine.predictiveDecelInterpolator
    internal val predictiveCommitInterpolator get() = animEngine.predictiveCommitInterp

    internal fun ensureCenteredPivot(target: View) {
        val w = if (target.width > 0) target.width.toFloat() else resources.displayMetrics.widthPixels.toFloat()
        val h = if (target.height > 0) target.height.toFloat() else resources.displayMetrics.heightPixels.toFloat()
        target.pivotX = w * 0.5f
        target.pivotY = h * 0.5f
    }

    internal fun applyRoundedCornersProgress(target: View, radiusPx: Float) {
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
    internal fun applyPredictiveBackPreview(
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

    internal fun cancelPredictiveBackPreview(foregroundView: View, backgroundView: View?) {
        ensureCenteredPivot(foregroundView)
        animEngine.morph(foregroundView, alpha = 1f, tx = 0f, ty = 0f, sx = 1f, sy = 1f, durationMs = 200L, interp = aosp17SpatialInterpolator) {
            applyRoundedCornersProgress(foregroundView, 0f)
        }
        if (backgroundView != null) {
            ensureCenteredPivot(backgroundView)
            animEngine.morph(backgroundView, alpha = 0.50f, tx = 0f, ty = 0f, sx = 0.94f, sy = 0.94f, durationMs = 200L, interp = aosp17SpatialInterpolator)
        }
    }

    internal fun animateAosp17PageTransition(target: View, forward: Boolean = true) {
        val dist = dpF(24f)
        target.alpha = 0f
        target.translationX = if (forward) dist else -dist
        target.translationY = 0f
        target.scaleX = 1f
        target.scaleY = 1f
        target.post { ensureCenteredPivot(target) }
        animEngine.morph(target, alpha = 1f, tx = 0f, durationMs = 220L, interp = aosp17SpatialInterpolator)
    }

    internal fun animateCenteredDialogAppear(sheet: View) {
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
    internal fun makeM3FloatingSurfaceDrawable(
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

    internal fun attachSmoothPressAnimation(target: View, minScale: Float = 0.95f) {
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

    internal fun createExpressiveDialog(maxWidthDp: Int = 430): Pair<Dialog, LinearLayout> {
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
    internal fun showBakaSuChooseDialog(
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

    internal fun animateSectionExpandCollapse(sectionView: View, expand: Boolean, durationMs: Long = 280L) {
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

    internal fun makeExpressiveChip(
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

    internal fun makeHorizontalChipRow(): Pair<HorizontalScrollView, LinearLayout> {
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

    internal val mediumTypeface: Typeface by lazy {
        try {
            Typeface.create("sans-serif-medium", Typeface.NORMAL)
        } catch (_: Throwable) {
            Typeface.DEFAULT_BOLD
        }
    }

    internal fun makeSectionLabel(textStr: String): TextView {
        return TextView(this).apply {
            text = textStr
            setTextColor(uiAccent)
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(dp(16), dp(14), dp(16), dp(6))
        }
    }

    internal fun makeSeekBarCard(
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

    internal fun makeBakaSuSwitchCard(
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

    internal fun makeBakaSuChooseCard(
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

    internal var headerActionsUpdateTheme: (() -> Unit)? = null

    internal fun makeHeaderConnectedActionsGroup(): LinearLayout {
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

    // SSH Server Persistence (delegated to SshCryptoStore Android Keystore AES-256-GCM vault)


    internal fun pillBg(fill: Int, stroke: Int, radiusPx: Int, strokeWidthPx: Int = -1): GradientDrawable {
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
    internal fun segmentedCardBg(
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

    internal fun requestHighRefreshRate() {
        val d = display ?: return
        val best = d.supportedModes.maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply {
            preferredDisplayModeId = best.modeId
        }
    }

    internal fun startForegroundKeepAlive() {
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
            if (TerminalShortcuts.handleKeyDown(keyCode, event, object : TerminalShortcuts.Host {
                override fun onShortcutCopy() {
                    val sel = nativeGetSelectedText()
                    if (sel.isNotEmpty()) {
                        copyToClipboard(sel, showToast = true)
                        stopTextSelection()
                    } else {
                        showTranscriptCopyDialog()
                    }
                }
                override fun onShortcutPaste() = pasteFromClipboard()
                override fun onShortcutNewSession() = createSession(asRoot = false)
                override fun onShortcutCloseSession() = closeCurrentSession()
                override fun onShortcutAdjustFontScale(delta: Float) = setCustomFontScale(fontScale + delta)
                override fun onShortcutResetFontScale() = setCustomFontScale(1.0f)
            })) {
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
        @JvmStatic external fun nativeSetBackgroundMode(inBackground: Boolean)
        @JvmStatic external fun nativeSetPowerSaveMode(powerSave: Boolean)
        @JvmStatic external fun nativeShouldAutoReleaseWakeLock(): Boolean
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
