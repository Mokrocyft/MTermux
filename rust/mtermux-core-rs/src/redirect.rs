//! Memory-safe path-rewriting, container-parent classification, 16-byte ELF/shebang patcher,
//! environment sanitization, and exec/shebang resolver for `libmtermux-redirect.so`.
//! Uses direct Linux syscalls to prevent `LD_PRELOAD` recursion.

use std::ffi::{CStr, CString, c_char, c_int, c_long, c_uint, c_void};
use std::sync::atomic::{AtomicI8, AtomicU64, Ordering};

pub const OLD_FILES_16: &[u8; 16] = b"com.termux/files";
pub const NEW_FILES_16: &[u8; 16] = b"com.mtermux/file";
pub const OLD_CACHE_16: &[u8; 16] = b"com.termux/cache";
pub const NEW_CACHE_16: &[u8; 16] = b"com.mtermux/cach";



const AT_FDCWD: c_int = -100;
const F_OK: c_int = 0;
const X_OK: c_int = 1;
const W_OK: c_int = 2;
const R_OK: c_int = 4;

const O_RDONLY: c_int = 0;
const O_WRONLY: c_int = 1;
const O_CLOEXEC: c_int = 0o200_0000;
#[cfg(target_arch = "aarch64")]
const O_NOFOLLOW: c_int = 0o10_0000;
#[cfg(not(target_arch = "aarch64"))]
const O_NOFOLLOW: c_int = 0o40_0000;

const ENOENT: c_int = 2;
const EINTR: c_int = 4;
const ENOEXEC: c_int = 8;
const EACCES: c_int = 13;
const ENOTDIR: c_int = 20;

#[cfg(target_arch = "aarch64")]
mod sys_nr {
    use std::ffi::c_long;
    pub const MKDIRAT: c_long = 34;
    pub const UNLINKAT: c_long = 35;
    pub const SYMLINKAT: c_long = 36;
    pub const RENAMEAT: c_long = 38;
    pub const FACCESSAT: c_long = 48;
    pub const FCHMODAT: c_long = 53;
    pub const OPENAT: c_long = 56;
    pub const READLINKAT: c_long = 78;
    pub const FSTAT: c_long = 80;
    pub const EXECVE: c_long = 221;

    #[repr(C)]
    #[derive(Clone, Copy)]
    pub struct KernelStat {
        pub st_dev: u64,
        pub st_ino: u64,
        pub st_mode: u32,
        pub st_nlink: u32,
        pub st_uid: u32,
        pub st_gid: u32,
        pub st_rdev: u64,
        pub __pad1: u64,
        pub st_size: i64,
        pub st_blksize: i32,
        pub __pad2: i32,
        pub st_blocks: i64,
        pub st_atime: i64,
        pub st_atime_nsec: i64,
        pub st_mtime: i64,
        pub st_mtime_nsec: i64,
        pub st_ctime: i64,
        pub st_ctime_nsec: i64,
        pub __unused: [u32; 2],
    }
}

#[cfg(not(target_arch = "aarch64"))]
mod sys_nr {
    use std::ffi::c_long;
    pub const FSTAT: c_long = 5;
    pub const EXECVE: c_long = 59;
    pub const OPENAT: c_long = 257;
    pub const MKDIRAT: c_long = 258;
    pub const UNLINKAT: c_long = 263;
    pub const RENAMEAT: c_long = 264;
    pub const SYMLINKAT: c_long = 266;
    pub const READLINKAT: c_long = 267;
    pub const FCHMODAT: c_long = 268;
    pub const FACCESSAT: c_long = 269;

    #[repr(C)]
    #[derive(Clone, Copy)]
    pub struct KernelStat {
        pub st_dev: u64,
        pub st_ino: u64,
        pub st_nlink: u64,
        pub st_mode: u32,
        pub st_uid: u32,
        pub st_gid: u32,
        pub __pad0: u32,
        pub st_rdev: u64,
        pub st_size: i64,
        pub st_blksize: i64,
        pub st_blocks: i64,
        pub st_atime: i64,
        pub st_atime_nsec: i64,
        pub st_mtime: i64,
        pub st_mtime_nsec: i64,
        pub st_ctime: i64,
        pub st_ctime_nsec: i64,
        pub __unused: [i64; 3],
    }
}

unsafe extern "C" {
    fn syscall(num: c_long, ...) -> c_long;
    fn read(fd: c_int, buf: *mut c_void, count: usize) -> isize;
    fn write(fd: c_int, buf: *const c_void, count: usize) -> isize;
    fn close(fd: c_int) -> c_int;
    fn fchmod(fd: c_int, mode: c_uint) -> c_int;
    fn getcwd(buf: *mut c_char, size: usize) -> *mut c_char;
    fn getenv(name: *const c_char) -> *const c_char;
    static environ: *const *mut c_char;
    #[cfg(target_os = "android")]
    fn __errno() -> *mut c_int;
    #[cfg(not(target_os = "android"))]
    fn __errno_location() -> *mut c_int;
}

#[inline]
fn set_errno(val: c_int) {
    unsafe {
        #[cfg(target_os = "android")]
        {
            *__errno() = val;
        }
        #[cfg(not(target_os = "android"))]
        {
            *__errno_location() = val;
        }
    }
}

#[inline]
fn get_errno() -> c_int {
    unsafe {
        #[cfg(target_os = "android")]
        {
            *__errno()
        }
        #[cfg(not(target_os = "android"))]
        {
            *__errno_location()
        }
    }
}

#[inline]
unsafe fn raw_access_at(dirfd: c_int, path: *const c_char, mode: c_int) -> c_int {
    unsafe { syscall(sys_nr::FACCESSAT, dirfd, path, mode, 0 as c_int) as c_int }
}

#[inline]
unsafe fn raw_open_at(dirfd: c_int, path: *const c_char, flags: c_int, mode: c_uint) -> c_int {
    unsafe { syscall(sys_nr::OPENAT, dirfd, path, flags, mode) as c_int }
}

#[inline]
unsafe fn raw_execve(
    path: *const c_char,
    argv: *const *mut c_char,
    envp: *const *mut c_char,
) -> c_int {
    unsafe { syscall(sys_nr::EXECVE, path, argv, envp) as c_int }
}

