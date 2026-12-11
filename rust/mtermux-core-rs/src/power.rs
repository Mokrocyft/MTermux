//! EcoCore — Adaptive Power, Thermal & Background Scheduling Governor for MTermux.
//!
//! Eliminates idle CPU wakeups (4 Hz -> 0 Hz via infinite `poll(-1)` when idle),
//! suppresses background JNI/UI redraw storms, and shifts background PTY threads
//! to Android's efficiency-core scheduling tier (`nice +10`, 12x chunk coalescing).

use std::sync::atomic::{AtomicBool, Ordering};

static APP_IN_BACKGROUND: AtomicBool = AtomicBool::new(false);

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

/// Computes optimal OS scheduling & I/O coalescing parameters for a terminal PTY thread.
pub fn decide_power_policy(
    in_background: bool,
    sync_output: bool,
    is_burst: bool,
) -> PowerDecision {
    if in_background {
        // Efficiency-first background mode:
        // - Zero JNI/UI wakeups while invisible
        // - Infinite poll(-1) when idle (0 Hz CPU wakeups)
        // - High chunk coalescing (12x 64KB) on efficiency cores (nice +10)
        PowerDecision {
            poll_timeout_ms: if sync_output { 64 } else { -1 },
            nice_level: 10,
            max_drain_batches: 12,
            notify_ui: 0,
        }
    } else {
        // Interactive foreground mode:
        // - Infinite poll(-1) when idle (0 Hz CPU wakeups even on screen-on idle!)
        // - 16ms frame-paced sync output when DEC 2026 synchronized output is active
        // - Burst boost (-12) for fast scrolling / large compiler output
        PowerDecision {
            poll_timeout_ms: if sync_output { 16 } else { -1 },
            nice_level: if is_burst { -12 } else { 0 },
            max_drain_batches: if is_burst { 6 } else { 3 },
            notify_ui: if sync_output { 0 } else { 1 },
        }
    }
}
