//! Pure Rust Bootstrap ZIP Extractor & Android 17 Environment Initializer (`com.mtermux`).
//!
//! and `runSecondStageBootstrapSilently`) with memory-safe Rust.

use std::fs::{self, OpenOptions};
use std::io::Write;
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::sync::Mutex;

#[cfg(unix)]
use std::os::unix::fs::{OpenOptionsExt, PermissionsExt, symlink};

use crate::{md5, redirect, security};

#[inline]
fn app_root_path() -> String {
    let root = crate::paths::root_str();
    Path::new(root)
        .parent()
        .and_then(|p| p.to_str())
        .filter(|s| !s.is_empty())
        .unwrap_or(root)
        .to_string()
}
#[inline]
fn files_real_path() -> &'static str { crate::paths::root_str() }
#[inline]
fn files_link_path() -> String { format!("{}/files", app_root_path()) }
#[inline]
fn prefix_path() -> &'static str { crate::paths::prefix_str() }
#[inline]
fn staging_path() -> String { format!("{}/usr-staging", files_real_path()) }
#[inline]
fn home_path() -> &'static str { crate::paths::home_str() }
#[inline]
fn bin_path() -> &'static str { crate::paths::bin_str() }
#[inline]
fn lib_path() -> &'static str { crate::paths::lib_str() }
#[inline]
fn tmp_path() -> &'static str { crate::paths::tmp_str() }
#[inline]
fn apt_archives_partial() -> String { format!("{}/cach/apt/archives/partial", app_root_path()) }
#[inline]
fn second_stage_marker() -> String { format!("{}/etc/.mtermux_second_stage_v4", prefix_path()) }
#[inline]
fn expand_script(tpl: &str) -> String {
    tpl.replace("__PREFIX__", prefix_path())
        .replace("__HOME__", home_path())
        .replace("__APP_ROOT__", &app_root_path())
}

// Raw DEFLATE decompression is handled directly by `crate::deflate::inflate_raw_into`.

static ENV_INIT_LOCK: Mutex<bool> = Mutex::new(false);

#[inline]
fn read_le16(buf: &[u8], off: usize) -> u16 {
    u16::from_le_bytes([buf[off], buf[off + 1]])
}

#[inline]
fn read_le32(buf: &[u8], off: usize) -> u32 {
    u32::from_le_bytes([buf[off], buf[off + 1], buf[off + 2], buf[off + 3]])
}

fn mkdir_p(path: &Path, mode: u32) {
    let _ = fs::create_dir_all(path);
    #[cfg(unix)]
    let _ = fs::set_permissions(path, fs::Permissions::from_mode(mode));
    #[cfg(not(unix))]
    let _ = mode;
}

fn write_file_mode(path: &Path, data: &[u8], mode: u32) -> bool {
    if let Some(parent) = path.parent() {
        let _ = fs::create_dir_all(parent);
    }
    let mut opts = OpenOptions::new();
    opts.write(true).create(true).truncate(true);
    #[cfg(unix)]
    opts.mode(mode);
    let Ok(mut f) = opts.open(path) else {
        return false;
    };
    if f.write_all(data).is_err() {
        return false;
    }
    #[cfg(unix)]
    let _ = fs::set_permissions(path, fs::Permissions::from_mode(mode));
    #[cfg(not(unix))]
    let _ = mode;
    true
}

fn force_symlink(target: &str, link_path: &Path) {
    if let Some(parent) = link_path.parent() {
        let _ = fs::create_dir_all(parent);
    }
    let _ = fs::remove_file(link_path);
    #[cfg(unix)]
    let _ = symlink(target, link_path);
    #[cfg(not(unix))]
    let _ = target;
}

fn remove_recursive_force(path: &Path) {
    let Ok(meta) = fs::symlink_metadata(path) else {
        return;
    };
    if meta.file_type().is_dir() && !meta.file_type().is_symlink() {
        if let Ok(entries) = fs::read_dir(path) {
            for e in entries.flatten() {
                remove_recursive_force(&e.path());
            }
        }
        let _ = fs::remove_dir(path);
    } else {
        #[cfg(unix)]
        if !meta.file_type().is_symlink() {
            let _ = fs::set_permissions(path, fs::Permissions::from_mode(0o700));
        }
        let _ = fs::remove_file(path);
    }
}

fn ensure_executable_permissions_in_dir(dir: &Path) {
    let Ok(entries) = fs::read_dir(dir) else {
        return;
    };
    for entry in entries.flatten() {
        let p = entry.path();
        let Ok(meta) = fs::symlink_metadata(&p) else {
            continue;
        };
        if meta.file_type().is_symlink() {
            continue;
        }
        #[cfg(unix)]
        let _ = fs::set_permissions(&p, fs::Permissions::from_mode(0o700));
        if meta.file_type().is_dir() {
            ensure_executable_permissions_in_dir(&p);
        }
    }
}

