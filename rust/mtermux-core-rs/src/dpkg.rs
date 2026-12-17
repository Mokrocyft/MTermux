//! Parser and sorter for dpkg/status files.

const CORE_PACKAGES: &[&str] = &[
    "apt", "attr", "bash", "bzip2", "ca-certificates", "command-not-found",
    "coreutils", "curl", "dash", "debianutils", "dialog", "diffutils",
    "dos2unix", "dpkg", "ed", "findutils", "gpgv", "grep", "gzip",
    "inetutils", "less", "lsof", "nano", "ncurses", "ncurses-ui-libs",
    "net-tools", "openssl", "patch", "pcre2", "procps", "psmisc",
    "readline", "resolv-conf", "sed", "tar", "termux-am", "termux-am-socket",
    "termux-core", "termux-exec", "termux-keyring", "termux-licenses",
    "termux-tools", "unzip", "util-linux", "xxd", "xz-utils", "zlib",
];

fn is_base_bootstrap_pkg(name: &str) -> bool {
    name.starts_with("lib") || CORE_PACKAGES.binary_search(&name).is_ok()
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PackageEntry {
    pub name: String,
    pub version: String,
    pub size_kb: String,
    pub desc: String,
    pub is_core: bool,
}

pub fn parse_dpkg_status(content: &str) -> String {
    let mut pkgs: Vec<PackageEntry> = Vec::new();

    for block in content.split("\n\n") {
        let mut pkg = "";
        let mut ver = "";
        let mut status = "";
        let mut size_kb = "0";
        let mut desc = "";
        let mut essential = "";
        let mut priority = "";

        for line in block.lines() {
            if let Some(v) = line.strip_prefix("Package: ") {
                pkg = v.trim();
            } else if let Some(v) = line.strip_prefix("Version: ") {
                ver = v.trim();
            } else if let Some(v) = line.strip_prefix("Status: ") {
                status = v.trim();
            } else if let Some(v) = line.strip_prefix("Installed-Size: ") {
                size_kb = v.trim();
            } else if let Some(v) = line.strip_prefix("Description: ") {
                desc = v.trim();
            } else if let Some(v) = line.strip_prefix("Essential: ") {
                essential = v.trim();
            } else if let Some(v) = line.strip_prefix("Priority: ") {
                priority = v.trim();
            }
        }

        if !pkg.is_empty() && status.contains("installed") {
            let is_core = essential == "yes"
                || priority == "required"
                || priority == "important"
                || is_base_bootstrap_pkg(pkg);
            pkgs.push(PackageEntry {
                name: pkg.to_string(),
                version: ver.to_string(),
                size_kb: size_kb.to_string(),
                desc: desc.to_string(),
                is_core,
            });
        }
    }

    // User-installed removable packages first, then alphabetically
    pkgs.sort_by(|a, b| a.is_core.cmp(&b.is_core).then_with(|| a.name.cmp(&b.name)));

    let mut out = String::with_capacity(pkgs.len() * 72);
    for p in pkgs {
        out.push_str(&p.name);
        out.push('\t');
        out.push_str(&p.version);
        out.push('\t');
        out.push_str(&p.size_kb);
        out.push('\t');
        out.push_str(&p.desc);
        out.push('\t');
        out.push(if p.is_core { '1' } else { '0' });
        out.push('\n');
    }
    out
}

/// Reads `<prefix>/var/lib/dpkg/status` and returns parsed TSV package rows.
pub fn get_installed_packages_from_prefix(prefix: &str) -> String {
    let status_path = format!("{}/var/lib/dpkg/status", prefix.trim_end_matches('/'));
    match std::fs::read_to_string(&status_path) {
        Ok(content) if !content.is_empty() => parse_dpkg_status(&content),
        _ => String::new(),
    }
}

use std::ffi::{CString, c_char, c_int, c_short};
use std::path::{Path, PathBuf};

const DPKG_LOCK_REL_PATHS: &[&str] = &[
    "var/lib/dpkg/lock",
    "var/lib/dpkg/lock-frontend",
    "var/lib/dpkg/triggers/Lock",
    "var/lib/apt/lists/lock",
    "var/cache/apt/archives/lock",
];

const O_RDWR: c_int = 2;
const O_CLOEXEC: c_int = 0o200_0000;
#[cfg(target_arch = "aarch64")]
const O_NOFOLLOW: c_int = 0o10_0000;
#[cfg(not(target_arch = "aarch64"))]
const O_NOFOLLOW: c_int = 0o40_0000;

const F_SETLK: c_int = 6;
const F_WRLCK: c_short = 1;
const F_UNLCK: c_short = 2;
const SEEK_SET: c_short = 0;

#[repr(C)]
struct Flock {
    l_type: c_short,
    l_whence: c_short,
    l_start: i64,
    l_len: i64,
    l_pid: i32,
}

unsafe extern "C" {
    fn open(pathname: *const c_char, flags: c_int, ...) -> c_int;
    fn fcntl(fd: c_int, cmd: c_int, ...) -> c_int;
    fn close(fd: c_int) -> c_int;
}

/// Attempts a non-blocking POSIX `F_SETLK` (`F_WRLCK`) probe on `lock_path`.
/// If the lock is acquired, no live `dpkg`/`apt` process owns it, so the stale
/// lock file is safely unlinked. If another process holds the lock, it is left untouched.
fn try_remove_stale_lock(lock_path: &Path) -> bool {
    let Ok(meta) = std::fs::symlink_metadata(lock_path) else {
        return false;
    };
    if !meta.file_type().is_file() || meta.len() > 64 {
        return false;
    }
    let Ok(cpath) = CString::new(lock_path.to_string_lossy().as_bytes()) else {
        return false;
    };
    let fd = unsafe { open(cpath.as_ptr(), O_RDWR | O_CLOEXEC | O_NOFOLLOW) };
    if fd < 0 {
        return false;
    }
    let mut fl = Flock {
        l_type: F_WRLCK,
        l_whence: SEEK_SET,
        l_start: 0,
        l_len: 0,
        l_pid: 0,
    };
    let acquired = unsafe { fcntl(fd, F_SETLK, &mut fl) } == 0;
    let removed = if acquired {
        let ok = std::fs::remove_file(lock_path).is_ok();
        fl.l_type = F_UNLCK;
        unsafe {
            let _ = fcntl(fd, F_SETLK, &mut fl);
        }
        ok
    } else {
        false
    };
    unsafe {
        close(fd);
    }
    removed
}

/// Self-heals stale `dpkg`/`apt` lock files left behind by an OOM kill or sudden crash,
/// verifying via non-blocking `fcntl(F_SETLK)` that no live process holds each lock.
pub fn cleanup_stale_dpkg_locks(prefix: &Path, app_root: Option<&Path>) -> usize {
    let mut candidates: Vec<PathBuf> = DPKG_LOCK_REL_PATHS
        .iter()
        .map(|rel| prefix.join(rel))
        .collect();
    if let Some(root) = app_root {
        candidates.push(root.join("cach/apt/archives/lock"));
        candidates.push(root.join("cache/apt/archives/lock"));
    }
    let mut removed = 0usize;
    for path in candidates {
        if try_remove_stale_lock(&path) {
            removed += 1;
        }
    }
    removed
}

#[cfg(test)]
mod lock_tests {
    use super::*;

    unsafe extern "C" {
        fn fork() -> c_int;
        fn kill(pid: c_int, sig: c_int) -> c_int;
        fn waitpid(pid: c_int, status: *mut c_int, options: c_int) -> c_int;
        fn pipe2(fds: *mut c_int, flags: c_int) -> c_int;
        fn read(fd: c_int, buf: *mut std::ffi::c_void, count: usize) -> isize;
        fn write(fd: c_int, buf: *const std::ffi::c_void, count: usize) -> isize;
        fn _exit(status: c_int) -> !;
    }

    #[test]
    fn stale_dpkg_lock_is_removed_when_unlocked() {
        let base = std::env::temp_dir().join(format!("mtermux_dpkg_stale_{}", std::process::id()));
        let dpkg_dir = base.join("var/lib/dpkg");
        std::fs::create_dir_all(&dpkg_dir).unwrap();
        let lock1 = dpkg_dir.join("lock");
        let lock2 = dpkg_dir.join("lock-frontend");
        std::fs::write(&lock1, b"").unwrap();
        std::fs::write(&lock2, b"").unwrap();

        let removed = cleanup_stale_dpkg_locks(&base, None);
        assert_eq!(removed, 2);
        assert!(!lock1.exists());
        assert!(!lock2.exists());
        let _ = std::fs::remove_dir_all(&base);
    }

    #[test]
    fn active_dpkg_lock_held_by_another_process_is_preserved() {
        let base = std::env::temp_dir().join(format!("mtermux_dpkg_live_{}", std::process::id()));
        let dpkg_dir = base.join("var/lib/dpkg");
        std::fs::create_dir_all(&dpkg_dir).unwrap();
        let lock_file = dpkg_dir.join("lock-frontend");
        std::fs::write(&lock_file, b"").unwrap();

        let mut ready_pipe = [-1 as c_int; 2];
        assert_eq!(unsafe { pipe2(ready_pipe.as_mut_ptr(), O_CLOEXEC) }, 0);
        let cpath = CString::new(lock_file.to_string_lossy().as_bytes()).unwrap();

        let pid = unsafe { fork() };
        assert!(pid >= 0);
        if pid == 0 {
            unsafe {
                close(ready_pipe[0]);
                let fd = open(cpath.as_ptr(), O_RDWR | O_CLOEXEC);
                let mut fl = Flock {
                    l_type: F_WRLCK,
                    l_whence: SEEK_SET,
                    l_start: 0,
                    l_len: 0,
                    l_pid: 0,
                };
                let ok: u8 = if fd >= 0 && fcntl(fd, F_SETLK, &mut fl) == 0 { 1 } else { 0 };
                let _ = write(ready_pipe[1], &ok as *const u8 as *const std::ffi::c_void, 1);
                // Hold lock until parent signals termination
                let mut dummy = 0u8;
                let _ = read(ready_pipe[1], &mut dummy as *mut u8 as *mut std::ffi::c_void, 1);
                loop {
                    std::thread::sleep(std::time::Duration::from_millis(50));
                }
            }
        }

        unsafe { close(ready_pipe[1]) };
        let mut status_byte = 0u8;
        let rn = unsafe {
            read(ready_pipe[0], &mut status_byte as *mut u8 as *mut std::ffi::c_void, 1)
        };
        unsafe { close(ready_pipe[0]) };
        assert_eq!(rn, 1);
        assert_eq!(status_byte, 1);

        // Live lock must NOT be removed
        assert_eq!(cleanup_stale_dpkg_locks(&base, None), 0);
        assert!(lock_file.exists());

        // Terminate holder process; now the stale lock MUST be cleaned up
        unsafe {
            kill(pid, 9);
            let mut st = 0;
            waitpid(pid, &mut st, 0);
        }
        assert_eq!(cleanup_stale_dpkg_locks(&base, None), 1);
        assert!(!lock_file.exists());
        let _ = std::fs::remove_dir_all(&base);
    }
}