#[inline]
unsafe fn raw_fchmodat(dirfd: c_int, path: *const c_char, mode: c_uint) -> c_int {
    unsafe { syscall(sys_nr::FCHMODAT, dirfd, path, mode, 0 as c_int) as c_int }
}

#[inline]
unsafe fn raw_fstat(fd: c_int, st: *mut sys_nr::KernelStat) -> c_int {
    unsafe { syscall(sys_nr::FSTAT, fd, st) as c_int }
}

const PATCH_CACHE_SLOTS: usize = 256;
static PATCH_CACHE: [AtomicU64; PATCH_CACHE_SLOTS] =
    [const { AtomicU64::new(0) }; PATCH_CACHE_SLOTS];

#[inline]
fn patch_fingerprint(st: &sys_nr::KernelStat) -> u64 {
    let mut h: u64 = 0xcbf2_9ce4_8422_2325;
    for v in [
        st.st_dev,
        st.st_ino,
        st.st_mtime as u64,
        st.st_mtime_nsec as u64,
        st.st_size as u64,
    ] {
        h ^= v;
        h = h.wrapping_mul(0x0100_0000_01b3);
    }
    // SplitMix64 finalizer for uniform slot distribution; reserve 0 as empty sentinel.
    h ^= h >> 30;
    h = h.wrapping_mul(0xbf58_476d_1ce4_e5b9);
    h ^= h >> 27;
    h = h.wrapping_mul(0x94d0_49bb_1331_11eb);
    h ^= h >> 31;
    if h == 0 { 1 } else { h }
}

#[inline]
fn patch_cache_contains(fp: u64) -> bool {
    PATCH_CACHE[(fp as usize) & (PATCH_CACHE_SLOTS - 1)].load(Ordering::Relaxed) == fp
}

#[inline]
fn patch_cache_insert(fp: u64) {
    PATCH_CACHE[(fp as usize) & (PATCH_CACHE_SLOTS - 1)].store(fp, Ordering::Relaxed);
}

fn read_all_fd(fd: c_int, buf: &mut [u8]) -> bool {
    let mut off = 0usize;
    while off < buf.len() {
        let n = unsafe {
            read(
                fd,
                buf.as_mut_ptr().add(off) as *mut c_void,
                buf.len() - off,
            )
        };
        if n < 0 {
            if get_errno() == EINTR {
                continue;
            }
            return false;
        }
        if n == 0 {
            return false;
        }
        off += n as usize;
    }
    true
}

fn write_all_fd(fd: c_int, buf: &[u8]) -> bool {
    let mut off = 0usize;
    while off < buf.len() {
        let n = unsafe { write(fd, buf.as_ptr().add(off) as *const c_void, buf.len() - off) };
        if n < 0 {
            if get_errno() == EINTR {
                continue;
            }
            return false;
        }
        off += n as usize;
    }
    true
}

fn write_cstr_pair(prefix: &[u8], suffix: &[u8], out_buf: &mut [u8]) -> Option<usize> {
    let total = prefix.len() + suffix.len();
    if total + 1 > out_buf.len() {
        return None;
    }
    out_buf[..prefix.len()].copy_from_slice(prefix);
    out_buf[prefix.len()..total].copy_from_slice(suffix);
    out_buf[total] = 0;
    Some(total)
}

const CONTAINER_PARENT_DIRS: &[&str] = &[
    "data",
    "data/data",
    "data/data/com.mtermux",
    "data/data/com.mtermux/cach",
    "data/data/com.mtermux/cache",
    "data/data/com.mtermux/file",
    "data/data/com.mtermux/file/usr",
    "data/data/com.mtermux/files",
    "data/data/com.mtermux/files/usr",
    "data/user",
    "data/user/0",
    "data/user/0/com.mtermux",
    "data/user/0/com.mtermux/file",
    "data/user/0/com.mtermux/file/usr",
    "data/user/0/com.mtermux/files",
    "data/user/0/com.mtermux/files/usr",
];

/// Zero-allocation check whether `path` refers to a container prefix directory that `dpkg`
/// inspects when unpacking.
pub fn is_container_parent_dir(path: &str) -> bool {
    let mut p = path;
    while let Some(rest) = p.strip_prefix("./") {
        p = rest;
    }
    p = p.trim_start_matches('/');
    if p.is_empty() || p == "." {
        return true;
    }
    let norm = p.trim_end_matches('/');
    if norm.len() >= 256 {
        return false;
    }
    CONTAINER_PARENT_DIRS.binary_search(&norm).is_ok()
}

/// Zero-allocation path segment rewriter for `LD_PRELOAD` hooks.
/// Writes the NUL-terminated rewritten path into `out_buf` and returns `Some(written_len)`
/// if `input` contained `com.termux` and fit inside `out_buf`, or `None` otherwise.
pub fn rewrite_termux_path_into(input: &[u8], out_buf: &mut [u8]) -> Option<usize> {
    if input.len() < 10 || out_buf.len() < 2 {
        return None;
    }
    if !input.windows(10).any(|w| w == b"com.termux") {
        return None;
    }
    let len = input.len();
    let max_out = out_buf.len() - 1;
    let mut i = 0;
    let mut o = 0;

    while i < len {
        if i + 16 <= len && &input[i..i + 16] == OLD_FILES_16 {
            if o + 16 > max_out {
                return None;
            }
            out_buf[o..o + 16].copy_from_slice(NEW_FILES_16);
            o += 16;
            i += 16;
        } else if i + 16 <= len && &input[i..i + 16] == OLD_CACHE_16 {
            if o + 16 > max_out {
                return None;
            }
            out_buf[o..o + 16].copy_from_slice(NEW_CACHE_16);
            o += 16;
            i += 16;
        } else if i + 10 <= len
            && &input[i..i + 10] == b"com.termux"
            && (i + 10 == len || input[i + 10] == b'/')
        {
            if o + 11 > max_out {
                return None;
            }
            out_buf[o..o + 11].copy_from_slice(b"com.mtermux");
            o += 11;
            i += 10;
        } else {
            if o + 1 > max_out {
                return None;
            }
            out_buf[o] = input[i];
            o += 1;
            i += 1;
        }
    }

    out_buf[o] = 0;
    Some(o)
}