fn is_dpkg_db_metadata(entry_name: &str) -> bool {
    entry_name == "var/lib/dpkg/status"
        || entry_name == "var/lib/dpkg/status-old"
        || (entry_name.starts_with("var/lib/dpkg/info/")
            && (entry_name.ends_with(".list")
                || entry_name.ends_with(".conffiles")
                || entry_name.ends_with(".md5sums")))
}

fn patch_buffer_tokens_in_place(buf: &mut [u8]) {
    let _ = redirect::replace_all_16(buf, redirect::OLD_FILES_16, redirect::NEW_FILES_16);
    let _ = redirect::replace_all_16(buf, redirect::OLD_CACHE_16, redirect::NEW_CACHE_16);
}

/// Restores canonical `/data/data/com.termux/files/usr/...` paths inside dpkg's
/// file-ownership database (`var/lib/dpkg/info/*.{list,conffiles,md5sums}` and
/// `var/lib/dpkg/status` `Conffiles:`) so `dpkg` package upgrades and `Replaces:`
/// (such as `openssl3` + `openssl 1:4.1.1`) match upstream `.deb` tar paths 1:1.
pub fn normalize_dpkg_database_paths(prefix: &Path) {
    let info_dir = prefix.join("var/lib/dpkg/info");
    if let Ok(rd) = fs::read_dir(&info_dir) {
        for entry in rd.flatten() {
            let p = entry.path();
            let name = entry.file_name();
            let name_s = name.to_string_lossy();
            if !(name_s.ends_with(".list")
                || name_s.ends_with(".conffiles")
                || name_s.ends_with(".md5sums"))
            {
                continue;
            }
            let Ok(mut data) = fs::read(&p) else { continue };
            let c1 = redirect::replace_all_16(&mut data, redirect::NEW_FILES_16, redirect::OLD_FILES_16);
            let c2 = redirect::replace_all_16(&mut data, redirect::NEW_CACHE_16, redirect::OLD_CACHE_16);
            if c1 || c2 {
                let _ = fs::write(&p, &data);
            }
        }
    }

    let status_file = prefix.join("var/lib/dpkg/status");
    if let Ok(bytes) = fs::read(&status_file) {
        let content = String::from_utf8_lossy(&bytes);
        let mut out = String::with_capacity(content.len() + 64);
        let mut in_conffiles = false;
        let mut changed = false;
        for seg in content.split_inclusive('\n') {
            if seg.starts_with("Conffiles:") {
                in_conffiles = true;
                out.push_str(seg);
            } else if in_conffiles && (seg.starts_with(' ') || seg.starts_with('\t')) {
                let norm = seg
                    .replace("com.mtermux/file", "com.termux/files")
                    .replace("com.mtermux/cach", "com.termux/cache");
                if norm != seg {
                    changed = true;
                }
                out.push_str(&norm);
            } else {
                if !seg.starts_with(' ') && !seg.starts_with('\t') {
                    in_conffiles = false;
                }
                out.push_str(seg);
            }
        }
        if changed {
            let _ = fs::write(&status_file, out.as_bytes());
        }
    }
}

/// Recomputes MD5 hashes for `Conffiles:` inside `staging/var/lib/dpkg/status` after in-place patching.
fn recompute_conffiles_md5(staging: &Path, prefix: &Path) {
    let status_file = staging.join("var/lib/dpkg/status");
    let Ok(content_bytes) = fs::read(&status_file) else {
        return;
    };
    let content = String::from_utf8_lossy(&content_bytes);
    let usr_pref = format!("{}/", prefix.to_string_lossy().trim_end_matches('/'));

    let mut out = String::with_capacity(content.len() + 256);
    let mut in_conffiles = false;
    let mut changed = false;

    for segment in content.split_inclusive('\n') {
        let (line_raw, has_nl) = match segment.strip_suffix('\n') {
            Some(l) => (l, true),
            None => (segment, false),
        };
        let mut line = line_raw.to_string();

        if line.starts_with("Conffiles:") {
            in_conffiles = true;
        } else if in_conffiles {
            if line.starts_with(' ') || line.starts_with('\t') {
                let trimmed = line.trim_start_matches([' ', '\t']);
                let mut parts = trimmed.splitn(3, [' ', '\t']);
                if let (Some(cf_abs), Some(rest1)) = (parts.next(), parts.next()) {
                    let rest1_trim = rest1.trim_start_matches([' ', '\t']);
                    let mut p2 = rest1_trim.splitn(2, [' ', '\t']);
                    let cf_canon = cf_abs
                        .replace("com.mtermux/file", "com.termux/files")
                        .replace("com.mtermux/cach", "com.termux/cache");
                    if let Some(old_md5) = p2.next()
                        && let Some(rel) = cf_canon
                            .strip_prefix("/data/data/com.termux/files/usr/")
                            .or_else(|| cf_abs.strip_prefix(&usr_pref))
                    {
                        let suffix = p2.next().map(|s| format!(" {s}")).unwrap_or_default();
                        let disk_path = staging.join(rel);
                        if let Some(real_md5) = md5::md5_file_hex(&disk_path)
                            && real_md5.len() == 32
                            && (real_md5 != old_md5 || cf_canon != cf_abs)
                        {
                            line = format!(" {cf_canon} {real_md5}{suffix}");
                            changed = true;
                        }
                    }
                }
            } else {
                in_conffiles = false;
            }
        }
        out.push_str(&line);
        if has_nl {
            out.push('\n');
        }
    }

    if changed {
        let _ = fs::write(&status_file, out.as_bytes());
    }
}

