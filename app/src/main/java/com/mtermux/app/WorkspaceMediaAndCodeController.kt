package com.mtermux.app

import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.view.animation.LinearInterpolator
import android.os.SystemClock
import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.util.TypedValue
import android.animation.ValueAnimator
import android.view.ViewConfiguration
import android.view.animation.PathInterpolator
import android.view.GestureDetector
import android.view.Gravity
import android.view.Menu
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsAnimation
import android.text.TextUtils
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedDispatcher
import com.mtermux.R
import java.io.File
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import com.mtermux.app.TermuxActivity.MorphingIndicatorView
import com.mtermux.app.TermuxActivity.PullToRefreshLayout
import com.mtermux.app.TermuxActivity.Companion.nativeCalculateDirWeight
import com.mtermux.app.TermuxActivity.Companion.nativeComputeLiquidPillStep
import com.mtermux.app.TermuxActivity.Companion.nativeConvertChmodInfo
import com.mtermux.app.TermuxActivity.Companion.nativeExecLocalRootCmd
import com.mtermux.app.TermuxActivity.Companion.nativeListLocalDir
import com.mtermux.app.TermuxActivity.Companion.nativeListRemoteSftpDir
import com.mtermux.app.TermuxActivity.Companion.nativeParseSshCommand
import com.mtermux.app.TermuxActivity.Companion.nativePingHostMs
import com.mtermux.app.TermuxActivity.Companion.nativeSendText
import com.mtermux.app.TermuxActivity.Companion.nativeStageKeyOrParseFileZillaXml
import com.mtermux.app.TermuxActivity.Companion.nativeTokenizeCodeSyntax

// Extracted Code Editor, Image Viewer, and SSH Vault/File helper functions from WorkspaceHubController.kt

internal fun isImageFileName(name: String): Boolean {
    val lower = name.lowercase()
    return lower.endsWith(".png") ||
        lower.endsWith(".jpg") ||
        lower.endsWith(".jpeg") ||
        lower.endsWith(".webp") ||
        lower.endsWith(".gif") ||
        lower.endsWith(".bmp") ||
        lower.endsWith(".ico") ||
        lower.endsWith(".svg")
}

internal fun detectSyntaxLanguageBadge(name: String): String {
    val lower = name.lowercase()
    return when {
        lower.endsWith(".sh") || lower.endsWith(".bash") || lower.endsWith(".zsh") || lower == ".bashrc" || lower == ".profile" -> "Shell / Bash"
        lower.endsWith(".py") || lower.endsWith(".pyw") -> "Python"
        lower.endsWith(".cpp") || lower.endsWith(".cc") || lower.endsWith(".cxx") || lower.endsWith(".hpp") || lower.endsWith(".h") || lower.endsWith(".c") -> "C / C++"
        lower.endsWith(".kt") || lower.endsWith(".kts") -> "Kotlin"
        lower.endsWith(".rs") -> "Rust"
        lower.endsWith(".go") -> "Go"
        lower.endsWith(".java") -> "Java"
        lower.endsWith(".js") || lower.endsWith(".ts") || lower.endsWith(".jsx") || lower.endsWith(".tsx") -> "JS / TS"
        lower.endsWith(".json") -> "JSON"
        lower.endsWith(".yaml") || lower.endsWith(".yml") -> "YAML"
        lower.endsWith(".toml") || lower.endsWith(".ini") || lower.endsWith(".conf") || lower.endsWith(".cfg") -> "Config / INI"
        lower.endsWith(".xml") || lower.endsWith(".html") || lower.endsWith(".htm") || lower.endsWith(".svg") -> "XML / SVG"
        lower.endsWith(".md") || lower.endsWith(".markdown") -> "Markdown"
        else -> "Code"
    }
}

private val sshVaultDir = File("/data/data/com.mtermux/file/home/.ssh")

internal fun listSshVaultPrivateKeys(): List<File> {
    if (!sshVaultDir.exists()) sshVaultDir.mkdirs()
    val ignoredNames = setOf("known_hosts", "known_hosts.old", "authorized_keys", "config", "environment")
    return sshVaultDir.listFiles()
        ?.filter { f ->
            f.isFile &&
                !f.name.endsWith(".pub", ignoreCase = true) &&
                !f.name.startsWith(".") &&
                f.name !in ignoredNames
        }
        ?.sortedByDescending { it.lastModified() }
        ?: emptyList()
}

