package com.mtermux.app

import android.app.AlertDialog
import android.view.Gravity
import android.widget.EditText
import android.widget.ScrollView
import kotlin.math.max

/**
 * Offloads heavy terminal scrollback transcript extraction and search to background threads
 * so multi-thousand-line buffers never block the Android UI thread (ANR prevention).
 */
internal fun TermuxActivity.showTranscriptCopyDialogAsync() {
    if (isFinishing || isDestroyed) return
    bg {
        val fullText = try {
            TermuxActivity.nativeGetTranscriptText()
        } catch (t: Throwable) {
            CrashDiagnostics.record("Transcript", t)
            ""
        }
        val previewLimit = 100_000
        val previewText = when {
            fullText.isEmpty() -> tr("Буфер пуст.", "Buffer is empty.")
            fullText.length > previewLimit -> tr(
                "[Показаны последние 100К символов из ${fullText.length}]\n\n",
                "[Showing last 100K chars of ${fullText.length}]\n\n"
            ) + fullText.substring(fullText.length - previewLimit)
            else -> fullText
        }
        safeRunOnUiThread {
            if (isFinishing || isDestroyed) return@safeRunOnUiThread
            val tv = tv(sp = 12f, color = COLOR_TEXT_BRIGHT, mono = true) {
                text = previewText
                setTextIsSelectable(true)
                setPadding(dp(16), dp(12), dp(16), dp(12))
            }
            val scroll = ScrollView(this).apply { addView(tv) }
            ignoreErr {
                AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle(tr("История сессии", "Session history"))
                    .setView(scroll)
                    .setPositiveButton(tr("Копировать всё", "Copy all")) { _, _ ->
                        copyToClipboard(fullText, true)
                    }
                    .setNeutralButton(tr("Вставить", "Paste")) { _, _ ->
                        pasteFromClipboard()
                    }
                    .setNegativeButton(tr("Закрыть", "Close"), null)
                    .show()
            }
        }
    }
}

internal fun TermuxActivity.showTerminalSearchDialogAsync() {
    if (isFinishing || isDestroyed) return
    val (dlg, sheet) = createSheetDialog(380)
    sheet.addView(tv(tr("Поиск в терминале", "Search in terminal"), sp = 17f, color = COLOR_TEXT_BRIGHT, bold = true) {
        setPadding(dp(4), 0, dp(4), dp(10))
    })
    val statusTv = tv(tr("Введите текст для поиска по буферу", "Enter text to search scrollback"), sp = 12f, color = COLOR_TEXT_DIM) {
        setPadding(dp(4), 0, dp(4), dp(8))
    }
    val input = EditText(this).apply {
        hint = tr("Поиск…", "Search…")
        setHintTextColor(COLOR_TEXT_DIM)
        setTextColor(COLOR_TEXT_BRIGHT)
        sp(14f)
        setSingleLine(true)
        setPadding(dp(14), dp(10), dp(14), dp(10))
        background = tonalBg(uiSurfaceHigh, dp(14))
        layoutParams = llp(b = dp(10))
    }
    sheet.addView(input)
    sheet.addView(statusTv)

    var matches: List<Triple<Int, Int, Int>> = emptyList()
    var matchIdx = 0
    var searchGeneration = 0

    fun jumpToMatch(idx: Int) {
        if (matches.isEmpty()) return
        matchIdx = ((idx % matches.size) + matches.size) % matches.size
        val (logicalY, col, _) = matches[matchIdx]
        val maxSb = TermuxActivity.nativeGetActiveScrollback()
        val targetOff = (-(logicalY - (terminalSurface.rows / 3))).coerceIn(0, max(0, maxSb))
        terminalSurface.scrollOffset = targetOff
        val screenRow = (logicalY + terminalSurface.scrollOffset).coerceIn(0, max(0, terminalSurface.rows - 1))
        TermuxActivity.nativeStartTextSelection(terminalSurface.scrollOffset, col, screenRow)
        terminalSurface.invalidateAllRows()
        statusTv.text = tr("Совпадение ${matchIdx + 1} из ${matches.size}", "Match ${matchIdx + 1} of ${matches.size}")
    }

    fun runSearch() {
        val q = input.text?.toString()?.trim().orEmpty()
        if (q.isEmpty()) {
            matches = emptyList()
            statusTv.text = tr("Введите текст для поиска", "Enter search query")
            return
        }
        val gen = ++searchGeneration
        statusTv.text = tr("Поиск…", "Searching…")
        bg {
            val raw = try {
                TermuxActivity.nativeSearchTerminal(q, 200)
            } catch (t: Throwable) {
                CrashDiagnostics.record("TerminalSearch", t)
                ""
            }
            val parsed = raw.lineSequence().mapNotNull { line ->
                val p = line.split('\t')
                if (p.size >= 3) Triple(p[0].toIntOrNull() ?: 0, p[1].toIntOrNull() ?: 0, p[2].toIntOrNull() ?: 1) else null
            }.toList()
            safeRunOnUiThread {
                if (gen != searchGeneration || isFinishing || isDestroyed) return@safeRunOnUiThread
                matches = parsed
                if (matches.isEmpty()) {
                    statusTv.text = tr("Ничего не найдено", "No matches found")
                } else {
                    jumpToMatch(0)
                }
            }
        }
    }

    val btnRow = row(Gravity.END) { layoutParams = llp(t = dp(4)) }
    fun addBtn(label: String, accent: Boolean = false, onClick: () -> Unit) {
        btnRow.addView(tv(label, sp = 13f, color = if (accent) uiOnAccent else COLOR_TEXT_BRIGHT, bold = true) {
            setPadding(dp(14), dp(9), dp(14), dp(9))
            background = tonalBg(if (accent) uiAccent else uiSurfaceHigh, dp(14))
            layoutParams = llp(WC, WC, s = dp(8))
            setOnClickListener { triggerHaptic(0.8f); onClick() }
        })
    }
    addBtn(tr("Назад", "Prev")) { if (matches.isEmpty()) runSearch() else jumpToMatch(matchIdx + 1) }
    addBtn(tr("Вперёд", "Next")) { if (matches.isEmpty()) runSearch() else jumpToMatch(matchIdx - 1) }
    addBtn(tr("Найти", "Find"), true) { runSearch() }
    sheet.addView(btnRow)
    ignoreErr {
        dlg.show()
        input.requestFocus()
    }
}