/// Full zero-allocation path resolver for `LD_PRELOAD` hooks:
/// redirects `/bin/sh`, `/system/bin/sh`, `/usr/bin/env`, `/bin/*`, `/usr/bin/*`, `/tmp*`,
/// and `com.termux` segments into `out_buf` (NUL-terminated).
pub fn resolve_redirect_path_into(in_cstr: &CStr, out_buf: &mut [u8]) -> bool {
    let bytes = in_cstr.to_bytes();
    // Shortest redirectable path is "/tmp" (4 bytes).
    if bytes.len() < 4 || out_buf.len() < 2 {
        return false;
    }

    if bytes[0] == b'/' {
        // Fast 2-byte prefix rejection for hot kernel/Android virtual trees that never
        // contain Termux paths or require /bin|/usr/bin|/tmp|/system/bin/sh rewriting.
        match bytes[1] {
            b'p' if bytes.starts_with(b"/proc/") => return false,
            b'a' if bytes.starts_with(b"/apex/") => return false,
            b'v' if bytes.starts_with(b"/vendor/") => return false,
            b'o' if bytes.starts_with(b"/odm/") => return false,
            b'd' if bytes.starts_with(b"/dev/") => return false,
            b'b' => {
                if bytes == b"/bin/sh"
                    && unsafe { raw_access_at(AT_FDCWD, in_cstr.as_ptr(), F_OK) } != 0
                {
                    return write_cstr_pair(crate::paths::get().sh_bin.as_bytes(), b"", out_buf)
                        .is_some();
                }
                if bytes == b"/bin/env"
                    && unsafe { raw_access_at(AT_FDCWD, in_cstr.as_ptr(), F_OK) } != 0
                {
                    return write_cstr_pair(crate::paths::get().env_bin.as_bytes(), b"", out_buf)
                        .is_some();
                }
                if let Some(rest) = bytes.strip_prefix(b"/bin/")
                    && !rest.is_empty()
                    && unsafe { raw_access_at(AT_FDCWD, in_cstr.as_ptr(), F_OK) } != 0
                {
                    return write_cstr_pair(crate::paths::get().bin_slash.as_bytes(), rest, out_buf)
                        .is_some();
                }
            }
            b'u' => {
                if bytes == b"/usr/bin/sh"
                    && unsafe { raw_access_at(AT_FDCWD, in_cstr.as_ptr(), F_OK) } != 0
                {
                    return write_cstr_pair(crate::paths::get().sh_bin.as_bytes(), b"", out_buf)
                        .is_some();
                }
                if bytes == b"/usr/bin/env"
                    && unsafe { raw_access_at(AT_FDCWD, in_cstr.as_ptr(), F_OK) } != 0
                {
                    return write_cstr_pair(crate::paths::get().env_bin.as_bytes(), b"", out_buf)
                        .is_some();
                }
                if let Some(rest) = bytes.strip_prefix(b"/usr/bin/")
                    && !rest.is_empty()
                    && unsafe { raw_access_at(AT_FDCWD, in_cstr.as_ptr(), F_OK) } != 0
                {
                    return write_cstr_pair(crate::paths::get().bin_slash.as_bytes(), rest, out_buf)
                        .is_some();
                }
            }
            b't' => {
                if (bytes == b"/tmp" || bytes == b"/tmp/")
                    && unsafe { raw_access_at(AT_FDCWD, c"/tmp".as_ptr(), W_OK) } != 0
                {
                    return write_cstr_pair(crate::paths::tmp_str().as_bytes(), b"", out_buf)
                        .is_some();
                }
                if let Some(rest) = bytes.strip_prefix(b"/tmp/")
                    && unsafe { raw_access_at(AT_FDCWD, c"/tmp".as_ptr(), W_OK) } != 0
                {
                    return write_cstr_pair(crate::paths::get().tmp_slash.as_bytes(), rest, out_buf)
                        .is_some();
                }
            }
            b's' => {
                if bytes.starts_with(b"/sys/")
                    || bytes.starts_with(b"/system/lib")
                    || bytes.starts_with(b"/system/framework")
                {
                    return false;
                }
                if bytes == b"/system/bin/sh"
                    && unsafe { raw_access_at(AT_FDCWD, crate::paths::get().sh_cstr.as_ptr(), R_OK) }
                        == 0
                {
                    return write_cstr_pair(crate::paths::get().sh_bin.as_bytes(), b"", out_buf)
                        .is_some();
                }
            }
            _ => {}
        }
    }

    rewrite_termux_path_into(bytes, out_buf).is_some()
}

/// Convenience allocating wrapper used in tests.
pub fn rewrite_termux_path_segments(input: &str) -> Option<String> {
    let mut buf = [0u8; 4096];
    let n = rewrite_termux_path_into(input.as_bytes(), &mut buf)?;
    std::str::from_utf8(&buf[..n]).ok().map(|s| s.to_string())
}

/// In-place 16-byte token replacement for ELF binaries and scripts (`com.termux/files` -> `com.mtermux/file`).
/// Zero-allocation. Returns `true` if at least one occurrence was patched.
pub fn replace_all_16(data: &mut [u8], old_tok: &[u8; 16], new_tok: &[u8; 16]) -> bool {
    let len = data.len();
    if len < 16 {
        return false;
    }
    let target = u128::from_ne_bytes(*old_tok);
    let first = old_tok[0];
    let limit = len - 16;
    let mut changed = false;
    let mut i = 0usize;

    #[cfg(target_arch = "aarch64")]
    let first_vec = unsafe { std::arch::aarch64::vdupq_n_u8(first) };

    while i <= limit {
        std::cfg_select! {
            target_arch = "aarch64" => {
                unsafe {
                    use std::arch::aarch64::{vceqq_u8, vld1q_u8, vmaxvq_u8};
                    while i + 16 <= limit {
                        let chunk = vld1q_u8(data.as_ptr().add(i));
                        if vmaxvq_u8(vceqq_u8(chunk, first_vec)) == 0 {
                            i += 16;
                        } else {
                            break;
                        }
                    }
                }
            }
            _ => {
                match data[i..=limit].iter().position(|&b| b == first) {
                    Some(off) => i += off,
                    None => break,
                }
            }
        }
        if i > limit {
            break;
        }
        if data[i] == first && let Ok(arr) = <[u8; 16]>::try_from(&data[i..i + 16]) && u128::from_ne_bytes(arr) == target {
            data[i..i + 16].copy_from_slice(new_tok);
            changed = true;
            i += 16;
        } else {
            i += 1;
        }
    }
    changed
}

