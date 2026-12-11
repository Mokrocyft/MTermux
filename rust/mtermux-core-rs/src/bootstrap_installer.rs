//! Pure Rust Bootstrap ZIP Extractor & Android 17 Environment Initializer (`com.mtermux`).
//!
//! Replaces ~720 lines of C++ (`extractBootstrapInCpp26`, `initializeEnvironmentAndAutoUpdater`,
//! `installUnifiedRedirectLibrary`, `installBuiltInSudoWrapper`, `wrapCommonDirectExecBinaries`,
//! and `runSecondStageBootstrapSilently`) with memory-safe Rust.

use std::fs::{self, OpenOptions};
use std::io::Write;
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::sync::Mutex;

#[cfg(unix)]
use std::os::unix::fs::{OpenOptionsExt, PermissionsExt, symlink};

use crate::{md5, redirect, security};

const APP_ROOT_PATH: &str = "/data/data/com.mtermux";
const FILES_REAL_PATH: &str = "/data/data/com.mtermux/file";
const FILES_LINK_PATH: &str = "/data/data/com.mtermux/files";
const PREFIX_PATH: &str = "/data/data/com.mtermux/file/usr";
const STAGING_PATH: &str = "/data/data/com.mtermux/file/usr-staging";
const HOME_PATH: &str = "/data/data/com.mtermux/file/home";
const BIN_PATH: &str = "/data/data/com.mtermux/file/usr/bin";
const LIB_PATH: &str = "/data/data/com.mtermux/file/usr/lib";
const TMP_PATH: &str = "/data/data/com.mtermux/file/usr/tmp";
const APT_ARCHIVES_PARTIAL: &str = "/data/data/com.mtermux/cach/apt/archives/partial";
const SECOND_STAGE_MARKER: &str = "/data/data/com.mtermux/file/usr/etc/.mtermux_second_stage_v4";

/// C callback for raw DEFLATE (`inflateInit2(-MAX_WBITS)`) supplied by Android NDK `libz`.
pub type InflateRawFn =
    unsafe extern "C" fn(src: *const u8, src_len: usize, dst: *mut u8, dst_len: usize) -> bool;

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

fn patch_buffer_tokens_in_place(buf: &mut [u8]) {
    let _ = redirect::replace_all_16(buf, redirect::OLD_FILES_16, redirect::NEW_FILES_16);
    let _ = redirect::replace_all_16(buf, redirect::OLD_CACHE_16, redirect::NEW_CACHE_16);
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
                    if let Some(old_md5) = p2.next()
                        && let Some(rel) = cf_abs.strip_prefix(&usr_pref)
                    {
                        let suffix = p2.next().map(|s| format!(" {s}")).unwrap_or_default();
                        let disk_path = staging.join(rel);
                        if let Some(real_md5) = md5::md5_file_hex(&disk_path)
                            && real_md5.len() == 32
                            && real_md5 != old_md5
                        {
                            line = format!(" {cf_abs} {real_md5}{suffix}");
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
    inflate_raw: Option<InflateRawFn>,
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
                let Some(infl) = inflate_raw else {
                    continue;
                };
                let ok = unsafe {
                    infl(
                        zip_data.as_ptr().add(data_offset),
                        comp_size,
                        out_buf.as_mut_ptr(),
                        uncomp_sz,
                    )
                };
                if !ok {
                    continue;
                }
            } else {
                continue;
            }
            patch_buffer_tokens_in_place(&mut out_buf);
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

pub fn extract_bootstrap_zip(zip_data: &[u8], inflate_raw: Option<InflateRawFn>) -> bool {
    extract_bootstrap_zip_to(
        zip_data,
        Path::new(STAGING_PATH),
        Path::new(PREFIX_PATH),
        inflate_raw,
    )
}

fn install_unified_redirect_library(native_lib_dir: &str) {
    let dst_so = PathBuf::from(LIB_PATH).join("libmtermux-redirect.so");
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
            "/data/data/com.mtermux/file/usr/lib/libtermux-exec.so",
            "/data/data/com.mtermux/file/usr/lib/libtermux-exec-ld-preload.so",
            "/data/data/com.mtermux/file/usr/lib/libtermux-exec-direct-ld-preload.so",
            "/data/data/com.mtermux/file/usr/lib/libtermux-exec-nosandbox-ld-preload.so",
        ];
        for alias in EXEC_ALIASES {
            force_symlink("libmtermux-redirect.so", Path::new(alias));
        }
    }
}

