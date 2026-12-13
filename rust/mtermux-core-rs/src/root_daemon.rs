//! Pure Rust persistent Android Root Shell Daemon (KernelSU / APatch / Magisk / Toybox nsenter).
//! Replaces C++ `resolveRootSuBinaryCpp26`, `ensureRootDaemonStartedLockedCpp26`, and `execRootShellCommandCpp26`.

mod libc {
    pub use std::os::raw::{c_char, c_int, c_short, c_void};
    #[allow(non_camel_case_types)]
    pub type pid_t = i32;

    pub const STDIN_FILENO: c_int = 0;
    pub const STDOUT_FILENO: c_int = 1;
    pub const STDERR_FILENO: c_int = 2;
    pub const X_OK: c_int = 1;
    pub const O_WRONLY: c_int = 1;
    pub const O_NONBLOCK: c_int = 0o4000;
    pub const O_CLOEXEC: c_int = 0o2000000;
    pub const F_GETFL: c_int = 3;
    pub const F_SETFL: c_int = 4;
    pub const SIGKILL: c_int = 9;
    pub const WNOHANG: c_int = 1;
    pub const EINTR: c_int = 4;
    pub const EAGAIN: c_int = 11;
    pub const POLLIN: c_short = 0x0001;
    pub const POLLERR: c_short = 0x0008;
    pub const POLLHUP: c_short = 0x0010;

    #[repr(C)]
    #[allow(non_camel_case_types)]
    pub struct pollfd {
        pub fd: c_int,
        pub events: c_short,
        pub revents: c_short,
    }

    unsafe extern "C" {
        pub fn pipe2(fds: *mut c_int, flags: c_int) -> c_int;
        pub fn fork() -> pid_t;
        pub fn setsid() -> pid_t;
        pub fn dup2(oldfd: c_int, newfd: c_int) -> c_int;
        pub fn close(fd: c_int) -> c_int;
        pub fn fcntl(fd: c_int, cmd: c_int, ...) -> c_int;
        pub fn open(pathname: *const c_char, flags: c_int, ...) -> c_int;
        pub fn unsetenv(name: *const c_char) -> c_int;
        pub fn execv(path: *const c_char, argv: *const *const c_char) -> c_int;
        pub fn _exit(status: c_int) -> !;
        pub fn read(fd: c_int, buf: *mut c_void, count: usize) -> isize;
        pub fn write(fd: c_int, buf: *const c_void, count: usize) -> isize;
        pub fn poll(fds: *mut pollfd, nfds: usize, timeout: c_int) -> c_int;
        pub fn kill(pid: pid_t, sig: c_int) -> c_int;
        pub fn waitpid(pid: pid_t, status: *mut c_int, options: c_int) -> pid_t;
        pub fn access(pathname: *const c_char, mode: c_int) -> c_int;
        pub fn getpid() -> pid_t;
    }
}

use std::ffi::CString;
use std::fs::File;
use std::io::Read;
use std::sync::Mutex;

const BIN_PATH: &str = "/data/data/com.mtermux/file/usr/bin";

const SU_CANDIDATES: &[&str] = &[
    "/data/adb/ksu/bin/su",
    "/data/adb/ap/bin/su",
    "/debug_ramdisk/su",
    "/sbin/su",
    "/system/bin/su",
    "/system/xbin/su",
    "/data/data/com.mtermux/file/usr/bin/su",
];

struct RootDaemonState {
    pid: libc::pid_t,
    in_fd: libc::c_int,
    out_fd: libc::c_int,
    seq: u32,
}

impl RootDaemonState {
    const fn new() -> Self {
        Self {
            pid: -1,
            in_fd: -1,
            out_fd: -1,
            seq: 1,
        }
    }

    fn close(&mut self) {
        if self.in_fd >= 0 {
            unsafe { libc::close(self.in_fd) };
            self.in_fd = -1;
        }
        if self.out_fd >= 0 {
            unsafe { libc::close(self.out_fd) };
            self.out_fd = -1;
        }
        if self.pid > 0 {
            unsafe {
                libc::kill(-self.pid, libc::SIGKILL);
                libc::kill(self.pid, libc::SIGKILL);
                let mut st: libc::c_int = 0;
                loop {
                    let w = libc::waitpid(self.pid, &mut st, 0);
                    if w >= 0 {
                        break;
                    }
                    if std::io::Error::last_os_error().raw_os_error() != Some(libc::EINTR) {
                        break;
                    }
                }
            }
            self.pid = -1;
        }
    }

