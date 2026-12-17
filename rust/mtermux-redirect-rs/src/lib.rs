//! Pure-Rust `LD_PRELOAD` syscall and libc path-redirection library (`libmtermux-redirect.so`).
//!
//! Pure-Rust `LD_PRELOAD` syscall interceptor library for MTermux.
//!
//! Exports all intercepted POSIX/Linux filesystem and `exec*` symbols while calling
//! direct kernel syscalls (or `dlsym(RTLD_NEXT, ...)` for libc wrappers like `fopen`,
//! `opendir`, `realpath`, `statvfs`) so there is zero recursion and zero runtime
//! dependency on `libmtermux-core.so`.

#![allow(clippy::missing_safety_doc, unknown_lints, invalid_runtime_symbol_definitions)]

#[allow(dead_code)]
#[path = "../../mtermux-core-rs/src/paths.rs"]
mod paths;

#[allow(dead_code)]
#[path = "../../mtermux-core-rs/src/redirect.rs"]
mod redirect;

use std::ffi::{CStr, c_char, c_int, c_long, c_uint, c_void};
use std::ptr;
use std::sync::atomic::{AtomicPtr, Ordering};

const RTLD_NEXT: *mut c_void = (-1isize) as *mut c_void;
const AT_FDCWD: c_int = -100;
const AT_SYMLINK_NOFOLLOW: c_int = 0x100;
const AT_REMOVEDIR: c_int = 0x200;
const O_RDONLY: c_int = 0;
const O_CREAT: c_int = 0o100;
const O_CLOEXEC: c_int = 0o200_0000;
const S_IFMT: u32 = 0o170000;
const S_IFREG: u32 = 0o100000;
const ENOSYS: c_int = 38;
const ENOENT: c_int = 2;
const EFAULT: c_int = 14;
const PATH_BUF_LEN: usize = 4096;
const MAX_PATCH_FILE_SIZE: usize = 128 * 1024 * 1024;

#[cfg(target_arch = "aarch64")]
mod sys_nr {
    use std::ffi::{c_int, c_long};
    pub const O_TMPFILE: c_int = 0o20040000;
    pub const SYS_OPENAT: c_long = 56;
    pub const SYS_NEWFSTATAT: c_long = 79;
    pub const SYS_FACCESSAT: c_long = 48;
    pub const SYS_MKDIRAT: c_long = 34;
    pub const SYS_UNLINKAT: c_long = 35;
    pub const SYS_RENAMEAT2: c_long = 276;
    pub const SYS_LINKAT: c_long = 37;
    pub const SYS_SYMLINKAT: c_long = 36;
    pub const SYS_READLINKAT: c_long = 78;
    pub const SYS_FCHMODAT: c_long = 53;
    pub const SYS_FCHOWNAT: c_long = 54;
    pub const SYS_UTIMENSAT: c_long = 88;
    pub const SYS_STATFS: c_long = 43;
    pub const SYS_CHDIR: c_long = 49;

    // asm-generic/stat.h layout for aarch64 Linux / Android Bionic (128 bytes)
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

#[cfg(target_arch = "x86_64")]
mod sys_nr {
    use std::ffi::{c_int, c_long};
    pub const O_TMPFILE: c_int = 0o20200000;
    pub const SYS_OPENAT: c_long = 257;
    pub const SYS_NEWFSTATAT: c_long = 262;
    pub const SYS_FACCESSAT: c_long = 269;
    pub const SYS_MKDIRAT: c_long = 258;
    pub const SYS_UNLINKAT: c_long = 263;
    pub const SYS_RENAMEAT2: c_long = 316;
    pub const SYS_LINKAT: c_long = 265;
    pub const SYS_SYMLINKAT: c_long = 266;
    pub const SYS_READLINKAT: c_long = 267;
    pub const SYS_FCHMODAT: c_long = 268;
    pub const SYS_FCHOWNAT: c_long = 260;
    pub const SYS_UTIMENSAT: c_long = 280;
    pub const SYS_STATFS: c_long = 137;
    pub const SYS_CHDIR: c_long = 80;

