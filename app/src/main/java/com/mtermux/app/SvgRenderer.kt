package com.mtermux.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Lightweight standalone native SVG vector graphics parser & renderer for File Explorer previews.
 */
object SvgRenderer {

    // Lightweight Native SVG Vector Graphics Renderer for File Explorer Preview
    fun parseSvgColor(raw: String?, fallback: Int): Int {
        val s = raw?.trim()?.lowercase().orEmpty()
        if (s.isEmpty() || s == "none" || s == "transparent") return 0
        if (s == "currentcolor" || s == "white" || s == "#fff") return 0xFFFFFFFF.toInt()
        if (s == "black" || s == "#000") return 0xFF000000.toInt()
        return try {
            if (s.startsWith("#") && s.length == 4) {
                val r = s[1]; val g = s[2]; val b = s[3]
                Color.parseColor("#$r$r$g$g$b$b")
            } else {
                Color.parseColor(s)
            }
        } catch (_: Throwable) {
            fallback
        }
    }

    fun parseSvgPathData(d: String): Path {
        val path = Path()
        var i = 0
        val n = d.length
        var curX = 0f
        var curY = 0f
        var startX = 0f
        var startY = 0f
        var lastCtrlX = 0f
        var lastCtrlY = 0f
        var cmd = ' '

        fun skipSep() {
            while (i < n && (d[i] <= ' ' || d[i] == ',')) i++
        }
        fun hasNextNumber(): Boolean {
            skipSep()
            if (i >= n) return false
            val c = d[i]
            return (c in '0'..'9') || c == '-' || c == '+' || c == '.'
        }
        fun nextFloat(): Float {
            skipSep()
            val start = i
            if (i < n && (d[i] == '-' || d[i] == '+')) i++
            var seenDot = false
            while (i < n) {
                val c = d[i]
                if (c in '0'..'9') {
                    i++
                } else if (c == '.' && !seenDot) {
                    seenDot = true
                    i++
                } else if ((c == 'e' || c == 'E') && i + 1 < n) {
                    i++
                    if (d[i] == '-' || d[i] == '+') i++
                } else {
                    break
                }
            }
            return d.substring(start, i).toFloatOrNull() ?: 0f
        }

        while (i < n) {
            skipSep()
            if (i >= n) break
            val ch = d[i]
            if (ch.isLetter()) {
                cmd = ch
                i++
            }
            when (cmd) {
                'M', 'm' -> {
                    val x = nextFloat()
                    val y = nextFloat()
                    curX = if (cmd == 'm') curX + x else x
                    curY = if (cmd == 'm') curY + y else y
                    path.moveTo(curX, curY)
                    startX = curX; startY = curY
                    lastCtrlX = curX; lastCtrlY = curY
                    cmd = if (cmd == 'm') 'l' else 'L'
                }
                'L', 'l' -> {
                    while (hasNextNumber()) {
                        val x = nextFloat()
                        val y = nextFloat()
                        curX = if (cmd == 'l') curX + x else x
                        curY = if (cmd == 'l') curY + y else y
                        path.lineTo(curX, curY)
                        lastCtrlX = curX; lastCtrlY = curY
                    }
                }
                'H', 'h' -> {
                    while (hasNextNumber()) {
                        val x = nextFloat()
                        curX = if (cmd == 'h') curX + x else x
                        path.lineTo(curX, curY)
                        lastCtrlX = curX; lastCtrlY = curY
                    }
                }
                'V', 'v' -> {
                    while (hasNextNumber()) {
                        val y = nextFloat()
                        curY = if (cmd == 'v') curY + y else y
                        path.lineTo(curX, curY)
                        lastCtrlX = curX; lastCtrlY = curY
                    }
                }
                'C', 'c' -> {
                    while (hasNextNumber()) {
                        val x1 = nextFloat(); val y1 = nextFloat()
                        val x2 = nextFloat(); val y2 = nextFloat()
                        val x = nextFloat(); val y = nextFloat()
                        val ax1 = if (cmd == 'c') curX + x1 else x1
                        val ay1 = if (cmd == 'c') curY + y1 else y1
                        val ax2 = if (cmd == 'c') curX + x2 else x2
                        val ay2 = if (cmd == 'c') curY + y2 else y2
                        val ax = if (cmd == 'c') curX + x else x
                        val ay = if (cmd == 'c') curY + y else y
                        path.cubicTo(ax1, ay1, ax2, ay2, ax, ay)
                        lastCtrlX = ax2; lastCtrlY = ay2
                        curX = ax; curY = ay
                    }
                }
                'S', 's' -> {
                    while (hasNextNumber()) {
                        val x2 = nextFloat(); val y2 = nextFloat()
                        val x = nextFloat(); val y = nextFloat()
                        val ax1 = 2f * curX - lastCtrlX
                        val ay1 = 2f * curY - lastCtrlY
                        val ax2 = if (cmd == 's') curX + x2 else x2
                        val ay2 = if (cmd == 's') curY + y2 else y2
                        val ax = if (cmd == 's') curX + x else x
                        val ay = if (cmd == 's') curY + y else y
                        path.cubicTo(ax1, ay1, ax2, ay2, ax, ay)
                        lastCtrlX = ax2; lastCtrlY = ay2
                        curX = ax; curY = ay
                    }
                }
                'Q', 'q' -> {
                    while (hasNextNumber()) {
                        val x1 = nextFloat(); val y1 = nextFloat()
                        val x = nextFloat(); val y = nextFloat()
                        val ax1 = if (cmd == 'q') curX + x1 else x1
                        val ay1 = if (cmd == 'q') curY + y1 else y1
                        val ax = if (cmd == 'q') curX + x else x
                        val ay = if (cmd == 'q') curY + y else y
                        path.quadTo(ax1, ay1, ax, ay)
                        lastCtrlX = ax1; lastCtrlY = ay1
                        curX = ax; curY = ay
                    }
                }
                'Z', 'z' -> {
                    path.close()
                    curX = startX; curY = startY
                    lastCtrlX = curX; lastCtrlY = curY
                }
                else -> {
                    if (hasNextNumber()) nextFloat() else i++
                }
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
        fun attrVal(attrs: String, name: String): String? {
            return Regex("\\b$name\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.getOrNull(1)
        }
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

    // Full-screen Sub-Page: Built-in Image & Graphics Viewer in File Explorer
}