    fn ensure_started(&mut self) -> bool {
        if self.pid > 0 && self.in_fd >= 0 && self.out_fd >= 0 {
            let mut st: libc::c_int = 0;
            let w = unsafe { libc::waitpid(self.pid, &mut st, libc::WNOHANG) };
            if w == 0 {
                return true;
            }
            self.close();
        }

        let su_bin = resolve_su_binary();
        let Ok(su_c) = CString::new(su_bin) else {
            return false;
        };

        let mut in_pipe = [0 as libc::c_int; 2];
        let mut out_pipe = [0 as libc::c_int; 2];
        if unsafe { libc::pipe2(in_pipe.as_mut_ptr(), libc::O_CLOEXEC) } != 0 {
            return false;
        }
        if unsafe { libc::pipe2(out_pipe.as_mut_ptr(), libc::O_CLOEXEC | libc::O_NONBLOCK) } != 0 {
            unsafe {
                libc::close(in_pipe[0]);
                libc::close(in_pipe[1]);
            }
            return false;
        }

        let pid = unsafe { libc::fork() };
        if pid < 0 {
            unsafe {
                libc::close(in_pipe[0]);
                libc::close(in_pipe[1]);
                libc::close(out_pipe[0]);
                libc::close(out_pipe[1]);
            }
            return false;
        }

        if pid == 0 {
            unsafe {
                libc::setsid();
                libc::close(in_pipe[1]);
                libc::close(out_pipe[0]);
                libc::dup2(in_pipe[0], libc::STDIN_FILENO);
                libc::close(in_pipe[0]);

                let fl = libc::fcntl(out_pipe[1], libc::F_GETFL, 0);
                if fl >= 0 {
                    libc::fcntl(out_pipe[1], libc::F_SETFL, fl & !libc::O_NONBLOCK);
                }
                libc::dup2(out_pipe[1], libc::STDOUT_FILENO);
                libc::close(out_pipe[1]);

                let dev_null = libc::open(c"/dev/null".as_ptr(), libc::O_WRONLY);
                if dev_null >= 0 {
                    libc::dup2(dev_null, libc::STDERR_FILENO);
                    if dev_null > 2 {
                        libc::close(dev_null);
                    }
                }
                libc::unsetenv(c"LD_PRELOAD".as_ptr());

                let use_mount_master = su_bin.contains("/ksu/")
                    || su_bin.contains("/ap/")
                    || su_bin.contains("/debug_ramdisk/")
                    || su_bin.contains("/sbin/");

                let arg0 = c"su".as_ptr();
                if use_mount_master {
                    let arg1 = c"--mount-master".as_ptr();
                    let argv = [arg0, arg1, std::ptr::null()];
                    libc::execv(su_c.as_ptr(), argv.as_ptr());
                }
                let argv = [arg0, std::ptr::null()];
                libc::execv(su_c.as_ptr(), argv.as_ptr());
                libc::_exit(127);
            }
        }

        unsafe {
            libc::close(in_pipe[0]);
            libc::close(out_pipe[1]);
        }
        self.pid = pid;
        self.in_fd = in_pipe[1];
        self.out_fd = out_pipe[0];

        let init_cmd = format!(
            "if [ \"$(readlink /proc/1/ns/mnt 2>/dev/null)\" != \"$(readlink /proc/self/ns/mnt 2>/dev/null)\" ]; then \
             if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- /system/bin/sh; \
             elif [ -x /system/bin/toybox ]; then exec /system/bin/toybox nsenter -t 1 -m -- /system/bin/sh; fi; fi\n\
             export PATH=\"{BIN_PATH}:/system/bin:/system/xbin:/sbin:$PATH\"\n"
        );
        let _ = unsafe {
            libc::write(
                self.in_fd,
                init_cmd.as_ptr() as *const libc::c_void,
                init_cmd.len(),
            )
        };
        true
    }
}

static ROOT_DAEMON: Mutex<RootDaemonState> = Mutex::new(RootDaemonState::new());

