//! Pure-Rust archive extractor for `.zip`, `.tar`, `.tar.gz`, and `.tgz`.
//!
//! Uses `crate::deflate::inflate_raw` (zero external crates) with strict Zip-Slip
//! path-traversal guards and Unix permission preservation, eliminating `unzip`,
//! `python3 -m zipfile`, and `tar` subprocesses for local archive extraction.

use std::fs::{self, File};
use std::io::Write;
use std::path::{Component, Path, PathBuf};

use crate::deflate;
use crate::root_daemon;

#[cfg(unix)]
use std::os::unix::fs::PermissionsExt;

const MAX_ARCHIVE_BYTES: usize = 256 * 1024 * 1024;

fn safe_join(dst_dir: &Path, raw_name: &str) -> Option<PathBuf> {
    let trimmed = raw_name.trim_start_matches('/');
    if trimmed.is_empty() {
        return None;
    }
    let mut out = PathBuf::from(dst_dir);
    for comp in Path::new(trimmed).components() {
        match comp {
            Component::Normal(seg) => out.push(seg),
            Component::CurDir => {}
            Component::ParentDir | Component::RootDir | Component::Prefix(_) => return None,
        }
    }
    if out == dst_dir {
        return None;
    }
    Some(out)
}

fn write_extracted_file(target: &Path, data: &[u8], mode: Option<u32>) -> std::io::Result<()> {
    if let Some(parent) = target.parent() {
        fs::create_dir_all(parent)?;
    }
    let mut f = File::create(target)?;
    f.write_all(data)?;
    #[cfg(unix)]
    if let Some(m) = mode {
        let masked = m & 0o777;
        if masked != 0 {
            let _ = fs::set_permissions(target, fs::Permissions::from_mode(masked));
        }
    }
    Ok(())
}

fn read_u16_le(b: &[u8], off: usize) -> Option<u16> {
    let s = b.get(off..off + 2)?;
    Some(u16::from_le_bytes([s[0], s[1]]))
}

fn read_u32_le(b: &[u8], off: usize) -> Option<u32> {
    let s = b.get(off..off + 4)?;
    Some(u32::from_le_bytes([s[0], s[1], s[2], s[3]]))
}

/// Extracts a ZIP archive (Stored method 0 and Deflate method 8) into `dst_dir`.
pub fn extract_zip_bytes(data: &[u8], dst_dir: &Path) -> Result<usize, &'static str> {
    if data.len() < 22 {
        return Err("zip too small");
    }
    let search_start = data.len().saturating_sub(65535 + 22);
    let mut eocd_off = None;
    for pos in (search_start..=data.len() - 22).rev() {
        if data.get(pos..pos + 4) == Some(b"PK\x05\x06") {
            eocd_off = Some(pos);
            break;
        }
    }
    let eocd = eocd_off.ok_or("missing zip EOCD")?;
    let total_entries = read_u16_le(data, eocd + 10).ok_or("bad EOCD")? as usize;
    let cd_size = read_u32_le(data, eocd + 12).ok_or("bad EOCD")? as usize;
    let cd_off = read_u32_le(data, eocd + 16).ok_or("bad EOCD")? as usize;
    if cd_off.saturating_add(cd_size) > data.len() {
        return Err("truncated central directory");
    }

    fs::create_dir_all(dst_dir).map_err(|_| "cannot create dst dir")?;
    let mut pos = cd_off;
    let mut extracted = 0usize;

    for _ in 0..total_entries {
        if pos + 46 > cd_off + cd_size || data.get(pos..pos + 4) != Some(b"PK\x01\x02") {
            break;
        }
        let method = read_u16_le(data, pos + 10).ok_or("bad CD")?;
        let comp_size = read_u32_le(data, pos + 20).ok_or("bad CD")? as usize;
        let uncomp_size = read_u32_le(data, pos + 24).ok_or("bad CD")? as usize;
        let name_len = read_u16_le(data, pos + 28).ok_or("bad CD")? as usize;
        let extra_len = read_u16_le(data, pos + 30).ok_or("bad CD")? as usize;
        let comment_len = read_u16_le(data, pos + 32).ok_or("bad CD")? as usize;
        let ext_attr = read_u32_le(data, pos + 38).ok_or("bad CD")?;
        let lfh_off = read_u32_le(data, pos + 42).ok_or("bad CD")? as usize;

        let name_bytes = data
            .get(pos + 46..pos + 46 + name_len)
            .ok_or("bad CD name")?;
        let name = std::str::from_utf8(name_bytes).unwrap_or("");
        pos += 46 + name_len + extra_len + comment_len;

        if let Some(target) = safe_join(dst_dir, name) {
            if name.ends_with('/') {
                let _ = fs::create_dir_all(&target);
                extracted += 1;
                continue;
            }
            if lfh_off + 30 > data.len() || data.get(lfh_off..lfh_off + 4) != Some(b"PK\x03\x04") {
                return Err("bad LFH");
            }
            let lfh_name_len = read_u16_le(data, lfh_off + 26).ok_or("bad LFH")? as usize;
            let lfh_extra_len = read_u16_le(data, lfh_off + 28).ok_or("bad LFH")? as usize;
            let data_off = lfh_off + 30 + lfh_name_len + lfh_extra_len;
            let payload = data
                .get(data_off..data_off.saturating_add(comp_size))
                .ok_or("truncated zip entry")?;

            let unix_mode = {
                let m = (ext_attr >> 16) & 0o777;
                if m != 0 { Some(m) } else { None }
            };

            match method {
                0 => {
                    write_extracted_file(&target, payload, unix_mode)
                        .map_err(|_| "write failed")?;
                    extracted += 1;
                }
                8 => {
                    let mut inflated = vec![0u8; uncomp_size];
                    if !deflate::inflate_raw_into(payload, &mut inflated) {
                        return Err("deflate error");
                    }
                    write_extracted_file(&target, &inflated, unix_mode)
                        .map_err(|_| "write failed")?;
                    extracted += 1;
                }
                _ => return Err("unsupported zip compression method"),
            }
        }
    }
    Ok(extracted)
}

