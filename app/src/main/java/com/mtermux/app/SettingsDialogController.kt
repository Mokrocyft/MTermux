@file:Suppress("DEPRECATION", "ClickableViewAccessibility", "SetTextI18n", "UNUSED_PARAMETER", "UNUSED_VARIABLE", "UNUSED_VALUE", "NAME_SHADOWING", "RedundantOverride")

package com.mtermux.app

import android.app.Dialog
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.animation.ValueAnimator
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedDispatcher
import com.mtermux.R
import java.io.File
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

import com.mtermux.app.TermuxActivity.ColorPreviewCanvasView
import com.mtermux.app.TermuxActivity.Companion.nativeDiscoverCustomFonts
import com.mtermux.app.TermuxActivity.Companion.nativeGenerateThemePalette
import com.mtermux.app.TermuxActivity.Companion.nativeSetDefaultCursorShape
import com.mtermux.app.TermuxActivity.Companion.nativeSetMaxScrollback

internal fun TermuxActivity.showCategorizedSettingsDialog() {
    var settingsBackCallback: OnBackAnimationCallback? = null
    val dlg = object : Dialog(this, R.style.Theme_Termux_TranslucentOverlay) {
        override fun onStart() {
            super.onStart()
            settingsBackCallback?.let { cb ->
                ignoreErr {
                    onBackInvokedDispatcher.registerOnBackInvokedCallback(
                        OnBackInvokedDispatcher.PRIORITY_OVERLAY,
                        cb
                    )
                }
            }
        }

        override fun onStop() {
            settingsBackCallback?.let { cb ->
                ignoreErr { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(cb) }
            }
            super.onStop()
        }
    }
    dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dlg.window?.apply {
        setFormat(android.graphics.PixelFormat.TRANSLUCENT)
        setBackgroundDrawable(ColorDrawable(0x00000000))
        addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        clearFlags(
            WindowManager.LayoutParams.FLAG_DIM_BEHIND or
                WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
        )
        setDimAmount(0f)
        setWindowAnimations(0)
        isStatusBarContrastEnforced = false
        isNavigationBarContrastEnforced = false
        setLayout(MP, MP)
        attributes = attributes.apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        setDecorFitsSystemWindows(false)
    }

    val pageRoot = FrameLayout(this).apply { setBackgroundColor(uiSurface) }
    applySafeWindowInsets(pageRoot, extraLeftDp = 0, extraTopDp = 8, extraRightDp = 0, extraBottomDp = 8)

    val mainCol = col {
        layoutParams = flp(MP, MP)
    }
    pageRoot.addView(mainCol)

    // Minimalist Top AppToolbar (No "Material 3" subtitle!)
    val toolbar = row(Gravity.CENTER_VERTICAL) { setPadding(dp(16), dp(8), dp(16), dp(10)) }
    val backBtn = FrameLayout(this).apply {
        background = tonalBg(uiSurfaceContainer, dp(20))
        layoutParams = llp(dp(40), dp(40), e = dp(14))
        addView(MaterialIconView(this@showCategorizedSettingsDialog, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
        attachSmoothPressAnimation(this, 0.90f)
    }
    val titleTv = tv(tr("Настройки", "Settings"), sp = 21f, color = COLOR_TEXT_BRIGHT, bold = true) {
        layoutParams = llp(0, WC, 1f)
    }
    toolbar.addView(backBtn)
    toolbar.addView(titleTv)
    mainCol.addView(toolbar)

    // Two-layer stage for Android 17 Predictive Back Gesture preview!
    val stageFrame = FrameLayout(this).apply { layoutParams = llp(MP, 0, 1f) }
    val homeScroll = ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        layoutParams = flp(MP, MP)
    }
    val homeContainer = col {
        setPadding(dp(16), dp(4), dp(16), dp(40))
    }
    homeScroll.addView(homeContainer)

    val detailScroll = ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        setBackgroundColor(uiSurface)
        visibility = View.GONE
        layoutParams = flp(MP, MP)
    }
    val detailContainer = col {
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
            if (::rootLayout.isInitialized) {
                ensureCenteredPivot(rootLayout)
                animEngine.morph(rootLayout, alpha = 1f, tx = 0f, ty = 0f, sx = 1f, sy = 1f, durationMs = 190L, interp = predictiveCommitInterpolator)
            }
            pageRoot.animate()
                .scaleX(0.86f)
                .scaleY(0.86f)
                .alpha(0f)
                .setDuration(190L)
                .setInterpolator(predictiveCommitInterpolator)
                .withEndAction {
                    resetActivityBackdropAfterPredictiveBack()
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
    // Shrinks the active page toward 88% with rounded 28dp corners and previews the previous screen underneath!
    val predictiveBackCallback = object : OnBackAnimationCallback {
        override fun onBackStarted(backEvent: BackEvent) {
            homeScroll.animate().cancel()
            detailScroll.animate().cancel()
            pageRoot.animate().cancel()
            if (!inSubPage && ::rootLayout.isInitialized) {
                rootLayout.animate().cancel()
            }
        }

        override fun onBackProgressed(backEvent: BackEvent) {
            if (inSubPage) {
                applyPredictiveBackPreview(detailScroll, homeScroll, backEvent)
            } else {
                val backdrop = if (::rootLayout.isInitialized) rootLayout else null
                applyPredictiveBackPreview(pageRoot, backdrop, backEvent)
            }
        }

        override fun onBackCancelled() {
            if (inSubPage) {
                cancelPredictiveBackPreview(detailScroll, homeScroll)
            } else {
                val backdrop = if (::rootLayout.isInitialized) rootLayout else null
                cancelPredictiveBackPreview(pageRoot, backdrop, restoreBackgroundToFull = true)
            }
        }

        override fun onBackInvoked() {
            triggerHaptic(0.75f)
            navigateBackToHomeMenu()
        }
    }
    settingsBackCallback = predictiveBackCallback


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
        refreshThemePalette()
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

    // Sub-page 1: Цвета и палитра (System Dynamic Monet by default + 4 styles + Monochrome)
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
            val swatchCanvases = ArrayList<Pair<Int, ColorPreviewCanvasView>>(ACCENT_SEEDS.size)
            val swatchCardBg = segmentedCardBg(0, 1, uiSurfaceLow, 0, 24f, 5f)
            val seedSectionWrap = col {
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
                    val toks = nativeGenerateThemePalette(effSeed, styleOpt.index)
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
                makeSwitchCard(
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
                            nativeGenerateThemePalette(sArgb, monetStyleIndex),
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
            val swatchCard = col {
                setPadding(dp(18), dp(16), dp(18), dp(16))
                background = swatchCardBg
            }
            val (swatchScroll, swatchRow) = makeHorizontalChipRow()

            for (seedOpt in ACCENT_SEEDS) {
                val previewTokens = nativeGenerateThemePalette(seedOpt.seedArgb, monetStyleIndex)
                val isSel = (colorSeedArgb == seedOpt.seedArgb)
                val swatchCanvas = ColorPreviewCanvasView(
                    this,
                    tokens = previewTokens,
                    isSwatchWithCenter = true,
                    seedCenterColor = seedOpt.seedArgb,
                    isSwatchSelected = isSel
                ).apply { layoutParams = llp(dp(50), dp(50)) }
                swatchCanvases.add(seedOpt.seedArgb to swatchCanvas)

                val swatchWrap = col(Gravity.CENTER_HORIZONTAL) {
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
                                nativeGenerateThemePalette(sArgb, monetStyleIndex),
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
                val styleTokens = nativeGenerateThemePalette(effectiveSeed, styleOpt.index)
                val fillCol = if (isSel) styleTokens[2] else uiSurfaceLow
                val titleCol = if (isSel) styleTokens[3] else COLOR_TEXT_BRIGHT
                val subCol = if (isSel) withAlpha(styleTokens[3], 205) else COLOR_TEXT_DIM

                styleCardCurFill[idx] = fillCol
                styleCardCurTitleCol[idx] = titleCol
                styleCardCurSubCol[idx] = subCol

                val cardBg = segmentedCardBg(idx, MONET_STYLES_2026.size, fillCol, 0, 24f, 5f)
                styleCardBgs.add(cardBg)

                val styleCard = row(Gravity.CENTER_VERTICAL) {
                    setPadding(dp(18), dp(15), dp(18), dp(15))
                    background = cardBg
                    layoutParams = llp(b = if (idx < MONET_STYLES_2026.lastIndex) dp(2) else dp(8))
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
                    layoutParams = llp(dp(56), dp(56), e = dp(16))
                }
                styleCardCanvases.add(previewCv)
                styleCard.addView(previewCv)

                val textCol = col {
                    layoutParams = llp(0, WC, 1f)
                }
                val tTv = tv(styleOpt.title, sp = 15.5f, color = titleCol, bold = true)
                val sTv = tv(tr(styleOpt.description, enDescriptions[idx]), sp = 12f, color = subCol) { setPadding(0, dp(3), 0, 0) }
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
                makeChooseCard(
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
                makeSwitchCard(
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
                makeChooseCard(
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
                makeSwitchCard(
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
                makeSwitchCard(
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
                makeChooseCard(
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

            val blinkNames = listOf("Smooth (VS Code)", "Phase (VS Code)", "Expand (VS Code)", "Blink", "Solid")
            detailContainer.addView(
                makeChooseCard(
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
                makeSwitchCard(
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
            row1Tokens.addAll(splitExtraKeysRow(lines[0]))
        }
        if (lines.size > 1) {
            row2Tokens.addAll(splitExtraKeysRow(lines[1]))
        }
        var activeEditRow = 0

        fun persistRows() {
            val builtSpec = buildString {
                if (row1Tokens.isNotEmpty()) append(row1Tokens.joinToString(EXTRA_KEYS_TOKEN_SEP))
                if (row2Tokens.isNotEmpty()) {
                    if (isNotEmpty()) append("\n")
                    append(row2Tokens.joinToString(EXTRA_KEYS_TOKEN_SEP))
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
                if (ls.isNotEmpty()) row1Tokens.addAll(splitExtraKeysRow(ls[0]))
                if (ls.size > 1) row2Tokens.addAll(splitExtraKeysRow(ls[1]))
                persistRows()
                populateKeyboardPage()
            }

            val curPresetIdx = when {
                row1Tokens.isEmpty() && row2Tokens.isEmpty() -> 3
                row2Tokens.isNotEmpty() -> 1
                row1Tokens == splitExtraKeysRow(VIM_TMUX_EXTRA_KEYS_SPEC) -> 2
                else -> 0
            }

            detailContainer.addView(makeSectionLabel(tr("Раскладка панели", "Extra keys layout")))
            detailContainer.addView(
                makeChooseCard(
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
                makeChooseCard(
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
                makeSwitchCard(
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
            val activeKeysCard = col {
                setPadding(dp(16), dp(14), dp(16), dp(16))
                background = segmentedCardBg(0, 2, uiSurfaceLow, 0, 24f, 5f)
                layoutParams = llp(b = dp(2))
            }

            if (targetList.isEmpty()) {
                activeKeysCard.addView(tv(tr("Ряд пуст — выберите клавиши из каталога ниже", "Row is empty — tap keys from the catalog below"), sp = 12.5f, color = COLOR_TEXT_DIM, gravity = Gravity.CENTER) {
                    background = tonalBg(uiSurfaceContainer, dp(14))
                    setPadding(dp(12), dp(16), dp(12), dp(16))
                    layoutParams = llp(b = dp(10))
                })
            } else {
                activeKeysCard.addView(tv(tr("Удерживайте клавишу для перетаскивания • Нажмите ✕ для удаления",
                        "Hold & drag any key to reorder • Tap ✕ to remove"), sp = 11.5f, color = COLOR_TEXT_DIM) {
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
                    layoutParams = llp(MP, gridTotalH, b = dp(12))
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

                    val lblTv = tv(disp, sp = 12.5f, color = COLOR_TEXT_BRIGHT, singleLine = true, gravity = Gravity.CENTER) {
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        layoutParams = flp(MP, MP, Gravity.CENTER, e = dp(18))
                    }
                    slotView.addView(lblTv)

                    val delBadge = FrameLayout(this).apply {
                        background = tonalBg(uiSurfaceContainer, dp(10))
                        layoutParams = flp(dp(20), dp(20), Gravity.END or Gravity.CENTER_VERTICAL)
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
                                    if (hypot(dx, dy) > dpF(10f)) v.removeCallbacks(startDragRunnable)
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
                    dragGrid.addView(slotView, flp(dp(72), cellH))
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

            // Balanced 3-button Material 3 connected action bar: [+ Своя клавиша | Очистить | Сброс]
            val actBarOuter = row(Gravity.CENTER_VERTICAL) {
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
                return tv(label, sp = 12.2f, bold = true, singleLine = true, gravity = Gravity.CENTER) {
                    setTextColor(if (isPrimary) uiOnAccentContainer else COLOR_TEXT_BRIGHT)
                    background = makeConnectedSegmentDrawable(
                        if (isPrimary) uiAccentContainer else uiSurfaceHigh,
                        dpF(leftR),
                        dpF(rightR)
                    )
                    layoutParams = llp(0, dp(36), weightVal).apply {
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
                    val (bindDlg, bindSheet) = createSheetDialog(420)
                    bindSheet.addView(tv(tr("Конструктор клавиши / макроса", "Custom Key & Macro Builder"), sp = 18f, color = COLOR_TEXT_BRIGHT, bold = true) {
                        setPadding(0, 0, 0, dp(4))
                    })
                    bindSheet.addView(tv(tr("Создайте кнопку для мгновенного ввода команды, текста или сочетания клавиш", "Create a button to send a shell command, text snippet, or key combo"), sp = 12f, color = COLOR_TEXT_DIM) {
                        setPadding(0, 0, 0, dp(10))
                    })

                    var macroMode = 0 // 0 = CMD (with Enter), 1 = TXT (without Enter), 2 = Key / Combo
                    val modeRow = row {
                        setPadding(0, 0, 0, dp(10))
                    }
                    val lblEdit = EditText(this).apply {
                        hint = tr("Надпись на кнопке (напр. top, git, C-c)", "Button label (e.g. top, git, C-c)")
                        setHintTextColor(COLOR_TEXT_DIM)
                        setTextColor(COLOR_TEXT_BRIGHT)
                        typeface = Typeface.MONOSPACE
                        sp(13f)
                        background = tonalBg(uiSurfaceLow, dp(14))
                        setPadding(dp(14), dp(10), dp(14), dp(10))
                        setSingleLine(true)
                    }
                    val actEdit = EditText(this).apply {
                        hint = tr("Команда с авто-Enter (напр. htop)", "Shell command with Enter (e.g. htop)")
                        setHintTextColor(COLOR_TEXT_DIM)
                        setTextColor(COLOR_TEXT_BRIGHT)
                        typeface = Typeface.MONOSPACE
                        sp(13f)
                        background = tonalBg(uiSurfaceLow, dp(14))
                        setPadding(dp(14), dp(10), dp(14), dp(10))
                        setSingleLine(true)
                        layoutParams = llp(t = dp(8))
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
                                tv(mTitle, sp = 12f, bold = true, singleLine = true, gravity = Gravity.CENTER) {
                                    setTextColor(if (sel) uiOnAccentContainer else COLOR_TEXT_BRIGHT)
                                    background = tonalBg(if (sel) uiAccentContainer else uiSurfaceHigh, dp(12))
                                    layoutParams = llp(0, dp(34), 1f).apply {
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

                    bindSheet.addView(tv(tr("Готовые шаблоны (нажмите для подстановки):", "Quick templates (tap to fill):"), sp = 11.5f, color = COLOR_TEXT_DIM) {
                        setPadding(0, dp(10), 0, dp(6))
                    })
                    val tplGrid = col {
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
                        val tRow = row {
                            layoutParams = llp(b = dp(6))
                        }
                        for ((idxT, itemT) in tChunk.withIndex()) {
                            val (tLbl, tAct, tMode) = itemT
                            tRow.addView(
                                tv(tLbl, sp = 11.8f, color = COLOR_TEXT_BRIGHT, singleLine = true, gravity = Gravity.CENTER) {
                                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                                    background = tonalBg(uiSurfaceHigh, dp(10))
                                    layoutParams = llp(0, dp(34), 1f).apply {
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

                    val btnBar = row(Gravity.END) { setPadding(0, dp(12), 0, 0) }
                    btnBar.addView(makeChip(tr("Отмена", "Cancel"), false) { bindDlg.dismiss() })
                    btnBar.addView(makeChip(tr("Добавить", "Add"), true) {
                        if (targetList.size >= MAX_EXTRA_KEYS_PER_ROW) {
                            toast(tr("Максимум $MAX_EXTRA_KEYS_PER_ROW клавиш в одном ряду", "Maximum $MAX_EXTRA_KEYS_PER_ROW keys per row"))
                            bindDlg.dismiss()
                            return@makeChip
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
                    toast(tr("Клавиши сброшены по умолчанию", "Extra keys reset to default"))
                }
            )
            activeKeysCard.addView(actBarOuter)
            detailContainer.addView(activeKeysCard)

            val catalogCard = col {
                setPadding(dp(16), dp(14), dp(16), dp(16))
                background = segmentedCardBg(1, 2, uiSurfaceLow, 0, 24f, 5f)
            }
            catalogCard.addView(tv(tr("Каталог специальных клавиш", "Special keys catalog"), sp = 14.5f, color = COLOR_TEXT_BRIGHT, bold = true) {
                setPadding(dp(2), 0, dp(2), dp(2))
            })
            catalogCard.addView(tv(tr("Нажмите на любую клавишу, чтобы добавить её в выбранный ряд", "Tap any key to add it to the currently edited row"), sp = 11.5f, color = COLOR_TEXT_DIM) {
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
                catalogCard.addView(tv(catName, sp = 11.8f, color = uiAccent, bold = true) { setPadding(dp(2), dp(8), dp(2), dp(6)) })
                for (kChunk in keyItems.chunked(4)) {
                    val gridRow = row {
                        layoutParams = llp(b = dp(6))
                    }
                    for ((colIdx, k) in kChunk.withIndex()) {
                        val (d, _) = parseKeyToken(k)
                        val alreadyInRow = targetList.contains(k)
                        gridRow.addView(
                            tv(if (alreadyInRow) "✓ $d" else "+ $d", sp = 12.2f, singleLine = true, gravity = Gravity.CENTER) {
                                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                                setTextColor(if (alreadyInRow) uiOnAccentContainer else COLOR_TEXT_BRIGHT)
                                background = tonalBg(
                                    if (alreadyInRow) uiAccentContainer else uiSurfaceHigh,
                                    dp(12)
                                )
                                layoutParams = llp(0, dp(38), 1f).apply {
                                    if (colIdx < 3) marginEnd = dp(6)
                                }
                                attachSmoothPressAnimation(this, 0.94f)
                                setOnClickListener {
                                    triggerHaptic(0.8f)
                                    if (targetList.size >= MAX_EXTRA_KEYS_PER_ROW) {
                                        toast(tr("Максимум $MAX_EXTRA_KEYS_PER_ROW клавиш в одном ряду", "Maximum $MAX_EXTRA_KEYS_PER_ROW keys per row"))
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
                makeSwitchCard(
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
                makeChooseCard(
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
        return row(Gravity.CENTER_VERTICAL) {
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = segmentedCardBg(index, total, uiSurfaceLow, 0, 24f, 5f)
            layoutParams = llp(b = if (index < total - 1) dp(2) else dp(10))

            addView(
                FrameLayout(this@showCategorizedSettingsDialog).apply {
                    background = tonalBg(uiAccentContainer, dp(14))
                    layoutParams = llp(dp(44), dp(44), e = dp(16))
                    addView(MaterialIconView(this@showCategorizedSettingsDialog, icon, uiAccent, 22f, 2.1f))
                }
            )

            val textCol = this@showCategorizedSettingsDialog.col {
                layoutParams = llp(0, WC, 1f, e = dp(10))
            }
            textCol.addView(this@showCategorizedSettingsDialog.tv(title, sp = 16.5f, color = COLOR_TEXT_BRIGHT, bold = true))
            textCol.addView(this@showCategorizedSettingsDialog.tv(subtitle, sp = 13f, color = COLOR_TEXT_DIM) {
                typeface = mediumTypeface
                setPadding(0, dp(2), 0, 0)
            })
            addView(textCol)

            addView(
                MaterialIconView(this@showCategorizedSettingsDialog, M3Icon.CHEVRON_RIGHT, COLOR_TEXT_DIM, 20f, 2.0f).apply {
                    layoutParams = llp(dp(24), dp(24))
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
                total = 4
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
                total = 4
            ) {
                requestIgnoreBatteryOptimizationsPermission()
            }
        )

        homeContainer.addView(
            makeMainSettingsNavCard(
                title = tr("Диагностика и краш-логи", "Diagnostics & crash logs"),
                subtitle = tr("Просмотр и копирование ~/.mtermux_crash.log и событий", "View and copy ~/.mtermux_crash.log and diagnostic events"),
                icon = M3Icon.FILE,
                index = 2,
                total = 4
            ) {
                showCrashDiagnosticsDialog()
            }
        )

        homeContainer.addView(
            makeMainSettingsNavCard(
                title = tr("Бэкап и восстановление (JSON)", "Backup & restore (JSON)"),
                subtitle = tr("Экспорт и импорт настроек, клавиш и SSH-профилей", "Export and import settings, extra keys, and SSH profiles"),
                icon = M3Icon.DOWNLOAD,
                index = 3,
                total = 4
            ) {
                val (bDlg, bSheet) = createSheetDialog(360)
                val backupFile = run {
                    val pub = java.io.File("/sdcard/Download/mtermux_backup.json")
                    if (pub.parentFile?.canWrite() == true) pub
                    else java.io.File(getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: filesDir, "mtermux_backup.json")
                }
                bSheet.addView(tv(tr("Резервная копия настроек", "Settings backup"), sp = 17f, color = COLOR_TEXT_BRIGHT, bold = true) {
                    setPadding(dp(4), 0, dp(4), dp(6))
                })
                bSheet.addView(tv(backupFile.absolutePath, sp = 11.5f, color = COLOR_TEXT_DIM, mono = true) {
                    setPadding(dp(4), 0, dp(4), dp(12))
                })
                val expBtn = tv(tr("Экспортировать в JSON", "Export to JSON"), sp = 13.5f, color = uiOnAccent, bold = true, gravity = Gravity.CENTER) {
                    setPadding(dp(16), dp(12), dp(16), dp(12))
                    background = tonalBg(uiAccent, dp(16))
                    layoutParams = llp(b = dp(8))
                    setOnClickListener {
                        triggerHaptic(0.9f)
                        val us = '\u001F'
                        val rs = '\u001E'
                        val prefsSb = StringBuilder()
                        for ((k, v) in prefs.all) {
                            if (k.startsWith("ssh_servers_")) continue
                            val ty = when (v) {
                                is Boolean -> "b"
                                is Int -> "i"
                                is Float -> "f"
                                is Long -> "l"
                                is String -> "s"
                                else -> null
                            } ?: continue
                            if (prefsSb.isNotEmpty()) prefsSb.append(rs)
                            prefsSb.append(ty).append(us).append(k).append(us).append(v.toString())
                        }
                        val servers = loadSshServers()
                        val sshSb = StringBuilder()
                        for (srv in servers) {
                            if (sshSb.isNotEmpty()) sshSb.append(rs)
                            val keyPath = if (srv.authType == 1) srv.secretOrKeyPath else ""
                            sshSb.append(srv.id).append(us)
                                .append(srv.label).append(us)
                                .append(srv.host).append(us)
                                .append(srv.port).append(us)
                                .append(srv.username).append(us)
                                .append(srv.authType).append(us)
                                .append(keyPath).append(us)
                                .append(srv.startupCommand).append(us)
                                .append(srv.useCompression).append(us)
                                .append(srv.forwardAgent).append(us)
                                .append(srv.localForwards).append(us)
                                .append(srv.remoteForwards).append(us)
                                .append(srv.dynamicSocksPort).append(us)
                                .append(srv.jumpHost).append(us)
                                .append(srv.keepAliveSec).append(us)
                                .append(srv.tunnelOnlyN).append(us)
                                .append(srv.ipv4Only).append(us)
                                .append(srv.customFlags)
                        }
                        val ok = TermuxActivity.nativeExportBackupJson(prefsSb.toString(), sshSb.toString(), backupFile.absolutePath)
                        if (ok) {
                            toast(tr("Сохранено (${servers.size} SSH): ${backupFile.name}", "Saved (${servers.size} SSH): ${backupFile.name}"), true)
                            bDlg.dismiss()
                        } else {
                            toast(tr("Ошибка экспорта бэкапа", "Export failed"), true)
                        }
                    }
                }
                val impBtn = tv(tr("Импортировать из JSON", "Import from JSON"), sp = 13.5f, color = COLOR_TEXT_BRIGHT, bold = true, gravity = Gravity.CENTER) {
                    setPadding(dp(16), dp(12), dp(16), dp(12))
                    background = tonalBg(uiSurfaceHigh, dp(16))
                    setOnClickListener {
                        triggerHaptic(0.9f)
                        if (!backupFile.exists()) {
                            toast(tr("Файл бэкапа не найден", "Backup file not found"), true)
                            return@setOnClickListener
                        }
                        val raw = TermuxActivity.nativeImportBackupJson(backupFile.absolutePath)
                        val gsIdx = raw.indexOf('\u001D')
                        if (gsIdx < 0) {
                            toast(tr("Ошибка импорта бэкапа", "Import failed"), true)
                            return@setOnClickListener
                        }
                        val prefsPart = raw.substring(0, gsIdx)
                        val sshPart = raw.substring(gsIdx + 1)
                        val ed = prefs.edit()
                        if (prefsPart.isNotEmpty()) {
                            for (rec in prefsPart.split('\u001E')) {
                                val p1 = rec.indexOf('\u001F')
                                val p2 = if (p1 >= 0) rec.indexOf('\u001F', p1 + 1) else -1
                                if (p1 <= 0 || p2 <= p1) continue
                                val ty = rec.substring(0, p1)
                                val k = rec.substring(p1 + 1, p2)
                                val v = rec.substring(p2 + 1)
                                when (ty) {
                                    "b" -> ed.putBoolean(k, v == "true")
                                    "i" -> v.toIntOrNull()?.let { ed.putInt(k, it) }
                                    "f" -> v.toFloatOrNull()?.let { ed.putFloat(k, it) }
                                    "l" -> v.toLongOrNull()?.let { ed.putLong(k, it) }
                                    "s" -> ed.putString(k, v)
                                }
                            }
                        }
                        ed.apply()
                        if (sshPart.isNotEmpty()) {
                            val existing = loadSshServers()
                            val seen = existing.map { "${it.username}@${it.host}:${it.port}" }.toMutableSet()
                            var idx = 0
                            for (rec in sshPart.split('\u001E')) {
                                val f = rec.split('\u001F')
                                if (f.size < 18) continue
                                val host = f[2].trim()
                                if (host.isEmpty()) continue
                                val user = f[4].ifEmpty { "root" }
                                val port = f[3].toIntOrNull() ?: 22
                                if (!seen.add("$user@$host:$port")) continue
                                existing.add(SshServerProfile(
                                    id = f[0].ifEmpty { "ssh_${System.currentTimeMillis()}_${idx++}" },
                                    label = f[1].ifEmpty { host },
                                    host = host, port = port, username = user,
                                    authType = f[5].toIntOrNull() ?: 0,
                                    secretOrKeyPath = f[6],
                                    startupCommand = f[7],
                                    useCompression = f[8] == "true",
                                    forwardAgent = f[9] == "true",
                                    localForwards = f[10],
                                    remoteForwards = f[11],
                                    dynamicSocksPort = f[12],
                                    jumpHost = f[13],
                                    keepAliveSec = f[14].toIntOrNull() ?: 0,
                                    tunnelOnlyN = f[15] == "true",
                                    ipv4Only = f[16] == "true",
                                    customFlags = f[17]
                                ))
                            }
                            saveSshServers(existing)
                        }
                        toast(tr("Настройки восстановлены — перезапуск…", "Settings restored — reloading…"), true)
                        bDlg.dismiss()
                        dlg.dismiss()
                        recreate()
                    }
                }
                bSheet.addView(expBtn)
                bSheet.addView(impBtn)
                bDlg.show()
            }
        )
    }

    rebuildHomeMenu()
    animateCenteredDialogAppear(pageRoot)
    dlg.setContentView(pageRoot)
    dlg.setOnDismissListener {
        resetActivityBackdropAfterPredictiveBack()
        ignoreErr { dlg.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(predictiveBackCallback) }
    }
    dlg.show()
}
