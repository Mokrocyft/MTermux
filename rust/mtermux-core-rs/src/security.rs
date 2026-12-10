//! Security & utility primitives: Zip-Slip validator, OSC URL sanitizer, Base64 encoder,
//! and fast case-insensitive UTF-8 terminal buffer search.

/// Returns `true` only if `entry` is a safe relative archive path (blocks Zip-Slip `..`,
/// absolute paths, NUL bytes, and Windows drive/backslash separators).
pub fn is_safe_zip_entry(entry: &str) -> bool {
    if entry.is_empty()
        || entry.starts_with('/')
        || entry.starts_with('\\')
        || entry.contains('\0')
        || entry.contains('\\')
    {
        return false;
    }
    for comp in entry.split('/') {
        if comp == ".." {
            return false;
        }
    }
    true
}

/// Strips all ASCII control bytes (`< 0x20` and `0x7F`) from a URL to prevent OSC/BEL/ESC injection.
/// Returns `None` if the result is empty or exceeds 8192 bytes.
pub fn sanitize_osc_url(raw: &str) -> Option<String> {
    let mut out = String::with_capacity(raw.len());
    for b in raw.bytes() {
        if b >= 0x20 && b != 0x7F {
            out.push(b as char);
        }
    }
    if out.is_empty() || out.len() > 8192 {
        None
    } else {
        Some(out)
    }
}

/// Standard RFC 4648 Base64 encoder (used by `mtermux-clip` OSC 52 clipboard output).
pub fn base64_encode(input: &[u8]) -> String {
    const TBL: &[u8; 64] = b"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    let mut out = String::with_capacity(input.len().div_ceil(3) * 4);
    let mut i = 0;
    while i < input.len() {
        let a = input[i] as u32;
        i += 1;
        let has_b = i < input.len();
        let b = if has_b {
            let v = input[i] as u32;
            i += 1;
            v
        } else {
            0
        };
        let has_c = i < input.len();
        let c = if has_c {
            let v = input[i] as u32;
            i += 1;
            v
        } else {
            0
        };
        let triple = (a << 16) | (b << 8) | c;
        out.push(TBL[((triple >> 18) & 0x3F) as usize] as char);
        out.push(TBL[((triple >> 12) & 0x3F) as usize] as char);
        out.push(if has_b { TBL[((triple >> 6) & 0x3F) as usize] as char } else { '=' });
        out.push(if has_c { TBL[(triple & 0x3F) as usize] as char } else { '=' });
    }
    out
}

/// Fast case-insensitive substring search returning the byte offset of the first match, if any.
pub fn search_text_case_insensitive(haystack: &str, needle: &str) -> Option<usize> {
    if needle.is_empty() {
        return Some(0);
    }
    let h_lower = haystack.to_lowercase();
    let n_lower = needle.to_lowercase();
    h_lower.find(&n_lower)
}
