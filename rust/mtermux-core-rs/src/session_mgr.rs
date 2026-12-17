//! Pure Rust PTY, Session Manager, Bootstrap Worker, Input Dispatcher, and Native Core State.
//! Native PTY session manager, event loop, selection, and zero-copy frame packing.

use std::collections::VecDeque;
use std::ffi::{CStr, CString};
use std::os::raw::{c_char, c_int, c_short, c_uint, c_ulong, c_ushort, c_void};
use std::os::unix::fs::MetadataExt;
use std::path::Path;
use std::sync::atomic::{AtomicBool, AtomicI32, AtomicUsize, Ordering};
use std::sync::{Arc, LazyLock, Mutex, RwLock};
use std::thread::{self, JoinHandle};

use crate::bootstrap_installer;
use crate::fs_utils;
use crate::power;
use crate::root_daemon;
use crate::ssh;
use crate::ssh_net;
use crate::vt_engine::VtEngine;
use crate::vt_keys;



const MODE_APP_CURSOR_KEYS: i32 = 1 << 0;
const MODE_BRACKETED_PASTE: i32 = 1 << 1;
const MODE_MOUSE_TRACKING: i32 = 1 << 3;
const MODE_MOUSE_SGR: i32 = 1 << 4;
const MODE_SYNC_OUTPUT: i32 = 1 << 7;

const AKEYCODE_ENTER: i32 = 66;
const AKEYCODE_NUMPAD_ENTER: i32 = 160;
const AMETA_ALT_ON: i32 = 2;
const AMETA_CTRL_ON: i32 = 4096;

mod sys {
    use super::*;

    pub const O_RDWR: c_int = 2;
    pub const O_NOCTTY: c_int = 0o400;
    pub const O_NONBLOCK: c_int = 0o4000;
    pub const O_CLOEXEC: c_int = 0o2000000;
    pub const R_OK: c_int = 4;
    pub const X_OK: c_int = 1;
    pub const EINTR: c_int = 4;
    pub const EAGAIN: c_int = 11;
    pub const EPERM: c_int = 1;
    pub const SIGHUP: c_int = 1;
    pub const SIGINT: c_int = 2;
    pub const SIGQUIT: c_int = 3;
    pub const SIGKILL: c_int = 9;
    pub const SIGPIPE: c_int = 13;
    pub const SIGCHLD: c_int = 17;
    pub const SIGTSTP: c_int = 20;
    pub const SIGTTIN: c_int = 21;
    pub const SIGTTOU: c_int = 22;
    pub const SIGTERM: c_int = 15;
    pub const SIGWINCH: c_int = 28;
    pub const SIG_UNBLOCK: c_int = 1;
    pub const POLLIN: c_short = 0x0001;
    pub const POLLOUT: c_short = 0x0004;
    pub const POLLERR: c_short = 0x0008;
    pub const POLLHUP: c_short = 0x0010;
    pub const EFD_CLOEXEC: c_int = 0o2000000;
    pub const EFD_NONBLOCK: c_int = 0o4000;
    pub const PRIO_PROCESS: c_int = 0;
    pub const CLOCK_MONOTONIC: c_int = 1;
    pub const TIOCSCTTY: c_ulong = 0x540E;
    pub const TIOCSWINSZ: c_ulong = 0x5414;
    pub const TCSANOW: c_int = 0;

    pub const ICRNL: u32 = 0o000400;
    pub const IXON: u32 = 0o002000;
    pub const IXANY: u32 = 0o004000;
    pub const IXOFF: u32 = 0o010000;
    pub const IMAXBEL: u32 = 0o020000;
    pub const IUTF8: u32 = 0o040000;
    pub const OPOST: u32 = 0o000001;
    pub const ONLCR: u32 = 0o000004;
    pub const CS8: u32 = 0o000060;
    pub const CREAD: u32 = 0o000200;
    pub const HUPCL: u32 = 0o002000;
    pub const ISIG: u32 = 0o000001;
    pub const ICANON: u32 = 0o000002;
    pub const ECHO: u32 = 0o000010;
    pub const ECHOE: u32 = 0o000020;
    pub const ECHOK: u32 = 0o000040;
    pub const ECHOCTL: u32 = 0o001000;
    pub const ECHOKE: u32 = 0o004000;
    pub const IEXTEN: u32 = 0o100000;
    pub const VTIME: usize = 5;
    pub const VMIN: usize = 6;
    pub const B38400: u32 = 0o000017;

    #[repr(C)]
    pub struct PollFd {
        pub fd: c_int,
        pub events: c_short,
        pub revents: c_short,
    }

    #[repr(C)]
    pub struct WinSize {
        pub ws_row: c_ushort,
        pub ws_col: c_ushort,
        pub ws_xpixel: c_ushort,
        pub ws_ypixel: c_ushort,
    }

    #[repr(C)]
    pub struct TimeSpec {
        pub tv_sec: i64,
        pub tv_nsec: i64,
    }

    #[cfg(target_os = "android")]
    #[repr(C)]
    pub struct Termios {
        pub c_iflag: u32,
        pub c_oflag: u32,
        pub c_cflag: u32,
        pub c_lflag: u32,
        pub c_line: u8,
        pub c_cc: [u8; 19],
        pub c_ispeed: u32,
        pub c_ospeed: u32,
    }

    #[cfg(not(target_os = "android"))]
    #[repr(C)]
    pub struct Termios {
        pub c_iflag: u32,
        pub c_oflag: u32,
        pub c_cflag: u32,
        pub c_lflag: u32,
        pub c_line: u8,
        pub c_cc: [u8; 32],
        pub c_ispeed: u32,
        pub c_ospeed: u32,
    }

    #[repr(C)]
    pub struct SigSet {
        pub bits: [u64; 16],
    }

    unsafe extern "C" {
        pub fn open(pathname: *const c_char, flags: c_int, ...) -> c_int;
        pub fn close(fd: c_int) -> c_int;
        pub fn read(fd: c_int, buf: *mut c_void, count: usize) -> isize;
        pub fn write(fd: c_int, buf: *const c_void, count: usize) -> isize;
        pub fn poll(fds: *mut PollFd, nfds: usize, timeout: c_int) -> c_int;
        pub fn ioctl(fd: c_int, req: c_ulong, ...) -> c_int;
        pub fn grantpt(fd: c_int) -> c_int;
        pub fn unlockpt(fd: c_int) -> c_int;
        pub fn ptsname_r(fd: c_int, buf: *mut c_char, buflen: usize) -> c_int;
        pub fn tcgetattr(fd: c_int, t: *mut Termios) -> c_int;
        pub fn tcsetattr(fd: c_int, opt: c_int, t: *const Termios) -> c_int;
        pub fn cfsetispeed(t: *mut Termios, speed: u32) -> c_int;
        pub fn cfsetospeed(t: *mut Termios, speed: u32) -> c_int;
        pub fn tcgetpgrp(fd: c_int) -> i32;
        pub fn fork() -> i32;
        pub fn setsid() -> i32;
        pub fn umask(mask: c_uint) -> c_uint;
        pub fn dup2(oldfd: c_int, newfd: c_int) -> c_int;
        pub fn chdir(path: *const c_char) -> c_int;
        pub fn execve(
            path: *const c_char,
            argv: *const *const c_char,
            envp: *const *const c_char,
        ) -> c_int;
        pub fn _exit(status: c_int) -> !;
        pub fn kill(pid: i32, sig: c_int) -> c_int;
        pub fn signal(sig: c_int, handler: usize) -> usize;
        pub fn waitpid(pid: i32, status: *mut c_int, options: c_int) -> i32;
        pub fn access(path: *const c_char, mode: c_int) -> c_int;
        pub fn eventfd(initval: c_uint, flags: c_int) -> c_int;
        pub fn sigfillset(set: *mut SigSet) -> c_int;
        pub fn sigprocmask(how: c_int, set: *const SigSet, oldset: *mut SigSet) -> c_int;
        pub fn setpriority(which: c_int, who: c_uint, prio: c_int) -> c_int;
        pub fn clock_gettime(clk_id: c_int, tp: *mut TimeSpec) -> c_int;
    }

    pub fn last_errno() -> c_int {
        std::io::Error::last_os_error().raw_os_error().unwrap_or(0)
    }

    pub fn monotonic_ms() -> i64 {
        let mut ts = TimeSpec { tv_sec: 0, tv_nsec: 0 };
        if unsafe { clock_gettime(CLOCK_MONOTONIC, &mut ts) } == 0 {
            ts.tv_sec.saturating_mul(1000).saturating_add(ts.tv_nsec / 1_000_000)
        } else {
            0
        }
    }
}