pub fn resolve_su_binary() -> &'static str {
    for &path in SU_CANDIDATES {
        if let Ok(c) = CString::new(path)
            && unsafe { libc::access(c.as_ptr(), libc::X_OK) } == 0
        {
            return path;
        }
    }
    "/system/bin/su"
}

fn shell_escape_single(s: &str) -> String {
    let mut out = String::with_capacity(s.len() + 4);
    out.push('\'');
    for ch in s.chars() {
        if ch == '\'' {
            out.push_str("'\"'\"'");
        } else {
            out.push(ch);
        }
    }
    out.push('\'');
    out
}

fn random_marker_u64(seq: u32) -> u64 {
    let mut buf = [0u8; 8];
    if let Ok(mut f) = File::open("/dev/urandom")
        && f.read_exact(&mut buf).is_ok()
    {
        return u64::from_ne_bytes(buf);
    }
    (seq as u64) ^ (unsafe { libc::getpid() } as u64)
}

/// Closes the persistent root daemon if running.
pub fn close_root_daemon() {
    if let Ok(mut guard) = ROOT_DAEMON.lock() {
        guard.close();
    }
}

/// Executes `shell_cmd` inside the persistent root shell daemon.
/// Returns `(ok, stdout)` where `ok` is true iff the command exited with code 0.
pub fn exec_root_shell_command(shell_cmd: &str, timeout_ms: i32) -> (bool, String) {
    let timeout_ms = timeout_ms.max(100);
    let Ok(mut guard) = ROOT_DAEMON.lock() else {
        return (false, String::new());
    };
    if !guard.ensure_started() {
        return (false, String::new());
    }

    guard.seq = guard.seq.wrapping_add(1);
    let rnd = random_marker_u64(guard.seq);
    let tok_hex = format!("{rnd:016x}");
    let start_marker = format!("__R_B_{tok_hex}__");
    let end_prefix = format!("__R_E_{tok_hex}__:");
    let escaped = shell_escape_single(shell_cmd);
    let payload = format!(
        "printf '{start_marker}\\n'; /system/bin/sh -c {escaped} 2>/dev/null; printf '\\n{end_prefix}%d\\n' $?\n"
    );

    let bytes = payload.as_bytes();
    let mut written = 0usize;
    while written < bytes.len() {
        let w = unsafe {
            libc::write(
                guard.in_fd,
                bytes[written..].as_ptr() as *const libc::c_void,
                bytes.len() - written,
            )
        };
        if w <= 0 {
            if std::io::Error::last_os_error().raw_os_error() == Some(libc::EINTR) {
                continue;
            }
            guard.close();
            return (false, String::new());
        }
        written += w as usize;
    }

    let mut raw_buf = Vec::<u8>::with_capacity(16384);
    let mut chunk = [0u8; 16384];
    let mut pfd = libc::pollfd {
        fd: guard.out_fd,
        events: libc::POLLIN | libc::POLLERR | libc::POLLHUP,
        revents: 0,
    };
    let mut elapsed = 0i32;
    let mut exit_code = -1i32;
    let mut found_end = false;
    let mut out_stdout = String::new();
    let end_bytes = end_prefix.as_bytes();
    let start_nl = format!("{start_marker}\n");

    while elapsed < timeout_ms {
        let pr = unsafe { libc::poll(&mut pfd, 1, 15) };
        if pr < 0 {
            if std::io::Error::last_os_error().raw_os_error() == Some(libc::EINTR) {
                continue;
            }
            break;
        }
        if pr == 0 {
            elapsed += 15;
            continue;
        }
        if (pfd.revents & (libc::POLLIN | libc::POLLERR | libc::POLLHUP)) != 0 {
            let n = unsafe {
                libc::read(
                    guard.out_fd,
                    chunk.as_mut_ptr() as *mut libc::c_void,
                    chunk.len(),
                )
            };
            if n > 0 {
                raw_buf.extend_from_slice(&chunk[..n as usize]);
                if let Some(end_pos) = find_subslice(&raw_buf, end_bytes) {
                    let after_prefix = end_pos + end_bytes.len();
                    if let Some(rel_nl) = raw_buf[after_prefix..].iter().position(|&b| b == b'\n') {
                        let code_slice = &raw_buf[after_prefix..after_prefix + rel_nl];
                        let code_str = String::from_utf8_lossy(code_slice);
                        exit_code = code_str.trim().parse::<i32>().unwrap_or(-1);

                        let content_start = find_subslice(&raw_buf, start_nl.as_bytes())
                            .map(|p| p + start_nl.len())
                            .unwrap_or(0);
                        if end_pos > content_start {
                            let mut s = String::from_utf8_lossy(&raw_buf[content_start..end_pos])
                                .into_owned();
                            if s.ends_with('\n') {
                                s.pop();
                            }
                            out_stdout = s;
                        }
                        found_end = true;
                        break;
                    }
                }
                if raw_buf.len() > 2 * 1024 * 1024 {
                    break;
                }
            } else if n == 0 {
                break;
            } else {
                let err = std::io::Error::last_os_error().raw_os_error();
                if err != Some(libc::EAGAIN) && err != Some(libc::EINTR) {
                    break;
                }
            }
        }
    }

    if !found_end {
        guard.close();
        return (false, String::new());
    }
    (exit_code == 0, out_stdout)
}