    // x86_64 Linux kernel struct stat layout (144 bytes)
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

#[repr(C)]
#[derive(Clone, Copy)]
pub struct TimeVal {
    pub tv_sec: c_long,
    pub tv_usec: c_long,
}

#[repr(C)]
#[derive(Clone, Copy)]
pub struct TimeSpec {
    pub tv_sec: c_long,
    pub tv_nsec: c_long,
}

unsafe extern "C" {
    static environ: *const *mut c_char;
    fn syscall(num: c_long, ...) -> c_long;
    fn read(fd: c_int, buf: *mut c_void, count: usize) -> isize;
    fn close(fd: c_int) -> c_int;
    fn dlsym(handle: *mut c_void, symbol: *const c_char) -> *mut c_void;
    fn fork() -> c_int;
    fn waitpid(pid: c_int, status: *mut c_int, options: c_int) -> c_int;
    fn _exit(status: c_int) -> !;
    fn malloc(size: usize) -> *mut c_void;
    fn free(p: *mut c_void);

    #[cfg(target_os = "android")]
    fn __errno() -> *mut c_int;
    #[cfg(not(target_os = "android"))]
    fn __errno_location() -> *mut c_int;
}

#[inline]
unsafe fn set_errno(val: c_int) {
    #[cfg(target_os = "android")]
    let ptr = unsafe { __errno() };
    #[cfg(not(target_os = "android"))]
    let ptr = unsafe { __errno_location() };
    if !ptr.is_null() {
        unsafe { *ptr = val };
    }
}

#[inline]
unsafe fn resolve_path(path: *const c_char, buf: &mut [u8; PATH_BUF_LEN]) -> *const c_char {
    if path.is_null() {
        return path;
    }
    let in_cstr = unsafe { CStr::from_ptr(path) };
    if redirect::resolve_redirect_path_into(in_cstr, buf) {
        buf.as_ptr().cast::<c_char>()
    } else {
        path
    }
}

#[inline]
unsafe fn is_container_parent(path: *const c_char) -> bool {
    if path.is_null() {
        return false;
    }
    let Ok(s) = unsafe { CStr::from_ptr(path) }.to_str() else {
        return false;
    };
    redirect::is_container_parent_dir(s)
}

#[inline]
unsafe fn resolve_next_sym(slot: &AtomicPtr<c_void>, sym: &'static CStr) -> *mut c_void {
    let cached = slot.load(Ordering::Acquire);
    if !cached.is_null() {
        return cached;
    }
    let found = unsafe { dlsym(RTLD_NEXT, sym.as_ptr()) };
    if !found.is_null() {
        slot.store(found, Ordering::Release);
    }
    found
}

#[inline]
fn envp_or_environ(envp: *const *mut c_char) -> *const *mut c_char {
    if envp.is_null() {
        unsafe { environ }
    } else {
        envp
    }
}

// =========================================================================
// exec* & system()
// =========================================================================

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn execve(
    filename: *const c_char,
    argv: *const *mut c_char,
    envp: *const *mut c_char,
) -> c_int {
    redirect::execute_resolved_path(filename, argv, envp_or_environ(envp), 0)
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn execv(filename: *const c_char, argv: *const *mut c_char) -> c_int {
    redirect::execute_resolved_path(filename, argv, unsafe { environ }, 0)
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn execvpe(
    file: *const c_char,
    argv: *const *mut c_char,
    envp: *const *mut c_char,
) -> c_int {
    redirect::search_path_and_execute(file, argv, envp_or_environ(envp))
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn execvp(file: *const c_char, argv: *const *mut c_char) -> c_int {
    redirect::search_path_and_execute(file, argv, unsafe { environ })
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn system(command: *const c_char) -> c_int {
    if command.is_null() {
        return 1;
    }
    let pid = unsafe { fork() };
    if pid < 0 {
        return -1;
    }
    if pid == 0 {
        let sh = paths::get().sh_cstr.as_ptr();
        let flag = c"-c".as_ptr();
        let argv: [*mut c_char; 4] = [
            sh.cast_mut(),
            flag.cast_mut(),
            command.cast_mut(),
            ptr::null_mut(),
        ];
        unsafe {
            redirect::execute_resolved_path(sh, argv.as_ptr(), environ, 0);
            _exit(127);
        }
    }
    let mut status: c_int = 0;
    let w = unsafe { waitpid(pid, &mut status, 0) };
    if w < 0 { -1 } else { status }
}

// =========================================================================
// open / openat / fopen / opendir
// =========================================================================

#[inline]
fn needs_mode(flags: c_int) -> bool {
    (flags & O_CREAT) != 0 || (flags & sys_nr::O_TMPFILE) == sys_nr::O_TMPFILE
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn openat(
    dfd: c_int,
    path: *const c_char,
    flags: c_int,
    mode: c_uint,
) -> c_int {
    let mut buf = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut buf) };
    let m: c_uint = if needs_mode(flags) { mode } else { 0 };
    unsafe { syscall(sys_nr::SYS_OPENAT, dfd, p, flags, m) as c_int }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn openat64(
    dfd: c_int,
    path: *const c_char,
    flags: c_int,
    mode: c_uint,
) -> c_int {
    unsafe { openat(dfd, path, flags, mode) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn open(path: *const c_char, flags: c_int, mode: c_uint) -> c_int {
    unsafe { openat(AT_FDCWD, path, flags, mode) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn open64(path: *const c_char, flags: c_int, mode: c_uint) -> c_int {
    unsafe { openat(AT_FDCWD, path, flags, mode) }
}

static REAL_FOPEN: AtomicPtr<c_void> = AtomicPtr::new(ptr::null_mut());
static REAL_FOPEN64: AtomicPtr<c_void> = AtomicPtr::new(ptr::null_mut());
static REAL_OPENDIR: AtomicPtr<c_void> = AtomicPtr::new(ptr::null_mut());

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn fopen(path: *const c_char, mode: *const c_char) -> *mut c_void {
    let fptr = unsafe { resolve_next_sym(&REAL_FOPEN, c"fopen") };
    if fptr.is_null() {
        unsafe { set_errno(ENOSYS) };
        return ptr::null_mut();
    }
    let mut buf = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut buf) };
    let func: unsafe extern "C" fn(*const c_char, *const c_char) -> *mut c_void =
        unsafe { std::mem::transmute(fptr) };
    unsafe { func(p, mode) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn fopen64(path: *const c_char, mode: *const c_char) -> *mut c_void {
    let fptr = unsafe { resolve_next_sym(&REAL_FOPEN64, c"fopen64") };
    if fptr.is_null() {
        return unsafe { fopen(path, mode) };
    }
    let mut buf = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut buf) };
    let func: unsafe extern "C" fn(*const c_char, *const c_char) -> *mut c_void =
        unsafe { std::mem::transmute(fptr) };
    unsafe { func(p, mode) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn opendir(path: *const c_char) -> *mut c_void {
    let fptr = unsafe { resolve_next_sym(&REAL_OPENDIR, c"opendir") };
    if fptr.is_null() {
        unsafe { set_errno(ENOSYS) };
        return ptr::null_mut();
    }
    let mut buf = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut buf) };
    let func: unsafe extern "C" fn(*const c_char) -> *mut c_void =
        unsafe { std::mem::transmute(fptr) };
    unsafe { func(p) }
}

// =========================================================================
// stat / statfs / statvfs / access
// =========================================================================

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn fstatat(
    dfd: c_int,
    path: *const c_char,
    st: *mut c_void,
    flags: c_int,
) -> c_int {
    let mut buf = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut buf) };
    unsafe { syscall(sys_nr::SYS_NEWFSTATAT, dfd, p, st, flags) as c_int }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn fstatat64(
    dfd: c_int,
    path: *const c_char,
    st: *mut c_void,
    flags: c_int,
) -> c_int {
    unsafe { fstatat(dfd, path, st, flags) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn stat(path: *const c_char, st: *mut c_void) -> c_int {
    unsafe { fstatat(AT_FDCWD, path, st, 0) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn stat64(path: *const c_char, st: *mut c_void) -> c_int {
    unsafe { fstatat(AT_FDCWD, path, st, 0) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn lstat(path: *const c_char, st: *mut c_void) -> c_int {
    unsafe { fstatat(AT_FDCWD, path, st, AT_SYMLINK_NOFOLLOW) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn lstat64(path: *const c_char, st: *mut c_void) -> c_int {
    unsafe { fstatat(AT_FDCWD, path, st, AT_SYMLINK_NOFOLLOW) }
}

static REAL_STATVFS: AtomicPtr<c_void> = AtomicPtr::new(ptr::null_mut());
static REAL_STATVFS64: AtomicPtr<c_void> = AtomicPtr::new(ptr::null_mut());

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn statvfs(path: *const c_char, st: *mut c_void) -> c_int {
    let fptr = unsafe { resolve_next_sym(&REAL_STATVFS, c"statvfs") };
    if fptr.is_null() {
        unsafe { set_errno(ENOSYS) };
        return -1;
    }
    let mut buf = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut buf) };
    let func: unsafe extern "C" fn(*const c_char, *mut c_void) -> c_int =
        unsafe { std::mem::transmute(fptr) };
    unsafe { func(p, st) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn statvfs64(path: *const c_char, st: *mut c_void) -> c_int {
    let fptr = unsafe { resolve_next_sym(&REAL_STATVFS64, c"statvfs64") };
    if fptr.is_null() {
        return unsafe { statvfs(path, st) };
    }
    let mut buf = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut buf) };
    let func: unsafe extern "C" fn(*const c_char, *mut c_void) -> c_int =
        unsafe { std::mem::transmute(fptr) };
    unsafe { func(p, st) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn statfs(path: *const c_char, st: *mut c_void) -> c_int {
    let mut buf = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut buf) };
    unsafe { syscall(sys_nr::SYS_STATFS, p, st) as c_int }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn statfs64(path: *const c_char, st: *mut c_void) -> c_int {
    unsafe { statfs(path, st) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn faccessat(
    dfd: c_int,
    path: *const c_char,
    mode: c_int,
    _flags: c_int,
) -> c_int {
    let mut buf = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut buf) };
    unsafe { syscall(sys_nr::SYS_FACCESSAT, dfd, p, mode) as c_int }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn access(path: *const c_char, mode: c_int) -> c_int {
    unsafe { faccessat(AT_FDCWD, path, mode, 0) }
}

// =========================================================================
// mkdir / unlink / rmdir / rename / link / symlink / readlink / realpath
// =========================================================================

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn mkdirat(dfd: c_int, path: *const c_char, mode: c_uint) -> c_int {
    let mut buf = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut buf) };
    unsafe { syscall(sys_nr::SYS_MKDIRAT, dfd, p, mode) as c_int }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn mkdir(path: *const c_char, mode: c_uint) -> c_int {
    unsafe { mkdirat(AT_FDCWD, path, mode) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn unlinkat(dfd: c_int, path: *const c_char, flags: c_int) -> c_int {
    let mut buf = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut buf) };
    if (flags & AT_REMOVEDIR) != 0 && unsafe { is_container_parent(p) } {
        return 0;
    }
    unsafe { syscall(sys_nr::SYS_UNLINKAT, dfd, p, flags) as c_int }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn rmdir(path: *const c_char) -> c_int {
    unsafe { unlinkat(AT_FDCWD, path, AT_REMOVEDIR) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn unlink(path: *const c_char) -> c_int {
    unsafe { unlinkat(AT_FDCWD, path, 0) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn renameat2(
    olddfd: c_int,
    oldp: *const c_char,
    newdfd: c_int,
    newp: *const c_char,
    flags: c_uint,
) -> c_int {
    let mut ob = [0u8; PATH_BUF_LEN];
    let mut nb = [0u8; PATH_BUF_LEN];
    let op = unsafe { resolve_path(oldp, &mut ob) };
    let np = unsafe { resolve_path(newp, &mut nb) };
    let r = unsafe { syscall(sys_nr::SYS_RENAMEAT2, olddfd, op, newdfd, np, flags) as c_int };
    if r == 0 && redirect::is_dpkg_process() && !np.is_null() {
        let mut st: sys_nr::KernelStat = unsafe { std::mem::zeroed() };
        let sr = unsafe {
            syscall(
                sys_nr::SYS_NEWFSTATAT,
                newdfd,
                np,
                (&raw mut st).cast::<c_void>(),
                AT_SYMLINK_NOFOLLOW,
            )
        };
        if sr == 0 && (st.st_mode & S_IFMT) == S_IFREG && st.st_size > 0 {
            let sz = st.st_size as usize;
            if sz <= MAX_PATCH_FILE_SIZE {
                let cpath = unsafe { CStr::from_ptr(np) };
                redirect::patch_installed_file_at(newdfd, cpath, st.st_mode & 0o7777, sz);
            }
        }
    }
    r
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn renameat(
    olddfd: c_int,
    oldp: *const c_char,
    newdfd: c_int,
    newp: *const c_char,
) -> c_int {
    unsafe { renameat2(olddfd, oldp, newdfd, newp, 0) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn rename(oldp: *const c_char, newp: *const c_char) -> c_int {
    unsafe { renameat2(AT_FDCWD, oldp, AT_FDCWD, newp, 0) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn linkat(
    olddfd: c_int,
    oldp: *const c_char,
    newdfd: c_int,
    newp: *const c_char,
    flags: c_int,
) -> c_int {
    let mut ob = [0u8; PATH_BUF_LEN];
    let mut nb = [0u8; PATH_BUF_LEN];
    let op = unsafe { resolve_path(oldp, &mut ob) };
    let np = unsafe { resolve_path(newp, &mut nb) };
    unsafe { syscall(sys_nr::SYS_LINKAT, olddfd, op, newdfd, np, flags) as c_int }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn link(oldp: *const c_char, newp: *const c_char) -> c_int {
    unsafe { linkat(AT_FDCWD, oldp, AT_FDCWD, newp, 0) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn symlinkat(
    target: *const c_char,
    newdfd: c_int,
    linkpath: *const c_char,
) -> c_int {
    let mut tb = [0u8; PATH_BUF_LEN];
    let mut lb = [0u8; PATH_BUF_LEN];
    let tp = unsafe { resolve_path(target, &mut tb) };
    let lp = unsafe { resolve_path(linkpath, &mut lb) };
    unsafe { syscall(sys_nr::SYS_SYMLINKAT, tp, newdfd, lp) as c_int }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn symlink(target: *const c_char, linkpath: *const c_char) -> c_int {
    unsafe { symlinkat(target, AT_FDCWD, linkpath) }
}

/// Stack-only, direct-syscall `/proc/self/cmdline` inspection (zero heap allocation,
/// zero `LD_PRELOAD` recursion) to recover the real executable path when launched via `linker64`.
fn read_real_exe_under_linker64(dst: &mut [u8]) -> Option<usize> {
    let fd = unsafe {
        syscall(
            sys_nr::SYS_OPENAT,
            AT_FDCWD,
            c"/proc/self/cmdline".as_ptr(),
            O_RDONLY | O_CLOEXEC,
            0 as c_uint,
        ) as c_int
    };
    if fd < 0 {
        return None;
    }
    let mut raw = [0u8; PATH_BUF_LEN];
    let n = unsafe { read(fd, raw.as_mut_ptr().cast::<c_void>(), raw.len()) };
    unsafe { close(fd) };
    if n <= 0 {
        return None;
    }
    let slice = &raw[..n as usize];
    let mut parts = slice.split(|&b| b == 0).filter(|s| !s.is_empty());
    let arg0 = parts.next()?;
    let arg1 = parts.next()?;
    if (arg0.ends_with(b"/linker64") || arg0 == b"linker64") && arg1.starts_with(b"/") {
        let take = arg1.len().min(dst.len());
        dst[..take].copy_from_slice(&arg1[..take]);
        return Some(take);
    }
    None
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn readlinkat(
    dfd: c_int,
    path: *const c_char,
    out_buf: *mut c_char,
    bufsiz: usize,
) -> isize {
    if !path.is_null() && !out_buf.is_null() && bufsiz > 0 {
        let p_bytes = unsafe { CStr::from_ptr(path) }.to_bytes();
        if p_bytes == b"/proc/self/exe" {
            let dst = unsafe { std::slice::from_raw_parts_mut(out_buf.cast::<u8>(), bufsiz) };
            if let Some(n) = read_real_exe_under_linker64(dst) {
                return n as isize;
            }
        }
    }
    let mut pb = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut pb) };
    let n = unsafe { syscall(sys_nr::SYS_READLINKAT, dfd, p, out_buf, bufsiz) as isize };
    if n > 0 && !out_buf.is_null() {
        let slice = unsafe { std::slice::from_raw_parts_mut(out_buf.cast::<u8>(), n as usize) };
        let _ = redirect::replace_all_16(slice, b"com.termux/files", b"com.mtermux/file");
        let _ = redirect::replace_all_16(slice, b"com.termux/cache", b"com.mtermux/cach");
    }
    n
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn readlink(path: *const c_char, out_buf: *mut c_char, bufsiz: usize) -> isize {
    unsafe { readlinkat(AT_FDCWD, path, out_buf, bufsiz) }
}

static REAL_REALPATH: AtomicPtr<c_void> = AtomicPtr::new(ptr::null_mut());

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn realpath(
    path: *const c_char,
    resolved_path: *mut c_char,
) -> *mut c_char {
    let fptr = unsafe { resolve_next_sym(&REAL_REALPATH, c"realpath") };
    if fptr.is_null() {
        unsafe { set_errno(ENOSYS) };
        return ptr::null_mut();
    }
    let mut pb = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut pb) };
    let func: unsafe extern "C" fn(*const c_char, *mut c_char) -> *mut c_char =
        unsafe { std::mem::transmute(fptr) };
    unsafe { func(p, resolved_path) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn canonicalize_file_name(path: *const c_char) -> *mut c_char {
    if path.is_null() {
        unsafe { set_errno(EFAULT) };
        return ptr::null_mut();
    }
    let out = unsafe { realpath(path, ptr::null_mut()) };
    if !out.is_null() {
        return out;
    }
    let buf = unsafe { malloc(PATH_BUF_LEN).cast::<c_char>() };
    if buf.is_null() {
        unsafe { set_errno(ENOENT) };
        return ptr::null_mut();
    }
    let r = unsafe { realpath(path, buf) };
    if r.is_null() {
        unsafe { free(buf.cast()) };
    }
    r
}

// =========================================================================
// chmod / chown / utimensat / utimes / chdir
// =========================================================================

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn fchmodat(
    dfd: c_int,
    path: *const c_char,
    mode: c_uint,
    _flags: c_int,
) -> c_int {
    let mut pb = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut pb) };
    unsafe { syscall(sys_nr::SYS_FCHMODAT, dfd, p, mode) as c_int }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn chmod(path: *const c_char, mode: c_uint) -> c_int {
    unsafe { fchmodat(AT_FDCWD, path, mode, 0) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn fchownat(
    dfd: c_int,
    path: *const c_char,
    owner: c_uint,
    group: c_uint,
    flags: c_int,
) -> c_int {
    let mut pb = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut pb) };
    unsafe { syscall(sys_nr::SYS_FCHOWNAT, dfd, p, owner, group, flags) as c_int }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn chown(path: *const c_char, owner: c_uint, group: c_uint) -> c_int {
    unsafe { fchownat(AT_FDCWD, path, owner, group, 0) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn lchown(path: *const c_char, owner: c_uint, group: c_uint) -> c_int {
    unsafe { fchownat(AT_FDCWD, path, owner, group, AT_SYMLINK_NOFOLLOW) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn utimensat(
    dfd: c_int,
    path: *const c_char,
    times: *const TimeSpec,
    flags: c_int,
) -> c_int {
    let mut pb = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut pb) };
    unsafe { syscall(sys_nr::SYS_UTIMENSAT, dfd, p, times, flags) as c_int }
}

#[inline]
unsafe fn utimes_common(path: *const c_char, tv: *const TimeVal, flags: c_int) -> c_int {
    if tv.is_null() {
        return unsafe { utimensat(AT_FDCWD, path, ptr::null(), flags) };
    }
    let t0 = unsafe { *tv };
    let t1 = unsafe { *tv.add(1) };
    let ts = [
        TimeSpec {
            tv_sec: t0.tv_sec,
            tv_nsec: t0.tv_usec.saturating_mul(1000),
        },
        TimeSpec {
            tv_sec: t1.tv_sec,
            tv_nsec: t1.tv_usec.saturating_mul(1000),
        },
    ];
    unsafe { utimensat(AT_FDCWD, path, ts.as_ptr(), flags) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn utimes(path: *const c_char, tv: *const TimeVal) -> c_int {
    unsafe { utimes_common(path, tv, 0) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn lutimes(path: *const c_char, tv: *const TimeVal) -> c_int {
    unsafe { utimes_common(path, tv, AT_SYMLINK_NOFOLLOW) }
}

#[cfg_attr(not(test), unsafe(no_mangle))]
pub unsafe extern "C" fn chdir(path: *const c_char) -> c_int {
    let mut pb = [0u8; PATH_BUF_LEN];
    let p = unsafe { resolve_path(path, &mut pb) };
    unsafe { syscall(sys_nr::SYS_CHDIR, p) as c_int }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn kernel_stat_and_mode_helpers_are_valid() {
        #[cfg(target_arch = "aarch64")]
        assert_eq!(std::mem::size_of::<sys_nr::KernelStat>(), 128);
        #[cfg(target_arch = "x86_64")]
        assert_eq!(std::mem::size_of::<sys_nr::KernelStat>(), 144);
        assert!(needs_mode(O_CREAT));
        assert!(needs_mode(sys_nr::O_TMPFILE));
        assert!(!needs_mode(0));
    }
}