fn parse_octal(field: &[u8]) -> u64 {
    let mut val = 0u64;
    for &b in field {
        if b == 0 || b == b' ' {
            if val > 0 {
                break;
            }
            continue;
        }
        if (b'0'..=b'7').contains(&b) {
            val = (val << 3) | u64::from(b - b'0');
        }
    }
    val
}

fn cstr_trim(field: &[u8]) -> &str {
    let end = field.iter().position(|&b| b == 0).unwrap_or(field.len());
    std::str::from_utf8(&field[..end]).unwrap_or("")
}

/// Extracts a POSIX/USTAR/GNU `.tar` stream into `dst_dir`.
pub fn extract_tar_bytes(data: &[u8], dst_dir: &Path) -> Result<usize, &'static str> {
    fs::create_dir_all(dst_dir).map_err(|_| "cannot create dst dir")?;
    let mut pos = 0usize;
    let mut extracted = 0usize;
    let mut gnu_long_name: Option<String> = None;

    while pos + 512 <= data.len() {
        let hdr = &data[pos..pos + 512];
        pos += 512;
        if hdr.iter().all(|&b| b == 0) {
            break;
        }
        let size = parse_octal(&hdr[124..136]) as usize;
        let mode = parse_octal(&hdr[100..108]) as u32;
        let typeflag = hdr[156];
        let payload = data
            .get(pos..pos.saturating_add(size))
            .ok_or("truncated tar entry")?;
        let padded = (size + 511) & !511;
        pos = pos.saturating_add(padded);

        if typeflag == b'L' {
            let s = cstr_trim(payload).to_string();
            gnu_long_name = Some(s);
            continue;
        }
        if typeflag == b'x' || typeflag == b'g' || typeflag == b'K' {
            continue;
        }

        let name = if let Some(long) = gnu_long_name.take() {
            long
        } else {
            let base = cstr_trim(&hdr[0..100]);
            let prefix = cstr_trim(&hdr[345..500]);
            if prefix.is_empty() {
                base.to_string()
            } else {
                format!("{prefix}/{base}")
            }
        };

        let Some(target) = safe_join(dst_dir, &name) else {
            continue;
        };

        match typeflag {
            b'5' => {
                let _ = fs::create_dir_all(&target);
                extracted += 1;
            }
            b'0' | 0 => {
                write_extracted_file(&target, payload, Some(mode)).map_err(|_| "write failed")?;
                extracted += 1;
            }
            b'2' => {
                #[cfg(unix)]
                {
                    let link_target = cstr_trim(&hdr[157..257]);
                    if !link_target.is_empty() {
                        if let Some(parent) = target.parent() {
                            let _ = fs::create_dir_all(parent);
                        }
                        let _ = fs::remove_file(&target);
                        let _ = std::os::unix::fs::symlink(link_target, &target);
                        extracted += 1;
                    }
                }
            }
            _ => {}
        }
    }
    Ok(extracted)
}

/// Decompresses an RFC 1952 GZIP stream using `crate::deflate::inflate_raw`.
pub fn gunzip_bytes(data: &[u8]) -> Result<Vec<u8>, &'static str> {
    if data.len() < 18 || data[0] != 0x1F || data[1] != 0x8B || data[2] != 8 {
        return Err("invalid gzip header");
    }
    let flg = data[3];
    let mut pos = 10usize;
    if (flg & 0x04) != 0 {
        let xlen = read_u16_le(data, pos).ok_or("bad gzip extra")? as usize;
        pos += 2 + xlen;
    }
    if (flg & 0x08) != 0 {
        while pos < data.len() && data[pos] != 0 {
            pos += 1;
        }
        pos += 1;
    }
    if (flg & 0x10) != 0 {
        while pos < data.len() && data[pos] != 0 {
            pos += 1;
        }
        pos += 1;
    }
    if (flg & 0x02) != 0 {
        pos += 2;
    }
    if pos + 8 > data.len() {
        return Err("truncated gzip");
    }
    let isize_hint = read_u32_le(data, data.len() - 4).unwrap_or(0) as usize;
    let mut out = vec![0u8; isize_hint];
    if !deflate::inflate_raw_into(&data[pos..data.len() - 8], &mut out) {
        return Err("gzip inflate error");
    }
    Ok(out)
}