internal fun detectSshKeyAlgorithmBadge(privFile: File): String {
    val pubFile = File(privFile.parentFile, "${privFile.name}.pub")
    val pubTxt = try { if (pubFile.exists()) pubFile.readText() else "" } catch (_: Throwable) { "" }
    val nameLow = privFile.name.lowercase()
    return when {
        pubTxt.startsWith("ssh-ed25519") || nameLow.contains("ed25519") -> "ED25519"
        pubTxt.startsWith("ssh-rsa") || nameLow.contains("rsa") -> "RSA"
        pubTxt.startsWith("ecdsa-") || nameLow.contains("ecdsa") -> "ECDSA"
        else -> "SSH KEY"
    }
}

internal fun TermuxActivity.openCodeViewerAndEditorSubPage(
    fileName: String,
    fullPath: String,
    initialContent: String,
    onSaveContent: (String) -> Unit,
    openHubSubPage: ((LinearLayout, () -> Unit) -> Unit) -> Unit
) {
    openHubSubPage { pageCol, closeSubPage ->
        var viewerFontScale = 1.0f
        var syntaxHighlightEnabled = true

        val topBar = row(Gravity.CENTER_VERTICAL) { setPadding(dp(16), dp(8), dp(16), dp(6)) }
        topBar.addView(
            FrameLayout(this).apply {
                background = tonalBg(uiSurfaceContainer, dp(20))
                layoutParams = llp(dp(40), dp(40), e = dp(12))
                addView(MaterialIconView(this@openCodeViewerAndEditorSubPage, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
                attachSmoothPressAnimation(this, 0.90f)
                setOnClickListener {
                    triggerHaptic(0.8f)
                    closeSubPage()
                }
            }
        )
        val titleCol = col {
            layoutParams = llp(0, WC, 1f)
        }
        titleCol.addView(tv(fileName, sp = 16f, color = COLOR_TEXT_BRIGHT, bold = true, singleLine = true))
        titleCol.addView(tv(fullPath, sp = 10.5f, color = COLOR_TEXT_DIM, mono = true, singleLine = true))
        topBar.addView(titleCol)

        val editorEt = EditText(this).apply {
            setText(initialContent)
            setTextColor(COLOR_TEXT_BRIGHT)
            typeface = Typeface.MONOSPACE
            sp(12.5f)
            gravity = Gravity.TOP or Gravity.START
            background = tonalBg(uiSurfaceLow, dp(20))
            setPadding(dp(16), dp(14), dp(16), dp(14))
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }

        val appliedSyntaxSpans = ArrayList<android.text.style.ForegroundColorSpan>(256)
        var isApplyingSyntaxSpans = false

        fun applyCpp26SyntaxHighlightNow() {
            if (isApplyingSyntaxSpans) return
            val editable = editorEt.text ?: return
            isApplyingSyntaxSpans = true
            try {
                for (oldSpan in appliedSyntaxSpans) {
                    editable.removeSpan(oldSpan)
                }
                appliedSyntaxSpans.clear()
                if (!syntaxHighlightEnabled || editable.isEmpty()) return

                val rawText = editable.toString()
                val triples = nativeTokenizeCodeSyntax(rawText, fileName)
                val textLen = editable.length
                var idx = 0
                while (idx + 2 < triples.size) {
                    val s = triples[idx]
                    val e = triples[idx + 1]
                    val cat = triples[idx + 2]
                    idx += 3
                    if (s >= 0 && e > s && e <= textLen) {
                        val tokenColor = when (cat) {
                            1 -> 0xFFC792EA.toInt() // Keyword: Expressive Violet
                            2 -> 0xFFC3E88D.toInt() // String: Pastel Mint Green
                            3 -> 0xFF697098.toInt() // Comment: Muted Slate
                            4 -> 0xFFF78C6C.toInt() // Number / Bool: Warm Coral
                            5 -> 0xFF82AAFF.toInt() // Function / $VAR / Builtin: Sky Blue
                            6 -> 0xFF89DDFF.toInt() // Preprocessor / @Annot / --flag: Ice Cyan
                            7 -> 0xFFFFCB6B.toInt() // Tag / Config Key / Heading: Golden Amber
                            else -> 0
                        }
                        if (tokenColor != 0) {
                            val span = android.text.style.ForegroundColorSpan(tokenColor)
                            editable.setSpan(span, s, e, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            appliedSyntaxSpans.add(span)
                        }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                isApplyingSyntaxSpans = false
            }
        }

        val zoomLabel = tv("100%", sp = 11.5f, color = uiAccent, mono = true) { setPadding(dp(6), 0, dp(6), 0) }
        topBar.addView(makeChip("A-", false) {
            viewerFontScale = (viewerFontScale - 0.1f).coerceIn(0.6f, 2.2f)
            editorEt.sp(12.5f * viewerFontScale)
            zoomLabel.text = "${(viewerFontScale * 100).roundToInt()}%"
        })
        topBar.addView(zoomLabel)
        topBar.addView(makeChip("A+", false) {
            viewerFontScale = (viewerFontScale + 0.1f).coerceIn(0.6f, 2.2f)
            editorEt.sp(12.5f * viewerFontScale)
            zoomLabel.text = "${(viewerFontScale * 100).roundToInt()}%"
        })
        topBar.addView(makeChip(tr("Сохранить", "Save"), true) {
            onSaveContent(editorEt.text.toString())
            closeSubPage()
        })
        pageCol.addView(topBar)

        // Sub-bar: native Syntax Language Badge + Line/Char Counter + Syntax Toggle Chip
        val syntaxSubBar = row(Gravity.CENTER_VERTICAL) { setPadding(dp(16), dp(2), dp(16), dp(6)) }
        val langBadgeTv = tv(sp = 11.2f, color = uiAccent, mono = true) {
            val langName = detectSyntaxLanguageBadge(fileName)
            val lineCnt = max(1, initialContent.count { it == '\n' } + 1)
            text = "$langName • $lineCnt ${tr("стр.", "lines")}"
            layoutParams = llp(0, WC, 1f)
        }
        syntaxSubBar.addView(langBadgeTv)

        var syntaxToggleChip: TextView? = null
        syntaxToggleChip = makeChip(
            tr("Подсветка: ВКЛ", "Syntax: ON"),
            true
        ) {
            syntaxHighlightEnabled = !syntaxHighlightEnabled
            syntaxToggleChip?.apply {
                text = if (syntaxHighlightEnabled) tr("Подсветка: ВКЛ", "Syntax: ON") else tr("Подсветка: ВЫКЛ", "Syntax: OFF")
                setTextColor(if (syntaxHighlightEnabled) uiAccent else COLOR_TEXT)
                background = tonalBg(if (syntaxHighlightEnabled) uiAccentContainer else uiSurfaceLow, dp(12))
            }
            applyCpp26SyntaxHighlightNow()
        }
        syntaxSubBar.addView(syntaxToggleChip)
        pageCol.addView(syntaxSubBar)

        val rehighlightRunnable = Runnable {
            val curText = editorEt.text?.toString().orEmpty()
            val langName = detectSyntaxLanguageBadge(fileName)
            val lineCnt = max(1, curText.count { it == '\n' } + 1)
            langBadgeTv.text = "$langName • $lineCnt ${tr("стр.", "lines")}"
            applyCpp26SyntaxHighlightNow()
        }

        editorEt.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (isApplyingSyntaxSpans) return
                editorEt.removeCallbacks(rehighlightRunnable)
                editorEt.postDelayed(rehighlightRunnable, 130L)
            }
        })

        val vScroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = llp(MP, 0, 1f, l = dp(14), t = dp(2), r = dp(14), b = dp(12))
        }
        vScroll.addView(editorEt)
        pageCol.addView(vScroll)

        editorEt.post { applyCpp26SyntaxHighlightNow() }
    }
}

internal fun TermuxActivity.openImageViewerSubPage(
    fileName: String,
    fullPath: String,
    imageBytes: ByteArray,
    onEditSvgCode: (() -> Unit)? = null,
    openHubSubPage: ((LinearLayout, () -> Unit) -> Unit) -> Unit
) {
    openHubSubPage { pageCol, closeSubPage ->
        val isSvg = fileName.lowercase().endsWith(".svg")
        val decodedBitmap: android.graphics.Bitmap? = try {
            if (isSvg) {
                SvgRenderer.renderSvgBytesToBitmap(imageBytes, uiAccent, 1024)
                    ?: android.graphics.BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            } else {
                android.graphics.BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            }
        } catch (_: Throwable) {
            null
        }

        var zoomScale = 1.0f
        var panX = 0f
        var panY = 0f
        var rotationDeg = 0f
        var bgMode = 0 // 0 = Checkerboard grid, 1 = Pure AMOLED black, 2 = Light surface

        val topBar = row(Gravity.CENTER_VERTICAL) { setPadding(dp(16), dp(8), dp(16), dp(8)) }
        topBar.addView(
            FrameLayout(this).apply {
                background = tonalBg(uiSurfaceContainer, dp(20))
                layoutParams = llp(dp(40), dp(40), e = dp(12))
                addView(MaterialIconView(this@openImageViewerSubPage, M3Icon.ARROW_BACK, COLOR_TEXT_BRIGHT, 21f, 2.15f))
                attachSmoothPressAnimation(this, 0.90f)
                setOnClickListener {
                    triggerHaptic(0.8f)
                    closeSubPage()
                }
            }
        )
        val titleCol = col {
            layoutParams = llp(0, WC, 1f)
        }
        titleCol.addView(tv(fileName, sp = 16f, color = COLOR_TEXT_BRIGHT, bold = true, singleLine = true))
        titleCol.addView(tv(fullPath, sp = 10.5f, color = COLOR_TEXT_DIM, mono = true, singleLine = true))
        topBar.addView(titleCol)

        val zoomBadgeTv = tv("100%", sp = 12f, color = uiAccent, mono = true) { setPadding(dp(8), 0, dp(8), 0) }
        topBar.addView(zoomBadgeTv)

        var canvasViewRef: View? = null

        topBar.addView(makeChip(tr("Поворот 90°", "Rotate 90°"), false) {
            rotationDeg = (rotationDeg + 90f) % 360f
            canvasViewRef?.invalidate()
        })
        if (isSvg && onEditSvgCode != null) {
            topBar.addView(makeChip(tr("Код SVG", "SVG Code"), true) {
                closeSubPage()
                onEditSvgCode()
            })
        }
        pageCol.addView(topBar)

        // Secondary controls bar: Background Mode (Grid / AMOLED / Light) + Reset Zoom
        val ctrlBar = row(Gravity.CENTER_VERTICAL) { setPadding(dp(16), dp(2), dp(16), dp(6)) }
        val metaTv = tv(sp = 11.2f, color = COLOR_TEXT_DIM, mono = true) {
            val wPx = decodedBitmap?.width ?: 0
            val hPx = decodedBitmap?.height ?: 0
            val ext = fileName.substringAfterLast('.', "IMG").uppercase()
            text = if (wPx > 0 && hPx > 0) {
                "$wPx × $hPx px • $ext • ${formatSize(imageBytes.size.toLong())}"
            } else {
                "$ext • ${formatSize(imageBytes.size.toLong())}"
            }
            layoutParams = llp(0, WC, 1f)
        }
        ctrlBar.addView(metaTv)

        var bgChip: TextView? = null
        bgChip = makeChip(tr("Фон: Сетка", "BG: Grid"), false) {
            bgMode = (bgMode + 1) % 3
            bgChip?.text = when (bgMode) {
                0 -> tr("Фон: Сетка", "BG: Grid")
                1 -> tr("Фон: Чёрный", "BG: Black")
                else -> tr("Фон: Светлый", "BG: Light")
            }
            canvasViewRef?.invalidate()
        }
        ctrlBar.addView(bgChip)
        ctrlBar.addView(makeChip(tr("Сброс 1:1", "Reset 1:1"), false) {
            zoomScale = 1.0f
            panX = 0f
            panY = 0f
            rotationDeg = 0f
            zoomBadgeTv.text = "100%"
            canvasViewRef?.invalidate()
        })
        pageCol.addView(ctrlBar)

        val imgCanvas = object : View(this) {
            private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            private val gridPaint = Paint()
            private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = dpF(1.2f)
            }
            private val clipRect = RectF()

            private val scaleDetect = ScaleGestureDetector(
                context,
                object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    override fun onScale(detector: ScaleGestureDetector): Boolean {
                        val prev = zoomScale
                        val next = (zoomScale * detector.scaleFactor).coerceIn(0.5f, 8.0f)
                        val factor = next / prev
                        val fx = detector.focusX - width * 0.5f
                        val fy = detector.focusY - height * 0.5f
                        panX = fx - (fx - panX) * factor
                        panY = fy - (fy - panY) * factor
                        zoomScale = next
                        zoomBadgeTv.text = "${(zoomScale * 100f).roundToInt()}%"
                        invalidate()
                        return true
                    }
                }
            )

            private val gestureDetect = GestureDetector(
                context,
                object : GestureDetector.SimpleOnGestureListener() {
                    override fun onDown(e: MotionEvent): Boolean = true

                    override fun onScroll(
                        e1: MotionEvent?,
                        e2: MotionEvent,
                        distanceX: Float,
                        distanceY: Float
                    ): Boolean {
                        if (scaleDetect.isInProgress) return false
                        panX -= distanceX
                        panY -= distanceY
                        invalidate()
                        return true
                    }

                    override fun onDoubleTap(e: MotionEvent): Boolean {
                        triggerHaptic(0.85f)
                        val startScale = zoomScale
                        val targetScale = if (zoomScale < 1.8f) 2.75f else 1.0f
                        val startX = panX
                        val startY = panY
                        val targetX = if (targetScale == 1.0f) 0f else (width * 0.5f - e.x) * 1.2f
                        val targetY = if (targetScale == 1.0f) 0f else (height * 0.5f - e.y) * 1.2f
                        ValueAnimator.ofFloat(0f, 1f).apply {
                            duration = 240L
                            interpolator = aosp17SpatialInterpolator
                            addUpdateListener { va ->
                                val t = va.animatedValue as Float
                                zoomScale = startScale + (targetScale - startScale) * t
                                panX = startX + (targetX - startX) * t
                                panY = startY + (targetY - startY) * t
                                zoomBadgeTv.text = "${(zoomScale * 100f).roundToInt()}%"
                                invalidate()
                            }
                            start()
                        }
                        return true
                    }
                }
            )

            override fun onTouchEvent(event: MotionEvent): Boolean {
                parent?.requestDisallowInterceptTouchEvent(true)
                scaleDetect.onTouchEvent(event)
                gestureDetect.onTouchEvent(event)
                return true
            }

            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val w = width.toFloat()
                val h = height.toFloat()
                if (w <= 0f || h <= 0f) return

                clipRect.set(0f, 0f, w, h)
                val rad = dpF(22f)
                val clipPath = Path().apply { addRoundRect(clipRect, rad, rad, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clipPath)

                when (bgMode) {
                    1 -> canvas.drawColor(0xFF000000.toInt())
                    2 -> canvas.drawColor(0xFFEAECEF.toInt())
                    else -> {
                        canvas.drawColor(0xFF12161F.toInt())
                        val cell = dpF(14f)
                        gridPaint.color = 0xFF1C2230.toInt()
                        var y = 0f
                        var rowIdx = 0
                        while (y < h) {
                            var x = if (rowIdx % 2 == 0) 0f else cell
                            while (x < w) {
                                canvas.drawRect(x, y, min(w, x + cell), min(h, y + cell), gridPaint)
                                x += cell * 2f
                            }
                            y += cell
                            rowIdx++
                        }
                    }
                }

                val bmp = decodedBitmap
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    val pad = dpF(20f)
                    val availW = (w - pad * 2f).coerceAtLeast(1f)
                    val availH = (h - pad * 2f).coerceAtLeast(1f)
                    val fitScale = min(availW / bmp.width.toFloat(), availH / bmp.height.toFloat())

                    canvas.save()
                    canvas.translate(w * 0.5f + panX, h * 0.5f + panY)
                    canvas.scale(zoomScale * fitScale, zoomScale * fitScale)
                    canvas.rotate(rotationDeg)
                    canvas.drawBitmap(bmp, -bmp.width * 0.5f, -bmp.height * 0.5f, bmpPaint)
                    canvas.restore()
                } else {
                    gridPaint.color = COLOR_TEXT_DIM
                    gridPaint.textSize = dpF(14f)
                    gridPaint.textAlign = Paint.Align.CENTER
                    canvas.drawText(
                        tr("Не удалось декодировать изображение", "Failed to decode image"),
                        w * 0.5f,
                        h * 0.5f,
                        gridPaint
                    )
                }

                borderPaint.color = withAlpha(uiAccent, 42)
                canvas.drawRoundRect(clipRect, rad, rad, borderPaint)
                canvas.restore()
            }
        }.apply { layoutParams = llp(MP, 0, 1f, l = dp(14), t = dp(4), r = dp(14), b = dp(14)) }
        canvasViewRef = imgCanvas
        pageCol.addView(imgCanvas)
    }
}

