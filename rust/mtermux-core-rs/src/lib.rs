//! MTermux Rust Core — Memory-safe native algorithms linked statically into
//! `libmtermux-core.so` and `libmtermux-redirect.so`.

pub mod anim;
pub mod bootstrap_blob;
pub mod dpkg;
pub mod fs_utils;
pub mod geometry;
pub mod md5;
pub mod net_utils;
pub mod oklch;
pub mod power;
pub mod redirect;
pub mod security;
pub mod ssh;
pub mod ssh_net;
pub mod syntax;
pub mod vt_graphics;
pub mod vt_helpers;
pub mod vt_keys;

use std::ffi::{CStr, CString};
use std::os::raw::c_char;
use std::path::Path;
use std::slice;

fn into_c_string_ptr(s: String) -> *mut c_char {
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

#[inline]
unsafe fn c_str_or_empty<'a>(ptr: *const c_char) -> &'a str {
    if ptr.is_null() {
        ""
    } else {
        unsafe { CStr::from_ptr(ptr) }.to_str().unwrap_or("")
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

/// Evaluates a Material 3 Expressive animation curve (`0..=5`).
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_eval_anim_curve(curve_type: i32, raw_t: f32) -> f32 {
    anim::eval_anim_curve(curve_type, raw_t)
}

/// Computes `[clampedLeft, curW, scaleY]` for the Liquid Pill physics engine.
#[unsafe(no_mangle)]
#[allow(clippy::too_many_arguments)]
pub unsafe extern "C" fn mtermux_rs_compute_liquid_pill_step(
    raw_t: f32,
    moving_right: bool,
    start_left: f32,
    start_right: f32,
    end_left: f32,
    end_right: f32,
    live_outer_w: f32,
    live_tab_w: f32,
    min_pill_w: f32,
    out_xyz: *mut f32,
) {
    if out_xyz.is_null() {
        return;
    }
    let res = anim::compute_liquid_pill_step(
        raw_t,
        moving_right,
        start_left,
        start_right,
        end_left,
        end_right,
        live_outer_w,
        live_tab_w,
        min_pill_w,
    );
    unsafe {
        std::ptr::copy_nonoverlapping(res.as_ptr(), out_xyz, 3);
    }
}

/// Converts chmod octal/symbolic/bitmask into `octal\tsymbolic\tmask`. Caller frees via `mtermux_rs_free_string`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_convert_chmod_info(
    input_ptr: *const c_char,
    is_dir: bool,
    bit_mask_override: i32,
) -> *mut c_char {
    let input = unsafe { c_str_or_empty(input_ptr) };
    into_c_string_ptr(fs_utils::convert_chmod_info(input, is_dir, bit_mask_override))
}

/// Recursively computes `(total_bytes, file_count)` without following symlinks.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_calculate_dir_weight(
    dir_path_ptr: *const c_char,
    out_total_bytes: *mut i64,
    out_file_count: *mut i64,
) {
    let dir_path = unsafe { c_str_or_empty(dir_path_ptr) };
    let (bytes, files) = fs_utils::calculate_dir_weight(dir_path);
    if !out_total_bytes.is_null() {
        unsafe { *out_total_bytes = bytes };
    }
    if !out_file_count.is_null() {
        unsafe { *out_file_count = files };
    }
}

/// Discovers custom `.ttf`/`.otf` fonts in standard MTermux/Android directories.
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_discover_custom_fonts() -> *mut c_char {
    into_c_string_ptr(fs_utils::discover_custom_fonts())
}

/// Parses remote SFTP `@@PWD@@` / `@@E@@` output with O(N log N) HashSet dedup & sort.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_parse_sftp_listing(
    raw_out_ptr: *const c_char,
    raw_out_len: usize,
    initial_remote_dir_ptr: *const c_char,
    search_query_ptr: *const c_char,
) -> *mut c_char {
    let raw_out = if raw_out_ptr.is_null() || raw_out_len == 0 {
        std::borrow::Cow::Borrowed("")
    } else {
        let bytes = unsafe { slice::from_raw_parts(raw_out_ptr as *const u8, raw_out_len) };
        String::from_utf8_lossy(bytes)
    };
    let initial_dir = unsafe { c_str_or_empty(initial_remote_dir_ptr) };
    let query = unsafe { c_str_or_empty(search_query_ptr) };
    into_c_string_ptr(fs_utils::parse_sftp_listing(&raw_out, initial_dir, query))
}

