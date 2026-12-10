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