/// Returns `true` when `target_path` invokes proot/chroot or a guest rootfs binary
/// where Android Bionic `LD_PRELOAD` must be stripped to prevent cross-libc crashes.
pub fn is_proot_or_chroot_exec(target_path: &str) -> bool {
    if target_path.contains("/installed-rootfs/") || target_path.contains("/chroot/") {
        return true;
    }
    target_path.ends_with("/proot") || target_path.ends_with("/chroot")
}

/// Cached, recursion-safe check whether the current process is `dpkg` / `dpkg-*`
/// (including invocations through Android's `linker64`).
pub fn is_dpkg_process() -> bool {
    static CACHED: AtomicI8 = AtomicI8::new(-1);
    let v = CACHED.load(Ordering::Relaxed);
    if v != -1 {
        return v == 1;
    }
    let mut is_dpkg = false;
    let fd = unsafe { raw_open_at(AT_FDCWD, c"/proc/self/cmdline".as_ptr(), O_RDONLY | O_CLOEXEC, 0) };
    if fd >= 0 {
        let mut buf = [0u8; 512];
        let n = unsafe { read(fd, buf.as_mut_ptr() as *mut c_void, buf.len() - 1) };
        unsafe { close(fd) };
        if n > 0 {
            let slice = &buf[..n as usize];
            let base_is_dpkg = |arg: &[u8]| -> bool {
                let base = match arg.iter().rposition(|&b| b == b'/') {
                    Some(idx) => &arg[idx + 1..],
                    None => arg,
                };
                base.starts_with(b"dpkg")
            };
            let end0 = slice.iter().position(|&b| b == 0).unwrap_or(slice.len());
            let arg0 = &slice[..end0];
            if base_is_dpkg(arg0) {
                is_dpkg = true;
            } else if (arg0.windows(8).any(|w| w == b"linker64")
                || arg0.windows(6).any(|w| w == b"linker"))
                && end0 + 1 < slice.len()
            {
                let rest = &slice[end0 + 1..];
                let end1 = rest.iter().position(|&b| b == 0).unwrap_or(rest.len());
                is_dpkg = base_is_dpkg(&rest[..end1]);
            }
        }
    }
    CACHED.store(i8::from(is_dpkg), Ordering::Relaxed);
    is_dpkg
}

/// Returns `true` for Android platform binaries under `/system/bin`, `/vendor/bin`, or `/apex`
/// (excluding `linker64`/`linker` which MTermux uses to run container PIE binaries).
/// These binaries link against Android's `/system/lib64` and crash if Termux's `LD_LIBRARY_PATH`
/// (e.g. Termux `liblzma.so` vs `/system/lib64/libunwindstack.so`) is injected.
pub fn is_android_system_binary(target: &str) -> bool {
    if target == "/system/bin/linker64" || target == "/system/bin/linker" {
        return false;
    }
    target.starts_with("/system/bin/")
        || target.starts_with("/system/xbin/")
        || target.starts_with("/vendor/bin/")
        || target.starts_with("/apex/")
}

/// Sanitizes process environment entries for `execve` inside the MTermux container.
pub fn sanitize_env_entries(entries: &[&str], target_path: Option<&str>) -> Vec<String> {
    let mut out = Vec::with_capacity(entries.len() + 5);
    let mut has_preload = false;
    let mut has_lib_path = false;
    let mut has_prefix = false;
    let mut has_tmpdir = false;
    let mut has_path = false;

    for &raw in entries {
        let mut entry = raw
            .replace("com.termux/files", "com.mtermux/file")
            .replace("com.termux/cache", "com.mtermux/cach");

        if let Some(val) = entry.strip_prefix("LD_PRELOAD=") {
            has_preload = true;
            if !val.contains("libmtermux-redirect.so") {
                let cleaned: Vec<&str> = val
                    .split(':')
                    .filter(|s| !s.is_empty() && !s.contains("libtermux-exec"))
                    .collect();
                if cleaned.is_empty() {
                    entry = format!("LD_PRELOAD={}", crate::paths::get().redirect_so);
                } else {
                    entry = format!("LD_PRELOAD={}:{}", crate::paths::get().redirect_so, cleaned.join(":"));
                }
            }
        } else if let Some(rest) = entry.strip_prefix("LD_LIBRARY_PATH=") {
            has_lib_path = true;
            if !rest.contains(crate::paths::lib_str()) {
                if rest.is_empty() {
                    entry = format!("LD_LIBRARY_PATH={}", crate::paths::lib_str());
                } else {
                    entry = format!("LD_LIBRARY_PATH={}:{rest}", crate::paths::lib_str());
                }
            }
        } else if entry.starts_with("PREFIX=") {
            has_prefix = true;
            entry = crate::paths::get().prefix_env.clone();
        } else if entry.starts_with("TMPDIR=") {
            has_tmpdir = true;
        } else if let Some(rest) = entry.strip_prefix("PATH=") {
            has_path = true;
            if !rest.contains(crate::paths::bin_str()) {
                entry = format!("PATH={0}:{0}/applets:{rest}", crate::paths::bin_str());
            }
        }
        out.push(entry);
    }

    let is_sys_bin = target_path.is_some_and(is_android_system_binary);
    let skip_bionic_preload = target_path.is_some_and(is_proot_or_chroot_exec);
    if is_sys_bin {
        // Android system binaries (/system/bin/app_process, cmd, pm, dumpsys, etc.)
        // must not load Termux's liblzma/libz/libc++ or libmtermux-redirect.so.
        out.retain(|s| !s.starts_with("LD_PRELOAD=") && !s.starts_with("LD_LIBRARY_PATH="));
    } else if skip_bionic_preload {
        out.retain(|s| !s.starts_with("LD_PRELOAD=") && !s.starts_with("LD_LIBRARY_PATH="));
        if !out.iter().any(|s| s.starts_with("PROOT_TMP_DIR=")) {
            out.push(format!("PROOT_TMP_DIR={}", crate::paths::tmp_str()));
        }
    } else {
        if !has_preload {
            out.push(format!("LD_PRELOAD={}", crate::paths::get().redirect_so));
        }
        if !has_lib_path {
            out.push(format!("LD_LIBRARY_PATH={}", crate::paths::lib_str()));
        }
    }
    if !has_prefix {
        out.push(crate::paths::get().prefix_env.clone());
    }
    if !has_tmpdir {
        out.push(format!("TMPDIR={}", crate::paths::tmp_str()));
    }
    if !has_path {
        out.push(format!(
            "PATH={0}:{0}/applets:/system/bin:/system/xbin", crate::paths::bin_str()
        ));
    }
    out
}

