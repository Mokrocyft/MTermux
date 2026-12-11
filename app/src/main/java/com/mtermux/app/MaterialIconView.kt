package com.mtermux.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal class MaterialIconView(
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
    private fun dpF(v: Float): Float = v * resources.displayMetrics.density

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
                fillPaint.color = (context as? TermuxActivity)?.uiSurfaceLow ?: 0xFF141820.toInt()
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
