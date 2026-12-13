//! MTermux Rust Core — Memory-safe native algorithms linked statically into
//! `libmtermux-core.so` and `libmtermux-redirect.so`.

pub mod anim;
pub mod app_logic;
pub mod bootstrap_blob;
pub mod bootstrap_installer;
pub mod deflate;
pub mod dpkg;
pub mod fs_utils;
pub mod geometry;
pub mod i18n;
pub mod icons;
pub mod jni_bridge;
pub mod md5;
pub mod net_utils;
pub mod oklch;
pub mod power;
pub mod redirect;
pub mod root_daemon;
pub mod security;
pub mod ssh;
pub mod ssh_net;
pub mod svg;
pub mod syntax;
pub mod vt_core;
pub mod vt_engine;
pub mod session_mgr;
pub mod vt_graphics;
pub mod vt_helpers;
pub mod vt_keys;

use std::ffi::{CStr, CString};
use std::os::raw::c_char;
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

/// Generates 14 ARGB Material 3 OKLCH OKLCH tokens into `out_tokens[0..14]`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_generate_theme_palette(
    seed_argb: u32,
    style_index: i32,
    out_tokens: *mut i32,
) {
    if out_tokens.is_null() {
        return;
    }
    let tokens = oklch::generate_theme_palette(seed_argb, style_index);
    unsafe {
        std::ptr::copy_nonoverlapping(tokens.as_ptr(), out_tokens, 14);
    }
}

/// Computes 120 (x, y) pairs (240 floats) for the Material 3 LoadingIndicator polygon.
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

/// Evaluates a Material 3 animation curve (`0..=5`).
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_eval_anim_curve(curve_type: i32, raw_t: f32) -> f32 {
    anim::eval_anim_curve(curve_type, raw_t)
}

/// Computes `[clampedLeft, curW, scaleY]` for the tab pill physics engine.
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

/// Parses a raw `ssh ...` command into a 13-field TSV string. Caller frees via `mtermux_rs_free_string`.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_parse_ssh_command(raw_cmd_ptr: *const c_char) -> *mut c_char {
    if raw_cmd_ptr.is_null() {
        return into_c_string_ptr(String::new());
    }
    let raw = unsafe { CStr::from_ptr(raw_cmd_ptr) }.to_string_lossy();
    into_c_string_ptr(ssh::parse_ssh_command(&raw))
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

// ============================================================================
// power policy Adaptive Power, VT Keys/Codepoint, Procedural Box-Drawing & Base64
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

