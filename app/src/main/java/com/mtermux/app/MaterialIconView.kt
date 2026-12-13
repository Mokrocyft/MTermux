package com.mtermux.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.max
import kotlin.math.min

/**
 * Thin Android Canvas renderer for Material 3 vector icons.
 * All 41 icon geometries are generated in pure Rust (`icons.rs`) and cached once per ordinal.
 */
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
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()
    private val rect = RectF()
    private val radii = FloatArray(8)

    private fun dpF(v: Float): Float = v * resources.displayMetrics.density

    private fun tintWithAlpha(alpha: Int): Int =
        ((alpha and 0xFF) shl 24) or (tintColor and 0x00FFFFFF)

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

        val cmds = getCachedCommands(icon.ordinal)
        val n = cmds.size
        var i = 0
        while (i < n) {
            when (cmds[i].toInt()) {
                0 -> {
                    if (i + 4 < n) canvas.drawLine(
                        ox + cmds[i + 1] * u, oy + cmds[i + 2] * u,
                        ox + cmds[i + 3] * u, oy + cmds[i + 4] * u,
                        strokePaint
                    )
                    i += 5
                }
                1 -> {
                    if (i + 5 < n) {
                        val cx = ox + cmds[i + 1] * u
                        val cy = oy + cmds[i + 2] * u
                        val r = cmds[i + 3] * u
                        val mode = cmds[i + 4].toInt()
                        val alpha = cmds[i + 5].toInt()
                        when (mode) {
                            0 -> canvas.drawCircle(cx, cy, r, strokePaint)
                            1 -> {
                                fillPaint.color = tintColor
                                canvas.drawCircle(cx, cy, r, fillPaint)
                            }
                            2 -> {
                                fillPaint.color = tintWithAlpha(alpha)
                                canvas.drawCircle(cx, cy, r, fillPaint)
                                canvas.drawCircle(cx, cy, r, strokePaint)
                            }
                            3 -> {
                                fillPaint.color = (context as? TermuxActivity)?.uiSurfaceLow ?: 0xFF141820.toInt()
                                canvas.drawCircle(cx, cy, r, fillPaint)
                                canvas.drawCircle(cx, cy, r, strokePaint)
                            }
                        }
                    }
                    i += 6
                }
                2 -> {
                    if (i + 7 < n) {
                        rect.set(ox + cmds[i + 1] * u, oy + cmds[i + 2] * u, ox + cmds[i + 3] * u, oy + cmds[i + 4] * u)
                        val rx = cmds[i + 5] * u
                        if (cmds[i + 6].toInt() == 1) {
                            fillPaint.color = tintWithAlpha(cmds[i + 7].toInt())
                            canvas.drawRoundRect(rect, rx, rx, fillPaint)
                        }
                        canvas.drawRoundRect(rect, rx, rx, strokePaint)
                    }
                    i += 8
                }
                3 -> {
                    if (i + 4 < n) {
                        rect.set(ox + cmds[i + 1] * u, oy + cmds[i + 2] * u, ox + cmds[i + 3] * u, oy + cmds[i + 4] * u)
                        canvas.drawOval(rect, strokePaint)
                    }
                    i += 5
                }
                4 -> {
                    if (i + 6 < n) {
                        rect.set(ox + cmds[i + 1] * u, oy + cmds[i + 2] * u, ox + cmds[i + 3] * u, oy + cmds[i + 4] * u)
                        canvas.drawArc(rect, cmds[i + 5], cmds[i + 6], false, strokePaint)
                    }
                    i += 7
                }
                5 -> {
                    if (i + 2 < n) path.moveTo(ox + cmds[i + 1] * u, oy + cmds[i + 2] * u)
                    i += 3
                }
                6 -> {
                    if (i + 2 < n) path.lineTo(ox + cmds[i + 1] * u, oy + cmds[i + 2] * u)
                    i += 3
                }
                7 -> {
                    if (i + 4 < n) path.quadTo(
                        ox + cmds[i + 1] * u, oy + cmds[i + 2] * u,
                        ox + cmds[i + 3] * u, oy + cmds[i + 4] * u
                    )
                    i += 5
                }
                8 -> {
                    path.close()
                    i += 1
                }
                9 -> {
                    if (i + 2 < n) {
                        if (cmds[i + 1].toInt() == 1) {
                            fillPaint.color = tintWithAlpha(cmds[i + 2].toInt())
                            canvas.drawPath(path, fillPaint)
                        }
                        canvas.drawPath(path, strokePaint)
                        path.reset()
                    }
                    i += 3
                }
                10 -> {
                    if (i + 7 < n) {
                        rect.set(ox + cmds[i + 1] * u, oy + cmds[i + 2] * u, ox + cmds[i + 3] * u, oy + cmds[i + 4] * u)
                        val rt = cmds[i + 5] * u
                        val rb = cmds[i + 6] * u
                        radii[0] = rt; radii[1] = rt; radii[2] = rt; radii[3] = rt
                        radii[4] = rb; radii[5] = rb; radii[6] = rb; radii[7] = rb
                        path.reset()
                        path.addRoundRect(rect, radii, Path.Direction.CW)
                        fillPaint.color = tintWithAlpha(cmds[i + 7].toInt())
                        canvas.drawPath(path, fillPaint)
                        canvas.drawPath(path, strokePaint)
                        path.reset()
                    }
                    i += 8
                }
                else -> break
            }
        }
    }

    companion object {
        private val cmdCache = arrayOfNulls<FloatArray>(41)

        private fun getCachedCommands(ordinal: Int): FloatArray {
            if (ordinal !in cmdCache.indices) return FloatArray(0)
            return cmdCache[ordinal] ?: TermuxActivity.nativeGetM3IconCommands(ordinal).also {
                cmdCache[ordinal] = it
            }
        }
    }
}