/// Extracts `bootstrap-aarch64.zip` into `staging` (with Zip-Slip protection, 16-byte path relocation,
/// `SYMLINKS.txt` materialization, and `dpkg/status` Conffiles MD5 sync), then atomically renames to `prefix`.
pub fn extract_bootstrap_zip_to(
    zip_data: &[u8],
    staging: &Path,
    prefix: &Path,
) -> bool {
    let zip_size = zip_data.len();
    if zip_size < 22 {
        return false;
    }

    let min_off = zip_size.saturating_sub(65_557);
    let mut eocd_off = None;
    let mut pos = zip_size - 22;
    loop {
        if read_le32(zip_data, pos) == 0x0605_4b50 {
            eocd_off = Some(pos);
            break;
        }
        if pos == min_off {
            break;
        }
        pos -= 1;
    }
    let Some(eocd) = eocd_off else {
        return false;
    };

    let total_entries = read_le16(zip_data, eocd + 10) as usize;
    let cd_size = read_le32(zip_data, eocd + 12) as usize;
    let cd_offset = read_le32(zip_data, eocd + 16) as usize;
    if cd_offset.saturating_add(cd_size) > zip_size {
        return false;
    }

    remove_recursive_force(staging);
    mkdir_p(staging, 0o700);

    let mut out_buf: Vec<u8> = Vec::with_capacity(512 * 1024);
    let mut symlinks: Vec<(String, PathBuf)> = Vec::with_capacity(1024);

    let mut ptr = cd_offset;
    for _ in 0..total_entries {
        if ptr + 46 > zip_size || read_le32(zip_data, ptr) != 0x0201_4b50 {
            break;
        }
        let method = read_le16(zip_data, ptr + 10);
        let comp_size = read_le32(zip_data, ptr + 20) as usize;
        let uncomp_sz = read_le32(zip_data, ptr + 24) as usize;
        let name_len = read_le16(zip_data, ptr + 28) as usize;
        let extra_len = read_le16(zip_data, ptr + 30) as usize;
        let comm_len = read_le16(zip_data, ptr + 32) as usize;
        let ext_attr = read_le32(zip_data, ptr + 38);
        let lfh_offset = read_le32(zip_data, ptr + 42) as usize;

        if ptr + 46 + name_len > zip_size {
            break;
        }
        let entry_name = String::from_utf8_lossy(&zip_data[ptr + 46..ptr + 46 + name_len]).into_owned();
        ptr += 46 + name_len + extra_len + comm_len;

        if !security::is_safe_zip_entry(&entry_name) {
            continue;
        }
        if uncomp_sz > 256 * 1024 * 1024 {
            continue;
        }
        if lfh_offset + 30 > zip_size || read_le32(zip_data, lfh_offset) != 0x0403_4b50 {
            continue;
        }
        let lfh_name_len = read_le16(zip_data, lfh_offset + 26) as usize;
        let lfh_extra_len = read_le16(zip_data, lfh_offset + 28) as usize;
        let data_offset = lfh_offset + 30 + lfh_name_len + lfh_extra_len;
        if data_offset.saturating_add(comp_size) > zip_size {
            continue;
        }

        if entry_name.ends_with('/') {
            mkdir_p(&staging.join(&entry_name), 0o700);
            continue;
        }

        out_buf.resize(uncomp_sz, 0);
        if uncomp_sz > 0 {
            if method == 0 && comp_size == uncomp_sz {
                out_buf.copy_from_slice(&zip_data[data_offset..data_offset + uncomp_sz]);
            } else if method == 8 {
                if !crate::deflate::inflate_raw_into(
                    &zip_data[data_offset..data_offset + comp_size],
                    &mut out_buf,
                ) {
                    continue;
                }
            } else {
                continue;
            }
            if !is_dpkg_db_metadata(&entry_name) {
                patch_buffer_tokens_in_place(&mut out_buf);
            }
        }

        if entry_name == "SYMLINKS.txt" {
            let text = String::from_utf8_lossy(&out_buf);
            for raw_line in text.lines() {
                let line = raw_line.trim_end_matches('\r');
                if let Some((old_target, rel_link)) = line.split_once('\u{2190}')
                    && !old_target.is_empty()
                    && security::is_safe_zip_entry(rel_link)
                {
                    symlinks.push((old_target.to_string(), staging.join(rel_link)));
                }
            }
        } else {
            let dst_file = staging.join(&entry_name);
            let zip_unix_mode = ((ext_attr >> 16) & 0xFFFF) as u16;
            let is_elf = out_buf.len() >= 4 && &out_buf[..4] == b"\x7fELF";
            let is_shebang = out_buf.len() >= 2 && &out_buf[..2] == b"#!";
            let is_exec = is_elf
                || is_shebang
                || (zip_unix_mode & 0o111) != 0
                || entry_name.starts_with("bin/")
                || entry_name.starts_with("libexec")
                || entry_name.starts_with("lib/apt/apt-helper")
                || entry_name.starts_with("lib/apt/methods")
                || entry_name.starts_with("etc/termux/bootstrap/")
                || entry_name.starts_with("var/lib/dpkg/info/");
            let mode = if is_exec { 0o700 } else { 0o600 };
            write_file_mode(&dst_file, &out_buf, mode);
        }
    }

    for (target, link_path) in &symlinks {
        force_symlink(target, link_path);
    }

    recompute_conffiles_md5(staging, prefix);

    remove_recursive_force(prefix);
    fs::rename(staging, prefix).is_ok()
}