/// Patches `com.termux/files` & `com.termux/cache` 16-byte tokens in an installed file in place.
/// Called after `rename*` or before `execve`. Uses direct syscalls only.
pub fn patch_installed_file_at(dirfd: c_int, path: &CStr, orig_perms: u32, file_size: usize) {
    let path_str = match path.to_str() {
        Ok(s) => s,
        Err(_) => return,
    };
    if !path_str.contains("com.mtermux/file") && !path_str.contains("com.mtermux/files") {
        return;
    }
    if path_str.contains("/var/lib/dpkg/")
        || path_str.contains(".dpkg-")
        || !(16..=64 * 1024 * 1024).contains(&file_size)
    {
        return;
    }
    let perms = orig_perms & 0o7777;
    if (perms & 0o400) == 0 {
        unsafe { raw_fchmodat(dirfd, path.as_ptr(), perms | 0o400) };
    }
    let rfd = unsafe { raw_open_at(dirfd, path.as_ptr(), O_RDONLY | O_CLOEXEC | O_NOFOLLOW, 0) };
    if rfd < 0 {
        return;
    }
    let mut st: sys_nr::KernelStat = unsafe { std::mem::zeroed() };
    let has_stat = unsafe { raw_fstat(rfd, &mut st) } == 0;
    let fp = if has_stat { patch_fingerprint(&st) } else { 0 };
    if fp != 0 && patch_cache_contains(fp) {
        unsafe { close(rfd) };
        return;
    }
    let mut data = vec![0u8; file_size];
    let ok = read_all_fd(rfd, &mut data);
    unsafe { close(rfd) };
    if !ok {
        return;
    }
    let c1 = replace_all_16(&mut data, OLD_FILES_16, NEW_FILES_16);
    let c2 = replace_all_16(&mut data, OLD_CACHE_16, NEW_CACHE_16);
    if c1 || c2 {
        unsafe { raw_fchmodat(dirfd, path.as_ptr(), perms | 0o600) };
        let wfd = unsafe { raw_open_at(dirfd, path.as_ptr(), O_WRONLY | O_CLOEXEC | O_NOFOLLOW, 0) };
        if wfd >= 0 {
            let _ = write_all_fd(wfd, &data);
            let is_elf = data.len() >= 4 && &data[..4] == b"\x7fELF";
            let mut restored = perms | 0o600;
            if is_elf
                || (perms & 0o111) != 0
                || path_str.contains("/bin/")
                || path_str.contains("/libexec/")
            {
                restored |= 0o100;
            }
            unsafe {
                fchmod(wfd, restored);
                let mut post_st: sys_nr::KernelStat = std::mem::zeroed();
                if raw_fstat(wfd, &mut post_st) == 0 {
                    patch_cache_insert(patch_fingerprint(&post_st));
                }
                close(wfd);
            }
        }
    } else if fp != 0 {
        patch_cache_insert(fp);
    }
}

fn ensure_direct_exec_wrapped() {
    let lib_dir = unsafe {
        let env_ptr = getenv(c"MTERMUX_NATIVE_LIB_DIR".as_ptr());
        if !env_ptr.is_null() {
            CStr::from_ptr(env_ptr).to_string_lossy().into_owned()
        } else {
            let fd = raw_open_at(
                AT_FDCWD,
                crate::paths::get().native_lib_marker_cstr.as_ptr(),
                O_RDONLY | O_CLOEXEC,
                0,
            );
            if fd < 0 {
                return;
            }
            let mut buf = [0u8; 512];
            let n = read(fd, buf.as_mut_ptr() as *mut c_void, buf.len() - 1);
            close(fd);
            if n <= 0 {
                return;
            }
            String::from_utf8_lossy(&buf[..n as usize]).trim().to_string()
        }
    };
    if lib_dir.is_empty() {
        return;
    }
    let Ok(exec_proxy) = CString::new(format!("{lib_dir}/libmtermux-exec.so")) else {
        return;
    };
    if unsafe { raw_access_at(AT_FDCWD, exec_proxy.as_ptr(), X_OK) } != 0 {
        return;
    }
    let real_dir = format!("{}/.mtermux-real", crate::paths::bin_str());
    if let Ok(real_dir_c) = CString::new(real_dir.as_str()) {
        unsafe { syscall(sys_nr::MKDIRAT, AT_FDCWD, real_dir_c.as_ptr(), 0o700 as c_uint) };
    }
    for name in ["git", "ssh", "scp", "sftp", "ssh-keygen", "gpg", "gpgv"] {
        let Ok(bin_c) = CString::new(format!("{}/{name}", crate::paths::bin_str())) else {
            continue;
        };
        let mut lbuf = [0u8; 4096];
        let ln = unsafe {
            syscall(
                sys_nr::READLINKAT,
                AT_FDCWD,
                bin_c.as_ptr(),
                lbuf.as_mut_ptr(),
                lbuf.len() - 1,
            )
        };
        if ln > 0 {
            let link_target = &lbuf[..ln as usize];
            if link_target.windows(18).any(|w| w == b"libmtermux-exec.so")
                && link_target != exec_proxy.as_bytes()
            {
                unsafe {
                    syscall(sys_nr::UNLINKAT, AT_FDCWD, bin_c.as_ptr(), 0 as c_int);
                    syscall(sys_nr::SYMLINKAT, exec_proxy.as_ptr(), AT_FDCWD, bin_c.as_ptr());
                }
            }
        } else {
            let fd = unsafe { raw_open_at(AT_FDCWD, bin_c.as_ptr(), O_RDONLY | O_CLOEXEC | O_NOFOLLOW, 0) };
            if fd >= 0 {
                unsafe { close(fd) };
                if let Ok(real_c) = CString::new(format!("{real_dir}/{name}")) {
                    let renamed = unsafe {
                        syscall(
                            sys_nr::RENAMEAT,
                            AT_FDCWD,
                            bin_c.as_ptr(),
                            AT_FDCWD,
                            real_c.as_ptr(),
                        )
                    };
                    if renamed == 0 {
                        unsafe {
                            raw_fchmodat(AT_FDCWD, real_c.as_ptr(), 0o700);
                            syscall(sys_nr::SYMLINKAT, exec_proxy.as_ptr(), AT_FDCWD, bin_c.as_ptr());
                        }
                    }
                }
            }
        }
    }
}