fn wrap_binary_for_direct_exec(bin_name: &str, exec_proxy_path: &str) {
    let bin_path = Path::new(BIN_PATH).join(bin_name);
    let real_dir = Path::new(BIN_PATH).join(".mtermux-real");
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
                    format!("{BIN_PATH}/{target_str}")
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
    let bin_path = Path::new(BIN_PATH).join(bin_name);
    let real_path = Path::new(BIN_PATH).join(".mtermux-real").join(bin_name);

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
        mkdir_p(Path::new("/data/data/com.mtermux/file/usr/etc"), 0o700);
        write_file_mode(
            Path::new("/data/data/com.mtermux/file/usr/etc/.mtermux_native_lib_dir"),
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
    mkdir_p(&Path::new(BIN_PATH).join(".mtermux-real"), 0o700);

    const DIRECT_EXEC_BINS: &[&str] = &["git", "ssh", "scp", "sftp", "ssh-keygen", "gpg", "gpgv"];
    for name in DIRECT_EXEC_BINS {
        wrap_binary_for_direct_exec(name, &exec_proxy_str);
    }
}

fn install_builtin_wrappers(native_lib_dir: &str) {
    const SUDO_SCRIPT: &str = r#"#!/data/data/com.mtermux/file/usr/bin/sh
for s in /data/adb/ksu/bin/su /data/adb/ap/bin/su /debug_ramdisk/su /sbin/su /system/bin/su /system/xbin/su; do
  if [ -x "$s" ]; then SU_BIN="$s"; break; fi
done
if [ -z "$SU_BIN" ]; then echo 'No su binary found on device' >&2; exit 1; fi
MM_FLAG=""
case "$SU_BIN" in /data/adb/ksu/*|/data/adb/ap/*|/debug_ramdisk/*|/sbin/*) MM_FLAG="--mount-master" ;; esac
unset LD_PRELOAD
sq() { printf "'%s'" "$(printf '%s' "$1" | sed "s/'/'\\''/g")"; }
ENV_PREFIX='unset LD_PRELOAD; export PATH=/data/data/com.mtermux/file/usr/bin:/data/data/com.mtermux/file/usr/bin/applets:/sbin:/system/bin:/system/xbin; export LD_LIBRARY_PATH=/data/data/com.mtermux/file/usr/lib; export PREFIX=/data/data/com.mtermux/file/usr; export HOME=/data/data/com.mtermux/file/home; export TMPDIR=/data/data/com.mtermux/file/usr/tmp'
if [ $# -eq 0 ] || [ "$1" = "-s" ] || [ "$1" = "-i" ]; then
  INNER="$ENV_PREFIX; exec /data/data/com.mtermux/file/usr/bin/bash -l"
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
        Path::new("/data/data/com.mtermux/file/usr/bin/sudo"),
        SUDO_SCRIPT.as_bytes(),
        0o700,
    );

    const SU_SCRIPT: &str = r#"#!/data/data/com.mtermux/file/usr/bin/sh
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
        Path::new("/data/data/com.mtermux/file/usr/bin/su"),
        SU_SCRIPT.as_bytes(),
        0o700,
    );

    const OPEN_URL_SCRIPT: &str = r#"#!/data/data/com.mtermux/file/usr/bin/sh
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
        "/data/data/com.mtermux/file/usr/bin/termux-open-url",
        "/data/data/com.mtermux/file/usr/bin/xdg-open",
        "/data/data/com.mtermux/file/usr/bin/termux-open",
        "/data/data/com.mtermux/file/usr/bin/sensible-browser",
        "/data/data/com.mtermux/file/usr/bin/www-browser",
        "/data/data/com.mtermux/file/usr/bin/x-www-browser",
    ];
    for p in OPEN_ALIASES {
        if has_native_open {
            force_symlink(&native_open.to_string_lossy(), Path::new(p));
        } else {
            let _ = fs::remove_file(p);
            write_file_mode(Path::new(p), OPEN_URL_SCRIPT.as_bytes(), 0o755);
        }
    }

    const CLIP_SET_SCRIPT: &str = r#"#!/data/data/com.mtermux/file/usr/bin/sh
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
        "/data/data/com.mtermux/file/usr/bin/termux-clipboard-set",
        "/data/data/com.mtermux/file/usr/bin/xclip",
        "/data/data/com.mtermux/file/usr/bin/xsel",
        "/data/data/com.mtermux/file/usr/bin/wl-copy",
        "/data/data/com.mtermux/file/usr/bin/pbcopy",
    ];
    for p in CLIP_ALIASES {
        if has_native_clip {
            force_symlink(&native_clip.to_string_lossy(), Path::new(p));
        } else {
            let _ = fs::remove_file(p);
            write_file_mode(Path::new(p), CLIP_SET_SCRIPT.as_bytes(), 0o755);
        }
    }

    let reload_path = Path::new("/data/data/com.mtermux/file/usr/bin/termux-reload-settings");
    let _ = fs::remove_file(reload_path);
    write_file_mode(
        reload_path,
        b"#!/data/data/com.mtermux/file/usr/bin/sh\nexit 0\n",
        0o755,
    );
}

fn run_second_stage_bootstrap_silently(preload_path: &Path, force_run: bool) {
    let marker = Path::new(SECOND_STAGE_MARKER);
    if !force_run && marker.exists() {
        return;
    }
    let bash_bin = Path::new("/data/data/com.mtermux/file/usr/bin/bash");
    if !bash_bin.is_file() {
        return;
    }

    let mut cmd = Command::new(bash_bin);
    cmd.args(["-l", "-c", "true"])
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .current_dir(HOME_PATH)
        .env("PREFIX", PREFIX_PATH)
        .env("HOME", HOME_PATH)
        .env("TMPDIR", TMP_PATH)
        .env(
            "PATH",
            "/data/data/com.mtermux/file/usr/bin:/data/data/com.mtermux/file/usr/bin/applets:/system/bin",
        )
        .env("LD_LIBRARY_PATH", LIB_PATH)
        .env("ANDROID__BUILD_VERSION_SDK", "37");
    if preload_path.is_file() {
        cmd.env("LD_PRELOAD", preload_path);
    }

    let status = cmd.status();
    if status.is_err() {
        // Fallback via Android dynamic linker64
        let mut lcmd = Command::new("/system/bin/linker64");
        lcmd.args(["/data/data/com.mtermux/file/usr/bin/bash", "-l", "-c", "true"])
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::null())
            .current_dir(HOME_PATH)
            .env("PREFIX", PREFIX_PATH)
            .env("HOME", HOME_PATH)
            .env("TMPDIR", TMP_PATH)
            .env(
                "PATH",
                "/data/data/com.mtermux/file/usr/bin:/data/data/com.mtermux/file/usr/bin/applets:/system/bin",
            )
            .env("LD_LIBRARY_PATH", LIB_PATH)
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

    for dir in [
        APP_ROOT_PATH,
        FILES_REAL_PATH,
        FILES_LINK_PATH,
        HOME_PATH,
        TMP_PATH,
        APT_ARCHIVES_PARTIAL,
        "/data/data/com.mtermux/cache/apt/archives/partial",
        "/data/data/com.mtermux/file/usr/var/lib/proot-distro/installed-rootfs",
    ] {
        mkdir_p(Path::new(dir), 0o700);
    }

    force_symlink(PREFIX_PATH, Path::new("/data/data/com.mtermux/files/usr"));
    force_symlink(HOME_PATH, Path::new("/data/data/com.mtermux/files/home"));

    let chosen_mirrors = Path::new("/data/data/com.mtermux/file/usr/etc/termux/chosen_mirrors");
    let default_mirrors = Path::new("/data/data/com.mtermux/file/usr/etc/termux/mirrors/default");
    if fs::symlink_metadata(chosen_mirrors).is_err() && default_mirrors.exists() {
        force_symlink(&default_mirrors.to_string_lossy(), chosen_mirrors);
    }

    ensure_executable_permissions_in_dir(Path::new(BIN_PATH));
    ensure_executable_permissions_in_dir(Path::new("/data/data/com.mtermux/file/usr/libexec"));
    ensure_executable_permissions_in_dir(Path::new("/data/data/com.mtermux/file/usr/lib/apt"));

    install_unified_redirect_library(native_lib_dir);
    install_builtin_wrappers(native_lib_dir);
    wrap_common_direct_exec_binaries(native_lib_dir);
    let dst_so = PathBuf::from(LIB_PATH).join("libmtermux-redirect.so");

    ensure_executable_permissions_in_dir(Path::new(
        "/data/data/com.mtermux/file/usr/var/lib/dpkg/info",
    ));
    mkdir_p(Path::new("/data/data/com.mtermux/file/usr/var/log/apt"), 0o700);
    mkdir_p(
        Path::new("/data/data/com.mtermux/file/usr/etc/apt/apt.conf.d"),
        0o700,
    );

    const APT_CONF: &str = concat!(
        "Dir \"/\";\n",
        "Dir::State \"/data/data/com.mtermux/file/usr/var/lib/apt\";\n",
        "Dir::State::status \"/data/data/com.mtermux/file/usr/var/lib/dpkg/status\";\n",
        "Dir::Cache \"/data/data/com.mtermux/cach/apt\";\n",
        "Dir::Cache::archives \"/data/data/com.mtermux/cach/apt/archives\";\n",
        "Dir::Log \"/data/data/com.mtermux/file/usr/var/log/apt\";\n",
        "Dir::Etc \"/data/data/com.mtermux/file/usr/etc/apt\";\n",
        "Dir::Bin::dpkg \"/data/data/com.mtermux/file/usr/bin/dpkg\";\n",
        "Dir::Bin::Methods \"/data/data/com.mtermux/file/usr/lib/apt/methods\";\n",
        "Dir::Bin::gpg \"/data/data/com.mtermux/file/usr/bin/gpgv\";\n",
        "Acquire::Sandbox::User \"root\";\n",
        "Dpkg::Options {\n",
        "   \"--force-not-root\";\n",
        "   \"--force-bad-path\";\n",
        "   \"--force-overwrite\";\n",
        "   \"--force-confdef\";\n",
        "   \"--force-confold\";\n",
        "};\n"
    );
    let apt_conf_path = Path::new("/data/data/com.mtermux/file/usr/etc/apt/apt.conf.d/00mtermux");
    let _ = fs::remove_file(apt_conf_path);
    write_file_mode(apt_conf_path, APT_CONF.as_bytes(), 0o644);

    mkdir_p(Path::new("/data/data/com.mtermux/file/usr/etc/profile.d"), 0o700);
    const PROF_TEXT: &str = concat!(
        "if [ -f \"/data/data/com.mtermux/file/usr/lib/libmtermux-redirect.so\" ]; then\n",
        "  export LD_PRELOAD=\"/data/data/com.mtermux/file/usr/lib/libmtermux-redirect.so\"\n",
        "fi\n",
        "export HISTCONTROL=ignoredups:erasedups\n",
        "export HISTSIZE=10000\n",
        "export HISTFILESIZE=20000\n",
        "export PROOT_TMP_DIR=/data/data/com.mtermux/file/usr/tmp\n"
    );
    write_file_mode(
        Path::new("/data/data/com.mtermux/file/usr/etc/profile.d/99-mtermux-preload.sh"),
        PROF_TEXT.as_bytes(),
        0o644,
    );

    run_second_stage_bootstrap_silently(&dst_so, just_extracted);
    install_unified_redirect_library(native_lib_dir);

    let bashrc_path = Path::new(HOME_PATH).join(".bashrc");
    const RC_TEXT: &str = concat!(
        "export TERM=xterm-256color\n",
        "export COLORTERM=truecolor\n",
        "export PREFIX=/data/data/com.mtermux/file/usr\n",
        "export HOME=/data/data/com.mtermux/file/home\n",
        "export TMPDIR=/data/data/com.mtermux/file/usr/tmp\n",
        "export PROOT_TMP_DIR=/data/data/com.mtermux/file/usr/tmp\n",
        "export PATH=\"$PREFIX/bin:$PREFIX/bin/applets:/system/bin:/system/xbin\"\n",
        "export LD_LIBRARY_PATH=\"$PREFIX/lib\"\n",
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
        write_file_mode(&bashrc_path, RC_TEXT.as_bytes(), 0o600);
    }

    let _ = fs::remove_file("/data/data/com.mtermux/file/usr/etc/motd");
    *initialized = true;
}