pub type SurfaceNotifyFn = extern "C" fn();

static SURFACE_NOTIFY_CB: AtomicUsize = AtomicUsize::new(0);

#[inline]
fn notify_surface() {
    let ptr = SURFACE_NOTIFY_CB.load(Ordering::Acquire);
    if ptr != 0 {
        let f: SurfaceNotifyFn = unsafe { std::mem::transmute(ptr) };
        f();
    }
}

const MAX_PTY_WRITE_QUEUE_BYTES: usize = 4 * 1024 * 1024;
const VT_LOCK_CHUNK_BYTES: usize = 4096;

fn path_accessible(path: &str, mode: c_int) -> bool {
    CString::new(path)
        .map(|c| unsafe { sys::access(c.as_ptr(), mode) == 0 })
        .unwrap_or(false)
}

fn resolve_executable<'a>(candidates: &'a [&'a str]) -> &'a str {
    for &c in candidates {
        if path_accessible(c, sys::X_OK) {
            return c;
        }
    }
    candidates.last().copied().unwrap_or("/system/bin/sh")
}

pub struct TerminalSession {
    pub vt: RwLock<VtEngine>,
    pty_fd: AtomicI32,
    wake_event_fd: AtomicI32,
    shell_pid: AtomicI32,
    is_root: bool,
    started: AtomicBool,
    running: AtomicBool,
    exit_code: AtomicI32,
    cell_w: AtomicI32,
    cell_h: AtomicI32,
    write_queue: Mutex<VecDeque<u8>>,
    has_pending_write: AtomicBool,
    reader_handle: Mutex<Option<JoinHandle<()>>>,
}

impl TerminalSession {
    pub fn new(rows: i32, cols: i32, max_scrollback: usize, cursor_shape: i32, is_root: bool) -> Self {
        Self {
            vt: RwLock::new(VtEngine::new(rows, cols, max_scrollback as i32, cursor_shape)),
            pty_fd: AtomicI32::new(-1),
            wake_event_fd: AtomicI32::new(-1),
            shell_pid: AtomicI32::new(-1),
            is_root,
            started: AtomicBool::new(false),
            running: AtomicBool::new(false),
            exit_code: AtomicI32::new(0),
            cell_w: AtomicI32::new(18),
            cell_h: AtomicI32::new(36),
            write_queue: Mutex::new(VecDeque::with_capacity(4096)),
            has_pending_write: AtomicBool::new(false),
            reader_handle: Mutex::new(None),
        }
    }

    pub fn mark_all_dirty(&self) {
        if let Ok(mut vt) = self.vt.write() {
            vt.mark_all_dirty();
        }
    }

    #[inline]
    fn wake_reader(&self) {
        let wake = self.wake_event_fd.load(Ordering::Acquire);
        if wake >= 0 {
            let one: u64 = 1;
            unsafe {
                let _ = sys::write(wake, &one as *const u64 as *const c_void, 8);
            }
        }
    }

    /// Non-blocking PTY write: attempts an immediate non-blocking write when the queue is
    /// empty, and buffers any remainder in `write_queue` for `reader_loop` `POLLOUT` draining
    /// so large pastes or stalled foreground processes never block the calling UI/JNI thread.
    pub fn write_to_pty(&self, data: &[u8]) {
        if !self.running.load(Ordering::Acquire) || data.is_empty() {
            return;
        }
        let fd = self.pty_fd.load(Ordering::Acquire);
        if fd < 0 {
            return;
        }
        let Ok(mut q) = self.write_queue.lock() else {
            return;
        };
        let mut written = 0usize;
        if q.is_empty() {
            while written < data.len() {
                let n = unsafe {
                    sys::write(
                        fd,
                        data[written..].as_ptr() as *const c_void,
                        data.len() - written,
                    )
                };
                if n > 0 {
                    written += n as usize;
                } else if n < 0 {
                    let e = sys::last_errno();
                    if e == sys::EINTR {
                        continue;
                    }
                    if e == sys::EAGAIN {
                        break;
                    }
                    return;
                } else {
                    return;
                }
            }
            if written >= data.len() {
                return;
            }
        }
        let rem = &data[written..];
        let avail = MAX_PTY_WRITE_QUEUE_BYTES.saturating_sub(q.len());
        if avail > 0 {
            let take = rem.len().min(avail);
            q.extend(&rem[..take]);
            self.has_pending_write.store(true, Ordering::Release);
            drop(q);
            self.wake_reader();
        }
    }

    /// Drains queued PTY writes on `POLLOUT` or wakeup without blocking.
    fn flush_write_queue(&self, fd: c_int) {
        if fd < 0 {
            return;
        }
        let Ok(mut q) = self.write_queue.lock() else {
            return;
        };
        while !q.is_empty() {
            let (s1, s2) = q.as_slices();
            let slice = if !s1.is_empty() { s1 } else { s2 };
            let n = unsafe { sys::write(fd, slice.as_ptr() as *const c_void, slice.len()) };
            if n > 0 {
                q.drain(..n as usize);
            } else if n < 0 {
                let e = sys::last_errno();
                if e == sys::EINTR {
                    continue;
                }
                if e == sys::EAGAIN {
                    break;
                }
                q.clear();
                break;
            } else {
                q.clear();
                break;
            }
        }
        self.has_pending_write.store(!q.is_empty(), Ordering::Release);
    }

    pub fn resize(&self, new_rows: i32, new_cols: i32, cell_w: i32, cell_h: i32) {
        let r = new_rows.max(2);
        let c = new_cols.max(4);
        let cw = cell_w.max(4);
        let ch = cell_h.max(8);
        self.cell_w.store(cw, Ordering::Relaxed);
        self.cell_h.store(ch, Ordering::Relaxed);
        if let Ok(mut vt) = self.vt.write() {
            vt.resize(r, c, cw, ch);
        }
        let fd = self.pty_fd.load(Ordering::Acquire);
        let pid = self.shell_pid.load(Ordering::Acquire);
        if fd >= 0 {
            let sz = sys::WinSize {
                ws_row: r as u16,
                ws_col: c as u16,
                ws_xpixel: (c * cw) as u16,
                ws_ypixel: (r * ch) as u16,
            };
            unsafe {
                sys::ioctl(fd, sys::TIOCSWINSZ, &sz);
                if pid > 0 {
                    sys::kill(-pid, sys::SIGWINCH);
                    sys::kill(pid, sys::SIGWINCH);
                }
            }
        }
    }

    pub fn is_currently_root_or_su(&self) -> bool {
        if self.is_root {
            return true;
        }
        let fd = self.pty_fd.load(Ordering::Acquire);
        let shell_pid = self.shell_pid.load(Ordering::Acquire);
        if fd >= 0 && shell_pid > 0 {
            let fg_pgrp = unsafe { sys::tcgetpgrp(fd) };
            if fg_pgrp > 0 && fg_pgrp != shell_pid {
                if unsafe { sys::kill(fg_pgrp, 0) } < 0 && sys::last_errno() == sys::EPERM {
                    return true;
                }
                if let Ok(meta) = std::fs::metadata(format!("/proc/{fg_pgrp}"))
                    && meta.uid() == 0 {
                        return true;
                    }
                if let Ok(comm) = std::fs::read_to_string(format!("/proc/{fg_pgrp}/comm")) {
                    let name = comm.trim();
                    if matches!(name, "su" | "sudo" | "tsu" | "ksud" | "magisk") {
                        return true;
                    }
                }
            }
        }
        self.vt.read().map(|vt| vt.has_root_prompt()).unwrap_or(false)
    }

    pub fn signal_stop_immediate(&self) {
        self.running.store(false, Ordering::Release);
        let wake = self.wake_event_fd.load(Ordering::Acquire);
        if wake >= 0 {
            let one: u64 = 1;
            unsafe {
                let _ = sys::write(wake, &one as *const u64 as *const c_void, 8);
            }
        }
        let fd = self.pty_fd.load(Ordering::Acquire);
        if fd >= 0 {
            let fg_pgrp = unsafe { sys::tcgetpgrp(fd) };
            if fg_pgrp > 0 {
                unsafe {
                    sys::kill(-fg_pgrp, sys::SIGHUP);
                    sys::kill(-fg_pgrp, sys::SIGTERM);
                    sys::kill(-fg_pgrp, sys::SIGKILL);
                }
            }
        }
        let pid = self.shell_pid.load(Ordering::Acquire);
        if pid > 0 {
            unsafe {
                sys::kill(-pid, sys::SIGHUP);
                sys::kill(-pid, sys::SIGTERM);
                sys::kill(-pid, sys::SIGKILL);
                sys::kill(pid, sys::SIGKILL);
            }
        }
    }

    pub fn stop_session(&self) {
        self.signal_stop_immediate();
        if let Ok(mut guard) = self.reader_handle.lock()
            && let Some(h) = guard.take() {
                let _ = h.join();
            }
        let fd = self.pty_fd.swap(-1, Ordering::AcqRel);
        if fd >= 0 {
            unsafe { sys::close(fd) };
        }
        let wake = self.wake_event_fd.swap(-1, Ordering::AcqRel);
        if wake >= 0 {
            unsafe { sys::close(wake) };
        }
        self.has_pending_write.store(false, Ordering::Release);
        if let Ok(mut q) = self.write_queue.lock() {
            q.clear();
        }
        let pid = self.shell_pid.swap(-1, Ordering::AcqRel);
        if pid > 0 {
            let mut st: c_int = 0;
            while unsafe { sys::waitpid(pid, &mut st, 0) } < 0 && sys::last_errno() == sys::EINTR {}
        }
    }

    fn reader_loop(self: Arc<Self>) {
        let mut buf = vec![0u8; 65536];
        let mut reply = Vec::with_capacity(64);

        while self.running.load(Ordering::Acquire) {
            let fd = self.pty_fd.load(Ordering::Acquire);
            let wake_fd = self.wake_event_fd.load(Ordering::Acquire);
            if fd < 0 {
                break;
            }
            let mut pty_events = sys::POLLIN | sys::POLLERR | sys::POLLHUP;
            if self.has_pending_write.load(Ordering::Acquire) {
                pty_events |= sys::POLLOUT;
            }
            let mut pfds = [
                sys::PollFd { fd, events: pty_events, revents: 0 },
                sys::PollFd { fd: wake_fd, events: sys::POLLIN, revents: 0 },
            ];
            let nfds = if wake_fd >= 0 { 2 } else { 1 };
            let sync_out = self.vt.read().map(|vt| (vt.modes & MODE_SYNC_OUTPUT) != 0).unwrap_or(false);
            let in_bg = power::is_background_mode();
            let idle_dec = power::decide_power_policy(in_bg, sync_out, false);
            let prc = unsafe { sys::poll(pfds.as_mut_ptr(), nfds, idle_dec.poll_timeout_ms) };
            if !self.running.load(Ordering::Acquire) {
                break;
            }
            if prc < 0 {
                if sys::last_errno() == sys::EINTR {
                    continue;
                }
                break;
            }
            if nfds == 2 && (pfds[1].revents & sys::POLLIN) != 0 {
                let mut counter: u64 = 0;
                unsafe {
                    let _ = sys::read(wake_fd, &mut counter as *mut u64 as *mut c_void, 8);
                }
                if !self.running.load(Ordering::Acquire) {
                    break;
                }
                if self.has_pending_write.load(Ordering::Acquire) {
                    self.flush_write_queue(fd);
                }
            }
            if (pfds[0].revents & sys::POLLOUT) != 0 {
                self.flush_write_queue(fd);
            }
            if prc == 0 {
                let need_notify = if let Ok(mut vt) = self.vt.write() {
                    let s = (vt.modes & MODE_SYNC_OUTPUT) != 0;
                    if s {
                        vt.mark_all_dirty();
                    }
                    s
                } else {
                    false
                };
                if need_notify {
                    notify_surface();
                }
                continue;
            }
            if (pfds[0].revents & (sys::POLLIN | sys::POLLERR | sys::POLLHUP)) != 0 {
                let n = unsafe { sys::read(fd, buf.as_mut_ptr() as *mut c_void, buf.len()) };
                if n <= 0 {
                    if n < 0 {
                        let e = sys::last_errno();
                        if e == sys::EINTR || e == sys::EAGAIN {
                            continue;
                        }
                    }
                    break;
                }
                power::record_pty_activity_ms(sys::monotonic_ms());
                let is_burst = n >= 8192;
                let in_bg_now = power::is_background_mode();
                let sync_now = self.vt.read().map(|vt| (vt.modes & MODE_SYNC_OUTPUT) != 0).unwrap_or(false);
                let dec = power::decide_power_policy(in_bg_now, sync_now, is_burst);
                if in_bg_now {
                    unsafe {
                        sys::setpriority(sys::PRIO_PROCESS, 0, dec.nice_level);
                    }
                }
                reply.clear();
                let mut sync_active = false;
                for chunk in buf[..n as usize].chunks(VT_LOCK_CHUNK_BYTES) {
                    if let Ok(mut vt) = self.vt.write() {
                        reply.extend_from_slice(&vt.process_stream(chunk));
                        sync_active = (vt.modes & MODE_SYNC_OUTPUT) != 0;
                    }
                }
                for _ in 0..dec.max_drain_batches {
                    let mut bpfd = sys::PollFd { fd, events: sys::POLLIN, revents: 0 };
                    if unsafe { sys::poll(&mut bpfd, 1, 0) } <= 0 || (bpfd.revents & sys::POLLIN) == 0 {
                        break;
                    }
                    let bn = unsafe { sys::read(fd, buf.as_mut_ptr() as *mut c_void, buf.len()) };
                    if bn <= 0 {
                        break;
                    }
                    for chunk in buf[..bn as usize].chunks(VT_LOCK_CHUNK_BYTES) {
                        if let Ok(mut vt) = self.vt.write() {
                            reply.extend_from_slice(&vt.process_stream(chunk));
                            sync_active = (vt.modes & MODE_SYNC_OUTPUT) != 0;
                        }
                    }
                }
                let should_wake = dec.notify_ui != 0 && !sync_active;
                if !reply.is_empty() {
                    self.write_to_pty(&reply);
                }
                if should_wake {
                    notify_surface();
                }
            }
        }

        let pid = self.shell_pid.load(Ordering::Acquire);
        if pid > 0 {
            let mut st: c_int = 0;
            while unsafe { sys::waitpid(pid, &mut st, 0) } < 0 {
                if sys::last_errno() != sys::EINTR {
                    break;
                }
            }
            if (st & 0x7f) == 0 {
                self.exit_code.store((st >> 8) & 0xff, Ordering::Release);
            } else {
                self.exit_code.store(-(st & 0x7f), Ordering::Release);
            }
        }

        self.running.store(false, Ordering::Release);
        let fd = self.pty_fd.swap(-1, Ordering::AcqRel);
        if fd >= 0 {
            unsafe { sys::close(fd) };
        }

        let code = self.exit_code.load(Ordering::Relaxed);
        let exit_msg = format!("\r\n\x1b[1;90m[Process exited ({code}) — press Enter]\x1b[0m\r\n");
        if let Ok(mut vt) = self.vt.write() {
            vt.clear_sync_output();
            let _ = vt.process_stream(exit_msg.as_bytes());
        }
        notify_surface();
    }

    pub fn start_process(
        self: &Arc<Self>,
        native_lib_dir: &str,
        rows: i32,
        cols: i32,
        cell_w: i32,
        cell_h: i32,
    ) -> bool {
        if self.started.swap(true, Ordering::AcqRel) {
            self.resize(rows, cols, cell_w, cell_h);
            return true;
        }
        self.resize(rows, cols, cell_w, cell_h);
        bootstrap_installer::initialize_environment(native_lib_dir, false);

        let preload_path = crate::paths::get().redirect_so.clone();
        let user_shells = [
            &crate::paths::get().zsh_bin,
            &crate::paths::get().bash_bin,
            &crate::paths::get().sh_bin,
            "/system/bin/sh",
        ];
        let su_bins = [
            "/debug_ramdisk/su",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su",
            &crate::paths::get().su_bin,
        ];

        let custom_shell_path = format!("{}/.termux/shell", crate::paths::home_str());
        let custom_shell_resolved = std::fs::canonicalize(&custom_shell_path)
            .ok()
            .and_then(|p| p.to_str().map(|s| s.to_string()))
            .filter(|s| path_accessible(s, sys::X_OK));
        let user_shell_owned = custom_shell_resolved
            .unwrap_or_else(|| resolve_executable(&user_shells).to_string());
        let user_shell = user_shell_owned.as_str();
        let login_bin = crate::paths::get().login_bin.as_str();
        let has_login = path_accessible(login_bin, sys::X_OK);

        let mut env_vec: Vec<String> = vec![
            "TERM=xterm-256color".into(),
            "COLORTERM=truecolor".into(),
            "TERM_PROGRAM=MTermux".into(),
            format!("HOME={}", crate::paths::home_str()),
            format!("PWD={}", crate::paths::home_str()),
            format!("PREFIX={}", crate::paths::prefix_str()),
            format!("TERMUX_PREFIX={}", crate::paths::prefix_str()),
            "TERMUX_APP__PACKAGE_NAME=com.mtermux".into(),
            "TERMUX_MAIN_PACKAGE_FORMAT=debian".into(),
            format!("TMPDIR={}", crate::paths::tmp_str()),
            format!("TMP={}", crate::paths::tmp_str()),
            format!("PROOT_TMP_DIR={}", crate::paths::tmp_str()),
            "LANG=en_US.UTF-8".into(),
            format!("PATH={0}:{0}/applets:/system/bin:/system/xbin:/sbin", crate::paths::bin_str()),
            format!("LD_LIBRARY_PATH={}", crate::paths::lib_str()),
            "ANDROID_DATA=/data".into(),
            "ANDROID_ROOT=/system".into(),
            "ANDROID__BUILD_VERSION_SDK=37".into(),
            "TERMUX_VERSION=0.119.0".into(),
            format!("BROWSER={}", crate::paths::get().browser_bin),
            format!("MTERMUX_APP_ROOT={}", crate::paths::root_str()),
            format!("SHELL={user_shell}"),
        ];
        if path_accessible(&preload_path, sys::R_OK) {
            env_vec.push(format!("LD_PRELOAD={preload_path}"));
        }
        if !native_lib_dir.is_empty() {
            env_vec.push(format!("MTERMUX_NATIVE_LIB_DIR={native_lib_dir}"));
        }
        // Forward Android platform env vars required by /system/bin/{am,pm,cmd,app_process}
        for key in [
            "EXTERNAL_STORAGE",
            "ANDROID_ASSETS",
            "ANDROID_STORAGE",
            "ANDROID_RUNTIME_ROOT",
            "ANDROID_ART_ROOT",
            "ANDROID_I18N_ROOT",
            "ANDROID_TZDATA_ROOT",
            "BOOTCLASSPATH",
            "DEX2OATBOOTCLASSPATH",
            "SYSTEMSERVERCLASSPATH",
            "ASEC_MOUNTPOINT",
            "LOOP_MOUNTPOINT",
        ] {
            if let Ok(val) = std::env::var(key)
                && !val.is_empty()
            {
                env_vec.push(format!("{key}={val}"));
            }
        }

        let (exec_path, arg_vec): (String, Vec<String>) = if self.is_root {
            let su = resolve_executable(&su_bins).to_string();
            let ap = crate::paths::get();
            let root_cmd = format!(
                "export PATH=\"{0}:{0}/applets:/sbin:/system/bin:/system/xbin:$PATH\"; \
                 export LD_LIBRARY_PATH=\"{1}\"; export PREFIX=\"{2}\"; \
                 export HOME=\"{3}\"; export TMPDIR=\"{4}\"; \
                 export TERM=xterm-256color; export COLORTERM=truecolor; unset LD_PRELOAD; \
                 cd \"{3}\" 2>/dev/null || true; \
                 if [ \"$(readlink /proc/1/ns/mnt 2>/dev/null)\" != \"$(readlink /proc/self/ns/mnt 2>/dev/null)\" ]; then \
                 if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- \"{5}\" -l; \
                 elif [ -x /system/bin/toybox ]; then exec /system/bin/toybox nsenter -t 1 -m -- \"{5}\" -l; fi; fi; \
                 exec \"{5}\" -l",
                ap.bin, ap.lib, ap.prefix, ap.home, ap.tmp, user_shell
            );
            let mut args = vec![su.clone()];
            if su.contains("/ksu/") || su.contains("/ap/") || su.contains("/debug_ramdisk/") || su.contains("/sbin/") {
                args.push("--mount-master".into());
            }
            args.push("-c".into());
            args.push(root_cmd);
            (su, args)
        } else if has_login {
            (login_bin.into(), vec!["-login".into()])
        } else {
            let base = user_shell.rsplit('/').next().unwrap_or("sh");
            (user_shell.into(), vec![format!("-{base}")])
        };

        let ptm = unsafe { sys::open(c"/dev/ptmx".as_ptr(), sys::O_RDWR | sys::O_NOCTTY | sys::O_NONBLOCK | sys::O_CLOEXEC) };
        if ptm < 0 {
            return false;
        }
        if unsafe { sys::grantpt(ptm) != 0 || sys::unlockpt(ptm) != 0 } {
            unsafe { sys::close(ptm) };
            return false;
        }
        let mut devname_buf = [0 as c_char; 64];
        if unsafe { sys::ptsname_r(ptm, devname_buf.as_mut_ptr(), devname_buf.len()) != 0 } {
            unsafe { sys::close(ptm) };
            return false;
        }

        unsafe {
            let mut tios: sys::Termios = std::mem::zeroed();
            sys::tcgetattr(ptm, &mut tios);
            tios.c_iflag |= sys::ICRNL | sys::IMAXBEL | sys::IUTF8;
            tios.c_iflag &= !(sys::IXON | sys::IXOFF | sys::IXANY);
            tios.c_oflag |= sys::OPOST | sys::ONLCR;
            tios.c_cflag |= sys::CS8 | sys::CREAD | sys::HUPCL;
            tios.c_lflag |= sys::ISIG | sys::ICANON | sys::ECHO | sys::ECHOE | sys::ECHOK
                | sys::ECHOCTL | sys::ECHOKE | sys::IEXTEN;
            tios.c_cc[sys::VMIN] = 1;
            tios.c_cc[sys::VTIME] = 0;
            sys::cfsetispeed(&mut tios, sys::B38400);
            sys::cfsetospeed(&mut tios, sys::B38400);
            sys::tcsetattr(ptm, sys::TCSANOW, &tios);

            let sz = sys::WinSize {
                ws_row: rows.max(2) as u16,
                ws_col: cols.max(4) as u16,
                ws_xpixel: (cols.max(4) * cell_w.max(4)) as u16,
                ws_ypixel: (rows.max(2) * cell_h.max(8)) as u16,
            };
            sys::ioctl(ptm, sys::TIOCSWINSZ, &sz);
        }

        // Pre-allocate all CStrings & pointer arrays BEFORE fork() so child is 100% async-signal-safe
        let c_exec = CString::new(exec_path).unwrap_or_else(|_| c"/system/bin/sh".to_owned());
        let c_args: Vec<CString> = arg_vec
            .into_iter()
            .filter_map(|s| CString::new(s).ok())
            .collect();
        let mut argv_ptrs: Vec<*const c_char> = c_args.iter().map(|s| s.as_ptr()).collect();
        argv_ptrs.push(std::ptr::null());

        let c_envs: Vec<CString> = env_vec
            .into_iter()
            .filter_map(|s| CString::new(s).ok())
            .collect();
        let mut envp_ptrs: Vec<*const c_char> = c_envs.iter().map(|s| s.as_ptr()).collect();
        envp_ptrs.push(std::ptr::null());

        let c_home = crate::paths::get().home_cstr.as_c_str();
        let c_root = c"/";
        let c_linker = c"/system/bin/linker64";
        let c_user_shell = CString::new(user_shell).unwrap_or_else(|_| c"/system/bin/sh".to_owned());
        let c_dash_l = c"-l";
        let linker_argv: [*const c_char; 4] = [
            c_linker.as_ptr(),
            c_user_shell.as_ptr(),
            c_dash_l.as_ptr(),
            std::ptr::null(),
        ];

        let pid = unsafe { sys::fork() };
        if pid < 0 {
            unsafe { sys::close(ptm) };
            return false;
        }
        if pid == 0 {
            unsafe {
                let mut mask = sys::SigSet { bits: [0u64; 16] };
                sys::sigfillset(&mut mask);
                sys::sigprocmask(sys::SIG_UNBLOCK, &mask, std::ptr::null_mut());
                for sig in [
                    sys::SIGHUP,
                    sys::SIGINT,
                    sys::SIGQUIT,
                    sys::SIGPIPE,
                    sys::SIGTERM,
                    sys::SIGCHLD,
                    sys::SIGTSTP,
                    sys::SIGTTIN,
                    sys::SIGTTOU,
                ] {
                    sys::signal(sig, 0);
                }
                sys::close(ptm);
                sys::setsid();
                sys::umask(0o022);
                let pts = sys::open(devname_buf.as_ptr(), sys::O_RDWR | sys::O_CLOEXEC);
                if pts < 0 {
                    sys::_exit(127);
                }
                sys::ioctl(pts, sys::TIOCSCTTY, 0 as c_int);
                sys::dup2(pts, 0);
                sys::dup2(pts, 1);
                sys::dup2(pts, 2);
                for fd in 3..1024 {
                    sys::close(fd);
                }
                if sys::chdir(c_home.as_ptr()) != 0 {
                    let _ = sys::chdir(c_root.as_ptr());
                }
                sys::execve(c_exec.as_ptr(), argv_ptrs.as_ptr(), envp_ptrs.as_ptr());
                if !self.is_root {
                    sys::execve(c_linker.as_ptr(), linker_argv.as_ptr(), envp_ptrs.as_ptr());
                }
                sys::_exit(127);
            }
        }

        self.pty_fd.store(ptm, Ordering::Release);
        let wake = unsafe { sys::eventfd(0, sys::EFD_NONBLOCK | sys::EFD_CLOEXEC) };
        self.wake_event_fd.store(wake, Ordering::Release);
        self.shell_pid.store(pid, Ordering::Release);
        self.running.store(true, Ordering::Release);

        let cloned = Arc::clone(self);
        if let Ok(handle) = thread::Builder::new().name("mtermux-pty".into()).spawn(move || {
            cloned.reader_loop();
        })
            && let Ok(mut guard) = self.reader_handle.lock() {
                *guard = Some(handle);
            }
        true
    }

    pub fn restart_if_exited(self: &Arc<Self>, native_lib_dir: &str) {
        if self.running.load(Ordering::Acquire) {
            return;
        }
        self.stop_session();
        let (r, c) = self.vt.read().map(|vt| (vt.rows, vt.cols)).unwrap_or((24, 80));
        let cw = self.cell_w.load(Ordering::Relaxed);
        let ch = self.cell_h.load(Ordering::Relaxed);
        self.started.store(false, Ordering::Release);
        let _ = self.start_process(native_lib_dir, r, c, cw, ch);
    }
}

struct MgrState {
    sessions: Vec<Arc<TerminalSession>>,
    active_idx: i32,
    native_lib_dir: String,
    ctrl_armed: bool,
    alt_armed: bool,
    default_cursor_shape: i32,
    default_max_scrollback: usize,
}

impl MgrState {
    fn new() -> Self {
        Self {
            sessions: Vec::new(),
            active_idx: -1,
            native_lib_dir: String::new(),
            ctrl_armed: false,
            alt_armed: false,
            default_cursor_shape: 0,
            default_max_scrollback: 4000,
        }
    }

    fn active(&self) -> Option<Arc<TerminalSession>> {
        if self.active_idx >= 0 && (self.active_idx as usize) < self.sessions.len() {
            Some(Arc::clone(&self.sessions[self.active_idx as usize]))
        } else {
            None
        }
    }

    fn at(&self, idx: i32) -> Option<Arc<TerminalSession>> {
        if idx >= 0 && (idx as usize) < self.sessions.len() {
            Some(Arc::clone(&self.sessions[idx as usize]))
        } else {
            None
        }
    }
}

static MGR: LazyLock<Mutex<MgrState>> = LazyLock::new(|| Mutex::new(MgrState::new()));
static BOOTSTRAP_STATE: AtomicI32 = AtomicI32::new(0);

fn mgr() -> &'static Mutex<MgrState> {
    &MGR
}