fn build_sanitized_cenv(envp: *const *mut c_char, target_path: &str) -> (Vec<CString>, Vec<*mut c_char>) {
    let src = if envp.is_null() {
        unsafe { environ }
    } else {
        envp
    };
    let mut entries: Vec<String> = Vec::new();
    if !src.is_null() {
        let mut i = 0usize;
        loop {
            let p = unsafe { *src.add(i) };
            if p.is_null() {
                break;
            }
            entries.push(unsafe { CStr::from_ptr(p) }.to_string_lossy().into_owned());
            i += 1;
        }
    }
    let refs: Vec<&str> = entries.iter().map(String::as_str).collect();
    let sanitized = sanitize_env_entries(&refs, Some(target_path));
    let cstrings: Vec<CString> = sanitized
        .into_iter()
        .filter_map(|s| CString::new(s).ok())
        .collect();
    let mut ptrs: Vec<*mut c_char> = cstrings.iter().map(|s| s.as_ptr() as *mut c_char).collect();
    ptrs.push(std::ptr::null_mut());
    (cstrings, ptrs)
}

fn collect_argv_ptrs(argv: *const *mut c_char) -> Vec<*mut c_char> {
    let mut out = Vec::new();
    if !argv.is_null() {
        let mut i = 0usize;
        loop {
            let p = unsafe { *argv.add(i) };
            if p.is_null() {
                break;
            }
            out.push(p);
            i += 1;
        }
    }
    out
}