pub fn extract_bootstrap_zip(zip_data: &[u8]) -> bool {
    extract_bootstrap_zip_to(
        zip_data,
        Path::new(&staging_path()),
        Path::new(prefix_path()),
    )
}

fn install_unified_redirect_library(native_lib_dir: &str) {
    let dst_so = PathBuf::from(lib_path()).join("libmtermux-redirect.so");
    if !native_lib_dir.is_empty() {
        let src_so = Path::new(native_lib_dir).join("libmtermux-redirect.so");
        if let Ok(bytes) = fs::read(&src_so) {
            write_file_mode(&dst_so, &bytes, 0o700);
        }
    }
    if dst_so.is_file() {
        #[cfg(unix)]
        let _ = fs::set_permissions(&dst_so, fs::Permissions::from_mode(0o700));
        const EXEC_ALIASES: &[&str] = &[
            "__PREFIX__/lib/libtermux-exec.so",
            "__PREFIX__/lib/libtermux-exec-ld-preload.so",
            "__PREFIX__/lib/libtermux-exec-direct-ld-preload.so",
            "__PREFIX__/lib/libtermux-exec-nosandbox-ld-preload.so",
        ];
        for alias in EXEC_ALIASES {
            let expanded = expand_script(alias);
            force_symlink("libmtermux-redirect.so", Path::new(&expanded));
        }
    }
}

fn wrap_binary_for_direct_exec(bin_name: &str, exec_proxy_path: &str) {
    let bin_dir = bin_path();
    let bin_path = Path::new(bin_dir).join(bin_name);
    let real_dir = Path::new(bin_dir).join(".mtermux-real");
    let real_path = real_dir.join(bin_name);

    let Ok(meta) = fs::symlink_metadata(&bin_path) else {
        return;
    };

    if meta.file_type().is_symlink() {
        if let Ok(target) = fs::read_link(&bin_path) {
            let target_str = target.to_string_lossy().into_owned();
            if target_str.contains("libmtermux-exec.so") {
                if target_str != exec_proxy_path {
                    force_symlink(exec_proxy_path, &bin_path);
                }
                return;
            }
            let base = target_str.rsplit('/').next().unwrap_or(&target_str);
            let real_sibling = real_dir.join(base);
            if real_sibling.exists() {
                force_symlink(&real_sibling.to_string_lossy(), &real_path);
            } else if let Ok(canon) = fs::canonicalize(&bin_path)
                && !canon.to_string_lossy().contains("libmtermux-exec.so")
            {
                force_symlink(&canon.to_string_lossy(), &real_path);
            } else {
                let abs_target = if target_str.starts_with('/') {
                    target_str
                } else {
                    format!("{bin_dir}/{target_str}")
                };
                force_symlink(&abs_target, &real_path);
            }
            force_symlink(exec_proxy_path, &bin_path);
        }
        return;
    }

    if meta.file_type().is_file() && fs::rename(&bin_path, &real_path).is_ok() {
        #[cfg(unix)]
        let _ = fs::set_permissions(&real_path, fs::Permissions::from_mode(0o700));
        force_symlink(exec_proxy_path, &bin_path);
    }
}

fn unwrap_binary_from_direct_exec(bin_name: &str) {
    let bin_dir = bin_path();
    let bin_path = Path::new(bin_dir).join(bin_name);
    let real_path = Path::new(bin_dir).join(".mtermux-real").join(bin_name);

    let Ok(meta) = fs::symlink_metadata(&bin_path) else {
        return;
    };
    if !meta.file_type().is_symlink() {
        return;
    }
    let Ok(target) = fs::read_link(&bin_path) else {
        return;
    };
    if !target.to_string_lossy().contains("libmtermux-exec.so") {
        return;
    }

    let Ok(rmeta) = fs::symlink_metadata(&real_path) else {
        return;
    };
    if rmeta.file_type().is_symlink() {
        if let Ok(rt) = fs::read_link(&real_path) {
            force_symlink(&rt.to_string_lossy(), &bin_path);
            let _ = fs::remove_file(&real_path);
        }
    } else if rmeta.file_type().is_file() {
        let _ = fs::remove_file(&bin_path);
        if fs::rename(&real_path, &bin_path).is_ok() {
            #[cfg(unix)]
            let _ = fs::set_permissions(&bin_path, fs::Permissions::from_mode(0o700));
        }
    }
}

