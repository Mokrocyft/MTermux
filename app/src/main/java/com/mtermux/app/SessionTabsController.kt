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

import com.mtermux.app.TermuxActivity.MaterialIconView
import com.mtermux.app.TermuxActivity.Companion.nativeCloseSession
import com.mtermux.app.TermuxActivity.Companion.nativeGetActiveIndex
import com.mtermux.app.TermuxActivity.Companion.nativeGetSessionCount
import com.mtermux.app.TermuxActivity.Companion.nativeInitAndPollBootstrap
import com.mtermux.app.TermuxActivity.Companion.nativeIsSessionRoot
import com.mtermux.app.TermuxActivity.Companion.nativeNewSession
import com.mtermux.app.TermuxActivity.Companion.nativeSendText
import com.mtermux.app.TermuxActivity.Companion.nativeSwitchSession

internal fun TermuxActivity.syncModifierButtons(mask: Int) {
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

internal fun TermuxActivity.createSession(asRoot: Boolean, runStartupCmd: Boolean = true) {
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

internal fun TermuxActivity.toggleSplitScreenMode(preferredSecondIdx: Int = -1) {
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

internal fun TermuxActivity.swapSplitScreenPanes() {
    if (!splitScreenEnabled || nativeGetSessionCount() < 2) return
    val tmp = splitTopSessionIdx
    splitTopSessionIdx = splitBottomSessionIdx
    splitBottomSessionIdx = tmp
    terminalSurface.syncSize(forceResize = true)
    rebuildTabs()
    terminalSurface.invalidateAllRows()
}

internal fun TermuxActivity.closeCurrentSession() {
    val active = nativeGetActiveIndex()
    if (active < 0) {
        exitAppCompletely()
        return
    }
    terminalSurface.stopTextSelection()
    val countBefore = nativeGetSessionCount()
    if (countBefore <= 1) {
        val rem = nativeCloseSession(active)
        if (rem <= 0) {
            exitAppCompletely()
        } else {
            KeepAliveService.refreshStatus(this)
        }
        return
    }

    val closedIdx = active
    val closedWasRoot = nativeIsSessionRoot(closedIdx)
    val closedLabel = (if (closedWasRoot) "# " else "$ ") + (closedIdx + 1)

    val rem = nativeCloseSession(active)
    if (rem <= 0) {
        exitAppCompletely()
    } else {
        KeepAliveService.refreshStatus(this)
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

internal fun TermuxActivity.showTabContextMenu(tabIndex: Int) {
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
                addView(MaterialIconView(this@showTabContextMenu, act.first, if (isDel) COLOR_ROOT else uiAccent, 18.5f, 2.0f))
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

internal fun TermuxActivity.rebuildTabs(
    closedTabIndex: Int = -1,
    closedTabWasRoot: Boolean = false,
    closedTabText: String = ""
) {
    if (!isTabSlidingIndicatorReady) return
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

            val scrollX = if (isTabScrollReady) tabScroll.scrollX else 0
            val viewportW = if (isTabScrollReady && tabScroll.width > 0) tabScroll.width else 99999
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
    if (isTabOuterContainerReady && isTabScrollReady) {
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
        if (isTabScrollReady && count > 4) {
            val startIdx = (active - 2).coerceIn(0, max(0, count - 4))
            val snapTarget = tabViews.getOrNull(startIdx)
            val targetScrollX = ((snapTarget?.left ?: targetView.left) - dp(1)).coerceAtLeast(0)
            tabScroll.smoothScrollTo(targetScrollX, 0)
            tabScroll.postDelayed({ updateSessionTabsBentoGeometry() }, 60L)
        } else if (isTabScrollReady) {
            tabScroll.scrollTo(0, 0)
            updateSessionTabsBentoGeometry()
        }
    }
}

internal fun TermuxActivity.copyToClipboard(text: String?, showToast: Boolean, isSensitive: Boolean = false) {
    if (text.isNullOrEmpty()) return
    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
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

internal fun TermuxActivity.pasteFromClipboard() {
    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val clip = cm.primaryClip ?: return
    if (clip.itemCount == 0) return
    val text = clip.getItemAt(0).coerceToText(this)
    if (!text.isNullOrEmpty()) {
        terminalSurface.pasteTextNatively(text.toString())
        rearmLockedModifiersIfNeeded()
        terminalSurface.resetScrollAndBlink()
    }
}

internal fun TermuxActivity.hasClipboardText(): Boolean {
    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    if (!cm.hasPrimaryClip()) return false
    val desc = cm.primaryClipDescription ?: return true
    return desc.hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_PLAIN) ||
        desc.hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_HTML) ||
        desc.mimeTypeCount > 0
}
