package com.mtermux.app

import android.view.KeyEvent

/**
 * Hardware keyboard shortcuts for MTermux sessions:
 * - Ctrl+Shift+C: Copy selection / transcript
 * - Ctrl+Shift+V: Paste from clipboard
 * - Ctrl+Shift+T: New terminal session
 * - Ctrl+Shift+W: Close current session
 * - Ctrl+Plus / Ctrl+Equals: Zoom in font
 * - Ctrl+Minus: Zoom out font
 * - Ctrl+0: Reset font zoom to 1.0x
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
        if (!event.isCtrlPressed || event.isAltPressed) return false

        if (event.isShiftPressed) {
            return when (keyCode) {
                KeyEvent.KEYCODE_C -> {
                    host.onShortcutCopy()
                    true
                }
                KeyEvent.KEYCODE_V -> {
                    host.onShortcutPaste()
                    true
                }
                KeyEvent.KEYCODE_T -> {
                    host.onShortcutNewSession()
                    true
                }
                KeyEvent.KEYCODE_W -> {
                    host.onShortcutCloseSession()
                    true
                }
                KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_EQUALS -> {
                    host.onShortcutAdjustFontScale(0.10f)
                    true
                }
                else -> false
            }
        }

        return when (keyCode) {
            KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_NUMPAD_ADD -> {
                host.onShortcutAdjustFontScale(0.10f)
                true
            }
            KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> {
                host.onShortcutAdjustFontScale(-0.10f)
                true
            }
            KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> {
                host.onShortcutResetFontScale()
                true
            }
            else -> false
        }
    }
}
