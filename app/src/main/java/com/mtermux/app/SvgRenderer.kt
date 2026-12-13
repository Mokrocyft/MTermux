package com.mtermux.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.min

/**
 * Thin Android Bitmap/Canvas executor for SVG previews.
 * All XML tag, attribute, viewport, CSS color, and `<path d>` parsing runs in pure Rust (`svg.rs`).
 */
object SvgRenderer {
    fun renderSvgBytesToBitmap(svgBytes: ByteArray, defaultAccent: Int, targetMaxPx: Int = 1024): Bitmap? {
        val svgText = try { String(svgBytes, Charsets.UTF_8) } catch (_: Throwable) { return null }
        val cmds = TermuxActivity.nativeParseSvgDocument(svgText, defaultAccent, targetMaxPx)
        if (cmds.size < 7 || cmds[0] == 0f) return null

        val vbX = cmds[1]; val vbY = cmds[2]; val vbW = cmds[3]; val vbH = cmds[4]
        val bmpW = cmds[5].toInt().coerceAtLeast(64); val bmpH = cmds[6].toInt().coerceAtLeast(64)

        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val scale = min(bmpW / vbW, bmpH / vbH)
        canvas.translate((bmpW - vbW * scale) * 0.5f - vbX * scale, (bmpH - vbH * scale) * 0.5f - vbY * scale)
        canvas.scale(scale, scale)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path()
        val rect = RectF()
        val n = cmds.size
        var i = 7
        while (i < n) {
            when (cmds[i].toInt()) {
                0 -> {
                    if (i + 2 < n) path.moveTo(cmds[i + 1], cmds[i + 2])
                    i += 3
                }
                1 -> {
                    if (i + 2 < n) path.lineTo(cmds[i + 1], cmds[i + 2])
                    i += 3
                }
                2 -> {
                    if (i + 6 < n) path.cubicTo(
                        cmds[i + 1], cmds[i + 2], cmds[i + 3], cmds[i + 4], cmds[i + 5], cmds[i + 6]
                    )
                    i += 7
                }
                3 -> {
                    if (i + 4 < n) path.quadTo(cmds[i + 1], cmds[i + 2], cmds[i + 3], cmds[i + 4])
                    i += 5
                }
                4 -> {
                    path.close()
                    i += 1
                }
                5 -> {
                    if (i + 5 < n) {
                        val x = cmds[i + 1]; val y = cmds[i + 2]
                        val rx = cmds[i + 5]
                        rect.set(x, y, x + cmds[i + 3], y + cmds[i + 4])
                        path.addRoundRect(rect, rx, rx, Path.Direction.CW)
                    }
                    i += 6
                }
                6 -> {
                    if (i + 3 < n) path.addCircle(cmds[i + 1], cmds[i + 2], cmds[i + 3], Path.Direction.CW)
                    i += 4
                }
                7 -> {
                    if (i + 4 < n) {
                        val cx = cmds[i + 1]; val cy = cmds[i + 2]
                        val rx = cmds[i + 3]; val ry = cmds[i + 4]
                        rect.set(cx - rx, cy - ry, cx + rx, cy + ry)
                        path.addOval(rect, Path.Direction.CW)
                    }
                    i += 5
                }
                8 -> {
                    if (i + 5 < n) {
                        val fillCol = (cmds[i + 1].toInt() shl 16) or (cmds[i + 2].toInt() and 0xFFFF)
                        val strokeCol = (cmds[i + 3].toInt() shl 16) or (cmds[i + 4].toInt() and 0xFFFF)
                        val strokeW = cmds[i + 5]
                        if (fillCol != 0) {
                            paint.style = Paint.Style.FILL
                            paint.color = fillCol
                            canvas.drawPath(path, paint)
                        }
                        if (strokeCol != 0) {
                            paint.style = Paint.Style.STROKE
                            paint.strokeWidth = strokeW
                            paint.color = strokeCol
                            canvas.drawPath(path, paint)
                        }
                        path.reset()
                    }
                    i += 6
                }
                else -> break
            }
        }
        return bmp
    }
}