/// Builds a sanitized SSH command string in Rust (blocking ProxyCommand/LocalCommand injection).
#[unsafe(no_mangle)]
#[allow(clippy::too_many_arguments)]
pub unsafe extern "C" fn mtermux_rs_build_ssh_command(
    askpass_prefix_ptr: *const c_char,
    host_ptr: *const c_char,
    port: i32,
    user_ptr: *const c_char,
    auth_type: i32,
    key_to_use_ptr: *const c_char,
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
) -> *mut c_char {
    let cmd = unsafe {
        ssh::build_ssh_command(
            c_str_or_empty(askpass_prefix_ptr),
            c_str_or_empty(host_ptr),
            port,
            c_str_or_empty(user_ptr),
            auth_type,
            c_str_or_empty(key_to_use_ptr),
            c_str_or_empty(local_fwds_ptr),
            c_str_or_empty(remote_fwds_ptr),
            c_str_or_empty(dynamic_port_ptr),
            c_str_or_empty(jump_host_ptr),
            keep_alive_sec,
            tunnel_only_n,
            compression,
            forward_agent,
            ipv4_only,
            c_str_or_empty(custom_flags_ptr),
            c_str_or_empty(startup_cmd_ptr),
        )
    };
    into_c_string_ptr(cmd)
}

