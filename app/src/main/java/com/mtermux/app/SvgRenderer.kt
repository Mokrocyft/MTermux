package com.mtermux.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Native SVG preview renderer (path & color parsing runs in Rust `svg.rs`).
 */
object SvgRenderer {
    fun parseSvgColor(raw: String?, fallback: Int): Int =
        TermuxActivity.nativeParseSvgColor(raw.orEmpty(), fallback)

    fun parseSvgPathData(d: String): Path {
        val path = Path()
        val cmds = TermuxActivity.nativeParseSvgPath(d)
        var i = 0
        val n = cmds.size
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
                        cmds[i + 1], cmds[i + 2],
                        cmds[i + 3], cmds[i + 4],
                        cmds[i + 5], cmds[i + 6],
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
                else -> break
            }
        }
        return path
    }

    fun renderSvgBytesToBitmap(svgBytes: ByteArray, defaultAccent: Int, targetMaxPx: Int = 1024): Bitmap? {
        val svgText = try { String(svgBytes, Charsets.UTF_8) } catch (_: Throwable) { return null }
        if (!svgText.contains("<svg", ignoreCase = true)) return null
        val vbMatch = Regex("viewBox\\s*=\\s*[\"']\\s*([-\\d.]+)[,\\s]+([-\\d.]+)[,\\s]+([\\d.]+)[,\\s]+([\\d.]+)\\s*[\"']", RegexOption.IGNORE_CASE).find(svgText)
        val wMatch = Regex("\\bwidth\\s*=\\s*[\"']\\s*([\\d.]+)", RegexOption.IGNORE_CASE).find(svgText)
        val hMatch = Regex("\\bheight\\s*=\\s*[\"']\\s*([\\d.]+)", RegexOption.IGNORE_CASE).find(svgText)

        val vbX = vbMatch?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 0f
        val vbY = vbMatch?.groupValues?.getOrNull(2)?.toFloatOrNull() ?: 0f
        val vbW = (vbMatch?.groupValues?.getOrNull(3)?.toFloatOrNull() ?: wMatch?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 24f).coerceAtLeast(1f)
        val vbH = (vbMatch?.groupValues?.getOrNull(4)?.toFloatOrNull() ?: hMatch?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 24f).coerceAtLeast(1f)

        val aspect = (vbW / vbH).coerceIn(0.1f, 10f)
        val bmpW = if (aspect >= 1f) targetMaxPx else (targetMaxPx * aspect).roundToInt().coerceAtLeast(64)
        val bmpH = if (aspect >= 1f) (targetMaxPx / aspect).roundToInt().coerceAtLeast(64) else targetMaxPx

        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val scale = min(bmpW / vbW, bmpH / vbH)
        canvas.translate((bmpW - vbW * scale) * 0.5f - vbX * scale, (bmpH - vbH * scale) * 0.5f - vbY * scale)
        canvas.scale(scale, scale)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val tagRegex = Regex("<(path|rect|circle|ellipse|line)\\b([^>]*)/?>", RegexOption.IGNORE_CASE)
        fun attrVal(attrs: String, name: String): String? =
            Regex("\\b$name\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.getOrNull(1)

        val rootFill = attrVal(svgText.substringBefore(">"), "fill")
        val rootStroke = attrVal(svgText.substringBefore(">"), "stroke")

        for (m in tagRegex.findAll(svgText)) {
            val tag = m.groupValues[1].lowercase()
            val attrs = m.groupValues[2]
            val p = when (tag) {
                "path" -> parseSvgPathData(attrVal(attrs, "d").orEmpty())
                "rect" -> Path().apply {
                    val x = attrVal(attrs, "x")?.toFloatOrNull() ?: 0f
                    val y = attrVal(attrs, "y")?.toFloatOrNull() ?: 0f
                    val w = attrVal(attrs, "width")?.toFloatOrNull() ?: 0f
                    val h = attrVal(attrs, "height")?.toFloatOrNull() ?: 0f
                    val rx = attrVal(attrs, "rx")?.toFloatOrNull() ?: 0f
                    if (w > 0f && h > 0f) addRoundRect(RectF(x, y, x + w, y + h), rx, rx, Path.Direction.CW)
                }
                "circle" -> Path().apply {
                    val cx = attrVal(attrs, "cx")?.toFloatOrNull() ?: 0f
                    val cy = attrVal(attrs, "cy")?.toFloatOrNull() ?: 0f
                    val r = attrVal(attrs, "r")?.toFloatOrNull() ?: 0f
                    if (r > 0f) addCircle(cx, cy, r, Path.Direction.CW)
                }
                "ellipse" -> Path().apply {
                    val cx = attrVal(attrs, "cx")?.toFloatOrNull() ?: 0f
                    val cy = attrVal(attrs, "cy")?.toFloatOrNull() ?: 0f
                    val rx = attrVal(attrs, "rx")?.toFloatOrNull() ?: 0f
                    val ry = attrVal(attrs, "ry")?.toFloatOrNull() ?: 0f
                    if (rx > 0f && ry > 0f) addOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), Path.Direction.CW)
                }
                "line" -> Path().apply {
                    moveTo(attrVal(attrs, "x1")?.toFloatOrNull() ?: 0f, attrVal(attrs, "y1")?.toFloatOrNull() ?: 0f)
                    lineTo(attrVal(attrs, "x2")?.toFloatOrNull() ?: 0f, attrVal(attrs, "y2")?.toFloatOrNull() ?: 0f)
                }
                else -> null
            } ?: continue

            val fillRaw = attrVal(attrs, "fill") ?: rootFill
            val strokeRaw = attrVal(attrs, "stroke") ?: rootStroke
            val fillCol = if (fillRaw == null && strokeRaw == null) defaultAccent else parseSvgColor(fillRaw, defaultAccent)
            val strokeCol = parseSvgColor(strokeRaw, 0)
            val strokeW = attrVal(attrs, "stroke-width")?.toFloatOrNull() ?: 1.8f

            if (fillCol != 0) {
                paint.style = Paint.Style.FILL
                paint.color = fillCol
                canvas.drawPath(p, paint)
            }
            if (strokeCol != 0) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = strokeW
                paint.color = strokeCol
                canvas.drawPath(p, paint)
            }
        }
        return bmp
    }
}
