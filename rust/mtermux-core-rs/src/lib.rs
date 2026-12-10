//! MTermux Rust Core — Memory-safe native algorithms linked statically into
//! `libmtermux-core.so` and `libmtermux-redirect.so`.

pub mod dpkg;
pub mod geometry;
pub mod md5;
pub mod oklch;
pub mod redirect;
pub mod security;
pub mod ssh;
pub mod syntax;

use std::ffi::{CStr, CString};
use std::os::raw::c_char;
use std::path::Path;
use std::slice;

fn into_c_string_ptr(s: String) -> *mut c_char {
    // Strip interior NULs defensively before creating CString
    let clean = if s.as_bytes().contains(&0) {
        s.replace('\0', "")
    } else {
        s
    };
    match CString::new(clean) {
        Ok(cs) => cs.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

/// Frees a heap string returned by any `mtermux_rs_*` function.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_free_string(ptr: *mut c_char) {
    if !ptr.is_null() {
        unsafe {
            let _ = CString::from_raw(ptr);
        }
    }
}

/// Frees an `i32` array returned by `mtermux_rs_tokenize_code_syntax`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_free_i32_array(ptr: *mut i32, len: usize) {
    if !ptr.is_null() && len > 0 {
        unsafe {
            let _ = Vec::from_raw_parts(ptr, len, len);
        }
    }
}

/// Generates 14 ARGB Material 3 ColorSpec 2026 OKLCH tokens into `out_tokens[0..14]`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_generate_colorspec2026_palette(
    seed_argb: u32,
    style_index: i32,
    out_tokens: *mut i32,
) {
    if out_tokens.is_null() {
        return;
    }
    let tokens = oklch::generate_colorspec2026_palette(seed_argb, style_index);
    unsafe {
        std::ptr::copy_nonoverlapping(tokens.as_ptr(), out_tokens, 14);
    }
}

/// Computes 120 (x, y) pairs (240 floats) for the Material 3 Expressive LoadingIndicator polygon.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_compute_m3_loading_polygon(
    phase: f32,
    pull_progress: f32,
    is_refreshing: bool,
    radius_px: f32,
    out_coords: *mut f32,
) {
    if out_coords.is_null() {
        return;
    }
    let mut coords = [0.0f32; geometry::M3_POLYGON_VERTICES * 2];
    geometry::compute_m3_loading_polygon(phase, pull_progress, is_refreshing, radius_px, &mut coords);
    unsafe {
        std::ptr::copy_nonoverlapping(coords.as_ptr(), out_coords, coords.len());
    }
}

/// Tokenizes UTF-16 source code into packed `[start, end, category]` triples.
/// Caller must free the returned buffer with `mtermux_rs_free_i32_array(ptr, *out_len)`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_tokenize_code_syntax(
    chars_ptr: *const u16,
    chars_len: usize,
    file_name_ptr: *const c_char,
    out_len: *mut usize,
) -> *mut i32 {
    if !out_len.is_null() {
        unsafe { *out_len = 0 };
    }
    if chars_ptr.is_null() || chars_len == 0 || out_len.is_null() {
        return std::ptr::null_mut();
    }
    let chars = unsafe { slice::from_raw_parts(chars_ptr, chars_len) };
    let fname = if file_name_ptr.is_null() {
        ""
    } else {
        unsafe { CStr::from_ptr(file_name_ptr) }.to_str().unwrap_or("")
    };
    let mut vec = syntax::tokenize_code_syntax_utf16(chars, fname);
    vec.shrink_to_fit();
    let len = vec.len();
    if len == 0 {
        return std::ptr::null_mut();
    }
    let ptr = vec.as_mut_ptr();
    std::mem::forget(vec);
    unsafe { *out_len = len };
    ptr
}

/// Computes lowercase 32-char RFC 1321 MD5 hex digest for a regular file (does not follow symlinks).
/// Writes 32 bytes + NUL terminator into `out_hex` (`>= 33` bytes). Returns `true` on success.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_md5_file_hex(
    path_ptr: *const c_char,
    out_hex: *mut c_char,
) -> bool {
    if path_ptr.is_null() || out_hex.is_null() {
        return false;
    }
    let path_str = match unsafe { CStr::from_ptr(path_ptr) }.to_str() {
        Ok(s) => s,
        Err(_) => return false,
    };
    let Some(hex) = md5::md5_file_hex(Path::new(path_str)) else {
        return false;
    };
    if hex.len() != 32 {
        return false;
    }
    unsafe {
        std::ptr::copy_nonoverlapping(hex.as_ptr() as *const c_char, out_hex, 32);
        *out_hex.add(32) = 0;
    }
    true
}

