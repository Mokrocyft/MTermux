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

import com.mtermux.app.TermuxActivity.Companion.nativeDispatchCustomKey
import com.mtermux.app.TermuxActivity.Companion.nativeGetModifierMask
import com.mtermux.app.TermuxActivity.Companion.nativeSendText

internal fun TermuxActivity.parseKeyToken(rawToken: String): Pair<String, String> {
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

internal fun TermuxActivity.restLeftR(baseR: Float, outerR: Float, morphT: Float): Float =
    baseR + (outerR - baseR) * morphT

internal fun TermuxActivity.rebuildExtraKeysBar() {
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

internal fun TermuxActivity.dispatchExtraKeyWithHoldSupport(actionSpec: String) {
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

internal fun TermuxActivity.rearmLockedModifiersIfNeeded() {
    var mask = nativeGetModifierMask()
    if (ctrlLocked && (mask and 1) == 0) {
        mask = nativeDispatchCustomKey("CTRL")
    }
    if (altLocked && (mask and 2) == 0) {
        mask = nativeDispatchCustomKey("ALT")
    }
    syncModifierButtons(mask)
}

internal fun TermuxActivity.createExtraKeyButton(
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