/// Returns Unicode display width (`0`, `1`, or `2`) for a codepoint.
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_char_display_width(cp: u32) -> i32 {
    vt_helpers::char_display_width(cp)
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
    let fname = unsafe { c_str_or_empty(file_name_ptr) };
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

/// Zero-allocation rewriter of `com.termux/files`, `com.termux/cache`, and `com.termux` path segments.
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


// ============================================================================
// EcoCore Adaptive Power, VT Keys/Codepoint, Procedural Box-Drawing & Base64
// ============================================================================
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_power_set_background(in_background: bool) {
    power::set_background_mode(in_background);
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_power_is_background() -> bool {
    power::is_background_mode()
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_power_decide(
    in_background: bool,
    sync_output: bool,
    is_burst: bool,
    out_decision: *mut power::PowerDecision,
) {
    if out_decision.is_null() {
        return;
    }
    let dec = power::decide_power_policy(in_background, sync_output, is_burst);
    unsafe {
        *out_decision = dec;
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_is_word_char(cp: u32) -> bool {
    if cp <= 0x20 {
        return false;
    }
    if cp < 0x7F {
        let b = cp as u8;
        return b.is_ascii_alphanumeric()
            || matches!(
                b,
                b'_' | b'-' | b'.' | b'/' | b':' | b'~' | b'+' | b'@' | b'?' | b'=' | b'&'
            );
    }
    true
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_encode_key_event(
    key_code: i32,
    meta_state: i32,
    app_cursor: bool,
    out_buf: *mut u8,
    out_cap: usize,
) -> usize {
    if out_buf.is_null() || out_cap == 0 {
        return 0;
    }
    let out = unsafe { slice::from_raw_parts_mut(out_buf, out_cap) };
    vt_keys::encode_key_event(key_code, meta_state, app_cursor, out)
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_encode_codepoint(
    cp: u32,
    ctrl_down: bool,
    alt_down: bool,
    out_buf: *mut u8,
    out_cap: usize,
) -> usize {
    if out_buf.is_null() || out_cap == 0 {
        return 0;
    }
    let out = unsafe { slice::from_raw_parts_mut(out_buf, out_cap) };
    vt_keys::encode_codepoint(cp, ctrl_down, alt_down, out)
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_emit_box_or_block(cp: u32, out_rects_4: *mut u32) -> usize {
    if out_rects_4.is_null() {
        return 0;
    }
    let mut tmp = [0u32; 4];
    let n = vt_graphics::emit_box_or_block(cp, &mut tmp);
    let out = unsafe { slice::from_raw_parts_mut(out_rects_4, 4) };
    out[..n].copy_from_slice(&tmp[..n]);
    n
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_base64_decode(
    input_ptr: *const c_char,
    input_len: usize,
    out_len: *mut usize,
) -> *mut c_char {
    if !out_len.is_null() {
        unsafe { *out_len = 0 };
    }
    if input_ptr.is_null() || input_len == 0 {
        return into_c_string_ptr(String::new());
    }
    let bytes = unsafe { slice::from_raw_parts(input_ptr as *const u8, input_len) };
    let decoded = vt_helpers::base64_decode(bytes);
    if !out_len.is_null() {
        unsafe { *out_len = decoded.len() };
    }
    let s = String::from_utf8_lossy(&decoded).into_owned();
    into_c_string_ptr(s)
}


#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_ping_host_ms(
    host_ptr: *const c_char,
    port: i32,
    timeout_ms: i32,
) -> i32 {
    let host = if host_ptr.is_null() {
        ""
    } else {
        unsafe { CStr::from_ptr(host_ptr) }.to_str().unwrap_or("")
    };
    net_utils::ping_host_ms(host, port, timeout_ms)
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_encode_custom_key(
    label_ptr: *const c_char,
    ctrl: bool,
    alt: bool,
    app_cursor: bool,
    out_buf: *mut u8,
    out_cap: usize,
) -> usize {
    if label_ptr.is_null() || out_buf.is_null() || out_cap == 0 {
        return 0;
    }
    let label = unsafe { CStr::from_ptr(label_ptr) }.to_str().unwrap_or("");
    let bytes = vt_keys::encode_custom_key(label, ctrl, alt, app_cursor);
    let n = bytes.len().min(out_cap);
    let out = unsafe { slice::from_raw_parts_mut(out_buf, out_cap) };
    out[..n].copy_from_slice(&bytes[..n]);
    n
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_encode_sgr_mouse(
    button: i32,
    col: i32,
    row: i32,
    max_cols: i32,
    max_rows: i32,
    pressed: bool,
    out_buf: *mut u8,
    out_cap: usize,
) -> usize {
    if out_buf.is_null() || out_cap == 0 {
        return 0;
    }
    let out = unsafe { slice::from_raw_parts_mut(out_buf, out_cap) };
    vt_keys::encode_sgr_mouse(button, col, row, max_cols, max_rows, pressed, out)
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_list_local_dir(
    dir_path_ptr: *const c_char,
    show_hidden: bool,
    search_query_ptr: *const c_char,
    out_opened_ok: *mut bool,
    out_count: *mut usize,
) -> *mut c_char {
    let dir = if dir_path_ptr.is_null() {
        "/"
    } else {
        unsafe { CStr::from_ptr(dir_path_ptr) }.to_str().unwrap_or("/")
    };
    let q = if search_query_ptr.is_null() {
        ""
    } else {
        unsafe { CStr::from_ptr(search_query_ptr) }.to_str().unwrap_or("")
    };
    let (opened, count, tsv) = fs_utils::list_local_dir(dir, show_hidden, q);
    if !out_opened_ok.is_null() {
        unsafe { *out_opened_ok = opened };
    }
    if !out_count.is_null() {
        unsafe { *out_count = count };
    }
    into_c_string_ptr(tsv)
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_parse_local_stat_lines(
    raw_out_ptr: *const c_char,
    raw_out_len: usize,
    dir_path_ptr: *const c_char,
    search_query_ptr: *const c_char,
) -> *mut c_char {
    let raw = if raw_out_ptr.is_null() || raw_out_len == 0 {
        ""
    } else {
        let bytes = unsafe { slice::from_raw_parts(raw_out_ptr as *const u8, raw_out_len) };
        std::str::from_utf8(bytes).unwrap_or("")
    };
    let dir = if dir_path_ptr.is_null() {
        "/"
    } else {
        unsafe { CStr::from_ptr(dir_path_ptr) }.to_str().unwrap_or("/")
    };
    let q = if search_query_ptr.is_null() {
        ""
    } else {
        unsafe { CStr::from_ptr(search_query_ptr) }.to_str().unwrap_or("")
    };
    into_c_string_ptr(fs_utils::parse_local_stat_lines(raw, dir, q))
}


/// Sets Android Power Saver mode in EcoCore v2.
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_power_set_power_save(power_save: bool) {
    power::set_power_save_mode(power_save);
}

/// Records the latest monotonic timestamp (ms) of live PTY I/O activity for Smart EcoWake.
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_power_record_activity_ms(now_ms: i64) {
    power::record_pty_activity_ms(now_ms);
}

/// Returns true when Smart EcoWake should automatically release a held Partial WakeLock.
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_power_should_auto_release_wakelock(
    now_ms: i64,
    active_sessions: i32,
) -> bool {
    power::should_auto_release_wakelock(now_ms, active_sessions)
}

/// Pure Rust secure SSH private key stager (`0600`, LF-normalized).
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_stage_private_key_secure(
    raw_input_ptr: *const c_char,
) -> *mut c_char {
    let raw = unsafe { c_str_or_empty(raw_input_ptr) };
    into_c_string_ptr(ssh_net::stage_private_key_secure(raw))
}

/// Pure Rust TOCTOU-safe one-shot self-deleting AskPass environment prefix.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_create_one_shot_askpass_env(
    auth_type: i32,
    secret_ptr: *const c_char,
) -> *mut c_char {
    let secret = unsafe { c_str_or_empty(secret_ptr) };
    into_c_string_ptr(ssh_net::create_one_shot_askpass_env(auth_type, secret))
}

/// Pure Rust direct-argv OpenSSH / SFTP remote command runner (zero `sh -c`).
#[unsafe(no_mangle)]
#[allow(clippy::too_many_arguments)]
pub unsafe extern "C" fn mtermux_rs_run_remote_sftp_command(
    host_ptr: *const c_char,
    port: i32,
    user_ptr: *const c_char,
    auth_type: i32,
    secret_ptr: *const c_char,
    jump_host_ptr: *const c_char,
    remote_sh_ptr: *const c_char,
    out_ok: *mut bool,
) -> *mut c_char {
    let host = unsafe { c_str_or_empty(host_ptr) };
    let user = unsafe { c_str_or_empty(user_ptr) };
    let secret = unsafe { c_str_or_empty(secret_ptr) };
    let jump_host = unsafe { c_str_or_empty(jump_host_ptr) };
    let remote_sh = unsafe { c_str_or_empty(remote_sh_ptr) };
    let (ok, output) = ssh_net::run_remote_sftp_command(
        host, port, user, auth_type, secret, jump_host, remote_sh,
    );
    if !out_ok.is_null() {
        unsafe { *out_ok = ok };
    }
    into_c_string_ptr(output)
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
                assert_eq!((argb as u32) >> 24, 0xFF);
            }
        }
        let mono = oklch::generate_colorspec2026_palette(0xFF808080, 0);
        for &argb in &mono {
            let u = argb as u32;
            let (r, g, b) = ((u >> 16) & 0xFF, (u >> 8) & 0xFF, u & 0xFF);
            assert!((r as i32 - g as i32).abs() <= 1 && (g as i32 - b as i32).abs() <= 1);
        }
    }

    #[test]
    fn m3_loading_polygon_finite_and_bounded() {
        let mut coords = [0.0f32; geometry::M3_POLYGON_VERTICES * 2];
        geometry::compute_m3_loading_polygon(0.0, 0.5, false, 48.0, &mut coords);
        assert!(coords.iter().all(|v| v.is_finite() && v.abs() <= 60.0));
        for step in 0..12 {
            geometry::compute_m3_loading_polygon(step as f32 * 0.55, 1.0, true, 48.0, &mut coords);
            assert!(coords.iter().all(|v| v.is_finite() && v.abs() <= 70.0));
        }
    }

    #[test]
    fn anim_curves_and_liquid_pill() {
        for c in 0..=5 {
            assert!(anim::eval_anim_curve(c, 0.0).abs() < 1e-5);
            assert!(anim::eval_anim_curve(c, 0.5).is_finite());
            assert!((anim::eval_anim_curve(c, 1.0) - 1.0).abs() <= 0.05);
        }
        let step = anim::compute_liquid_pill_step(0.5, true, 0.0, 100.0, 100.0, 200.0, 300.0, 100.0, 40.0);
        assert!(step[0] >= 0.0 && step[1] >= 40.0 && (0.90..=1.04).contains(&step[2]));
    }

    #[test]
    fn chmod_and_sftp_listing_parser() {
        assert_eq!(fs_utils::convert_chmod_info("755", true, -1), "755\tdrwxr-xr-x\t493");
        assert_eq!(fs_utils::convert_chmod_info("-rw-r--r--", false, -1), "644\t-rw-r--r--\t420");
        assert_eq!(fs_utils::convert_chmod_info("", false, 0o600), "600\t-rw-------\t384");

        let raw = "@@PWD@@/home/dev\n\
@@E@@regular file|2048|1700000000|-rw-r--r--|b.txt\n\
@@E@@directory|4096|1700000001|drwxr-xr-x|src\n\
@@E@@regular file|2048|1700000000|-rw-r--r--|b.txt\n";
        let out = fs_utils::parse_sftp_listing(raw, "/", "");
        let lines: Vec<&str> = out.lines().collect();
        assert_eq!(lines[0], "OK");
        assert_eq!(lines[1], "/home/dev");
        assert_eq!(lines.len(), 4); // deduplicated!
        assert!(lines[2].starts_with("src\t/home/dev/src\t1\t0\t"));
        assert!(lines[3].starts_with("b.txt\t/home/dev/b.txt\t0\t2048\t"));
    }

    #[test]
    fn ssh_builder_blocks_injection() {
        let cmd = ssh::build_ssh_command(
            "",
            "--evil;rm -rf /",
            2222,
            "alice",
            1,
            "/home/key",
            "8080:80",
            "",
            "1080",
            "bastion",
            30,
            false,
            true,
            true,
            true,
            "-o ProxyCommand=evil -o LocalCommand=bad -v",
            "tmux attach",
        );
        assert!(!cmd.to_ascii_lowercase().contains("proxycommand"));
        assert!(!cmd.to_ascii_lowercase().contains("localcommand"));
        assert!(cmd.contains(" -p 2222"));
        assert!(cmd.contains(" -L '8080:127.0.0.1:80'"));
        assert!(cmd.contains(" -v") || cmd.contains(" '-v'"));
        assert!(cmd.contains(" -- 'alice@evilrm-rf/' 'tmux attach'"));
    }

    #[test]
    fn vt_helpers_wcwidth_and_osc() {
        assert_eq!(vt_helpers::char_display_width('A' as u32), 1);
        assert_eq!(vt_helpers::char_display_width(0x0301), 0); // combining acute
        assert_eq!(vt_helpers::char_display_width(0x4E2D), 2); // CJK '中'
        assert_eq!(vt_helpers::char_display_width(0x1F680), 2); // rocket emoji
        assert_eq!(vt_helpers::base64_decode(b"TVRlcm11eA=="), b"MTermux");
        assert!(vt_helpers::is_allowed_osc777_url("https://github.com/test"));
        assert!(!vt_helpers::is_allowed_osc777_url("file:///etc/passwd"));
        assert!(!vt_helpers::is_allowed_osc777_url("javascript:alert(1)"));
    }

    #[test]
    fn syntax_lexer_rust_and_json_and_xml() {
        let rust_code: Vec<u16> = "pub fn main() { let x = 0xFF; // hi\n }".encode_utf16().collect();
        let toks = syntax::tokenize_code_syntax_utf16(&rust_code, "main.rs");
        assert!(toks.len() >= 15 && toks.len() % 3 == 0);
        assert_eq!(&toks[0..3], &[0, 3, 1]);
        assert_eq!(&toks[3..6], &[4, 6, 1]);

        let json_code: Vec<u16> = "{\"host\": \"127.0.0.1\", \"port\": 22}".encode_utf16().collect();
        let jtoks = syntax::tokenize_code_syntax_utf16(&json_code, "config.json");
        assert_eq!(jtoks[2], 7);
        assert_eq!(jtoks[5], 2);

        let xml_code: Vec<u16> = "<Server host=\"a\"><!-- c --></Server>".encode_utf16().collect();
        let xtoks = syntax::tokenize_code_syntax_utf16(&xml_code, "sites.xml");
        assert!(xtoks.chunks(3).any(|c| c[2] == 7));
        assert!(xtoks.chunks(3).any(|c| c[2] == 3));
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
";
        let tsv = dpkg::parse_dpkg_status(status);
        let lines: Vec<&str> = tsv.lines().collect();
        assert_eq!(lines.len(), 2);
        assert!(lines[0].starts_with("ripgrep\t"));
        assert!(lines[1].starts_with("bash\t"));
    }

    #[test]
    fn ssh_parser_and_filezilla_and_escaping() {
        let parsed = ssh::parse_ssh_command("ssh -p 2222 -L 8080:80 -C -N alice@example.com");
        let fields: Vec<&str> = parsed.split('\t').collect();
        assert_eq!(fields[0], "example.com");
        assert_eq!(fields[1], "2222");
        assert_eq!(fields[2], "alice");
        assert_eq!(fields[3], "8080:127.0.0.1:80");
        assert_eq!(ssh::shell_escape_single("a'b"), "'a'\\''b'");
        assert_eq!(ssh::sanitize_target_token("--evil;rm -rf"), "evilrm-rf");
        let xml = "<FileZilla3><Servers><Server><Host>10.0.0.5</Host><Port>2200</Port><User>dev</User><Name>Prod</Name></Server></Servers></FileZilla3>";
        assert_eq!(ssh::parse_filezilla_xml_raw(xml), "Prod\t10.0.0.5\t2200\tdev\t\t\n");
    }

    #[test]
    fn redirect_paths_container_dirs_and_elf_patcher() {
        assert!(redirect::is_container_parent_dir("/data/data/com.mtermux/file/usr/"));
        assert!(!redirect::is_container_parent_dir("/data/data/com.mtermux/file/usr/bin"));
        assert_eq!(
            redirect::rewrite_termux_path_segments("/data/data/com.termux/files/usr/bin/bash"),
            Some("/data/data/com.mtermux/file/usr/bin/bash".to_string())
        );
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
        assert_eq!(
            security::sanitize_osc_url("https://example.com/\x1b]52;c;abc\x07ok"),
            Some("https://example.com/]52;c;abcok".to_string())
        );
        assert_eq!(security::base64_encode(b"MTermux"), "TVRlcm11eA==");
        assert_eq!(security::search_text_case_insensitive("Hello MTermux!", "mtermux"), Some(6));
    }

    #[test]
    fn ecocore_power_governor_policies() {
        let fg_idle = power::decide_power_policy(false, false, false);
        assert_eq!(fg_idle.poll_timeout_ms, -1); // 0 Hz idle wakeup!
        assert_eq!(fg_idle.nice_level, 0);
        assert_eq!(fg_idle.notify_ui, 1);

        let fg_burst = power::decide_power_policy(false, false, true);
        assert_eq!(fg_burst.nice_level, -12);
        assert_eq!(fg_burst.max_drain_batches, 6);

        let bg = power::decide_power_policy(true, false, true);
        assert_eq!(bg.poll_timeout_ms, -1);
        assert_eq!(bg.nice_level, 10);
        assert_eq!(bg.max_drain_batches, 12);
        assert_eq!(bg.notify_ui, 0);
    }

    #[test]
    fn vt_keys_and_box_graphics() {
        let mut buf = [0u8; 32];
        let n = vt_keys::encode_key_event(19, 0, true, &mut buf); // DPAD_UP + appCursor
        assert_eq!(&buf[..n], b"\x1bOA");
        let n2 = vt_keys::encode_key_event(61, 1, false, &mut buf); // Shift+Tab
        assert_eq!(&buf[..n2], b"\x1b[Z");
        let n3 = vt_keys::encode_codepoint(b'c' as u32, true, false, &mut buf); // Ctrl+C
        assert_eq!(&buf[..n3], &[3u8]);

        let mut rects = [0u32; 4];
        assert_eq!(vt_graphics::emit_box_or_block(0x2588, &mut rects), 1); // █
        assert_eq!(vt_graphics::emit_box_or_block(0x2554, &mut rects), 4); // ╔ double corner
        assert_eq!(vt_graphics::emit_box_or_block(0x2599, &mut rects), 2); // ▙ quadrant
        assert_eq!(vt_graphics::emit_box_or_block(b'A' as u32, &mut rects), 0);
    }

    #[test]
    fn custom_keys_mouse_and_local_dir() {
        assert_eq!(vt_keys::encode_custom_key("CTRL+c", false, false, false), vec![3u8]);
        assert_eq!(vt_keys::encode_custom_key("ALT+BKSP", false, false, false), b"\x1b\x7f");
        assert_eq!(vt_keys::encode_custom_key("UP", false, false, true), b"\x1bOA");
        assert_eq!(vt_keys::encode_custom_key("ls\\n", false, false, false), b"ls\r");

        let mut mbuf = [0u8; 48];
        let mn = vt_keys::encode_sgr_mouse(0, 10, 5, 80, 24, true, &mut mbuf);
        assert_eq!(&mbuf[..mn], b"\x1b[<0;10;5M");

        let (ok, cnt, tsv) = fs_utils::list_local_dir("src", false, "lib");
        assert!(ok && cnt >= 1 && tsv.contains("lib.rs"));

        let raw = "@@E@@file|10|1700000000|-rw-r--r--|a.txt\n@@E@@file|20|1700000001|-rw-r--r--|a.txt\n@@E@@directory|4096|1700000002|drwxr-xr-x|bin\n";
        let parsed = fs_utils::parse_local_stat_lines(raw, "/data", "");
        let lines: Vec<_> = parsed.lines().collect();
        assert_eq!(lines.len(), 2);
        assert!(lines[0].starts_with("bin\t/data/bin\t1\t"));
        assert!(lines[1].starts_with("a.txt\t/data/a.txt\t0\t"));
    }

    #[test]
    fn ecocore_v2_power_saver_and_ecowake() {
        power::set_power_save_mode(true);
        let ultra = power::decide_power_policy(true, true, true);
        assert_eq!(ultra.nice_level, 15);
        assert_eq!(ultra.max_drain_batches, 16);
        assert_eq!(ultra.poll_timeout_ms, 120);
        assert_eq!(ultra.notify_ui, 0);

        let fg_saver = power::decide_power_policy(false, false, false);
        assert_eq!(fg_saver.nice_level, 2);

        // Smart EcoWake idle auto-release
        power::set_background_mode(true);
        power::record_pty_activity_ms(1_000);
        assert!(power::should_auto_release_wakelock(2_000, 0)); // 0 sessions -> drop
        assert!(!power::should_auto_release_wakelock(1_000 + 4 * 60 * 1000, 1)); // 4 min < 5 min
        assert!(power::should_auto_release_wakelock(1_000 + 5 * 60 * 1000, 1)); // 5 min in Power Saver -> drop

        power::set_power_save_mode(false);
        assert!(!power::should_auto_release_wakelock(1_000 + 9 * 60 * 1000, 1)); // 9 min < 10 min
        assert!(power::should_auto_release_wakelock(1_000 + 10 * 60 * 1000, 1)); // 10 min normal -> drop

        power::set_background_mode(false);
        assert!(!power::should_auto_release_wakelock(1_000 + 30 * 60 * 1000, 1)); // foreground -> keep
    }

    #[test]
    fn ssh_net_guards_and_askpass_filters() {
        assert_eq!(ssh_net::create_one_shot_askpass_env(1, "secret"), "");
        assert_eq!(ssh_net::create_one_shot_askpass_env(0, ""), "");
        assert_eq!(
            ssh_net::create_one_shot_askpass_env(0, "-----BEGIN OPENSSH PRIVATE KEY-----"),
            ""
        );
        let (ok, msg) = ssh_net::run_remote_sftp_command(
            "example.com",
            22,
            "root",
            0,
            "",
            "",
            "pwd",
        );
        assert!(!ok && !msg.is_empty());
    }

    #[test]
    fn hypernet_rfc8305_and_hyperssh_2026() {
        use std::net::{IpAddr, Ipv4Addr, Ipv6Addr, SocketAddr};

        let addrs = vec![
            SocketAddr::new(IpAddr::V6(Ipv6Addr::LOCALHOST), 22),
            SocketAddr::new(IpAddr::V6(Ipv6Addr::new(0x2001, 0xdb8, 0, 0, 0, 0, 0, 1)), 22),
            SocketAddr::new(IpAddr::V4(Ipv4Addr::LOCALHOST), 22),
            SocketAddr::new(IpAddr::V4(Ipv4Addr::new(10, 0, 0, 1)), 22),
            SocketAddr::new(IpAddr::V4(Ipv4Addr::LOCALHOST), 22), // duplicate
        ];
        let interleaved = net_utils::interleave_rfc8305(addrs);
        assert_eq!(interleaved.len(), 4);
        assert!(interleaved[0].is_ipv6());
        assert!(interleaved[1].is_ipv4());
        assert!(interleaved[2].is_ipv6());
        assert!(interleaved[3].is_ipv4());

        // Android 108-byte sun_path safety & determinism
        let mux1 = ssh_net::compute_mux_socket_path("dev", "very-long-hostname.production.internal.example.com", 2222, "bastion.example.com");
        let mux2 = ssh_net::compute_mux_socket_path("dev", "very-long-hostname.production.internal.example.com", 2222, "bastion.example.com");
        assert_eq!(mux1, mux2);
        assert!(mux1.to_string_lossy().len() < 100);

        // Self-healing error classification
        assert!(ssh_net::is_transient_mux_or_net_error("Control socket connect(/tmp/.mx_1): Connection refused"));
        assert!(ssh_net::is_transient_mux_or_net_error("client_loop: send disconnect: Broken pipe"));
        assert!(!ssh_net::is_transient_mux_or_net_error("Permission denied (publickey)."));
        assert!(!ssh_net::is_transient_mux_or_net_error("Host key verification failed."));

        // IPv6-native SSH command parser & hardened builder
        let parsed_v6 = ssh::parse_ssh_command("ssh dev@[2001:db8::1]:2222");
        let f: Vec<&str> = parsed_v6.split('\t').collect();
        assert_eq!(f[0], "2001:db8::1");
        assert_eq!(f[1], "2222");
        assert_eq!(f[2], "dev");

        let built = ssh::build_ssh_command(
            "", "2001:db8::1", 2222, "dev", 1, "/home/k",
            "8080:80", "", "", "", 15, true, false, false, false,
            "-o RemoteCommand=evil -o KnownHostsCommand=bad", ""
        );
        assert!(built.contains("IdentitiesOnly=yes"));
        assert!(built.contains("ExitOnForwardFailure=yes"));
        assert!(built.contains("TCPKeepAlive=yes"));
        assert!(built.contains("IPQoS=lowdelay"));
        assert!(!built.to_ascii_lowercase().contains("remotecommand"));
        assert!(!built.to_ascii_lowercase().contains("knownhostscommand"));
    }
}