/// Parses `dpkg/status` text and returns sorted TSV lines. Caller frees via `mtermux_rs_free_string`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_parse_dpkg_status(
    content_ptr: *const c_char,
    content_len: usize,
) -> *mut c_char {
    if content_ptr.is_null() || content_len == 0 {
        return into_c_string_ptr(String::new());
    }
    let bytes = unsafe { slice::from_raw_parts(content_ptr as *const u8, content_len) };
    let text = String::from_utf8_lossy(bytes);
    into_c_string_ptr(dpkg::parse_dpkg_status(&text))
}

/// Parses a raw `ssh ...` command into a 13-field TSV string. Caller frees via `mtermux_rs_free_string`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_parse_ssh_command(raw_cmd_ptr: *const c_char) -> *mut c_char {
    if raw_cmd_ptr.is_null() {
        return into_c_string_ptr(String::new());
    }
    let raw = unsafe { CStr::from_ptr(raw_cmd_ptr) }.to_string_lossy();
    into_c_string_ptr(ssh::parse_ssh_command(&raw))
}

/// Parses FileZilla XML `<Server>` blocks into raw 6-field TSV lines. Caller frees via `mtermux_rs_free_string`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_parse_filezilla_xml_raw(xml_ptr: *const c_char) -> *mut c_char {
    if xml_ptr.is_null() {
        return into_c_string_ptr(String::new());
    }
    let xml = unsafe { CStr::from_ptr(xml_ptr) }.to_string_lossy();
    into_c_string_ptr(ssh::parse_filezilla_xml_raw(&xml))
}

/// Returns `true` if `path` is a container prefix directory (e.g. `/data/data/com.mtermux/file/usr`).
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_is_container_parent_dir(path_ptr: *const c_char) -> bool {
    if path_ptr.is_null() {
        return false;
    }
    let path = unsafe { CStr::from_ptr(path_ptr) }.to_string_lossy();
    redirect::is_container_parent_dir(&path)
}

/// Rewrites `com.termux/files`, `com.termux/cache`, and `com.termux` path segments into `out_buf`.
/// Returns `true` if rewritten into `out_buf`, or `false` if no rewrite was needed or buffer too small.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_rewrite_termux_path(
    in_ptr: *const c_char,
    out_buf: *mut c_char,
    out_cap: usize,
) -> bool {
    if in_ptr.is_null() || out_buf.is_null() || out_cap < 2 {
        return false;
    }
    let input_bytes = unsafe { CStr::from_ptr(in_ptr) }.to_bytes();
    let out_slice = unsafe { slice::from_raw_parts_mut(out_buf as *mut u8, out_cap) };
    redirect::rewrite_termux_path_into(input_bytes, out_slice).is_some()
}

/// In-place 16-byte ELF/shebang binary patcher. Returns `true` if any bytes were modified.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_replace_all_16(
    data_ptr: *mut u8,
    data_len: usize,
    old_tok_ptr: *const u8,
    new_tok_ptr: *const u8,
) -> bool {
    if data_ptr.is_null() || old_tok_ptr.is_null() || new_tok_ptr.is_null() || data_len < 16 {
        return false;
    }
    let data = unsafe { slice::from_raw_parts_mut(data_ptr, data_len) };
    let old_tok: &[u8; 16] = unsafe { &*(old_tok_ptr as *const [u8; 16]) };
    let new_tok: &[u8; 16] = unsafe { &*(new_tok_ptr as *const [u8; 16]) };
    redirect::replace_all_16(data, old_tok, new_tok)
}