/// Core `execve` implementation in pure Rust: resolves redirected paths, handles `#!` shebangs,
/// sanitizes environment, patches 16-byte tokens, and falls back to `sh` / `/system/bin/linker64`.
pub fn execute_resolved_path(
    raw_filename: *const c_char,
    argv: *const *mut c_char,
    envp: *const *mut c_char,
    depth: c_int,
) -> c_int {
    if raw_filename.is_null() || depth > 4 {
        set_errno(ENOENT);
        return -1;
    }
    let in_cstr = unsafe { CStr::from_ptr(raw_filename) };
    if in_cstr.to_bytes().is_empty() {
        set_errno(ENOENT);
        return -1;
    }

    let mut resolved_buf = [0u8; 4096];
    let resolved_str = if resolve_redirect_path_into(in_cstr, &mut resolved_buf) {
        let nul = resolved_buf
            .iter()
            .position(|&b| b == 0)
            .unwrap_or(resolved_buf.len());
        String::from_utf8_lossy(&resolved_buf[..nul]).into_owned()
    } else {
        in_cstr.to_string_lossy().into_owned()
    };

    let target_str = if !resolved_str.starts_with('/') {
        let mut cwd_buf = [0u8; 1024];
        let cwd_ptr = unsafe { getcwd(cwd_buf.as_mut_ptr() as *mut c_char, cwd_buf.len()) };
        if !cwd_ptr.is_null() {
            let cwd = unsafe { CStr::from_ptr(cwd_ptr) }.to_string_lossy();
            let rel = resolved_str.strip_prefix("./").unwrap_or(&resolved_str);
            format!("{cwd}/{rel}")
        } else {
            resolved_str
        }
    } else {
        resolved_str
    };

    let Ok(target_c) = CString::new(target_str.as_str()) else {
        set_errno(ENOENT);
        return -1;
    };

    let mut orig_argv = collect_argv_ptrs(argv);
    let gh_path_c = crate::paths::get().gh_cstr.as_c_str();
    if target_str == "/system/bin/linker64" && orig_argv.len() >= 3 {
        let a1 = unsafe { CStr::from_ptr(orig_argv[1]) }.to_bytes();
        let a2 = unsafe { CStr::from_ptr(orig_argv[2]) }.to_bytes();
        if !a1.starts_with(b"/") && a1 == b"auth" && a2 == b"git-credential" {
            orig_argv.insert(1, gh_path_c.as_ptr() as *mut c_char);
        }
    }

    // Wrap Go binaries' sibling tools (git/ssh/gpg) when needed
    let base = target_str.rsplit('/').next().unwrap_or(&target_str);
    if matches!(base, "gh" | "go" | "lazygit" | "rclone") {
        ensure_direct_exec_wrapped();
    }

    let (_env_store, env_ptrs) = build_sanitized_cenv(envp, &target_str);

    let mut eff_argv = if orig_argv.is_empty() {
        vec![target_c.as_ptr() as *mut c_char]
    } else {
        orig_argv
    };
    eff_argv.push(std::ptr::null_mut());

    // Read header for #! shebang handling
    let fd = unsafe { raw_open_at(AT_FDCWD, target_c.as_ptr(), O_RDONLY | O_CLOEXEC, 0) };
    if fd >= 0 {
        let mut hdr = [0u8; 512];
        let n = unsafe { read(fd, hdr.as_mut_ptr() as *mut c_void, hdr.len() - 1) };
        unsafe { close(fd) };
        if n >= 2 && hdr[0] == b'#' && hdr[1] == b'!' {
            let line = &hdr[2..n as usize];
            let end = line
                .iter()
                .position(|&b| b == b'\n' || b == b'\r')
                .unwrap_or(line.len());
            let trimmed = String::from_utf8_lossy(&line[..end]).trim().to_string();
            if !trimmed.is_empty() {
                let mut parts = trimmed.splitn(2, |c: char| c.is_ascii_whitespace());
                let interp_raw = parts.next().unwrap_or("");
                let opt_arg = parts.next().map(str::trim).filter(|s| !s.is_empty());
                if let Ok(interp_in) = CString::new(interp_raw) {
                    let mut interp_buf = [0u8; 4096];
                    let resolved_interp = if resolve_redirect_path_into(&interp_in, &mut interp_buf) {
                        let nul = interp_buf
                            .iter()
                            .position(|&b| b == 0)
                            .unwrap_or(interp_buf.len());
                        CString::new(&interp_buf[..nul]).unwrap_or(interp_in)
                    } else {
                        interp_in
                    };
                    let opt_c = opt_arg.and_then(|s| CString::new(s).ok());
                    let mut script_args: Vec<*mut c_char> = Vec::with_capacity(eff_argv.len() + 3);
                    script_args.push(resolved_interp.as_ptr() as *mut c_char);
                    if let Some(ref oc) = opt_c {
                        script_args.push(oc.as_ptr() as *mut c_char);
                    }
                    script_args.push(target_c.as_ptr() as *mut c_char);
                    if eff_argv.len() > 2 {
                        script_args.extend_from_slice(&eff_argv[1..eff_argv.len() - 1]);
                    }
                    script_args.push(std::ptr::null_mut());
                    return execute_resolved_path(
                        resolved_interp.as_ptr(),
                        script_args.as_ptr(),
                        env_ptrs.as_ptr(),
                        depth + 1,
                    );
                }
            }
        }
    }

    let mut rc = unsafe { raw_execve(target_c.as_ptr(), eff_argv.as_ptr(), env_ptrs.as_ptr()) };
    if rc < 0 && get_errno() == ENOEXEC {
        let sh_c = crate::paths::get().sh_cstr.as_c_str();
        let mut sh_args = Vec::with_capacity(eff_argv.len() + 2);
        sh_args.push(sh_c.as_ptr() as *mut c_char);
        sh_args.push(target_c.as_ptr() as *mut c_char);
        if eff_argv.len() > 2 {
            sh_args.extend_from_slice(&eff_argv[1..eff_argv.len() - 1]);
        }
        sh_args.push(std::ptr::null_mut());
        return execute_resolved_path(sh_c.as_ptr(), sh_args.as_ptr(), env_ptrs.as_ptr(), depth + 1);
    }
    if rc < 0 && get_errno() == EACCES {
        unsafe { raw_fchmodat(AT_FDCWD, target_c.as_ptr(), 0o700) };
        rc = unsafe { raw_execve(target_c.as_ptr(), eff_argv.as_ptr(), env_ptrs.as_ptr()) };
        if rc < 0 && matches!(get_errno(), EACCES | ENOEXEC) {
            let check_fd =
                unsafe { raw_open_at(AT_FDCWD, target_c.as_ptr(), O_RDONLY | O_CLOEXEC, 0) };
            let mut is_elf = false;
            let mut elf_type: u16 = 0;
            if check_fd >= 0 {
                let mut hdr = [0u8; 18];
                let n = unsafe { read(check_fd, hdr.as_mut_ptr() as *mut c_void, hdr.len()) };
                if n >= 4 && &hdr[..4] == b"\x7fELF" {
                    is_elf = true;
                    if n >= 18 {
                        elf_type = u16::from_le_bytes([hdr[16], hdr[17]]);
                    }
                }
                unsafe { close(check_fd) };
            }
            if is_elf {
                if elf_type == 2 {
                    let msg = format!(
                        "mtermux: '{}' is a non-PIE ELF (ET_EXEC); Android linker64 requires PIE (ET_DYN). Rebuild with -buildmode=pie / -fPIE.\n",
                        target_str
                    );
                    unsafe {
                        let _ = write(2, msg.as_ptr() as *const c_void, msg.len());
                    }
                    set_errno(ENOEXEC);
                    return -1;
                }
                let linker_c = c"/system/bin/linker64";
                let mut l_args = Vec::with_capacity(eff_argv.len() + 2);
                l_args.push(linker_c.as_ptr() as *mut c_char);
                l_args.push(target_c.as_ptr() as *mut c_char);
                if eff_argv.len() > 2 {
                    l_args.extend_from_slice(&eff_argv[1..eff_argv.len() - 1]);
                }
                l_args.push(std::ptr::null_mut());
                return unsafe { raw_execve(linker_c.as_ptr(), l_args.as_ptr(), env_ptrs.as_ptr()) };
            } else {
                let sh_c = crate::paths::get().sh_cstr.as_c_str();
                let mut sh_args = Vec::with_capacity(eff_argv.len() + 2);
                sh_args.push(sh_c.as_ptr() as *mut c_char);
                sh_args.push(target_c.as_ptr() as *mut c_char);
                if eff_argv.len() > 2 {
                    sh_args.extend_from_slice(&eff_argv[1..eff_argv.len() - 1]);
                }
                sh_args.push(std::ptr::null_mut());
                return execute_resolved_path(
                    sh_c.as_ptr(),
                    sh_args.as_ptr(),
                    env_ptrs.as_ptr(),
                    depth + 1,
                );
            }
        }
    }
    rc
}

