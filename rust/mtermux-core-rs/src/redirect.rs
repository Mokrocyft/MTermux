//! Memory-safe, zero-allocation path-rewriting, container-parent classification, and 16-byte
//! ELF/shebang patcher for MTermux's LD_PRELOAD redirect library (`libmtermux-redirect.so`).

pub const OLD_FILES_16: &[u8; 16] = b"com.termux/files";
pub const NEW_FILES_16: &[u8; 16] = b"com.mtermux/file";
pub const OLD_CACHE_16: &[u8; 16] = b"com.termux/cache";
pub const NEW_CACHE_16: &[u8; 16] = b"com.mtermux/cach";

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
    // Fast scan: check if "com.termux" occurs anywhere
    if !input.windows(10).any(|w| w == b"com.termux") {
        return None;
    }
    let len = input.len();
    let max_out = out_buf.len() - 1; // reserve NUL terminator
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

/// Convenience allocating wrapper used in tests.
pub fn rewrite_termux_path_segments(input: &str) -> Option<String> {
    let mut buf = [0u8; 4096];
    let n = rewrite_termux_path_into(input.as_bytes(), &mut buf)?;
    std::str::from_utf8(&buf[..n]).ok().map(|s| s.to_string())
}

/// In-place 16-byte token replacement for ELF binaries and scripts (`com.termux/files` -> `com.mtermux/file`).
/// Zero-allocation. Returns `true` if at least one occurrence was patched.
pub fn replace_all_16(data: &mut [u8], old_tok: &[u8; 16], new_tok: &[u8; 16]) -> bool {
    if data.len() < 16 {
        return false;
    }
    let mut changed = false;
    let mut i = 0;
    while i + 16 <= data.len() {
        if &data[i..i + 16] == old_tok {
            data[i..i + 16].copy_from_slice(new_tok);
            changed = true;
            i += 16;
        } else {
            i += 1;
        }
    }
    changed
}

const REDIRECT_SO_PATH: &str = "/data/data/com.mtermux/file/usr/lib/libmtermux-redirect.so";
const USR_LIB_PATH: &str = "/data/data/com.mtermux/file/usr/lib";
const USR_BIN_PATH: &str = "/data/data/com.mtermux/file/usr/bin";
const USR_TMP_PATH: &str = "/data/data/com.mtermux/file/usr/tmp";

/// Returns `true` when `target_path` invokes proot/chroot or a guest rootfs binary
/// where Android Bionic `LD_PRELOAD` must be stripped to prevent cross-libc crashes.
pub fn is_proot_or_chroot_exec(target_path: &str) -> bool {
    if target_path.contains("/installed-rootfs/") || target_path.contains("/chroot/") {
        return true;
    }
    target_path.ends_with("/proot") || target_path.ends_with("/chroot")
}

/// Checks whether the current process is `dpkg` / `dpkg-deb` / `dpkg-query` via `/proc/self/comm`.
pub fn is_dpkg_process() -> bool {
    if let Ok(comm) = std::fs::read_to_string("/proc/self/comm") {
        let trimmed = comm.trim();
        return trimmed == "dpkg" || trimmed.starts_with("dpkg-");
    }
    false
}

/// Sanitizes process environment entries for `execve` inside the MTermux container:
/// rewrites legacy `com.termux/files` & `com.termux/cache` tokens, ensures `PREFIX`, `TMPDIR`,
/// `PATH`, `LD_LIBRARY_PATH`, and manages `LD_PRELOAD` (stripping it for proot/chroot).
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
            if !val.contains("libmtermux-redirect.so") && !val.contains("libtermux-exec") {
                if val.is_empty() {
                    entry = format!("LD_PRELOAD={REDIRECT_SO_PATH}");
                } else {
                    entry = format!("LD_PRELOAD={REDIRECT_SO_PATH}:{val}");
                }
            } else {
                entry = format!("LD_PRELOAD={REDIRECT_SO_PATH}");
            }
        } else if let Some(rest) = entry.strip_prefix("LD_LIBRARY_PATH=") {
            has_lib_path = true;
            if !rest.contains(USR_LIB_PATH) {
                if rest.is_empty() {
                    entry = format!("LD_LIBRARY_PATH={USR_LIB_PATH}");
                } else {
                    entry = format!("LD_LIBRARY_PATH={USR_LIB_PATH}:{rest}");
                }
            }
        } else if entry.starts_with("PREFIX=") {
            has_prefix = true;
            entry = "PREFIX=/data/data/com.mtermux/file/usr".to_string();
        } else if entry.starts_with("TMPDIR=") {
            has_tmpdir = true;
        } else if let Some(rest) = entry.strip_prefix("PATH=") {
            has_path = true;
            if !rest.contains(USR_BIN_PATH) {
                entry = format!("PATH={USR_BIN_PATH}:{USR_BIN_PATH}/applets:{rest}");
            }
        }
        out.push(entry);
    }

    let skip_bionic_preload = target_path.is_some_and(is_proot_or_chroot_exec);
    if skip_bionic_preload {
        out.retain(|s| !(s.starts_with("LD_PRELOAD=") && s.contains("libmtermux-redirect.so")));
        out.push(format!("PROOT_TMP_DIR={USR_TMP_PATH}"));
    } else if !has_preload {
        out.push(format!("LD_PRELOAD={REDIRECT_SO_PATH}"));
    }
    if !has_lib_path {
        out.push(format!("LD_LIBRARY_PATH={USR_LIB_PATH}"));
    }
    if !has_prefix {
        out.push("PREFIX=/data/data/com.mtermux/file/usr".to_string());
    }
    if !has_tmpdir {
        out.push(format!("TMPDIR={USR_TMP_PATH}"));
    }
    if !has_path {
        out.push(format!(
            "PATH={USR_BIN_PATH}:{USR_BIN_PATH}/applets:/system/bin:/system/xbin"
        ));
    }
    out
}
