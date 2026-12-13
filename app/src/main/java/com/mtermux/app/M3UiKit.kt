package com.mtermux.app

import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

// Shared Material 3 Expressive UI Kit primitives for MTermux controllers.

internal fun TermuxActivity.m3IconBadge(
    icon: M3Icon,
    bgColor: Int = uiAccentContainer,
    iconColor: Int = uiOnAccentContainer,
    sizeDp: Int = 40,
    radiusDp: Int = 12,
    iconSizeDp: Float = 20f,
    strokeDp: Float = 2.0f,
    endMarginDp: Int = 12
): FrameLayout = FrameLayout(this).apply {
    background = tonalBg(bgColor, dp(radiusDp))
    layoutParams = llp(dp(sizeDp), dp(sizeDp), e = dp(endMarginDp))
    addView(MaterialIconView(this@m3IconBadge, icon, iconColor, iconSizeDp, strokeDp))
}

internal fun TermuxActivity.m3TonalIconButton(
    icon: M3Icon,
    bgColor: Int = uiSurfaceContainer,
    iconColor: Int = COLOR_TEXT_BRIGHT,
    sizeDp: Int = 40,
    radiusDp: Int = 20,
    iconSizeDp: Float = 21f,
    strokeDp: Float = 2.15f,
    endMarginDp: Int = 14,
    onClick: () -> Unit
): FrameLayout = FrameLayout(this).apply {
    background = tonalBg(bgColor, dp(radiusDp))
    layoutParams = llp(dp(sizeDp), dp(sizeDp), e = dp(endMarginDp))
    addView(MaterialIconView(this@m3TonalIconButton, icon, iconColor, iconSizeDp, strokeDp))
    attachSmoothPressAnimation(this, 0.90f)
    setOnClickListener {
        triggerHaptic(0.8f)
        onClick()
    }
}

internal fun TermuxActivity.m3SubPageHeader(
    title: String,
    subtitle: String? = null,
    subtitleColor: Int = uiAccent,
    subtitleMono: Boolean = true,
    onBack: () -> Unit
): LinearLayout {
    val toolbar = row(Gravity.CENTER_VERTICAL) { setPadding(dp(16), dp(8), dp(16), dp(10)) }
    toolbar.addView(m3TonalIconButton(M3Icon.ARROW_BACK, onClick = onBack))
    val titleCol = col { layoutParams = llp(0, WC, 1f) }
    titleCol.addView(tv(title, sp = 19.5f, color = COLOR_TEXT_BRIGHT, bold = true))
    if (!subtitle.isNullOrEmpty()) {
        titleCol.addView(tv(subtitle, sp = 10.5f, color = subtitleColor, mono = subtitleMono, singleLine = true))
    }
    toolbar.addView(titleCol)
    return toolbar
}

internal fun TermuxActivity.m3ActionPillButton(
    label: String,
    bgColor: Int = uiAccent,
    textColor: Int = uiOnAccent,
    radiusDp: Int = 16,
    onClick: () -> Unit
): TextView = tv(label, sp = 13.5f, color = textColor, bold = true, gravity = Gravity.CENTER) {
    background = tonalBg(bgColor, dp(radiusDp))
    setPadding(dp(16), dp(11), dp(16), dp(11))
    attachSmoothPressAnimation(this, 0.96f)
    setOnClickListener {
        triggerHaptic(0.8f)
        onClick()
    }
}