/// Core `execvp`/`execvpe` PATH lookup + execution in pure Rust.
pub fn search_path_and_execute(
    file: *const c_char,
    argv: *const *mut c_char,
    envp: *const *mut c_char,
) -> c_int {
    if file.is_null() {
        set_errno(ENOENT);
        return -1;
    }
    let file_cstr = unsafe { CStr::from_ptr(file) };
    let file_bytes = file_cstr.to_bytes();
    if file_bytes.is_empty() {
        set_errno(ENOENT);
        return -1;
    }
    if file_bytes.contains(&b'/') {
        return execute_resolved_path(file, argv, envp, 0);
    }

    let src_env = if envp.is_null() {
        unsafe { environ }
    } else {
        envp
    };
    let mut path_env: Option<String> = None;
    if !src_env.is_null() {
        let mut i = 0usize;
        loop {
            let p = unsafe { *src_env.add(i) };
            if p.is_null() {
                break;
            }
            let s = unsafe { CStr::from_ptr(p) }.to_string_lossy();
            if let Some(rest) = s.strip_prefix("PATH=") {
                path_env = Some(rest.to_string());
                break;
            }
            i += 1;
        }
    }
    let path_str = path_env.unwrap_or_else(|| format!("{}:/system/bin", crate::paths::bin_str()));
    let file_str = file_cstr.to_string_lossy();

    for dir in path_str.split(':') {
        let dir_eff = if dir.is_empty() { "." } else { dir };
        let Ok(cand_c) = CString::new(format!("{dir_eff}/{file_str}")) else {
            continue;
        };
        let mut buf = [0u8; 4096];
        let check_ptr = if resolve_redirect_path_into(&cand_c, &mut buf) {
            buf.as_ptr() as *const c_char
        } else {
            cand_c.as_ptr()
        };
        if unsafe { raw_access_at(AT_FDCWD, check_ptr, R_OK) } == 0 {
            let rc = execute_resolved_path(check_ptr, argv, envp, 0);
            if rc == 0 || !matches!(get_errno(), ENOENT | ENOTDIR) {
                return rc;
            }
        }
    }
    set_errno(ENOENT);
    -1
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn resolve_redirect_path_rewrites_termux_and_missing_bins() {
        let mut out = [0u8; 4096];
        let c1 = CString::new("/data/data/com.termux/files/usr/bin/bash").unwrap();
        assert!(resolve_redirect_path_into(&c1, &mut out));
        let nul = out.iter().position(|&b| b == 0).unwrap();
        assert_eq!(&out[..nul], b"/data/data/com.mtermux/file/usr/bin/bash");

        let c2 = CString::new("/usr/bin/definitely_nonexistent_mtermux_tool_xyz").unwrap();
        assert!(resolve_redirect_path_into(&c2, &mut out));
        let nul2 = out.iter().position(|&b| b == 0).unwrap();
        assert_eq!(
            &out[..nul2],
            b"/data/data/com.mtermux/file/usr/bin/definitely_nonexistent_mtermux_tool_xyz"
        );
    }

    #[test]
    fn patch_installed_file_rewrites_tokens_in_temp_file() {
        let dir = std::env::temp_dir().join("com.mtermux/file/usr/bin");
        let _ = std::fs::create_dir_all(&dir);
        let file = dir.join("mtermux_redirect_test.sh");
        let content = b"#!/data/data/com.termux/files/usr/bin/sh
echo /data/data/com.termux/cache/x
";
        std::fs::write(&file, content).unwrap();
        let cpath = CString::new(file.to_string_lossy().as_ref()).unwrap();
        patch_installed_file_at(AT_FDCWD, &cpath, 0o644, content.len());
        let patched = std::fs::read(&file).unwrap();
        assert!(patched.windows(16).any(|w| w == NEW_FILES_16));
        assert!(patched.windows(16).any(|w| w == NEW_CACHE_16));
        assert!(!patched.windows(16).any(|w| w == OLD_FILES_16));
        let _ = std::fs::remove_file(&file);
    }

    #[test]
    fn patch_installed_file_skips_dpkg_metadata() {
        let dir = std::env::temp_dir().join("com.mtermux/file/usr/var/lib/dpkg/info");
        let _ = std::fs::create_dir_all(&dir);
        let file = dir.join("openssl3.list");
        let content = b"/data/data/com.termux/files/usr/lib/libcrypto.so.3\n";
        std::fs::write(&file, content).unwrap();
        let cpath = CString::new(file.to_string_lossy().as_ref()).unwrap();
        patch_installed_file_at(AT_FDCWD, &cpath, 0o644, content.len());
        let after = std::fs::read(&file).unwrap();
        assert_eq!(after, content);
        let _ = std::fs::remove_file(&file);
    }

    #[test]
    fn sanitize_env_strips_ld_vars_for_android_system_binaries() {
        let env = [
            "LD_LIBRARY_PATH=/data/data/com.mtermux/file/usr/lib",
            "LD_PRELOAD=/data/app/lib/arm64/libmtermux-redirect.so",
            "PATH=/data/data/com.mtermux/file/usr/bin:/system/bin",
        ];
        let sys_out = sanitize_env_entries(&env, Some("/system/bin/app_process64"));
        assert!(!sys_out.iter().any(|e| e.starts_with("LD_LIBRARY_PATH=")));
        assert!(!sys_out.iter().any(|e| e.starts_with("LD_PRELOAD=")));

        let linker_out = sanitize_env_entries(&env, Some("/system/bin/linker64"));
        assert!(linker_out.iter().any(|e| e.starts_with("LD_LIBRARY_PATH=")));
        assert!(linker_out.iter().any(|e| e.starts_with("LD_PRELOAD=")));
    }

    #[test]
    fn fast_reject_skips_virtual_and_native_paths() {
        let mut out = [0u8; 4096];
        for p in [
            "/proc/self/stat",
            "/dev/null",
            "/sys/devices/system/cpu/online",
            "/apex/com.android.runtime/lib64/bionic/libc.so",
            "/vendor/lib64/libEGL.so",
            "/system/lib64/libc.so",
            "/data/data/com.mtermux/file/usr/bin/ls",
            "a",
        ] {
            let c = CString::new(p).unwrap();
            assert!(!resolve_redirect_path_into(&c, &mut out), "should reject {p}");
        }
    }

    #[test]
    fn patch_cache_records_and_invalidates_on_file_change() {
        let dir = std::env::temp_dir().join("com.mtermux/file/usr/bin");
        let _ = std::fs::create_dir_all(&dir);
        let file = dir.join("mtermux_patch_cache_test.sh");
        let clean = b"#!/data/data/com.mtermux/file/usr/bin/sh\necho clean\n";
        std::fs::write(&file, clean).unwrap();
        let cpath = CString::new(file.to_string_lossy().as_ref()).unwrap();

        // First scan populates PATCH_CACHE for this (ino, mtime, size)
        patch_installed_file_at(AT_FDCWD, &cpath, 0o644, clean.len());
        let rfd = unsafe { raw_open_at(AT_FDCWD, cpath.as_ptr(), O_RDONLY | O_CLOEXEC, 0) };
        assert!(rfd >= 0);
        let mut st: sys_nr::KernelStat = unsafe { std::mem::zeroed() };
        assert_eq!(unsafe { raw_fstat(rfd, &mut st) }, 0);
        unsafe { close(rfd) };
        let fp1 = patch_fingerprint(&st);
        assert!(patch_cache_contains(fp1));

        // Rewrite with different size containing old token -> fingerprint changes -> gets patched!
        let dirty = b"#!/data/data/com.termux/files/usr/bin/sh\necho needs_patch_now\n";
        std::fs::write(&file, dirty).unwrap();
        patch_installed_file_at(AT_FDCWD, &cpath, 0o644, dirty.len());
        let after = std::fs::read(&file).unwrap();
        assert!(after.windows(16).any(|w| w == NEW_FILES_16));
        assert!(!after.windows(16).any(|w| w == OLD_FILES_16));
        let _ = std::fs::remove_file(&file);
    }
}
