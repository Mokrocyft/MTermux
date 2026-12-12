package com.mtermux.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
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
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.OverScroller
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.window.BackEvent
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.mtermux.R
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Extracted Material 3 choice dialogs & toggle/selector cards from TermuxActivity.kt

internal fun TermuxActivity.showChooseDialog(
    title: String,
    items: List<String>,
    descriptions: List<String?> = emptyList(),
    selectedIndex: Int,
    onSelected: (Int) -> Unit
) {
    if (items.isEmpty()) return
    val (dlg, sheet) = createSheetDialog(430)
    sheet.setPadding(dp(22), dp(22), dp(22), dp(16))

    var currentIndex = safeClampInt(selectedIndex, 0, max(0, items.lastIndex))

    sheet.addView(tv(title, sp = 18.5f, color = COLOR_TEXT_BRIGHT, bold = true, gravity = Gravity.CENTER) {
        setPadding(dp(8), 0, dp(8), dp(16))
    })

    val scroll = ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        layoutParams = llp()
    }
    val segCol = col {
    }
    scroll.addView(segCol)
    sheet.addView(scroll)

    class ChooseRowRef(
        val index: Int,
        val row: LinearLayout,
        val bgDrawable: GradientDrawable,
        val radioView: TermuxActivity.M3RadioButtonView,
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
        val row = row(Gravity.CENTER_VERTICAL) {
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = bg
            tag = initialFill
            layoutParams = llp(b = if (i < items.lastIndex) dp(2) else 0)
            attachSmoothPressAnimation(this, 0.98f)
        }

        val radio = M3RadioButtonView(this, checked = isSel).apply {
            layoutParams = llp(dp(24), dp(24), e = dp(14))
        }
        row.addView(radio)

        val textCol = col {
            layoutParams = llp(0, WC, 1f)
        }
        val titleTv = tv(items[i], sp = 14.5f) {
            setTextColor(if (isSel) uiOnAccentContainer else COLOR_TEXT_BRIGHT)
            typeface = if (isSel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        textCol.addView(titleTv)

        var descTv: TextView? = null
        val desc = descriptions.getOrNull(i)
        if (!desc.isNullOrBlank()) {
            descTv = tv(desc, sp = 11.5f) {
                setTextColor(if (isSel) withAlpha(uiOnAccentContainer, 200) else COLOR_TEXT_DIM)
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

    val footer = row(Gravity.END or Gravity.CENTER_VERTICAL) { setPadding(0, dp(14), 0, 0) }
    footer.addView(tv(tr("Отмена", "Cancel"), sp = 13.5f, color = uiAccent, bold = true) {
        setPadding(dp(16), dp(10), dp(16), dp(10))
        attachSmoothPressAnimation(this, 0.93f)
        setOnClickListener {
            triggerHaptic(0.75f)
            dlg.dismiss()
        }
    })
    footer.addView(tv(tr("ОК", "OK"), sp = 13.5f, color = uiOnAccent, bold = true) {
        background = tonalBg(uiAccent, dp(18))
        setPadding(dp(20), dp(9), dp(20), dp(9))
        layoutParams = llp(WC, WC, s = dp(6))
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

internal fun TermuxActivity.makeSwitchCard(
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
    return row(Gravity.CENTER_VERTICAL) {
        setPadding(dp(18), dp(15), dp(18), dp(15))
        val cardBgDrawable = if (isMasterSwitch) {
            tonalBg(if (checked) uiAccentContainer else uiSurfaceLow, dp(28))
        } else {
            segmentedCardBg(index, total, uiSurfaceLow, 0, 22f, 5f)
        }
        background = cardBgDrawable
        layoutParams = llp(b = if (isMasterSwitch) dp(12) else if (index < total - 1) dp(2) else dp(8))

        val iconBoxBg = tonalBg(if (isMasterSwitch && checked) uiAccent else uiAccentContainer, dp(12))
        val iconView = MaterialIconView(
            this@makeSwitchCard,
            icon,
            if (isMasterSwitch && checked) uiOnAccent else uiAccent,
            20.5f,
            2.05f
        )
        val iconBox = FrameLayout(this@makeSwitchCard).apply {
            background = iconBoxBg
            layoutParams = llp(dp(40), dp(40), e = dp(14))
            addView(iconView)
        }
        addView(iconBox)

        val col = this@makeSwitchCard.col {
            layoutParams = llp(0, WC, 1f, e = dp(12))
        }
        val titleTv = this@makeSwitchCard.tv(title, sp = 15.5f, bold = true) {
            setTextColor(if (isMasterSwitch && checked) uiOnAccentContainer else COLOR_TEXT_BRIGHT)
        }
        val subTv = this@makeSwitchCard.tv(subtitle, sp = 12.8f) {
            setTextColor(if (isMasterSwitch && checked) withAlpha(uiOnAccentContainer, 215) else COLOR_TEXT_DIM)
            typeface = mediumTypeface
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

        val sw = ToggleSwitchView(this@makeSwitchCard, checked) { newVal ->
            animateMasterCardColors(newVal)
            onToggle(newVal)
        }.apply { layoutParams = llp(dp(52), dp(32)) }
        addView(sw)

        attachSmoothPressAnimation(this, 0.98f)
        setOnClickListener {
            triggerHaptic(0.85f)
            val next = !sw.isCheckedState
            sw.setCheckedAnimated(next, invokeCallback = true)
        }
    }
}

internal fun TermuxActivity.makeChooseCard(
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
    return row(Gravity.CENTER_VERTICAL) {
        setPadding(dp(18), dp(15), dp(18), dp(15))
        background = segmentedCardBg(index, total, uiSurfaceLow, 0, 22f, 5f)
        layoutParams = llp(b = if (index < total - 1) dp(2) else dp(8))

        addView(
            FrameLayout(this@makeChooseCard).apply {
                background = tonalBg(uiAccentContainer, dp(12))
                layoutParams = llp(dp(40), dp(40), e = dp(14))
                addView(MaterialIconView(this@makeChooseCard, icon, uiAccent, 20.5f, 2.05f))
            }
        )

        val col = this@makeChooseCard.col {
            layoutParams = llp(0, WC, 1f, e = dp(10))
        }
        col.addView(this@makeChooseCard.tv(title, sp = 15.5f, color = COLOR_TEXT_BRIGHT, bold = true))
        if (!subtitle.isNullOrBlank()) {
            col.addView(this@makeChooseCard.tv(subtitle, sp = 12.5f, color = COLOR_TEXT_DIM) {
                typeface = mediumTypeface
                setPadding(0, dp(2), 0, 0)
            })
        }
        val valLabelTv = this@makeChooseCard.tv(currentValText, sp = 13f, color = uiAccent, bold = true) {
            setPadding(0, dp(4), 0, 0)
            visibility = if (currentValText.isNotBlank()) View.VISIBLE else View.GONE
        }
        col.addView(valLabelTv)
        addView(col)

        addView(
            MaterialIconView(this@makeChooseCard, M3Icon.CHEVRON_RIGHT, COLOR_TEXT_DIM, 20f, 2.0f).apply {
                layoutParams = llp(dp(22), dp(22))
            }
        )

        attachSmoothPressAnimation(this, 0.98f)
        setOnClickListener {
            triggerHaptic(0.85f)
            showChooseDialog(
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
