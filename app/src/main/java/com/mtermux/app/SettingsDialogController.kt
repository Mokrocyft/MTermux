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

import com.mtermux.app.TermuxActivity.ColorPreviewCanvasView
import com.mtermux.app.TermuxActivity.MaterialIconView
import com.mtermux.app.TermuxActivity.Companion.nativeDiscoverCustomFonts
import com.mtermux.app.TermuxActivity.Companion.nativeGenerateColorSpec2026Palette
import com.mtermux.app.TermuxActivity.Companion.nativeSetDefaultCursorShape
import com.mtermux.app.TermuxActivity.Companion.nativeSetMaxScrollback

internal fun TermuxActivity.showCategorizedSettingsDialog() {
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
        addView(MaterialIconView(this@showCategorizedSettingsDialog, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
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
                        addView(MaterialIconView(this@showCategorizedSettingsDialog, M3Icon.CLOSE, COLOR_TEXT_DIM, 11.5f, 2.0f))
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
                                this@showCategorizedSettingsDialog,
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
                        this@showCategorizedSettingsDialog,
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
                                            this@showCategorizedSettingsDialog,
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
                FrameLayout(this@showCategorizedSettingsDialog).apply {
                    background = tonalBg(uiAccentContainer, dp(14))
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply {
                        marginEnd = dp(16)
                    }
                    addView(MaterialIconView(this@showCategorizedSettingsDialog, icon, uiAccent, 22f, 2.1f))
                }
            )

            val textCol = LinearLayout(this@showCategorizedSettingsDialog).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(10)
                }
            }
            textCol.addView(TextView(this@showCategorizedSettingsDialog).apply {
                text = title
                setTextColor(COLOR_TEXT_BRIGHT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
                typeface = Typeface.DEFAULT_BOLD
            })
            textCol.addView(TextView(this@showCategorizedSettingsDialog).apply {
                text = subtitle
                setTextColor(COLOR_TEXT_DIM)
                typeface = mediumTypeface
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(0, dp(2), 0, 0)
            })
            addView(textCol)

            addView(
                MaterialIconView(this@showCategorizedSettingsDialog, M3Icon.CHEVRON_RIGHT, COLOR_TEXT_DIM, 20f, 2.0f).apply {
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