/// Returns `true` if `entry` is a safe relative ZIP archive path (no Zip-Slip traversal).
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_is_safe_zip_entry(entry_ptr: *const c_char) -> bool {
    if entry_ptr.is_null() {
        return false;
    }
    let entry = unsafe { CStr::from_ptr(entry_ptr) }.to_string_lossy();
    security::is_safe_zip_entry(&entry)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn md5_rfc1321_vectors() {
        assert_eq!(md5::md5_hex(b""), "d41d8cd98f00b204e9800998ecf8427e");
        assert_eq!(md5::md5_hex(b"a"), "0cc175b9c0f1b6a831c399e269772661");
        assert_eq!(md5::md5_hex(b"abc"), "900150983cd24fb0d6963f7d28e17f72");
        assert_eq!(
            md5::md5_hex(b"message digest"),
            "f96b697d7cb7938d525a2f31aaf161d0"
        );
        assert_eq!(
            md5::md5_hex(b"abcdefghijklmnopqrstuvwxyz"),
            "c3fcd3d76192e4007dfb496cca67e13b"
        );
        assert_eq!(
            md5::md5_hex(b"12345678901234567890123456789012345678901234567890123456789012345678901234567890"),
            "57edf4a22be3c955ac49da2e2107b67a"
        );
    }

    #[test]
    fn oklch_palette_all_styles_and_monochrome() {
        for style in 0..=3 {
            let palette = oklch::generate_colorspec2026_palette(0xFF4285F4, style);
            assert_eq!(palette.len(), 14);
            for &argb in &palette {
                assert_eq!((argb as u32) >> 24, 0xFF, "alpha must be opaque");
            }
        }
        // Monochrome seed must produce neutral grays (R == G == B)
        let mono = oklch::generate_colorspec2026_palette(0xFF808080, 0);
        for &argb in &mono {
            let u = argb as u32;
            let r = (u >> 16) & 0xFF;
            let g = (u >> 8) & 0xFF;
            let b = u & 0xFF;
            assert!((r as i32 - g as i32).abs() <= 1 && (g as i32 - b as i32).abs() <= 1);
        }
    }

    #[test]
    fn m3_loading_polygon_finite_and_bounded() {
        let mut coords = [0.0f32; geometry::M3_POLYGON_VERTICES * 2];
        geometry::compute_m3_loading_polygon(0.0, 0.5, false, 48.0, &mut coords);
        for &v in &coords {
            assert!(v.is_finite());
            assert!(v.abs() <= 60.0);
        }
        for step in 0..12 {
            geometry::compute_m3_loading_polygon(step as f32 * 0.55, 1.0, true, 48.0, &mut coords);
            for &v in &coords {
                assert!(v.is_finite());
                assert!(v.abs() <= 70.0);
            }
        }
    }

    #[test]
    fn syntax_lexer_rust_and_json_and_xml() {
        let rust_code: Vec<u16> = "pub fn main() { let x = 0xFF; // hi\n }".encode_utf16().collect();
        let toks = syntax::tokenize_code_syntax_utf16(&rust_code, "main.rs");
        assert!(toks.len() >= 15);
        assert_eq!(toks.len() % 3, 0);
        // `pub` -> keyword (1)
        assert_eq!(&toks[0..3], &[0, 3, 1]);
        // `fn` -> keyword (1)
        assert_eq!(&toks[3..6], &[4, 6, 1]);

        let json_code: Vec<u16> = "{\"host\": \"127.0.0.1\", \"port\": 22}".encode_utf16().collect();
        let jtoks = syntax::tokenize_code_syntax_utf16(&json_code, "config.json");
        // `"host"` followed by `:` -> category 7
        assert_eq!(jtoks[2], 7);
        // `"127.0.0.1"` -> string category 2
        assert_eq!(jtoks[5], 2);

        let xml_code: Vec<u16> = "<Server host=\"a\"><!-- c --></Server>".encode_utf16().collect();
        let xtoks = syntax::tokenize_code_syntax_utf16(&xml_code, "sites.xml");
        assert!(xtoks.chunks(3).any(|c| c[2] == 7)); // tag
        assert!(xtoks.chunks(3).any(|c| c[2] == 3)); // comment
    }

    #[test]
    fn dpkg_status_parser_sorts_user_before_core() {
        let status = "\
Package: bash
Status: install ok installed
Essential: yes
Installed-Size: 1200
Version: 5.3.0
Description: GNU Bourne Again SHell

Package: ripgrep
Status: install ok installed
Priority: optional
Installed-Size: 4500
Version: 14.1.1
Description: Fast grep alternative

Package: removed-pkg
Status: deinstall ok config-files
Version: 1.0
Description: Not installed
";
        let tsv = dpkg::parse_dpkg_status(status);
        let lines: Vec<&str> = tsv.lines().collect();
        assert_eq!(lines.len(), 2);
        assert!(lines[0].starts_with("ripgrep\t14.1.1\t4500\tFast grep alternative\t0"));
        assert!(lines[1].starts_with("bash\t5.3.0\t1200\tGNU Bourne Again SHell\t1"));
    }

    #[test]
    fn ssh_parser_and_filezilla_and_escaping() {
        let parsed = ssh::parse_ssh_command("ssh -p 2222 -L 8080:80 -C -N alice@example.com");
        let fields: Vec<&str> = parsed.split('\t').collect();
        assert_eq!(fields[0], "example.com");
        assert_eq!(fields[1], "2222");
        assert_eq!(fields[2], "alice");
        assert_eq!(fields[3], "8080:127.0.0.1:80");
        assert_eq!(fields[8], "1"); // -N
        assert_eq!(fields[9], "1"); // -C

        assert_eq!(ssh::shell_escape_single("a'b"), "'a'\\''b'");
        assert_eq!(ssh::sanitize_target_token("--evil;rm -rf"), "evilrm-rf");

        let xml = "<FileZilla3><Servers><Server><Host>10.0.0.5</Host><Port>2200</Port><User>dev</User><Name>Prod</Name></Server></Servers></FileZilla3>";
        let fz = ssh::parse_filezilla_xml_raw(xml);
        assert_eq!(fz, "Prod\t10.0.0.5\t2200\tdev\t\t\n");
    }

    #[test]
    fn redirect_paths_container_dirs_and_elf_patcher() {
        assert!(redirect::is_container_parent_dir("/data/data/com.mtermux/file/usr/"));
        assert!(redirect::is_container_parent_dir("./data/data/com.mtermux"));
        assert!(!redirect::is_container_parent_dir("/data/data/com.mtermux/file/usr/bin"));

        assert_eq!(
            redirect::rewrite_termux_path_segments("/data/data/com.termux/files/usr/bin/bash"),
            Some("/data/data/com.mtermux/file/usr/bin/bash".to_string())
        );
        assert_eq!(
            redirect::rewrite_termux_path_segments("/data/data/com.termux/cache/apt"),
            Some("/data/data/com.mtermux/cach/apt".to_string())
        );
        assert_eq!(
            redirect::rewrite_termux_path_segments("/data/data/com.termux"),
            Some("/data/data/com.mtermux".to_string())
        );
        assert_eq!(redirect::rewrite_termux_path_segments("/etc/hosts"), None);

        let mut blob = b"\x7fELF/data/data/com.termux/files/usr/lib\0/data/data/com.termux/cache/x".to_vec();
        assert!(redirect::replace_all_16(&mut blob, redirect::OLD_FILES_16, redirect::NEW_FILES_16));
        assert!(redirect::replace_all_16(&mut blob, redirect::OLD_CACHE_16, redirect::NEW_CACHE_16));
        assert_eq!(
            blob,
            b"\x7fELF/data/data/com.mtermux/file/usr/lib\0/data/data/com.mtermux/cach/x"
        );
    }

    #[test]
    fn security_zip_slip_osc_base64_and_search() {
        assert!(security::is_safe_zip_entry("usr/bin/bash"));
        assert!(!security::is_safe_zip_entry("../evil"));
        assert!(!security::is_safe_zip_entry("usr/../../etc/passwd"));
        assert!(!security::is_safe_zip_entry("/etc/passwd"));
        assert!(!security::is_safe_zip_entry("a\\b"));

        assert_eq!(
            security::sanitize_osc_url("https://example.com/\x1b]52;c;abc\x07ok"),
            Some("https://example.com/]52;c;abcok".to_string())
        );
        assert_eq!(security::sanitize_osc_url("\x07\x1b"), None);

        assert_eq!(security::base64_encode(b""), "");
        assert_eq!(security::base64_encode(b"f"), "Zg==");
        assert_eq!(security::base64_encode(b"fo"), "Zm8=");
        assert_eq!(security::base64_encode(b"foo"), "Zm9v");
        assert_eq!(security::base64_encode(b"MTermux"), "TVRlcm11eA==");

        assert_eq!(security::search_text_case_insensitive("Hello MTermux!", "mtermux"), Some(6));
        assert_eq!(security::search_text_case_insensitive("Hello", "xyz"), None);
    }
}