fn wrap_common_direct_exec_binaries(native_lib_dir: &str) {
    if !native_lib_dir.is_empty() {
        mkdir_p(Path::new(&crate::paths::get().etc), 0o700);
        write_file_mode(
            Path::new(&crate::paths::get().native_lib_marker),
            native_lib_dir.as_bytes(),
            0o644,
        );
    }

    const UNWRAP_BINS: &[&str] = &[
        "bash", "sh", "zsh", "dash", "less", "curl", "tar", "bsdtar", "unzip", "gzip", "xz",
        "sed", "awk", "grep", "find", "env", "nano", "vim",
    ];
    for name in UNWRAP_BINS {
        unwrap_binary_from_direct_exec(name);
    }

    if native_lib_dir.is_empty() {
        return;
    }
    let exec_proxy = Path::new(native_lib_dir).join("libmtermux-exec.so");
    if !exec_proxy.is_file() {
        return;
    }
    let exec_proxy_str = exec_proxy.to_string_lossy().into_owned();
    mkdir_p(&Path::new(bin_path()).join(".mtermux-real"), 0o700);

    const DIRECT_EXEC_BINS: &[&str] = &["git", "ssh", "scp", "sftp", "ssh-keygen", "gpg", "gpgv"];
    for name in DIRECT_EXEC_BINS {
        wrap_binary_for_direct_exec(name, &exec_proxy_str);
    }
}