fn find_subslice(haystack: &[u8], needle: &[u8]) -> Option<usize> {
    if needle.is_empty() || haystack.len() < needle.len() {
        return None;
    }
    haystack.windows(needle.len()).position(|w| w == needle)
}

const ROOT_IO_TMP_DIR: &str = "/data/data/com.mtermux/file/usr/tmp";

fn shell_escape_root(s: &str) -> String {
    let mut out = String::with_capacity(s.len() + 2);
    out.push('\'');
    for ch in s.chars() {
        if ch == '\'' {
            out.push_str("'\"'\"'");
        } else {
            out.push(ch);
        }
    }
    out.push('\'');
    out
}

/// Reads up to `max_bytes` raw binary bytes from `path` via the persistent root daemon (zero Base64).
pub fn read_root_file_bytes(path: &str, max_bytes: i32) -> Vec<u8> {
    let cap = max_bytes.clamp(1024, 32 * 1024 * 1024) as usize;
    // Fast path: direct read if already accessible without root
    if let Ok(mut f) = File::open(path) {
        let mut buf = Vec::new();
        let mut take = f.by_ref().take(cap as u64);
        if take.read_to_end(&mut buf).is_ok() {
            return buf;
        }
    }
    let _ = std::fs::create_dir_all(ROOT_IO_TMP_DIR);
    let pid = unsafe { libc::getpid() };
    let nanos = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap_or_default()
        .as_nanos();
    let stage = format!("{ROOT_IO_TMP_DIR}/.root_r_{pid}_{nanos:x}");
    let esc_src = shell_escape_root(path);
    let esc_dst = shell_escape_root(&stage);
    let cmd = format!("(head -c {cap} -- {esc_src} 2>/dev/null || cat -- {esc_src}) > {esc_dst} && chmod 644 -- {esc_dst}");
    let (ok, _) = exec_root_shell_command(&cmd, 25_000);
    let bytes = if ok {
        std::fs::read(&stage).unwrap_or_default()
    } else {
        Vec::new()
    };
    let _ = std::fs::remove_file(&stage);
    bytes
}

/// Writes raw binary `data` to `path` via the persistent root daemon (zero Base64, up to 16 MB+).
pub fn write_root_file_bytes(path: &str, data: &[u8], octal_mode: &str) -> bool {
    let _ = std::fs::create_dir_all(ROOT_IO_TMP_DIR);
    let pid = unsafe { libc::getpid() };
    let nanos = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap_or_default()
        .as_nanos();
    let stage = format!("{ROOT_IO_TMP_DIR}/.root_w_{pid}_{nanos:x}");
    if std::fs::write(&stage, data).is_err() {
        return false;
    }
    let _ = crate::app_logic::chmod_path(&stage, "600");
    let esc_src = shell_escape_root(&stage);
    let esc_dst = shell_escape_root(path);
    let mode_clean: String = octal_mode
        .trim()
        .chars()
        .filter(|c| ('0'..='7').contains(c))
        .take(4)
        .collect();
    let cmd = if mode_clean.len() >= 3 {
        format!("cat -- {esc_src} > {esc_dst} && chmod {mode_clean} -- {esc_dst}")
    } else {
        format!("cat -- {esc_src} > {esc_dst}")
    };
    let (ok, _) = exec_root_shell_command(&cmd, 25_000);
    let _ = std::fs::remove_file(&stage);
    ok
}
