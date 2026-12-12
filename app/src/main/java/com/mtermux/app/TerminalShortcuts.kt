package com.mtermux.app

import android.view.KeyEvent

/**
 * Hardware keyboard shortcut dispatcher (key/modifier decoding runs in Rust `vt_keys.rs`).
 */
internal object TerminalShortcuts {
    interface Host {
        fun onShortcutCopy()
        fun onShortcutPaste()
        fun onShortcutNewSession()
        fun onShortcutCloseSession()
        fun onShortcutAdjustFontScale(delta: Float)
        fun onShortcutResetFontScale()
    }

    fun handleKeyDown(keyCode: Int, event: KeyEvent, host: Host): Boolean {
        return when (TermuxActivity.nativeResolveShortcut(keyCode, event.isCtrlPressed, event.isAltPressed, event.isShiftPressed)) {
            1 -> { host.onShortcutCopy(); true }
            2 -> { host.onShortcutPaste(); true }
            3 -> { host.onShortcutNewSession(); true }
            4 -> { host.onShortcutCloseSession(); true }
            5 -> { host.onShortcutAdjustFontScale(0.10f); true }
            6 -> { host.onShortcutAdjustFontScale(-0.10f); true }
            7 -> { host.onShortcutResetFontScale(); true }
            else -> false
        }
    }
}