fn install_builtin_wrappers(native_lib_dir: &str) {
    const SUDO_SCRIPT: &str = r#"#!__PREFIX__/bin/sh
for s in /data/adb/ksu/bin/su /data/adb/ap/bin/su /debug_ramdisk/su /sbin/su /system/bin/su /system/xbin/su; do
  if [ -x "$s" ]; then SU_BIN="$s"; break; fi
done
if [ -z "$SU_BIN" ]; then echo 'No su binary found on device' >&2; exit 1; fi
MM_FLAG=""
case "$SU_BIN" in /data/adb/ksu/*|/data/adb/ap/*|/debug_ramdisk/*|/sbin/*) MM_FLAG="--mount-master" ;; esac
unset LD_PRELOAD
sq() { printf "'%s'" "$(printf '%s' "$1" | sed "s/'/'\\''/g")"; }
ENV_PREFIX='unset LD_PRELOAD; export PATH=__PREFIX__/bin:__PREFIX__/bin/applets:/sbin:/system/bin:/system/xbin; export LD_LIBRARY_PATH=__PREFIX__/lib; export PREFIX=__PREFIX__; export HOME=__HOME__; export TMPDIR=__PREFIX__/tmp'
if [ $# -eq 0 ] || [ "$1" = "-s" ] || [ "$1" = "-i" ]; then
  INNER="$ENV_PREFIX; exec __PREFIX__/bin/bash -l"
else
  CMD="exec"
  for arg in "$@"; do
    CMD="$CMD $(sq "$arg")"
  done
  INNER="$ENV_PREFIX; $CMD"
fi
INNER_SQ=$(sq "$INNER")
exec "$SU_BIN" $MM_FLAG -c "if [ \"\$(readlink /proc/1/ns/mnt 2>/dev/null)\" != \"\$(readlink /proc/self/ns/mnt 2>/dev/null)\" ]; then if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- /system/bin/sh -c $INNER_SQ; elif [ -x /system/bin/toybox ]; then exec /system/bin/toybox nsenter -t 1 -m -- /system/bin/sh -c $INNER_SQ; fi; fi; exec /system/bin/sh -c $INNER_SQ"
"#;
    write_file_mode(
        &Path::new(bin_path()).join("sudo"),
        expand_script(SUDO_SCRIPT).as_bytes(),
        0o700,
    );

    const SU_SCRIPT: &str = r#"#!__PREFIX__/bin/sh
for s in /data/adb/ksu/bin/su /data/adb/ap/bin/su /debug_ramdisk/su /sbin/su /system/bin/su /system/xbin/su; do
  if [ -x "$s" ]; then SU_BIN="$s"; break; fi
done
if [ -z "$SU_BIN" ]; then echo 'No su program found on this device.' >&2; exit 1; fi
MM_FLAG=""
case " $* " in *' --mount-master '*|*' -mm '*) ;; *) case "$SU_BIN" in /data/adb/ksu/*|/data/adb/ap/*|/debug_ramdisk/*|/sbin/*) MM_FLAG="--mount-master" ;; esac ;; esac
unset LD_PRELOAD
sq() { printf "'%s'" "$(printf '%s' "$1" | sed "s/'/'\\''/g")"; }
if [ $# -eq 0 ]; then
  exec "$SU_BIN" $MM_FLAG -c 'if [ "$(readlink /proc/1/ns/mnt 2>/dev/null)" != "$(readlink /proc/self/ns/mnt 2>/dev/null)" ]; then if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- /system/bin/sh; elif [ -x /system/bin/toybox ]; then exec /system/bin/toybox nsenter -t 1 -m -- /system/bin/sh; fi; fi; exec /system/bin/sh'
elif [ "$1" = "-c" ] && [ $# -ge 2 ]; then
  shift
  INNER_SQ=$(sq "$*")
  exec "$SU_BIN" $MM_FLAG -c "if [ \"\$(readlink /proc/1/ns/mnt 2>/dev/null)\" != \"\$(readlink /proc/self/ns/mnt 2>/dev/null)\" ]; then if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- /system/bin/sh -c $INNER_SQ; elif [ -x /system/bin/toybox ]; then exec /system/bin/toybox nsenter -t 1 -m -- /system/bin/sh -c $INNER_SQ; fi; fi; exec /system/bin/sh -c $INNER_SQ"
fi
exec "$SU_BIN" $MM_FLAG "$@"
"#;
    write_file_mode(
        &Path::new(bin_path()).join("su"),
        expand_script(SU_SCRIPT).as_bytes(),
        0o700,
    );

    const OPEN_URL_SCRIPT: &str = r#"#!__PREFIX__/bin/sh
if [ $# -eq 0 ]; then
  echo "Usage: termux-open-url <url>" >&2
  exit 1
fi
URL="$1"
if [ -w /dev/tty ]; then
  printf '\033]777;open;%s\007' "$URL" > /dev/tty 2>/dev/null || true
else
  printf '\033]777;open;%s\007' "$URL" 2>/dev/null || true
fi
/system/bin/am start --user 0 -a android.intent.action.VIEW -d "$URL" >/dev/null 2>&1 || \
/system/bin/cmd activity start -a android.intent.action.VIEW -d "$URL" >/dev/null 2>&1 || true
exit 0
"#;

    let native_open = if native_lib_dir.is_empty() {
        PathBuf::new()
    } else {
        Path::new(native_lib_dir).join("libmtermux-open.so")
    };
    let has_native_open = native_open.is_file();
    const OPEN_ALIASES: &[&str] = &[
        "termux-open-url",
        "xdg-open",
        "termux-open",
        "sensible-browser",
        "www-browser",
        "x-www-browser",
    ];
    for name in OPEN_ALIASES {
        let p = Path::new(bin_path()).join(name);
        if has_native_open {
            force_symlink(&native_open.to_string_lossy(), &p);
        } else {
            let _ = fs::remove_file(&p);
            write_file_mode(&p, expand_script(OPEN_URL_SCRIPT).as_bytes(), 0o755);
        }
    }

    const CLIP_SET_SCRIPT: &str = r#"#!__PREFIX__/bin/sh
for arg in "$@"; do
  case "$arg" in
    -version|--version|-v)
      echo "xclip version 0.13"
      exit 0
      ;;
    -o|-out)
      exit 0
      ;;
  esac
done
if [ $# -gt 0 ] && [ "${1#-}" = "$1" ] && [ ! -f "$1" ]; then
  DATA=$(printf "%s" "$*")
else
  DATA=$(cat)
fi
if [ -n "$DATA" ]; then
  B64=$(printf "%s" "$DATA" | base64 | tr -d '\n')
  if [ -w /dev/tty ]; then
    printf '\033]52;c;%s\007' "$B64" > /dev/tty 2>/dev/null || printf '\033]52;c;%s\007' "$B64"
  else
    printf '\033]52;c;%s\007' "$B64"
  fi
fi
exit 0
"#;
    let native_clip = if native_lib_dir.is_empty() {
        PathBuf::new()
    } else {
        Path::new(native_lib_dir).join("libmtermux-clip.so")
    };
    let has_native_clip = native_clip.is_file();
    const CLIP_ALIASES: &[&str] = &[
        "termux-clipboard-set",
        "xclip",
        "xsel",
        "wl-copy",
        "pbcopy",
    ];
    for name in CLIP_ALIASES {
        let p = Path::new(bin_path()).join(name);
        if has_native_clip {
            force_symlink(&native_clip.to_string_lossy(), &p);
        } else {
            let _ = fs::remove_file(&p);
            write_file_mode(&p, expand_script(CLIP_SET_SCRIPT).as_bytes(), 0o755);
        }
    }

    let reload_path = Path::new(bin_path()).join("termux-reload-settings");
    let _ = fs::remove_file(&reload_path);
    let reload_body = format!(
        "#!{}/sh\n/system/bin/am broadcast --user 0 -a com.mtermux.app.RELOAD_SETTINGS -p com.mtermux >/dev/null 2>&1 || true\nexit 0\n",
        bin_path()
    );
    write_file_mode(&reload_path, reload_body.as_bytes(), 0o755);

    let storage_path = Path::new(bin_path()).join("termux-setup-storage");
    let _ = fs::remove_file(&storage_path);
    let storage_body = format!(
        "#!{}/sh\n/system/bin/am broadcast --user 0 -a com.mtermux.app.REQUEST_STORAGE_PERMISSIONS -p com.mtermux >/dev/null 2>&1 || true\n",
        bin_path()
    );
    write_file_mode(&storage_path, storage_body.as_bytes(), 0o755);
}

fn run_second_stage_bootstrap_silently(preload_path: &Path, force_run: bool) {
    let marker_str = second_stage_marker();
    let marker = Path::new(&marker_str);
    if !force_run && marker.exists() {
        return;
    }
    let bash_bin = Path::new(&crate::paths::get().bash_bin);
    if !bash_bin.is_file() {
        return;
    }

    let mut cmd = Command::new(bash_bin);
    cmd.args(["-l", "-c", "true"])
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .current_dir(home_path())
        .env("PREFIX", prefix_path())
        .env("HOME", home_path())
        .env("TMPDIR", tmp_path())
        .env(
            "PATH",
            format!("{0}:{0}/applets:/system/bin", bin_path()),
        )
        .env("LD_LIBRARY_PATH", lib_path())
        .env("ANDROID__BUILD_VERSION_SDK", "37");
    if preload_path.is_file() {
        cmd.env("LD_PRELOAD", preload_path);
    }

    let status = cmd.status();
    if status.is_err() {
        // Fallback via Android dynamic linker64
        let mut lcmd = Command::new("/system/bin/linker64");
        lcmd.args([crate::paths::get().bash_bin.as_str(), "-l", "-c", "true"])
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::null())
            .current_dir(home_path())
            .env("PREFIX", prefix_path())
            .env("HOME", home_path())
            .env("TMPDIR", tmp_path())
            .env(
                "PATH",
                format!("{0}:{0}/applets:/system/bin", bin_path()),
            )
            .env("LD_LIBRARY_PATH", lib_path())
            .env("ANDROID__BUILD_VERSION_SDK", "37");
        if preload_path.is_file() {
            lcmd.env("LD_PRELOAD", preload_path);
        }
        let _ = lcmd.status();
    }

    write_file_mode(marker, b"", 0o600);
}

/// Initializes MTermux directories, symlinks, permissions, preload library, wrappers,
/// `apt.conf.d/00mtermux`, `profile.d/99-mtermux-preload.sh`, and `.bashrc`.
pub fn initialize_environment(native_lib_dir: &str, just_extracted: bool) {
    let Ok(mut initialized) = ENV_INIT_LOCK.lock() else {
        return;
    };
    if *initialized && !just_extracted {
        return;
    }

    let cache_apt = format!("{}/cache/apt/archives/partial", app_root_path());
    let proot_rootfs = format!("{}/var/lib/proot-distro/installed-rootfs", prefix_path());
    for dir in [
        app_root_path().as_str(),
        files_real_path(),
        files_link_path().as_str(),
        home_path(),
        tmp_path(),
        apt_archives_partial().as_str(),
        cache_apt.as_str(),
        proot_rootfs.as_str(),
    ] {
        mkdir_p(Path::new(dir), 0o700);
    }

    force_symlink(prefix_path(), &Path::new(&files_link_path()).join("usr"));
    force_symlink(home_path(), &Path::new(&files_link_path()).join("home"));

    let chosen_mirrors_pb = Path::new(prefix_path()).join("etc/termux/chosen_mirrors");
    let chosen_mirrors = chosen_mirrors_pb.as_path();
    let default_mirrors_pb = Path::new(prefix_path()).join("etc/termux/mirrors/default");
    let default_mirrors = default_mirrors_pb.as_path();
    if fs::symlink_metadata(chosen_mirrors).is_err() && default_mirrors.exists() {
        force_symlink(&default_mirrors.to_string_lossy(), chosen_mirrors);
    }

    ensure_executable_permissions_in_dir(Path::new(bin_path()));
    ensure_executable_permissions_in_dir(&Path::new(prefix_path()).join("libexec"));
    ensure_executable_permissions_in_dir(&Path::new(lib_path()).join("apt"));

    install_unified_redirect_library(native_lib_dir);
    install_builtin_wrappers(native_lib_dir);
    wrap_common_direct_exec_binaries(native_lib_dir);
    let dst_so = PathBuf::from(lib_path()).join("libmtermux-redirect.so");

    normalize_dpkg_database_paths(Path::new(prefix_path()));
    let _ = crate::dpkg::cleanup_stale_dpkg_locks(
        Path::new(prefix_path()),
        Some(Path::new(app_root_path().as_str())),
    );
    if let Ok(entries) = fs::read_dir(Path::new(prefix_path()).join("var/lib/dpkg/info")) {
        for entry in entries.flatten() {
            let p = entry.path();
            let name = entry.file_name();
            let ns = name.to_string_lossy();
            if ns.ends_with(".postinst")
                || ns.ends_with(".preinst")
                || ns.ends_with(".prerm")
                || ns.ends_with(".postrm")
                || ns.ends_with(".config")
            {
                #[cfg(unix)]
                let _ = fs::set_permissions(&p, fs::Permissions::from_mode(0o700));
            }
        }
    }
    mkdir_p(&Path::new(prefix_path()).join("var/log/apt"), 0o700);
    mkdir_p(
        &Path::new(prefix_path()).join("etc/apt/apt.conf.d"),
        0o700,
    );

    const APT_CONF: &str = concat!(
        "Dir \"/\";\n",
        "Dir::State \"__PREFIX__/var/lib/apt\";\n",
        "Dir::State::status \"__PREFIX__/var/lib/dpkg/status\";\n",
        "Dir::Cache \"__APP_ROOT__/cach/apt\";\n",
        "Dir::Cache::archives \"__APP_ROOT__/cach/apt/archives\";\n",
        "Dir::Log \"__PREFIX__/var/log/apt\";\n",
        "Dir::Etc \"__PREFIX__/etc/apt\";\n",
        "Dir::Bin::dpkg \"__PREFIX__/bin/dpkg\";\n",
        "Dir::Bin::Methods \"__PREFIX__/lib/apt/methods\";\n",
        "Dir::Bin::gpg \"__PREFIX__/bin/gpgv\";\n",
        "Acquire::Sandbox::User \"root\";\n",
        "Dpkg::Options {\n",
        "   \"--force-not-root\";\n",
        "   \"--force-bad-path\";\n",
        "   \"--force-overwrite\";\n",
        "   \"--force-confdef\";\n",
        "   \"--force-confold\";\n",
        "};\n"
    );
    let apt_conf_pb = Path::new(prefix_path()).join("etc/apt/apt.conf.d/00mtermux");
    let apt_conf_path = apt_conf_pb.as_path();
    let _ = fs::remove_file(apt_conf_path);
    write_file_mode(apt_conf_path, expand_script(APT_CONF).as_bytes(), 0o644);

    mkdir_p(&Path::new(prefix_path()).join("etc/profile.d"), 0o700);
    const PROF_TEXT: &str = concat!(
        "if [ -f \"__PREFIX__/lib/libmtermux-redirect.so\" ]; then\n",
        "  export LD_PRELOAD=\"__PREFIX__/lib/libmtermux-redirect.so\"\n",
        "fi\n",
        "export HISTCONTROL=ignoredups:erasedups\n",
        "export HISTSIZE=10000\n",
        "export HISTFILESIZE=20000\n",
        "export PROOT_TMP_DIR=__PREFIX__/tmp\n"
    );
    write_file_mode(
        &Path::new(prefix_path()).join("etc/profile.d/99-mtermux-preload.sh"),
        expand_script(PROF_TEXT).as_bytes(),
        0o644,
    );

    run_second_stage_bootstrap_silently(&dst_so, just_extracted);
    install_unified_redirect_library(native_lib_dir);

    let bashrc_path = Path::new(home_path()).join(".bashrc");
    const RC_TEXT: &str = concat!(
        "export TERM=xterm-256color\n",
        "export COLORTERM=truecolor\n",
        "export PREFIX=__PREFIX__\n",
        "export HOME=__HOME__\n",
        "export TMPDIR=__PREFIX__/tmp\n",
        "export PROOT_TMP_DIR=__PREFIX__/tmp\n",
        "case \":$PATH:\" in *\":$PREFIX/bin:\"*) ;; *) export PATH=\"$PREFIX/bin:$PREFIX/bin/applets:$PATH:/system/bin:/system/xbin\" ;; esac\n",
        "if [ -f \"$PREFIX/lib/libmtermux-redirect.so\" ]; then\n",
        "  export LD_PRELOAD=\"$PREFIX/lib/libmtermux-redirect.so\"\n",
        "fi\n",
        "export HISTCONTROL=ignoredups:erasedups\n",
        "export HISTSIZE=10000\n",
        "export HISTFILESIZE=20000\n",
        "shopt -s histappend 2>/dev/null || true\n",
        "PROMPT_COMMAND='history -a'\n",
        "alias ll='ls -lah --color=auto'\n",
        "alias update='pkg update -y && pkg upgrade -y'\n",
        "PS1='\\[\\e[1;38;2;110;148;204m\\]\\w\\[\\e[0m\\] \\[\\e[1;90m\\]›\\[\\e[0m\\] '\n"
    );
    if just_extracted || !bashrc_path.exists() {
        write_file_mode(&bashrc_path, expand_script(RC_TEXT).as_bytes(), 0o600);
    }

    let _ = fs::remove_file(Path::new(prefix_path()).join("etc/motd"));
    *initialized = true;
}