fn active_session() -> Option<Arc<TerminalSession>> {
    mgr().lock().ok().and_then(|s| s.active())
}

fn session_at(idx: i32) -> Option<Arc<TerminalSession>> {
    mgr().lock().ok().and_then(|s| s.at(idx))
}

// ============================================================================
// Public Rust & C-ABI Entry Points for the Thin JNI Shim
// ============================================================================

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_set_callbacks(notify_cb: Option<SurfaceNotifyFn>) {
    SURFACE_NOTIFY_CB.store(notify_cb.map(|f| f as usize).unwrap_or(0), Ordering::Release);
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_init_and_poll_bootstrap(
    native_lib_dir: *const c_char,
    blob_ptr: *const u8,
    blob_len: usize,
) -> i32 {
    let st = BOOTSTRAP_STATE.load(Ordering::Acquire);
    if st == 2 {
        return 2;
    }
    if st == 0
        && let Ok(mut g) = mgr().lock()
            && BOOTSTRAP_STATE.load(Ordering::Relaxed) == 0 {
                if !native_lib_dir.is_null()
                    && let Ok(s) = unsafe { CStr::from_ptr(native_lib_dir) }.to_str() {
                        g.native_lib_dir = s.to_string();
                    }
                let lib_dir = g.native_lib_dir.clone();
                let b_addr = blob_ptr as usize;
                BOOTSTRAP_STATE.store(1, Ordering::Release);
                let _ = thread::Builder::new().name("mtermux-boot".into()).spawn(move || {
                    let ap = crate::paths::get();
                    let has_bash = Path::new(&ap.bash_bin).symlink_metadata().is_ok()
                        || Path::new(&format!("{}/.mtermux-real/bash", ap.bin)).symlink_metadata().is_ok();
                    let has_dpkg = path_accessible(&ap.dpkg_status, sys::R_OK);
                    let mut extracted = false;
                    if (!has_bash || !has_dpkg) && b_addr != 0 && blob_len > 0 {
                        let slice = unsafe { std::slice::from_raw_parts(b_addr as *const u8, blob_len) };
                        extracted = bootstrap_installer::extract_bootstrap_zip(slice);
                    }
                    bootstrap_installer::initialize_environment(&lib_dir, extracted);
                    BOOTSTRAP_STATE.store(2, Ordering::Release);
                    notify_surface();
                });
            }
    BOOTSTRAP_STATE.load(Ordering::Acquire)
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_new_session(
    as_root: bool,
    rows: i32,
    cols: i32,
    cell_w: i32,
    cell_h: i32,
) -> i32 {
    let (sess, lib_dir, idx) = {
        let Ok(mut g) = mgr().lock() else { return -1 };
        let sess = Arc::new(TerminalSession::new(
            rows,
            cols,
            g.default_max_scrollback,
            g.default_cursor_shape,
            as_root,
        ));
        let lib_dir = g.native_lib_dir.clone();
        g.sessions.push(Arc::clone(&sess));
        g.active_idx = (g.sessions.len() as i32) - 1;
        (sess, lib_dir, g.active_idx)
    };
    if rows > 0 && cols > 0 {
        let _ = sess.start_process(&lib_dir, rows, cols, cell_w, cell_h);
    }
    idx
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_switch_session(index: i32) {
    if let Ok(mut g) = mgr().lock()
        && index >= 0 && (index as usize) < g.sessions.len() {
            g.active_idx = index;
            g.sessions[index as usize].mark_all_dirty();
        }
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_close_session(index: i32) -> i32 {
    let (to_close, rem) = {
        let Ok(mut g) = mgr().lock() else { return 0 };
        let removed = if index >= 0 && (index as usize) < g.sessions.len() {
            let s = g.sessions.remove(index as usize);
            if g.sessions.is_empty() {
                g.active_idx = -1;
            } else if g.active_idx >= g.sessions.len() as i32 {
                g.active_idx = (g.sessions.len() as i32) - 1;
            }
            if g.active_idx >= 0 {
                g.sessions[g.active_idx as usize].mark_all_dirty();
            }
            Some(s)
        } else {
            None
        };
        (removed, g.sessions.len() as i32)
    };
    if let Some(s) = to_close {
        s.signal_stop_immediate();
        let _ = thread::spawn(move || s.stop_session());
    }
    rem
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_destroy_all() {
    let old = {
        let Ok(mut g) = mgr().lock() else { return };
        g.active_idx = -1;
        std::mem::take(&mut g.sessions)
    };
    for s in old {
        s.stop_session();
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_session_count() -> i32 {
    mgr().lock().map(|g| g.sessions.len() as i32).unwrap_or(0)
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_active_index() -> i32 {
    mgr().lock().map(|g| g.active_idx).unwrap_or(-1)
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_is_session_root(index: i32) -> bool {
    session_at(index).map(|s| s.is_currently_root_or_su()).unwrap_or(false)
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_resize_active(rows: i32, cols: i32, cell_w: i32, cell_h: i32) {
    let (sess, lib_dir) = {
        let Ok(g) = mgr().lock() else { return };
        (g.active(), g.native_lib_dir.clone())
    };
    if let Some(s) = sess {
        let _ = s.start_process(&lib_dir, rows, cols, cell_w, cell_h);
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_resize_session_at(
    index: i32,
    rows: i32,
    cols: i32,
    cell_w: i32,
    cell_h: i32,
) {
    let (sess, lib_dir) = {
        let Ok(g) = mgr().lock() else { return };
        (g.at(index), g.native_lib_dir.clone())
    };
    if let Some(s) = sess
        && rows > 0 && cols > 0 {
            let _ = s.start_process(&lib_dir, rows, cols, cell_w, cell_h);
        }
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_consume_frame_dirty(index: i32) -> bool {
    let s = if index < 0 { active_session() } else { session_at(index) };
    s.and_then(|x| x.vt.write().ok().map(|mut vt| vt.consume_frame_dirty()))
        .unwrap_or(false)
}

pub fn consume_osc52_string() -> Option<String> {
    active_session().and_then(|s| s.vt.write().ok().and_then(|mut vt| vt.consume_osc52_clipboard()))
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_consume_osc52() -> *mut c_char {
    match consume_osc52_string() {
        Some(text) => CString::new(text).map(|c| c.into_raw()).unwrap_or(std::ptr::null_mut()),
        None => std::ptr::null_mut(),
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_start_selection(scroll_offset: i32, screen_col: i32, screen_row: i32) {
    if let Some(s) = active_session()
        && let Ok(mut vt) = s.vt.write() {
            vt.start_selection_at(scroll_offset, screen_col, screen_row);
        }
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_on_selection_touch(
    action: i32,
    scroll_offset: i32,
    touch_x: f32,
    touch_y: f32,
    cell_w: f32,
    cell_h: f32,
    view_w: f32,
    view_h: f32,
    radius_px: f32,
) -> i32 {
    active_session()
        .and_then(|s| {
            s.vt.write().ok().map(|mut vt| {
                vt.on_selection_touch(action, scroll_offset, touch_x, touch_y, cell_w, cell_h, view_w, view_h, radius_px)
            })
        })
        .unwrap_or(0)
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_get_selection_geom(
    scroll_offset: i32,
    cell_w: f32,
    cell_h: f32,
    view_w: f32,
    view_h: f32,
    radius_px: f32,
    out_geom: *mut f32,
) -> bool {
    if out_geom.is_null() {
        return false;
    }
    let Some(s) = active_session() else { return false };
    let Ok(vt) = s.vt.read() else { return false };
    if let Some(arr) = vt.compute_selection_geometry(scroll_offset, cell_w, cell_h, view_w, view_h, radius_px) {
        let slice = unsafe { std::slice::from_raw_parts_mut(out_geom, 14) };
        slice.copy_from_slice(&arr);
        true
    } else {
        false
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_stop_selection() -> bool {
    active_session()
        .and_then(|s| s.vt.write().ok().map(|mut vt| vt.stop_selection()))
        .unwrap_or(false)
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_is_selecting() -> bool {
    active_session()
        .and_then(|s| s.vt.read().ok().map(|vt| vt.sel_active))
        .unwrap_or(false)
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_select_all(scroll_offset: i32) {
    if let Some(s) = active_session()
        && let Ok(mut vt) = s.vt.write() {
            vt.select_visible_page(scroll_offset);
        }
}

pub fn get_selected_text_string() -> String {
    active_session()
        .and_then(|s| s.vt.read().ok().map(|vt| vt.extract_selected_text()))
        .unwrap_or_default()
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_get_selected_text() -> *mut c_char {
    CString::new(get_selected_text_string())
        .map(|c| c.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_dispatch_custom_key(label_ptr: *const c_char) -> i32 {
    if label_ptr.is_null() {
        return 0;
    }
    let label = unsafe { CStr::from_ptr(label_ptr) }.to_string_lossy().into_owned();
    let (sess, lib_dir, ctrl, alt, mask) = {
        let Ok(mut g) = mgr().lock() else { return 0 };
        if label == "CTRL" {
            g.ctrl_armed = !g.ctrl_armed;
            return (if g.ctrl_armed { 1 } else { 0 }) | (if g.alt_armed { 2 } else { 0 });
        } else if label == "ALT" {
            g.alt_armed = !g.alt_armed;
            return (if g.ctrl_armed { 1 } else { 0 }) | (if g.alt_armed { 2 } else { 0 });
        }
        let s = g.active();
        let ld = g.native_lib_dir.clone();
        let c = g.ctrl_armed;
        let a = g.alt_armed;
        g.ctrl_armed = false;
        g.alt_armed = false;
        (s, ld, c, a, 0)
    };
    if let Some(s) = sess
        && !label.is_empty() {
            if !s.running.load(Ordering::Acquire) && (label == "ENTER" || label == "RET") {
                s.restart_if_exited(&lib_dir);
                return mask;
            }
            let app_cursor = s.vt.read().map(|vt| (vt.modes & MODE_APP_CURSOR_KEYS) != 0).unwrap_or(false);
            let encoded = vt_keys::encode_custom_key(&label, ctrl, alt, app_cursor);
            if !encoded.is_empty() {
                s.write_to_pty(&encoded);
            }
        }
    mask
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_modifier_mask() -> i32 {
    mgr()
        .lock()
        .map(|g| (if g.ctrl_armed { 1 } else { 0 }) | (if g.alt_armed { 2 } else { 0 }))
        .unwrap_or(0)
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_send_text(text_ptr: *const c_char, is_paste: bool) {
    if text_ptr.is_null() {
        return;
    }
    let (sess, lib_dir, ctrl, alt) = {
        let Ok(mut g) = mgr().lock() else { return };
        let s = g.active();
        let ld = g.native_lib_dir.clone();
        let c = g.ctrl_armed;
        let a = g.alt_armed;
        g.ctrl_armed = false;
        g.alt_armed = false;
        (s, ld, c, a)
    };
    let Some(s) = sess else { return };
    let payload = unsafe { CStr::from_ptr(text_ptr) }.to_bytes();
    if !s.running.load(Ordering::Acquire) && (payload == b"\n" || payload == b"\r" || payload == b"\r\n") {
        s.restart_if_exited(&lib_dir);
        return;
    }

    let mut sanitized = Vec::with_capacity(payload.len());
    let mut i = 0usize;
    while i < payload.len() {
        let c = payload[i];
        if c == 0xC2 && i + 1 < payload.len() && payload[i + 1] == 0xA0 {
            sanitized.push(b' ');
            i += 2;
        } else if c == b'\r' && i + 1 < payload.len() && payload[i + 1] == b'\n' {
            sanitized.push(b'\r');
            i += 2;
        } else if c == b'\n' {
            sanitized.push(b'\r');
            i += 1;
        } else if is_paste && c == 0x1B {
            i += 1;
        } else {
            sanitized.push(c);
            i += 1;
        }
    }

    if is_paste {
        let bp = s.vt.read().map(|vt| (vt.modes & MODE_BRACKETED_PASTE) != 0).unwrap_or(false);
        if bp {
            let mut wrapped = Vec::with_capacity(sanitized.len() + 12);
            wrapped.extend_from_slice(b"\x1b[200~");
            wrapped.extend_from_slice(&sanitized);
            wrapped.extend_from_slice(b"\x1b[201~");
            s.write_to_pty(&wrapped);
        } else {
            s.write_to_pty(&sanitized);
        }
    } else if (ctrl || alt) && !sanitized.is_empty() {
        let text_str = String::from_utf8_lossy(&sanitized);
        if let Some(first_ch) = text_str.chars().next() {
            let kitty_flags = s.vt.read().map(|vt| vt.kitty_keyboard_flags()).unwrap_or(0);
            let mut kbuf = [0u8; 32];
            let kn = vt_keys::encode_codepoint_kitty(first_ch as u32, ctrl, alt, kitty_flags, &mut kbuf);
            if kn > 0 {
                s.write_to_pty(&kbuf[..kn]);
            }
            let consumed = first_ch.len_utf8();
            if consumed < text_str.len() {
                s.write_to_pty(text_str[consumed..].as_bytes());
            }
        }
    } else if !sanitized.is_empty() {
        s.write_to_pty(&sanitized);
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_send_key_event(key_code: i32, unicode_char: i32, meta_state: i32) -> i32 {
    let (sess, meta) = {
        let Ok(mut g) = mgr().lock() else { return 0 };
        let Some(s) = g.active() else { return 0 };
        if !s.running.load(Ordering::Acquire)
            && (key_code == AKEYCODE_ENTER || key_code == AKEYCODE_NUMPAD_ENTER)
        {
            return 2;
        }
        let m = meta_state
            | (if g.ctrl_armed { AMETA_CTRL_ON } else { 0 })
            | (if g.alt_armed { AMETA_ALT_ON } else { 0 });
        g.ctrl_armed = false;
        g.alt_armed = false;
        (s, m)
    };
    let (app_cursor, kitty_flags) = sess
        .vt
        .read()
        .map(|vt| ((vt.modes & MODE_APP_CURSOR_KEYS) != 0, vt.kitty_keyboard_flags()))
        .unwrap_or((false, 0));
    let mut kbuf = [0u8; 32];
    let kn = vt_keys::encode_key_event_kitty(key_code, meta, app_cursor, kitty_flags, &mut kbuf);
    if kn > 0 {
        sess.write_to_pty(&kbuf[..kn]);
        return 1;
    }
    if unicode_char > 0 {
        let mut cbuf = [0u8; 32];
        let cn = vt_keys::encode_codepoint_kitty(
            unicode_char as u32,
            (meta & AMETA_CTRL_ON) != 0,
            (meta & AMETA_ALT_ON) != 0,
            kitty_flags,
            &mut cbuf,
        );
        if cn > 0 {
            sess.write_to_pty(&cbuf[..cn]);
        }
        return 1;
    }
    0
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_send_mouse(button: i32, col: i32, row: i32, pressed: bool) {
    let Some(s) = active_session() else { return };
    let (modes, max_c, max_r) = match s.vt.read() {
        Ok(vt) => (vt.modes, vt.cols, vt.rows),
        Err(_) => return,
    };
    if (modes & MODE_MOUSE_TRACKING) == 0 {
        return;
    }
    if (modes & MODE_MOUSE_SGR) != 0 {
        let mut mbuf = [0u8; 48];
        let mn = vt_keys::encode_sgr_mouse(button, col, row, max_c, max_r, pressed, &mut mbuf);
        if mn > 0 {
            s.write_to_pty(&mbuf[..mn]);
        }
    } else {
        // Legacy X10/VT200 mouse reporting (\x1b[M<cb><cx><cy>)
        let c = col.clamp(1, max_c.min(223));
        let r = row.clamp(1, max_r.min(223));
        let cb = if !pressed && button < 64 { 3 } else { button };
        let seq = [
            0x1Bu8,
            b'[',
            b'M',
            (32 + cb).clamp(32, 255) as u8,
            (32 + c).clamp(33, 255) as u8,
            (32 + r).clamp(33, 255) as u8,
        ];
        s.write_to_pty(&seq);
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_get_scrollback() -> i32 {
    active_session()
        .and_then(|s| s.vt.read().ok().map(|vt| vt.get_scrollback_count()))
        .unwrap_or(0)
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_consume_dirty_rows_mask(
    rows: i32,
    out_words: *mut i64,
    max_words: usize,
) -> i32 {
    if rows <= 0 || out_words.is_null() || max_words == 0 {
        return 0;
    }
    let Some(s) = active_session() else {
        return 0;
    };
    let Ok(mut vt) = s.vt.write() else {
        return 0;
    };
    let words = unsafe { std::slice::from_raw_parts_mut(out_words, max_words) };
    words.fill(0);
    let limit = (rows as usize).min(max_words * 64);
    let mut dirty_count = 0i32;
    for r in 0..limit {
        if vt.is_row_dirty(r as i32) {
            words[r >> 6] |= 1i64 << (r & 63);
            dirty_count += 1;
        }
    }
    vt.clear_dirty_flags();
    dirty_count
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_pack_row_render(
    index: i32,
    scroll_offset: i32,
    screen_row: i32,
    out_bg: *mut i32,
    bg_cap: usize,
    out_gl: *mut i32,
    gl_cap: usize,
) -> i32 {
    if out_bg.is_null() || out_gl.is_null() || bg_cap < 3 || gl_cap < 4 {
        return 0;
    }
    let s = if index < 0 { active_session() } else { session_at(index) };
    let Some(s) = s else { return 0 };
    let Ok(vt) = s.vt.read() else { return 0 };
    let bg_slice = unsafe { std::slice::from_raw_parts_mut(out_bg, bg_cap) };
    let gl_slice = unsafe { std::slice::from_raw_parts_mut(out_gl, gl_cap) };
    vt.pack_row_render(screen_row, scroll_offset, bg_slice, gl_slice)
}


/// Packs multiple dirty rows into a single contiguous `DirectByteBuffer` int stream using
/// **1 `RwLock::read()`** acquisition and **1 JNI crossing** for the entire 120 Hz frame.
///
/// Layout in `out_ints`:
///   `[packed_row_count, (screen_row, packed_counts, bg_runs[bg*3], glyphs[gl*4]) ...]`
/// Returns the number of rows packed into `out_ints`.
pub fn pack_frame_direct(
    index: i32,
    scroll_offset: i32,
    start_row: i32,
    end_row: i32,
    dirty_mask_lo: i64,
    dirty_mask_hi: i64,
    force_all: bool,
    out_ints: &mut [i32],
) -> i32 {
    if out_ints.len() < 16 {
        return 0;
    }
    let s = if index < 0 { active_session() } else { session_at(index) };
    let Some(s) = s else { return 0 };
    let Ok(vt) = s.vt.read() else { return 0 };

    let r0 = start_row.max(0);
    let r1 = end_row.min(vt.rows).min(128);
    if r0 >= r1 {
        out_ints[0] = 0;
        return 0;
    }

    let mut bg_tmp = [0i32; 256 * 3];
    let mut gl_tmp = [0i32; 512 * 4];
    let mut cursor = 1usize;
    let mut row_count = 0i32;

    for r in r0..r1 {
        if !force_all {
            let bit = if r < 64 {
                (dirty_mask_lo >> r) & 1
            } else {
                (dirty_mask_hi >> (r - 64)) & 1
            };
            if bit == 0 {
                continue;
            }
        }
        let packed = vt.pack_row_render(r, scroll_offset, &mut bg_tmp, &mut gl_tmp);
        let bg_count = ((packed as u32) >> 16) as usize;
        let gl_count = (packed & 0xFFFF) as usize;
        let needed = 2 + bg_count * 3 + gl_count * 4;
        if cursor + needed > out_ints.len() {
            break;
        }
        out_ints[cursor] = r;
        out_ints[cursor + 1] = packed;
        cursor += 2;
        if bg_count > 0 {
            let n = bg_count * 3;
            out_ints[cursor..cursor + n].copy_from_slice(&bg_tmp[..n]);
            cursor += n;
        }
        if gl_count > 0 {
            let n = gl_count * 4;
            out_ints[cursor..cursor + n].copy_from_slice(&gl_tmp[..n]);
            cursor += n;
        }
        row_count += 1;
    }
    out_ints[0] = row_count;
    row_count
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_set_default_cursor_shape(shape: i32) {
    let clamped = shape.clamp(0, 2);
    if let Ok(mut g) = mgr().lock() {
        g.default_cursor_shape = clamped;
        for s in &g.sessions {
            if let Ok(mut vt) = s.vt.write() {
                vt.set_default_cursor_shape(clamped);
            }
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_set_max_scrollback(max_lines: i32) {
    let clamped = if max_lines <= 0 || max_lines >= 1_000_000 {
        2_000_000
    } else {
        max_lines.clamp(500, 1_000_000)
    };
    if let Ok(mut g) = mgr().lock() {
        g.default_max_scrollback = clamped as usize;
        for s in &g.sessions {
            if let Ok(mut vt) = s.vt.write() {
                vt.set_max_scrollback(clamped);
            }
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_set_pre_delete_count(count: i32) {
    if let Some(s) = active_session()
        && let Ok(mut vt) = s.vt.write() {
            vt.pre_delete_count = count.max(0);
        }
}

pub fn get_input_line_before_cursor_string() -> String {
    active_session()
        .and_then(|s| s.vt.read().ok().map(|vt| vt.get_input_line_before_cursor()))
        .unwrap_or_default()
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_get_input_line_before_cursor() -> *mut c_char {
    CString::new(get_input_line_before_cursor_string())
        .map(|c| c.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_get_cursor_state(index: i32) -> i32 {
    let s = if index < 0 { active_session() } else { session_at(index) };
    s.and_then(|x| x.vt.read().ok().map(|vt| vt.get_cursor_state()))
        .unwrap_or(-1)
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_get_modes_mask() -> i32 {
    active_session()
        .and_then(|s| s.vt.read().ok().map(|vt| vt.modes))
        .unwrap_or(0)
}

pub fn get_transcript_text_string() -> String {
    active_session()
        .and_then(|s| s.vt.read().ok().map(|vt| vt.get_transcript_text()))
        .unwrap_or_default()
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_get_transcript_text() -> *mut c_char {
    CString::new(get_transcript_text_string())
        .map(|c| c.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_should_auto_release_wakelock() -> bool {
    let sessions = mtermux_rs_mgr_session_count();
    power::should_auto_release_wakelock(sys::monotonic_ms(), sessions)
}

/// Searches the active terminal scrollback + screen for `query` (case-insensitive).
/// Returns newline-separated `logicalRow\tstartCol\tlength` entries (newest-first).
pub fn search_terminal_string(query: &str, max_matches: i32) -> String {
    let Some(s) = active_session() else {
        return String::new();
    };
    let hits = s
        .vt
        .read()
        .map(|vt| vt.search_text(query, max_matches.clamp(1, 500) as usize))
        .unwrap_or_default();
    let mut out = String::with_capacity(hits.len() * 16);
    for (r, c, l) in hits {
        use std::fmt::Write;
        let _ = writeln!(out, "{r}\t{c}\t{l}");
    }
    out
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_search_terminal(query_ptr: *const c_char, max_matches: i32) -> *mut c_char {
    if query_ptr.is_null() {
        return c"".to_owned().into_raw();
    }
    let query = unsafe { CStr::from_ptr(query_ptr) }.to_string_lossy();
    CString::new(search_terminal_string(&query, max_matches))
        .map(|c| c.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

/// Extracts an `http://` or `https://` URL at `(scroll_offset, screen_row, col)` in the active session.
pub fn get_url_at_cell_string(scroll_offset: i32, screen_row: i32, col: i32) -> String {
    active_session()
        .and_then(|s| s.vt.read().ok().and_then(|vt| vt.url_at_cell(scroll_offset, screen_row, col)))
        .unwrap_or_default()
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_get_url_at_cell(scroll_offset: i32, screen_row: i32, col: i32) -> *mut c_char {
    CString::new(get_url_at_cell_string(scroll_offset, screen_row, col))
        .map(|c| c.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

/// Lists a local directory with automatic root `su` fallback for protected paths (`/`, `/data`, `/system`).
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_mgr_list_local_dir_full(
    dir_path_ptr: *const c_char,
    show_hidden: bool,
    query_ptr: *const c_char,
) -> *mut c_char {
    let dir_raw = if dir_path_ptr.is_null() {
        "/"
    } else {
        unsafe { CStr::from_ptr(dir_path_ptr) }.to_str().unwrap_or("/")
    };
    let dir_path = if dir_raw.is_empty() { "/" } else { dir_raw };
    let query = if query_ptr.is_null() {
        ""
    } else {
        unsafe { CStr::from_ptr(query_ptr) }.to_str().unwrap_or("")
    };

    let (opened_ok, entry_count, mut out) = fs_utils::list_local_dir(dir_path, show_hidden, query);
    if !opened_ok
        || (entry_count == 0
            && (dir_path == "/" || dir_path.starts_with("/data") || dir_path.starts_with("/system")))
    {
        let pattern = if show_hidden { "* .*" } else { "*" };
        let esc = ssh::shell_escape_single(dir_path);
        let root_script = format!(
            "cd -- {esc} 2>/dev/null && {{ stat -L -c '@@E@@%F|%s|%Y|%A|%n' -- {pattern} 2>/dev/null; \
             stat -c '@@E@@%F|%s|%Y|%A|%n' -- {pattern} 2>/dev/null; }}; true"
        );
        let (ok, body) = root_daemon::exec_root_shell_command(&root_script, 6000);
        if ok && !body.is_empty() {
            out = fs_utils::parse_local_stat_lines(&body, dir_path, query);
        }
    }
    CString::new(out).map(|c| c.into_raw()).unwrap_or(std::ptr::null_mut())
}

/// Builds a complete SSH command (including one-shot askpass env and 0600 private key staging).
#[unsafe(no_mangle)]
#[allow(clippy::too_many_arguments)]
pub extern "C" fn mtermux_rs_mgr_build_ssh_command_full(
    host_ptr: *const c_char,
    port: i32,
    user_ptr: *const c_char,
    auth_type: i32,
    secret_ptr: *const c_char,
    local_fwds_ptr: *const c_char,
    remote_fwds_ptr: *const c_char,
    dynamic_port_ptr: *const c_char,
    jump_host_ptr: *const c_char,
    keep_alive_sec: i32,
    tunnel_only_n: bool,
    compression: bool,
    forward_agent: bool,
    ipv4_only: bool,
    custom_flags_ptr: *const c_char,
    startup_cmd_ptr: *const c_char,
    with_askpass: bool,
) -> *mut c_char {
    let s = |p: *const c_char| -> String {
        if p.is_null() {
            String::new()
        } else {
            unsafe { CStr::from_ptr(p) }.to_string_lossy().into_owned()
        }
    };
    let host = s(host_ptr);
    let user = s(user_ptr);
    let secret = s(secret_ptr);
    let local_fwds = s(local_fwds_ptr);
    let remote_fwds = s(remote_fwds_ptr);
    let dynamic_port = s(dynamic_port_ptr);
    let jump_host = s(jump_host_ptr);
    let custom_flags = s(custom_flags_ptr);
    let startup_cmd = s(startup_cmd_ptr);

    let askpass_prefix = if with_askpass {
        ssh_net::create_one_shot_askpass_env(auth_type, &secret)
    } else {
        String::new()
    };
    let mut key_to_use = String::new();
    if auth_type == 1 && !secret.is_empty() {
        let trimmed = secret.trim();
        key_to_use = trimmed.to_string();
        if with_askpass
            || trimmed.starts_with("/sdcard")
            || trimmed.starts_with("/storage")
            || !path_accessible(trimmed, sys::R_OK)
        {
            let staged = ssh_net::stage_private_key_secure(trimmed);
            if !staged.is_empty() {
                key_to_use = staged;
            }
        }
    }
    let built = ssh::build_ssh_command(
        &askpass_prefix,
        &host,
        port,
        &user,
        auth_type,
        &key_to_use,
        &local_fwds,
        &remote_fwds,
        &dynamic_port,
        &jump_host,
        keep_alive_sec,
        tunnel_only_n,
        compression,
        forward_agent,
        ipv4_only,
        &custom_flags,
        &startup_cmd,
    );
    CString::new(built).map(|c| c.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[cfg(test)]
mod pty_queue_tests {
    use super::*;

    unsafe extern "C" {
        fn pipe2(fds: *mut c_int, flags: c_int) -> c_int;
    }

    #[test]
    fn nonblocking_write_queue_buffers_and_flushes_without_blocking() {
        let mut fds = [-1 as c_int; 2];
        assert_eq!(unsafe { pipe2(fds.as_mut_ptr(), sys::O_NONBLOCK | sys::O_CLOEXEC) }, 0);
        let (rfd, wfd) = (fds[0], fds[1]);

        let sess = TerminalSession::new(24, 80, 1000, 0, false);
        sess.pty_fd.store(wfd, Ordering::Release);
        sess.running.store(true, Ordering::Release);

        // Write 256 KB (> kernel pipe buffer ~64 KB) — must return immediately and queue remainder
        let payload: Vec<u8> = (0..(256 * 1024)).map(|i| (i % 251) as u8).collect();
        sess.write_to_pty(&payload);
        assert!(sess.has_pending_write.load(Ordering::Acquire));

        let mut received = Vec::with_capacity(payload.len());
        let mut rbuf = [0u8; 8192];
        for _ in 0..256 {
            loop {
                let n = unsafe { sys::read(rfd, rbuf.as_mut_ptr() as *mut c_void, rbuf.len()) };
                if n > 0 {
                    received.extend_from_slice(&rbuf[..n as usize]);
                } else {
                    break;
                }
            }
            if !sess.has_pending_write.load(Ordering::Acquire) {
                break;
            }
            sess.flush_write_queue(wfd);
        }
        // Final drain after last flush
        loop {
            let n = unsafe { sys::read(rfd, rbuf.as_mut_ptr() as *mut c_void, rbuf.len()) };
            if n > 0 {
                received.extend_from_slice(&rbuf[..n as usize]);
            } else {
                break;
            }
        }

        assert!(!sess.has_pending_write.load(Ordering::Acquire));
        assert_eq!(received.len(), payload.len());
        assert_eq!(received, payload);

        unsafe {
            sys::close(rfd);
            sys::close(wfd);
        }
    }
}
