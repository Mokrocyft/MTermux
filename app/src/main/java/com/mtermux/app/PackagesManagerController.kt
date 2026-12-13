package com.mtermux.app

import android.animation.ValueAnimator
import android.app.Dialog
import kotlin.math.roundToInt
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// Extracted APT / dpkg Packages Manager tab controller from WorkspaceHubController.kt.

internal fun TermuxActivity.renderPackagesTabExt(
    contentFrame: FrameLayout,
    forwardAnim: Boolean,
    dlg: Dialog,
    selectedPackageNames: MutableSet<String>,
    onSelectionChanged: () -> Unit,
    onUserPackagesLoaded: (List<String>) -> Unit,
    onRegisterRefresh: (() -> Unit) -> Unit
) {
        contentFrame.removeAllViews()
        animateAosp17PageTransition(contentFrame, forward = forwardAnim)

        val outer = col {
            setPadding(dp(14), dp(10), dp(14), dp(6))
            layoutParams = flp(MP, MP)
        }
        contentFrame.addView(outer)

        val summaryCard = row(Gravity.CENTER_VERTICAL) {
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = tonalBg(uiSurfaceLow, dp(22))
            layoutParams = llp(b = dp(10))
        }

        val allBadge = row(Gravity.CENTER_VERTICAL) {
            background = tonalBg(uiAccentContainer, dp(13))
            setPadding(dp(11), dp(7), dp(13), dp(7))
            layoutParams = llp(WC, WC, e = dp(8))
        }
        allBadge.addView(
            MaterialIconView(this, M3Icon.ALL_PACKAGES, uiAccent, 18.5f, 2.0f).apply {
                layoutParams = llp(dp(20), dp(20), e = dp(6))
            }
        )
        val allBadgeTv = tv(sp = 12.5f, color = COLOR_TEXT_BRIGHT, bold = true)
        allBadge.addView(allBadgeTv)
        summaryCard.addView(allBadge)

        val sizeBadge = row(Gravity.CENTER_VERTICAL) {
            background = tonalBg(uiSurfaceContainer, dp(13))
            setPadding(dp(11), dp(7), dp(13), dp(7))
        }
        sizeBadge.addView(
            MaterialIconView(this, M3Icon.STORAGE, uiAccent, 18.5f, 2.0f).apply {
                layoutParams = llp(dp(20), dp(20), e = dp(6))
            }
        )
        val sizeBadgeTv = tv(sp = 12f, color = COLOR_TEXT_BRIGHT, mono = true)
        sizeBadge.addView(sizeBadgeTv)
        summaryCard.addView(sizeBadge)

        summaryCard.addView(View(this).apply { layoutParams = llp(0, dp(1), 1f) })

        val upgradeBtn = FrameLayout(this).apply {
            background = tonalBg(uiAccentContainer, dp(13))
            layoutParams = llp(dp(40), dp(40))
            addView(MaterialIconView(this@renderPackagesTabExt, M3Icon.REFRESH, uiAccent, 21f, 2.15f))
            attachSmoothPressAnimation(this, 0.90f)
            setOnClickListener {
                triggerHaptic(0.9f)
                dlg.dismiss()
                TermuxActivity.nativeSendText("pkg upgrade -y -o Dpkg::Options::=\"--force-confdef\" -o Dpkg::Options::=\"--force-confold\"\n", false)
            }
        }
        summaryCard.addView(upgradeBtn)
        outer.addView(summaryCard)

        val pkgScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = flp(MP, MP)
        }
        val pkgCol = col {
            setPadding(0, dp(2), 0, dp(24))
        }
        pkgScroll.addView(pkgCol)

        lateinit var populatePackagesInPlace: () -> Unit
        data class PkgCardRef(
            val pkgName: String,
            val idx: Int,
            val total: Int,
            val card: LinearLayout,
            val trashBtn: FrameLayout
        )
        val userPkgCardRefs = ArrayList<PkgCardRef>()

        var prevAnyPkgSelected = selectedPackageNames.isNotEmpty()
        var pkgTrashAnim: ValueAnimator? = null

        fun syncPkgSelectionInPlace(changedPkg: String? = null) {
            val anySelected = selectedPackageNames.isNotEmpty()
            val modeFlipped = (anySelected != prevAnyPkgSelected)
            prevAnyPkgSelected = anySelected
            for (ref in userPkgCardRefs) {
                val isSel = selectedPackageNames.contains(ref.pkgName)
                val rowFill = if (isSel) blendColor(uiSurfaceLow, uiAccentContainer, 0.55f) else uiSurfaceLow
                ref.card.background = segmentedCardBg(ref.idx, ref.total, rowFill, 0, 20f, 5f)
                if (!modeFlipped) ref.trashBtn.visibility = if (anySelected) View.GONE else View.VISIBLE
                if (changedPkg != null && ref.pkgName == changedPkg) animEngine.pulse(ref.card, 0.97f, 190L)
            }
            if (modeFlipped && userPkgCardRefs.isNotEmpty()) {
                pkgTrashAnim?.cancel()
                val showTrash = !anySelected
                val startW = if (showTrash) 0f else dpF(38f)
                val endW = if (showTrash) dpF(38f) else 0f
                for (ref in userPkgCardRefs) {
                    ref.trashBtn.visibility = View.VISIBLE
                }
                pkgTrashAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 220L
                    interpolator = EASE_OUT_CUBIC
                    addUpdateListener { va ->
                        val t = safeClamp(va.animatedValue as Float, 0f, 1f)
                        val curW = (startW + (endW - startW) * t).roundToInt()
                        val curAlpha = if (showTrash) t else (1f - t)
                        val curScale = 0.65f + 0.35f * curAlpha
                        for (ref in userPkgCardRefs) {
                            ref.trashBtn.alpha = curAlpha
                            ref.trashBtn.scaleX = curScale
                            ref.trashBtn.scaleY = curScale
                            val lp = ref.trashBtn.layoutParams as LinearLayout.LayoutParams
                            lp.width = curW
                            ref.trashBtn.layoutParams = lp
                        }
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            for (ref in userPkgCardRefs) {
                                ref.trashBtn.visibility = if (showTrash) View.VISIBLE else View.GONE
                                ref.trashBtn.alpha = 1f
                                ref.trashBtn.scaleX = 1f
                                ref.trashBtn.scaleY = 1f
                                val lp = ref.trashBtn.layoutParams as LinearLayout.LayoutParams
                                lp.width = dp(38)
                                ref.trashBtn.layoutParams = lp
                            }
                        }
                    })
                    start()
                }
            }
        }

        fun makePkgCard(pkg: DpkgPackageInfo, idx: Int, total: Int, allowDelete: Boolean): LinearLayout {
            val isPkgSelected = allowDelete && selectedPackageNames.contains(pkg.name)
            val rowFill = if (isPkgSelected) blendColor(uiSurfaceLow, uiAccentContainer, 0.55f) else uiSurfaceLow
            var trashBtnRef: FrameLayout? = null
            val cardLayout = row(Gravity.CENTER_VERTICAL) {
                setPadding(dp(14), dp(11), dp(12), dp(11))
                background = segmentedCardBg(idx, total, rowFill, 0, 20f, 5f)
                layoutParams = llp(b = if (idx < total - 1) dp(2) else dp(10))

                if (allowDelete) {
                    attachSmoothPressAnimation(this, 0.975f)
                    setOnClickListener {
                        if (selectedPackageNames.isNotEmpty()) {
                            triggerHaptic(0.85f)
                            if (selectedPackageNames.contains(pkg.name)) {
                                selectedPackageNames.remove(pkg.name)
                            } else {
                                selectedPackageNames.add(pkg.name)
                            }
                            onSelectionChanged()
                            syncPkgSelectionInPlace(pkg.name)
                        } else {
                            triggerHaptic(0.75f)
                            copyToClipboard(pkg.name, true)
                        }
                    }
                    setOnLongClickListener {
                        triggerHaptic(1.25f)
                        if (selectedPackageNames.contains(pkg.name)) {
                            selectedPackageNames.remove(pkg.name)
                        } else {
                            selectedPackageNames.add(pkg.name)
                        }
                        onSelectionChanged()
                        syncPkgSelectionInPlace(pkg.name)
                        true
                    }
                }

                val infoCol = this@renderPackagesTabExt.col {
                    layoutParams = llp(0, WC, 1f, e = dp(10))
                }
                infoCol.addView(this@renderPackagesTabExt.tv(sp = 13f, color = COLOR_TEXT_BRIGHT, bold = true, singleLine = true) {
                    text = "${pkg.name} (${pkg.version})"
                })
                infoCol.addView(this@renderPackagesTabExt.tv(sp = 10.5f, color = COLOR_TEXT_DIM, singleLine = true) {
                    text = "${formatSize(pkg.sizeKb * 1024L)} • ${pkg.description}"
                    setPadding(0, dp(2), 0, 0)
                })
                addView(infoCol)

                if (allowDelete) {
                    val tBtn = FrameLayout(this@renderPackagesTabExt).apply {
                        background = tonalBg(COLOR_ROOT_CONTAINER, dp(12))
                        layoutParams = llp(dp(38), dp(38))
                        visibility = if (selectedPackageNames.isEmpty()) View.VISIBLE else View.GONE
                        addView(MaterialIconView(this@renderPackagesTabExt, M3Icon.TRASH, COLOR_PASTEL_RED, 19.5f, 2.0f))
                        attachSmoothPressAnimation(this, 0.90f)
                        setOnClickListener {
                            triggerHaptic(0.9f)
                            dlg.dismiss()
                            if (TermuxActivity.nativeIsValidAptPackageName(pkg.name)) TermuxActivity.nativeSendText("apt remove -y -- ${shellEscapeSingle(pkg.name)}\n", false)
                        }
                    }
                    trashBtnRef = tBtn
                    addView(tBtn)
                }
            }
            if (allowDelete && trashBtnRef != null) {
                userPkgCardRefs.add(PkgCardRef(pkg.name, idx, total, cardLayout, trashBtnRef))
            }
            return cardLayout
        }

        populatePackagesInPlace = {
            val installed = parseInstalledDpkgPackages()
            val totalKb = installed.sumOf { it.sizeKb }
            val userPackages = installed.filter { !it.isCore }
            val corePackages = installed.filter { it.isCore }
            onUserPackagesLoaded(userPackages.map { it.name })

            allBadgeTv.text = "${tr("Всего", "Total")}: ${installed.size}"
            sizeBadgeTv.text = formatSize(totalKb * 1024L)

            userPkgCardRefs.clear()
            pkgCol.removeAllViews()
            if (userPackages.isNotEmpty()) {
                pkgCol.addView(tv(sp = 12.5f, color = uiAccent, bold = true) {
                    text = tr("Установленные пакеты (${userPackages.size})", "Installed packages (${userPackages.size})")
                    setPadding(dp(8), dp(4), dp(8), dp(6))
                })
                for ((idx, pkg) in userPackages.withIndex()) {
                    pkgCol.addView(makePkgCard(pkg, idx, userPackages.size, allowDelete = true))
                }
            }

            pkgCol.addView(tv(sp = 12.5f, color = COLOR_TEXT_DIM, bold = true) {
                text = tr("Системные пакеты (${corePackages.size})", "Core system packages (${corePackages.size})")
                setPadding(dp(8), dp(8), dp(8), dp(6))
            })
            for ((idx, pkg) in corePackages.withIndex()) {
                pkgCol.addView(makePkgCard(pkg, idx, corePackages.size, allowDelete = false))
            }
        }
        onRegisterRefresh {
            if (userPkgCardRefs.isNotEmpty()) syncPkgSelectionInPlace(null) else populatePackagesInPlace()
        }

        val ptrPackages = PullToRefreshLayout(this, pkgScroll) { finishPtr ->
            bg {
                val installed = parseInstalledDpkgPackages()
                safeRunOnUiThread {
                    populatePackagesInPlace()
                    finishPtr()
                }
            }
        }.apply { layoutParams = llp(MP, 0, 1f) }
        outer.addView(ptrPackages)
        populatePackagesInPlace()
}