fn shell_escape_single(s: &str) -> String {
    let mut out = String::with_capacity(s.len() + 2);
    out.push('\'');
    for ch in s.chars() {
        if ch == '\'' {
            out.push_str("'\"'\"'");
        } else {
            out.push(ch);
        }
    }
    out.push('\'');
    out
}

/// Extracts `.zip`, `.tar`, `.tar.gz`, or `.tgz` natively in Rust, falling back to `root_daemon`
/// only if `allow_root_fallback` is true and direct I/O fails (e.g. root-owned destination).
pub fn extract_archive(archive_path: &str, dst_dir: &str, allow_root_fallback: bool) -> bool {
    let ap = archive_path.trim();
    let dp = dst_dir.trim();
    if ap.is_empty() || dp.is_empty() {
        return false;
    }
    let lower = ap.to_ascii_lowercase();
    let direct_ok = match fs::metadata(ap) {
        Ok(meta) if meta.len() as usize <= MAX_ARCHIVE_BYTES => {
            if let Ok(bytes) = fs::read(ap) {
                let dst = Path::new(dp);
                if lower.ends_with(".zip") {
                    extract_zip_bytes(&bytes, dst).is_ok()
                } else if lower.ends_with(".tar.gz") || lower.ends_with(".tgz") {
                    gunzip_bytes(&bytes)
                        .and_then(|tar| extract_tar_bytes(&tar, dst))
                        .is_ok()
                } else if lower.ends_with(".tar") {
                    extract_tar_bytes(&bytes, dst).is_ok()
                } else {
                    false
                }
            } else {
                false
            }
        }
        _ => false,
    };

    if direct_ok {
        return true;
    }
    if allow_root_fallback {
        let cmd = if lower.ends_with(".zip") {
            format!(
                "cd -- {} && (unzip -o -- {} || python3 -m zipfile -e {} .)",
                shell_escape_single(dp),
                shell_escape_single(ap),
                shell_escape_single(ap)
            )
        } else {
            format!(
                "cd -- {} && tar -xf {}",
                shell_escape_single(dp),
                shell_escape_single(ap)
            )
        };
        return root_daemon::exec_root_shell_command(&cmd, 60_000).0;
    }
    false
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::zip_writer;
    use std::time::{SystemTime, UNIX_EPOCH};

    fn tmp_dir(tag: &str) -> PathBuf {
        let ns = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .map(|d| d.as_nanos())
            .unwrap_or(0);
        let d = std::env::temp_dir().join(format!("mtermux_arc_{tag}_{}_{ns}", std::process::id()));
        let _ = fs::create_dir_all(&d);
        d
    }

    #[test]
    fn zip_roundtrip_and_zip_slip_blocked() {
        let root = tmp_dir("zip");
        let src_dir = root.join("src");
        let _ = fs::create_dir_all(&src_dir);
        let _ = fs::write(src_dir.join("hello.txt"), b"native rust zip extract!");
        let zip_file = root.join("test.zip");
        assert!(zip_writer::compress_paths_to_zip(
            &[src_dir.to_str().unwrap_or("")],
            zip_file.to_str().unwrap_or("")
        ));

        let out_dir = root.join("out");
        assert!(extract_archive(
            zip_file.to_str().unwrap_or(""),
            out_dir.to_str().unwrap_or(""),
            false
        ));
        assert_eq!(
            fs::read_to_string(out_dir.join("src/hello.txt")).unwrap_or_default(),
            "native rust zip extract!"
        );
        assert!(safe_join(&out_dir, "../escape.txt").is_none());
        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn tar_extract_works() {
        let root = tmp_dir("tar");
        let content = b"hello tar!";
        let mut tar = vec![0u8; 512 * 4];
        tar[..9].copy_from_slice(b"a/msg.txt");
        tar[100..107].copy_from_slice(b"0000644");
        let sz_oct = format!("{:011o}", content.len());
        tar[124..135].copy_from_slice(sz_oct.as_bytes());
        tar[156] = b'0';
        tar[512..512 + content.len()].copy_from_slice(content);

        let out_dir = root.join("out");
        assert_eq!(extract_tar_bytes(&tar, &out_dir), Ok(1));
        assert_eq!(
            fs::read_to_string(out_dir.join("a/msg.txt")).unwrap_or_default(),
            "hello tar!"
        );
        let _ = fs::remove_dir_all(&root);
    }
}
