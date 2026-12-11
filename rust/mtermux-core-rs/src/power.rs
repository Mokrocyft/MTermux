//! EcoCore v2 — Adaptive Power, Thermal, Power-Saver & EcoWake Governor for MTermux.
//!
//! - Eliminates idle CPU wakeups (4 Hz -> 0 Hz via infinite `poll(-1)` when idle)
//! - Suppresses 100% of background JNI/UI redraw storms
//! - Shifts background PTY threads to Android efficiency tier (`nice +10`, or `nice +15` in Power Saver)
//! - Tracks live PTY I/O timestamps for Smart EcoWake auto-release (auto-drops forgotten WakeLock
//!   after 10 minutes of zero PTY activity in background)

use std::sync::atomic::{AtomicBool, AtomicI64, Ordering};

static APP_IN_BACKGROUND: AtomicBool = AtomicBool::new(false);
static POWER_SAVE_MODE: AtomicBool = AtomicBool::new(false);
static LAST_PTY_ACTIVITY_MS: AtomicI64 = AtomicI64::new(0);

/// 10 minutes of zero PTY activity in background triggers automatic EcoWake release.
const ECOWAKE_IDLE_RELEASE_MS: i64 = 10 * 60 * 1000;

#[repr(C)]
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct PowerDecision {
    /// Timeout for `poll()` in milliseconds (`-1` = infinite 0 Hz sleep until PTY or wake event).
    pub poll_timeout_ms: i32,
    /// POSIX `setpriority(PRIO_PROCESS, 0, nice_level)` target.
    pub nice_level: i32,
    /// Maximum immediate non-blocking PTY drain batches per wakeup.
    pub max_drain_batches: i32,
    /// Non-zero if native thread should wake Android UI surface via JNI.
    pub notify_ui: i32,
}

pub fn set_background_mode(in_background: bool) {
    APP_IN_BACKGROUND.store(in_background, Ordering::Release);
}

pub fn is_background_mode() -> bool {
    APP_IN_BACKGROUND.load(Ordering::Acquire)
}

pub fn set_power_save_mode(power_save: bool) {
    POWER_SAVE_MODE.store(power_save, Ordering::Release);
}

pub fn is_power_save_mode() -> bool {
    POWER_SAVE_MODE.load(Ordering::Acquire)
}

pub fn record_pty_activity_ms(now_ms: i64) {
    LAST_PTY_ACTIVITY_MS.store(now_ms, Ordering::Release);
}

pub fn last_pty_activity_ms() -> i64 {
    LAST_PTY_ACTIVITY_MS.load(Ordering::Acquire)
}

/// Returns `true` when EcoWake should automatically release a held Partial WakeLock
/// (either all sessions closed, or background + zero PTY activity for >= 10 minutes).
pub fn should_auto_release_wakelock(now_ms: i64, active_sessions: i32) -> bool {
    if active_sessions <= 0 {
        return true;
    }
    if !is_background_mode() {
        return false;
    }
    let last = last_pty_activity_ms();
    if last <= 0 || now_ms <= last {
        return false;
    }
    let threshold = if is_power_save_mode() {
        ECOWAKE_IDLE_RELEASE_MS / 2 // 5 minutes in Android Power Saver
    } else {
        ECOWAKE_IDLE_RELEASE_MS // 10 minutes normally
    };
    (now_ms - last) >= threshold
}

/// Computes optimal OS scheduling & I/O coalescing parameters for a terminal PTY thread.
pub fn decide_power_policy(
    in_background: bool,
    sync_output: bool,
    is_burst: bool,
) -> PowerDecision {
    let power_save = is_power_save_mode();
    if in_background {
        if power_save {
            // Ultra-Eco background mode (Android Power Saver active):
            // lowest priority (+15), 16x 64KB chunk coalescing, 120ms sync pacing, zero UI wakeups
            PowerDecision {
                poll_timeout_ms: if sync_output { 120 } else { -1 },
                nice_level: 15,
                max_drain_batches: 16,
                notify_ui: 0,
            }
        } else {
            // Standard EcoCore background mode:
            PowerDecision {
                poll_timeout_ms: if sync_output { 64 } else { -1 },
                nice_level: 10,
                max_drain_batches: 12,
                notify_ui: 0,
            }
        }
    } else {
        // Interactive foreground mode:
        // Infinite poll(-1) when idle (0 Hz CPU wakeups even with screen on!)
        let nice = if power_save {
            if is_burst { -4 } else { 2 }
        } else if is_burst {
            -12
        } else {
            0
        };
        PowerDecision {
            poll_timeout_ms: if sync_output { 16 } else { -1 },
            nice_level: nice,
            max_drain_batches: if is_burst { 6 } else { 3 },
            notify_ui: if sync_output { 0 } else { 1 },
        }
    }
}
