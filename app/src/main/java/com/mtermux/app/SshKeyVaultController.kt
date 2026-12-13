package com.mtermux.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

// Extracted SSH Key Vault controller — all keygen & pubkey derivation executed natively in Rust.

internal fun TermuxActivity.generateSshKeyPairInVaultExt(
    sshVaultDir: File,
    algo: String,
    keyFileName: String,
    comment: String,
    onDone: (ok: Boolean, msg: String, privFile: File?) -> Unit
) {
    bg {
        val raw = TermuxActivity.nativeGenerateSshKey(
            sshVaultDir.absolutePath,
            algo,
            keyFileName,
            comment.ifEmpty { "termux@android" }
        )
        if (raw.startsWith("OK\n")) {
            val path = raw.removePrefix("OK\n").trim()
            safeRunOnUiThread { onDone(true, path, File(path)) }
        } else {
            val err = raw.removePrefix("ERR\n").trim().ifEmpty { "ssh-keygen error" }
            safeRunOnUiThread { onDone(false, err, null) }
        }
    }
}

internal fun TermuxActivity.openSshKeyVaultSubPageExt(
    sshVaultDir: File,
    openHubSubPage: ((LinearLayout, () -> Unit) -> Unit) -> Unit,
    onVaultClosed: () -> Unit
) {
    fun generateSshKeyPairInVault(
        algo: String,
        keyFileName: String,
        comment: String,
        onDone: (ok: Boolean, msg: String, privFile: File?) -> Unit
    ) = generateSshKeyPairInVaultExt(sshVaultDir, algo, keyFileName, comment, onDone)

        openHubSubPage { pageCol, closeSubPage ->
            val toolbar = m3SubPageHeader(
                title = tr("Хранилище ключей SSH", "SSH Key Vault"),
                subtitle = sshVaultDir.absolutePath
            ) {
                closeSubPage()
                onVaultClosed()
            }
            pageCol.addView(toolbar)

            val vaultScroll = ScrollView(this).apply {
                isVerticalScrollBarEnabled = false
                layoutParams = llp(MP, 0, 1f)
            }
            val vaultCol = col {
                setPadding(dp(16), dp(4), dp(16), dp(36))
            }
            vaultScroll.addView(vaultCol)
            pageCol.addView(vaultScroll)

            lateinit var rebuildVaultList: () -> Unit

            fun openGenerateKeySheet() {
                val (gDlg, gSheet) = createSheetDialog(420)
                var selectedAlgo = "ed25519"

                val hero = FrameLayout(this).apply {
                    background = tonalBg(uiAccentContainer, dp(18))
                    layoutParams = llp(dp(54), dp(54), gravity = Gravity.CENTER_HORIZONTAL, b = dp(10))
                    addView(MaterialIconView(this@openSshKeyVaultSubPageExt, M3Icon.KEY, uiAccent, 26f, 2.15f))
                }
                gSheet.addView(hero)
                gSheet.addView(tv(tr("Создать новый SSH-ключ", "Generate new SSH key"), sp = 18.5f, color = COLOR_TEXT_BRIGHT, bold = true, gravity = Gravity.CENTER) {
                    setPadding(0, 0, 0, dp(12))
                })

                val algoRow = row(Gravity.CENTER_VERTICAL) {
                    background = tonalBg(uiSurfaceLow, dp(16))
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    layoutParams = llp(b = dp(10))
                }

                val nameBox = col {
                    background = tonalBg(uiSurfaceLow, dp(16))
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    layoutParams = llp(b = dp(8))
                }
                nameBox.addView(tv(tr("Имя файла ключа в ~/.ssh", "Key filename in ~/.ssh"), sp = 11f, color = uiAccent, bold = true))
                val nameEt = EditText(this).apply {
                    setText("id_ed25519")
                    hint = "id_ed25519"
                    setHintTextColor(COLOR_TEXT_DIM)
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    sp(13.5f)
                    setSingleLine(true)
                    background = null
                    setPadding(0, dp(4), 0, 0)
                }
                nameBox.addView(nameEt)

                val commentBox = col {
                    background = tonalBg(uiSurfaceLow, dp(16))
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    layoutParams = llp(b = dp(14))
                }
                commentBox.addView(tv(tr("Комментарий (-C)", "Comment (-C)"), sp = 11f, color = uiAccent, bold = true))
                val commentEt = EditText(this).apply {
                    setText("termux@android")
                    hint = "user@device"
                    setHintTextColor(COLOR_TEXT_DIM)
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    sp(13f)
                    setSingleLine(true)
                    background = null
                    setPadding(0, dp(4), 0, 0)
                }
                commentBox.addView(commentEt)

                val algoBtns = ArrayList<TextView>(2)
                val algos = listOf("ed25519" to tr("Ed25519 (Быстрый)", "Ed25519 (Fast)"), "rsa" to "RSA 4096")
                fun syncAlgoTabs() {
                    for ((idx, pair) in algos.withIndex()) {
                        val isSel = (selectedAlgo == pair.first)
                        val tv = algoBtns[idx]
                        tv.background = makeConnectedSegmentDrawable(
                            if (isSel) uiAccentContainer else uiSurfaceHigh,
                            if (idx == 0 || isSel) dpF(12f) else dpF(4f),
                            if (idx == 1 || isSel) dpF(12f) else dpF(4f)
                        )
                        tv.setTextColor(if (isSel) uiOnAccentContainer else COLOR_TEXT_DIM)
                    }
                }
                for ((idx, pair) in algos.withIndex()) {
                    val tv = tv(pair.second, sp = 12f, bold = true, singleLine = true, gravity = Gravity.CENTER) {
                        setPadding(dp(10), dp(9), dp(10), dp(9))
                        layoutParams = llp(0, WC, 1f).apply {
                            if (idx == 0) marginEnd = dp(3)
                        }
                        attachSmoothPressAnimation(this, 0.95f)
                        setOnClickListener {
                            triggerHaptic(0.8f)
                            selectedAlgo = pair.first
                            val curName = nameEt.text.toString().trim()
                            if (curName == "id_ed25519" || curName == "id_rsa" || curName.isEmpty()) {
                                nameEt.setText(if (selectedAlgo == "rsa") "id_rsa" else "id_ed25519")
                            }
                            syncAlgoTabs()
                        }
                    }
                    algoBtns.add(tv)
                    algoRow.addView(tv)
                }
                syncAlgoTabs()

                gSheet.addView(algoRow)
                gSheet.addView(nameBox)
                gSheet.addView(commentBox)

                val btnRow = row(Gravity.END) {
                }
                btnRow.addView(makeChip(tr("Отмена", "Cancel"), false) { gDlg.dismiss() })
                btnRow.addView(makeChip(tr("Создать ключ", "Generate key"), true) {
                    val keyName = nameEt.text.toString().trim().ifEmpty {
                        if (selectedAlgo == "rsa") "id_rsa" else "id_ed25519"
                    }
                    val commentStr = commentEt.text.toString().trim()
                    gDlg.dismiss()
                    toast(tr("Генерация ключа $keyName…", "Generating $keyName…"))
                    generateSshKeyPairInVault(keyName, selectedAlgo, commentStr) { ok, msg, _ ->
                        if (ok) {
                            toast(tr("Ключ создан: $keyName", "Created key: $keyName"))
                            rebuildVaultList()
                        } else {
                            toast("Error: $msg", true)
                        }
                    }
                })
                gSheet.addView(btnRow)
                gDlg.show()
            }

            fun openImportKeySheet() {
                val (iDlg, iSheet) = createSheetDialog(430)
                val hero = FrameLayout(this).apply {
                    background = tonalBg(uiAccentContainer, dp(18))
                    layoutParams = llp(dp(54), dp(54), gravity = Gravity.CENTER_HORIZONTAL, b = dp(10))
                    addView(MaterialIconView(this@openSshKeyVaultSubPageExt, M3Icon.UPLOAD, uiAccent, 26f, 2.15f))
                }
                iSheet.addView(hero)
                iSheet.addView(tv(tr("Импорт SSH-ключа в хранилище", "Import SSH key into vault"), sp = 18f, color = COLOR_TEXT_BRIGHT, bold = true, gravity = Gravity.CENTER) {
                    setPadding(0, 0, 0, dp(12))
                })

                val pickFileCard = row(Gravity.CENTER_VERTICAL) {
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    background = tonalBg(uiAccentContainer, dp(18))
                    layoutParams = llp(b = dp(10))
                    attachSmoothPressAnimation(this, 0.97f)
                    setOnClickListener {
                        triggerHaptic(0.85f)
                        iDlg.dismiss()
                        launchSystemFilePickerForImport { uri ->
                            bg {
                                try {
                                    val rawName = TermuxActivity.nativeSanitizeSafeFilename(queryUriDisplayName(uri), "imported_key")
                                    val content = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                                    if (content.contains("PRIVATE KEY")) {
                                        val dst = File(sshVaultDir, rawName.removeSuffix(".pem").removeSuffix(".key"))
                                        dst.writeText(if (content.endsWith("\n")) content else "$content\n")
                                        TermuxActivity.nativeFsChmod(dst.absolutePath, "600", false)
                                        // Derive public key natively in Rust (zero JVM subprocesses)
                                        TermuxActivity.nativeDeriveSshPublicKey(dst.absolutePath)
                                        safeRunOnUiThread {
                                            toast(tr("Импортирован ключ: ${dst.name}", "Imported key: ${dst.name}"))
                                            rebuildVaultList()
                                        }
                                    } else {
                                        val staged = TermuxActivity.nativeStageKeyOrParseFileZillaXml(content, false)
                                        safeRunOnUiThread {
                                            if (staged.isNotEmpty()) {
                                                toast(tr("Ключ добавлен в хранилище", "Key staged in vault"))
                                                rebuildVaultList()
                                            } else {
                                                toast(tr("Файл не содержит приватного SSH-ключа", "File is not a private SSH key"), true)
                                            }
                                        }
                                    }
                                } catch (e: Throwable) {
                                    safeRunOnUiThread {
                                        toast("Error: ${e.message}")
                                    }
                                }
                            }
                        }
                    }
                }
                pickFileCard.addView(
                    FrameLayout(this).apply {
                        background = tonalBg(blendColor(uiAccentContainer, uiAccent, 0.22f), dp(12))
                        layoutParams = llp(dp(38), dp(38), e = dp(12))
                        addView(MaterialIconView(this@openSshKeyVaultSubPageExt, M3Icon.FOLDER_OPEN, uiOnAccentContainer, 20f, 2.0f))
                    }
                )
                val pfCol = col {
                    layoutParams = llp(0, WC, 1f)
                }
                pfCol.addView(tv(tr("Выбрать файл ключа через проводник", "Select key file via Android picker"), sp = 13.5f, color = uiOnAccentContainer, bold = true))
                pfCol.addView(tv(tr("Поддерживаются OpenSSH, PEM, id_ed25519, id_rsa", "Supports OpenSSH, PEM, id_ed25519, id_rsa"), sp = 11f, color = uiAccent))
                pickFileCard.addView(pfCol)
                iSheet.addView(pickFileCard)

                val nameInputBox = col {
                    background = tonalBg(uiSurfaceLow, dp(16))
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    layoutParams = llp(b = dp(8))
                }
                nameInputBox.addView(tv(tr("Имя ключа в хранилище", "Key name in vault"), sp = 11f, color = uiAccent, bold = true))
                val nameEt = EditText(this).apply {
                    setText("imported_ed25519")
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    sp(13f)
                    setSingleLine(true)
                    background = null
                    setPadding(0, dp(3), 0, 0)
                }
                nameInputBox.addView(nameEt)
                iSheet.addView(nameInputBox)

                val pemBox = col {
                    background = tonalBg(uiSurfaceLow, dp(16))
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    layoutParams = llp(b = dp(12))
                }
                pemBox.addView(tv(tr("Или вставьте приватный ключ (PEM / OpenSSH)", "Or paste private key text (PEM / OpenSSH)"), sp = 11f, color = uiAccent, bold = true))
                val pemEt = EditText(this).apply {
                    hint = "-----BEGIN OPENSSH PRIVATE KEY-----\n..."
                    setHintTextColor(COLOR_TEXT_DIM)
                    setTextColor(COLOR_TEXT_BRIGHT)
                    typeface = Typeface.MONOSPACE
                    sp(11.5f)
                    minLines = 3
                    maxLines = 6
                    gravity = Gravity.TOP or Gravity.START
                    background = null
                    setPadding(0, dp(4), 0, 0)
                }
                pemBox.addView(pemEt)
                iSheet.addView(pemBox)

                val bRow = row(Gravity.END) {
                }
                bRow.addView(makeChip(tr("Отмена", "Cancel"), false) { iDlg.dismiss() })
                bRow.addView(makeChip(tr("Сохранить в хранилище", "Save to vault"), true) {
                    val pem = pemEt.text.toString().trim()
                    val kName = TermuxActivity.nativeSanitizeSafeFilename(nameEt.text.toString(), "imported_key")
                    if (!pem.contains("PRIVATE KEY")) {
                        toast(tr("Вставьте корректный приватный ключ", "Paste a valid private key"))
                        return@makeChip
                    }
                    val dst = File(sshVaultDir, kName)
                    dst.writeText(if (pem.endsWith("\n")) pem else "$pem\n")
                    TermuxActivity.nativeFsChmod(dst.absolutePath, "600", false)
                    iDlg.dismiss()
                    toast(tr("Ключ сохранён: ${dst.name}", "Saved key: ${dst.name}"))
                    rebuildVaultList()
                })
                iSheet.addView(bRow)
                iDlg.show()
            }

            rebuildVaultList = {
                vaultCol.removeAllViews()

                // Connected Material 3 Top Action Capsule: [ + Создать ключ | Импорт ключа ]
                val topActionsGroup = row(Gravity.CENTER_VERTICAL) {
                    background = tonalBg(uiSurfaceLow, dp(22))
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    layoutParams = llp(b = dp(14))
                }

                val createKeyBtn = row(Gravity.CENTER) {
                    background = makeConnectedSegmentDrawable(uiAccentContainer, dpF(18f), dpF(5f))
                    setPadding(dp(14), dp(11), dp(14), dp(11))
                    layoutParams = llp(0, WC, 1f, e = dp(3))
                    attachSmoothPressAnimation(this, 0.95f)
                    setOnClickListener {
                        triggerHaptic(0.85f)
                        openGenerateKeySheet()
                    }
                }
                createKeyBtn.addView(
                    MaterialIconView(this, M3Icon.ADD, uiAccent, 18.5f, 2.15f).apply {
                        layoutParams = llp(dp(19), dp(19), e = dp(6))
                    }
                )
                createKeyBtn.addView(tv(tr("Создать ключ", "Generate key"), sp = 13f, color = uiOnAccentContainer, bold = true, singleLine = true))

                val importKeyBtn = row(Gravity.CENTER) {
                    background = makeConnectedSegmentDrawable(uiSurfaceHigh, dpF(5f), dpF(18f))
                    setPadding(dp(14), dp(11), dp(14), dp(11))
                    layoutParams = llp(0, WC, 1f)
                    attachSmoothPressAnimation(this, 0.95f)
                    setOnClickListener {
                        triggerHaptic(0.85f)
                        openImportKeySheet()
                    }
                }
                importKeyBtn.addView(
                    MaterialIconView(this, M3Icon.UPLOAD, uiAccent, 18f, 2.0f).apply {
                        layoutParams = llp(dp(19), dp(19), e = dp(6))
                    }
                )
                importKeyBtn.addView(tv(tr("Импортировать", "Import key"), sp = 13f, color = COLOR_TEXT_BRIGHT, bold = true, singleLine = true))

                topActionsGroup.addView(createKeyBtn)
                topActionsGroup.addView(importKeyBtn)
                vaultCol.addView(topActionsGroup)

                val keys = listSshVaultPrivateKeys()
                if (keys.isEmpty()) {
                    val emptyCard = col(Gravity.CENTER) {
                        background = tonalBg(uiSurfaceLow, dp(24))
                        setPadding(dp(24), dp(36), dp(24), dp(36))
                    }
                    emptyCard.addView(
                        FrameLayout(this).apply {
                            background = tonalBg(uiAccentContainer, dp(16))
                            layoutParams = llp(dp(52), dp(52), b = dp(12))
                            addView(MaterialIconView(this@openSshKeyVaultSubPageExt, M3Icon.KEY, uiAccent, 25f, 2.1f))
                        }
                    )
                    emptyCard.addView(tv(tr("Хранилище SSH-ключей пусто", "SSH Key Vault is empty"), sp = 15.5f, color = COLOR_TEXT_BRIGHT, bold = true, gravity = Gravity.CENTER))
                    emptyCard.addView(tv(tr("Создайте новый ключ Ed25519 / RSA 4096 или импортируйте готовый ключ. Все ключи из хранилища доступны при создании SSH-сервера.",
                            "Generate a new Ed25519 / RSA 4096 key or import an existing private key. All vault keys are offered when creating an SSH server."), sp = 12f, color = COLOR_TEXT_DIM, gravity = Gravity.CENTER) {
                        setPadding(0, dp(6), 0, 0)
                    })
                    vaultCol.addView(emptyCard)
                } else {
                    vaultCol.addView(makeSectionLabel(tr("Сохранённые ключи (${keys.size})", "Saved keys (${keys.size})")))
                    for ((kIdx, privFile) in keys.withIndex()) {
                        val pubFile = File(sshVaultDir, "${privFile.name}.pub")
                        val pubTxt = try { if (pubFile.exists()) pubFile.readText().trim() else "" } catch (_: Throwable) { "" }
                        val algoBadge = detectSshKeyAlgorithmBadge(privFile)

                        val card = col {
                            setPadding(dp(16), dp(14), dp(14), dp(14))
                            background = segmentedCardBg(kIdx, keys.size, uiSurfaceLow, 0, 22f, 5f)
                            layoutParams = llp(b = if (kIdx < keys.lastIndex) dp(3) else dp(12))
                        }

                        val topRow = row(Gravity.CENTER_VERTICAL) {
                        }
                        topRow.addView(
                            FrameLayout(this).apply {
                                background = tonalBg(uiAccentContainer, dp(13))
                                layoutParams = llp(dp(40), dp(40), e = dp(12))
                                addView(MaterialIconView(this@openSshKeyVaultSubPageExt, M3Icon.KEY, uiAccent, 20f, 2.05f))
                            }
                        )
                        val metaCol = col {
                            layoutParams = llp(0, WC, 1f)
                        }
                        metaCol.addView(tv(privFile.name, sp = 15f, color = COLOR_TEXT_BRIGHT, bold = true, singleLine = true))
                        metaCol.addView(tv(privFile.absolutePath, sp = 10.5f, color = COLOR_TEXT_DIM, mono = true, singleLine = true) {
                            ellipsize = TextUtils.TruncateAt.START
                        })
                        topRow.addView(metaCol)

                        topRow.addView(tv(algoBadge, sp = 10.5f, color = uiAccent, mono = true) {
                            background = tonalBg(uiAccentContainer, dp(8))
                            setPadding(dp(9), dp(4), dp(9), dp(4))
                        })
                        card.addView(topRow)

                        if (pubTxt.isNotEmpty()) {
                            card.addView(tv(pubTxt, sp = 11f, color = uiAccent, mono = true) {
                                maxLines = 2
                                ellipsize = TextUtils.TruncateAt.MIDDLE
                                setTextIsSelectable(true)
                                background = tonalBg(uiSurfaceContainer, dp(12))
                                setPadding(dp(11), dp(8), dp(11), dp(8))
                                layoutParams = llp(t = dp(10))
                            })
                        }

                        // Connected Material 3 segmented action bar so all labels fit cleanly without truncation!
                        val actionsRow = row(Gravity.CENTER_VERTICAL) {
                            background = tonalBg(uiSurfaceContainer, dp(16))
                            setPadding(dp(3), dp(3), dp(3), dp(3))
                            layoutParams = llp(t = dp(10))
                        }
                        fun makeVaultActionSeg(
                            icon: M3Icon,
                            textStr: String,
                            leftR: Float,
                            rightR: Float,
                            fillCol: Int,
                            txtCol: Int,
                            marginEndDp: Int,
                            weightVal: Float,
                            onClick: () -> Unit
                        ): LinearLayout {
                            return row(Gravity.CENTER) {
                                background = makeConnectedSegmentDrawable(fillCol, leftR, rightR)
                                setPadding(dp(10), dp(8), dp(10), dp(8))
                                layoutParams = llp(0, WC, weightVal).apply {
                                    if (marginEndDp > 0) marginEnd = dp(marginEndDp)
                                }
                                addView(
                                    MaterialIconView(this@openSshKeyVaultSubPageExt, icon, txtCol, 15.5f, 2.0f).apply {
                                        layoutParams = llp(dp(16), dp(16), e = dp(5))
                                    }
                                )
                                addView(this@openSshKeyVaultSubPageExt.tv(textStr, sp = 12f, color = txtCol, bold = true, singleLine = true))
                                attachSmoothPressAnimation(this, 0.94f)
                                setOnClickListener {
                                    triggerHaptic(0.8f)
                                    onClick()
                                }
                            }
                        }
                        if (pubTxt.isNotEmpty()) {
                            actionsRow.addView(
                                makeVaultActionSeg(
                                    icon = M3Icon.COPY,
                                    textStr = ".pub",
                                    leftR = dpF(13f),
                                    rightR = dpF(4f),
                                    fillCol = uiAccentContainer,
                                    txtCol = uiOnAccentContainer,
                                    marginEndDp = 2,
                                    weightVal = 1.05f
                                ) {
                                    copyToClipboard(pubTxt, true)
                                }
                            )
                        }
                        actionsRow.addView(
                            makeVaultActionSeg(
                                icon = M3Icon.COPY,
                                textStr = tr("Путь", "Path"),
                                leftR = if (pubTxt.isNotEmpty()) dpF(4f) else dpF(13f),
                                rightR = dpF(4f),
                                fillCol = uiSurfaceHigh,
                                txtCol = COLOR_TEXT_BRIGHT,
                                marginEndDp = 2,
                                weightVal = 1.0f
                            ) {
                                copyToClipboard(privFile.absolutePath, true)
                            }
                        )
                        actionsRow.addView(
                            makeVaultActionSeg(
                                icon = M3Icon.TRASH,
                                textStr = tr("Удалить", "Delete"),
                                leftR = dpF(4f),
                                rightR = dpF(13f),
                                fillCol = COLOR_ROOT_CONTAINER,
                                txtCol = COLOR_ROOT,
                                marginEndDp = 0,
                                weightVal = 1.05f
                            ) {
                                privFile.delete()
                                if (pubFile.exists()) pubFile.delete()
                                rebuildVaultList()
                            }
                        )
                        card.addView(actionsRow)
                        vaultCol.addView(card)
                    }
                }
            }

            rebuildVaultList()
        }
}