/// Sets Android Power Saver mode in power policy.
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_power_set_power_save(power_save: bool) {
    power::set_power_save_mode(power_save);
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

/// Executes a shell command in the persistent Rust root daemon (`OK\n<stdout>` or `ERR\n<stdout>`).
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_exec_root_shell(
    shell_cmd_ptr: *const c_char,
    timeout_ms: i32,
) -> *mut c_char {
    let cmd = unsafe { c_str_or_empty(shell_cmd_ptr) };
    let (ok, out) = root_daemon::exec_root_shell_command(cmd, timeout_ms);
    let prefix = if ok { "OK\n" } else { "ERR\n" };
    into_c_string_ptr(format!("{prefix}{out}"))
}

/// Zero-allocation static binary-search UI localization lookup (RU/UK/EN/DE/ES/FR/PL/PT/TR/ZH).
#[unsafe(no_mangle)]
pub unsafe extern "C" fn mtermux_rs_translate_ui(
    lang_ptr: *const c_char,
    ru_ptr: *const c_char,
    en_ptr: *const c_char,
) -> *mut c_char {
    let lang = unsafe { c_str_or_empty(lang_ptr) };
    let ru = unsafe { c_str_or_empty(ru_ptr) };
    let en = unsafe { c_str_or_empty(en_ptr) };
    into_c_string_ptr(i18n::translate_ui(lang, ru, en))
}

/// Checks whether the current process is `dpkg` / `dpkg-*` via `/proc/self/comm`.
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_is_dpkg_process() -> bool {
    redirect::is_dpkg_process()
}

/// Reads `<prefix>/var/lib/dpkg/status` and returns parsed TSV package rows.
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_get_installed_packages(prefix_ptr: *const c_char) -> *mut c_char {
    let prefix = unsafe { c_str_or_empty(prefix_ptr) };
    into_c_string_ptr(dpkg::get_installed_packages_from_prefix(prefix))
}

/// Lists a remote SFTP directory via SSH in a single pass and parses entries.
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_list_remote_sftp_dir(
    host_ptr: *const c_char,
    port: i32,
    user_ptr: *const c_char,
    auth_type: i32,
    secret_ptr: *const c_char,
    jump_host_ptr: *const c_char,
    remote_dir_ptr: *const c_char,
    show_hidden: bool,
    search_query_ptr: *const c_char,
) -> *mut c_char {
    let out = ssh_net::list_remote_sftp_dir(
        unsafe { c_str_or_empty(host_ptr) },
        port,
        unsafe { c_str_or_empty(user_ptr) },
        auth_type,
        unsafe { c_str_or_empty(secret_ptr) },
        unsafe { c_str_or_empty(jump_host_ptr) },
        unsafe { c_str_or_empty(remote_dir_ptr) },
        show_hidden,
        unsafe { c_str_or_empty(search_query_ptr) },
    );
    into_c_string_ptr(out)
}

/// Stages a private key or parses a FileZilla XML export and stages all referenced keys.
#[unsafe(no_mangle)]
pub extern "C" fn mtermux_rs_stage_key_or_parse_filezilla(
    input_ptr: *const c_char,
    is_filezilla_xml: bool,
) -> *mut c_char {
    let out = ssh_net::stage_key_or_parse_filezilla(unsafe { c_str_or_empty(input_ptr) }, is_filezilla_xml);
    into_c_string_ptr(out)
}

// ============================================================================
// Opaque Rust VT100/xterm Terminal Engine FFI (`vt_engine.rs`)
// ============================================================================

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
            let palette = oklch::generate_theme_palette(0xFF4285F4, style);
            assert_eq!(palette.len(), 14);
            for &argb in &palette {
                assert_eq!((argb as u32) >> 24, 0xFF);
            }
        }
        let mono = oklch::generate_theme_palette(0xFF808080, 0);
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
        assert!(toks.len() >= 15 && toks.len().is_multiple_of(3));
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
    fn power_governor_policies() {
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
    fn power_saver_and_idle_wakelock() {
        power::set_power_save_mode(true);
        let ultra = power::decide_power_policy(true, true, true);
        assert_eq!(ultra.nice_level, 15);
        assert_eq!(ultra.max_drain_batches, 16);
        assert_eq!(ultra.poll_timeout_ms, 120);
        assert_eq!(ultra.notify_ui, 0);

        let fg_saver = power::decide_power_policy(false, false, false);
        assert_eq!(fg_saver.nice_level, 2);

        // idle WakeLock idle auto-release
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
    fn rfc8305_and_ssh_net() {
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

    #[test]
    fn vt_core_palette_sgr_osc_and_selection() {
        let mut pal = [0u32; 256];
        vt_core::init_xterm_palette(&mut pal);
        assert_eq!(pal[0], 0xFF00_0000);
        assert_eq!(pal[15], 0xFFFF_FFFF);
        assert_eq!(pal[196], 0xFFFF_0000); // pure red in 6x6x6 cube

        let mut fg = 0xFFEB_EBF0;
        let mut bg = 0xFF0B_0E14;
        let mut flags = 0u16;
        // Bold + Undercurl (4:3) + TrueColor fg (38;2;10;20;30)
        let params = [1, 4, 3, 38, 2, 10, 20, 30];
        let colons = [0, 0, 1, 0, 0, 0, 0, 0];
        let mut ul_rgb565 = 0u16;
        vt_core::apply_sgr(&params, &colons, &pal, 0xFFEB_EBF0, 0xFF0B_0E14, &mut fg, &mut bg, &mut flags, &mut ul_rgb565);
        assert_ne!(flags & vt_core::FLAG_BOLD, 0);
        assert_ne!(flags & vt_core::FLAG_UNDERCURL, 0);
        assert_eq!(vt_core::FLAG_BLINK, 1 << 4);
        assert_eq!(vt_core::FLAG_INVERSE, 1 << 5);
        assert_eq!(vt_core::FLAG_INVISIBLE, 1 << 6);
        assert_eq!(vt_core::FLAG_STRIKETHROUGH, 1 << 7);
        assert_eq!(vt_core::FLAG_UNDERCURL, 1 << 10);
        assert_eq!(vt_core::FLAG_DOUBLE_UNDERLINE, 1 << 11);
        assert_eq!(fg, 0xFF0A_141E);

        // OSC 0 title, OSC 52 anti-spoof, OSC 777 URL
        assert_eq!(vt_core::parse_osc_sequence("2;MTermux Shell"), (1, "MTermux Shell".to_string()));
        assert_eq!(vt_core::parse_osc_sequence("52;c;TVRlcm11eA=="), (2, "MTermux".to_string()));
        assert_eq!(
            vt_core::parse_osc_sequence("777;open;https://github.com/test"),
            (2, "__MTERMUX_OPEN_URL__:https://github.com/test".to_string())
        );
        assert_eq!(vt_core::parse_osc_sequence("777;open;file:///etc/passwd").0, 0);

        // Selection geometry finite & ordered
        let mut geom = [0.0f32; 14];
        vt_core::compute_selection_geometry(2, 3, 10, 3, 0, 18.0, 36.0, 1080.0, 2400.0, 14.0, &mut geom);
        assert!(geom.iter().all(|v| v.is_finite()));
        assert!(geom[5] > geom[0]);
        assert!(geom[12] > geom[10] && geom[13] > geom[11]);
    }

    #[test]
    fn bootstrap_installer_stored_zip_and_zip_slip_guard() {
        // Build a minimal stored ZIP in memory with a valid file + a Zip-Slip entry + SYMLINKS.txt
        fn add_stored(
            out: &mut Vec<u8>,
            cd: &mut Vec<u8>,
            name: &str,
            data: &[u8],
        ) {
            let lfh_off = out.len() as u32;
            out.extend_from_slice(&0x0403_4b50u32.to_le_bytes());
            out.extend_from_slice(&20u16.to_le_bytes());
            out.extend_from_slice(&0u16.to_le_bytes());
            out.extend_from_slice(&0u16.to_le_bytes()); // stored
            out.extend_from_slice(&0u16.to_le_bytes());
            out.extend_from_slice(&0u16.to_le_bytes());
            out.extend_from_slice(&0u32.to_le_bytes());
            out.extend_from_slice(&(data.len() as u32).to_le_bytes());
            out.extend_from_slice(&(data.len() as u32).to_le_bytes());
            out.extend_from_slice(&(name.len() as u16).to_le_bytes());
            out.extend_from_slice(&0u16.to_le_bytes());
            out.extend_from_slice(name.as_bytes());
            out.extend_from_slice(data);

            cd.extend_from_slice(&0x0201_4b50u32.to_le_bytes());
            cd.extend_from_slice(&0x0314u16.to_le_bytes());
            cd.extend_from_slice(&20u16.to_le_bytes());
            cd.extend_from_slice(&0u16.to_le_bytes());
            cd.extend_from_slice(&0u16.to_le_bytes());
            cd.extend_from_slice(&0u16.to_le_bytes());
            cd.extend_from_slice(&0u16.to_le_bytes());
            cd.extend_from_slice(&0u32.to_le_bytes());
            cd.extend_from_slice(&(data.len() as u32).to_le_bytes());
            cd.extend_from_slice(&(data.len() as u32).to_le_bytes());
            cd.extend_from_slice(&(name.len() as u16).to_le_bytes());
            cd.extend_from_slice(&0u16.to_le_bytes());
            cd.extend_from_slice(&0u16.to_le_bytes());
            cd.extend_from_slice(&0u16.to_le_bytes());
            cd.extend_from_slice(&0u16.to_le_bytes());
            cd.extend_from_slice(&0u32.to_le_bytes());
            cd.extend_from_slice(&lfh_off.to_le_bytes());
            cd.extend_from_slice(name.as_bytes());
        }

        let mut zip = Vec::new();
        let mut cd = Vec::new();
        add_stored(&mut zip, &mut cd, "bin/hello", b"#!/data/data/com.termux/files/usr/bin/sh\necho hi\n");
        add_stored(&mut zip, &mut cd, "../evil.sh", b"bad");
        add_stored(&mut zip, &mut cd, "SYMLINKS.txt", "hello\u{2190}bin/hi\n".as_bytes());
        let cd_off = zip.len() as u32;
        let cd_sz = cd.len() as u32;
        zip.extend_from_slice(&cd);
        zip.extend_from_slice(&0x0605_4b50u32.to_le_bytes());
        zip.extend_from_slice(&0u16.to_le_bytes());
        zip.extend_from_slice(&0u16.to_le_bytes());
        zip.extend_from_slice(&3u16.to_le_bytes());
        zip.extend_from_slice(&3u16.to_le_bytes());
        zip.extend_from_slice(&cd_sz.to_le_bytes());
        zip.extend_from_slice(&cd_off.to_le_bytes());
        zip.extend_from_slice(&0u16.to_le_bytes());

        let base = std::env::temp_dir().join(format!("mtermux_bs_test_{}", std::process::id()));
        let staging = base.join("staging");
        let prefix = base.join("prefix");
        let _ = std::fs::remove_dir_all(&base);
        let ok = bootstrap_installer::extract_bootstrap_zip_to(&zip, &staging, &prefix);
        assert!(ok);
        let extracted = std::fs::read_to_string(prefix.join("bin/hello")).unwrap();
        assert!(extracted.contains("/data/data/com.mtermux/file/usr/bin/sh"));
        assert!(!base.join("evil.sh").exists());
        assert!(prefix.join("bin/hi").symlink_metadata().unwrap().file_type().is_symlink());
        let _ = std::fs::remove_dir_all(&base);
    }

    #[test]
    fn i18n_redirect_and_pack_row_render() {
        assert_eq!(i18n::translate_ui("uk", "Настройки", "Settings"), "Налаштування");
        assert_eq!(i18n::translate_ui("uk", "Сессия 3", "Session 3"), "Сесія 3");
        assert_eq!(i18n::translate_ui("de", "Файлы", "Files"), "Dateien");
        assert_eq!(i18n::translate_ui("zh", "Сессия 2", "Session 2"), "会话 2");
        assert_eq!(i18n::translate_ui("ru", "Привет", "Hello"), "Привет");

        assert!(redirect::is_proot_or_chroot_exec("/data/data/com.mtermux/file/usr/bin/proot"));
        assert!(!redirect::is_proot_or_chroot_exec("/data/data/com.mtermux/file/usr/bin/bash"));
        let env_in = ["PREFIX=/data/data/com.termux/files/usr", "FOO=bar"];
        let env_out = redirect::sanitize_env_entries(&env_in, None);
        assert!(env_out.iter().any(|s| s == "PREFIX=/data/data/com.mtermux/file/usr"));
        assert!(env_out.iter().any(|s| s.starts_with("LD_PRELOAD=")));
        let env_proot = redirect::sanitize_env_entries(&env_in, Some("/usr/bin/proot"));
        assert!(!env_proot.iter().any(|s| s.starts_with("LD_PRELOAD=")));
        assert!(env_proot.iter().any(|s| s.starts_with("PROOT_TMP_DIR=")));

        let cells = [
            vt_core::VtCell { codepoint: '$' as u32, fg: 0xFFD0D6E0, bg: vt_core::DEFAULT_BG, flags: 0, reserved: 0, underline_rgb565: 0 },
            vt_core::VtCell { codepoint: ' ' as u32, fg: 0xFFD0D6E0, bg: vt_core::DEFAULT_BG, flags: 0, reserved: 0, underline_rgb565: 0 },
            vt_core::VtCell { codepoint: 'l' as u32, fg: 0xFFD0D6E0, bg: 0xFF112233, flags: 0, reserved: 0, underline_rgb565: 0 },
            vt_core::VtCell { codepoint: 's' as u32, fg: 0xFFD0D6E0, bg: 0xFF112233, flags: 0, reserved: 0, underline_rgb565: 0 },
        ];
        assert_eq!(vt_core::find_prompt_end_col(&cells, 4), 2);
        let mut bg = [0i32; 30];
        let mut gl = [0i32; 40];
        let packed = vt_core::pack_row_render(&cells, -1, -1, true, 4, 0, &mut bg, 10, &mut gl, 10);
        let bg_cnt = (packed >> 16) & 0xFFFF;
        let gl_cnt = packed & 0xFFFF;
        assert_eq!(bg_cnt, 1);
        assert_eq!(gl_cnt, 3); // '$', 'l', 's'
        assert_eq!(bg[0], 2);
        assert_eq!(bg[1], 4);
    }

    #[test]
    fn dpkg_prefix_and_filezilla_staging() {
        // Non-existent prefix returns empty string safely
        assert!(dpkg::get_installed_packages_from_prefix("/nonexistent_mtermux_test_dir").is_empty());
        // FileZilla XML with password entry produces 6-column TSV with auth_type=0
        let xml = "<FileZilla3><Servers><Server><Name>Prod</Name><Host>10.0.0.1</Host><Port>2222</Port><User>root</User></Server></Servers></FileZilla3>";
        let rows = ssh_net::stage_key_or_parse_filezilla(xml, true);
        assert_eq!(rows, "Prod\t10.0.0.1\t2222\troot\t0\t\n");
    }

    #[test]
    fn vt_engine_multiline_scroll_reflow_selection_search() {
        let mut vt = vt_engine::VtEngine::new(5, 20, 100, 0);
        let reply = vt.process_stream(b"row0\r\nrow1\r\nrow2\x1b[6n");
        assert_eq!(reply, b"\x1b[3;5R");

        // Verify distinct rows pack distinct glyphs (regression guard against row-0 duplication)
        let mut bg0 = [0i32; 60];
        let mut gl0 = [0i32; 80];
        let mut bg1 = [0i32; 60];
        let mut gl1 = [0i32; 80];
        let p0 = vt.pack_row_render(0, 0, &mut bg0, &mut gl0);
        let p1 = vt.pack_row_render(1, 0, &mut bg1, &mut gl1);
        assert_eq!(p0 & 0xFFFF, 4);
        assert_eq!(p1 & 0xFFFF, 4);
        assert_eq!(gl0[3 * 4], '0' as i32);
        assert_eq!(gl1[3 * 4], '1' as i32);

        // Selection & extraction
        vt.start_selection_at(0, 1, 1);
        assert!(vt.sel_active);
        assert_eq!(vt.extract_selected_text(), "row1");
        assert!(vt.stop_selection());
        assert!(!vt.sel_active);

        // Search
        let found = vt.search_terminal("ROW2");
        assert!(found.contains("row2"));

        // Alt screen save/restore
        vt.process_stream(b"\x1b[?1049halt");
        assert_ne!(vt.modes & vt_engine::MODE_ALT_SCREEN, 0);
        vt.process_stream(b"\x1b[?1049l");
        assert_eq!(vt.modes & vt_engine::MODE_ALT_SCREEN, 0);

        // Reflow on resize
        vt.resize(4, 10, 18, 36);
        assert_eq!(vt.rows, 4);
        assert_eq!(vt.cols, 10);
    }
}
