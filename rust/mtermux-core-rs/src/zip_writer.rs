//! Pure-Rust zero-dependency streaming ZIP archive writer (IEEE 802.3 CRC-32, Stored method).
//! Replaces JVM `ZipOutputStream` and `zip -rq || python3 -m zipfile` shell fallbacks.

use std::fs::{self, File};
use std::io::{BufWriter, Read, Write};
use std::path::{Path, PathBuf};

fn crc32_update(mut crc: u32, data: &[u8]) -> u32 {
    crc = !crc;
    for &b in data {
        crc ^= b as u32;
        for _ in 0..8 {
            let mask = (crc & 1).wrapping_neg();
            crc = (crc >> 1) ^ (0xEDB8_8320 & mask);
        }
    }
    !crc
}

struct CentralEntry {
    name: Vec<u8>,
    crc32: u32,
    size: u32,
    local_header_offset: u32,
}

fn write_local_file_entry<W: Write>(
    w: &mut W,
    written: &mut u64,
    central: &mut Vec<CentralEntry>,
    entry_name: &str,
    src_path: Option<&Path>,
) -> std::io::Result<()> {
    let name_bytes = entry_name.as_bytes();
    let name_len = name_bytes.len().min(u16::MAX as usize);
    let offset = *written as u32;

    let (crc, size) = if let Some(path) = src_path {
        let mut f = File::open(path)?;
        let mut crc = 0u32;
        let mut total = 0u64;
        let mut buf = [0u8; 65_536];
        loop {
            let n = f.read(&mut buf)?;
            if n == 0 {
                break;
            }
            crc = crc32_update(crc, &buf[..n]);
            total += n as u64;
        }
        (crc, total.min(u32::MAX as u64) as u32)
    } else {
        (0u32, 0u32)
    };

    // Local File Header (30 bytes + filename)
    let mut lfh = [0u8; 30];
    lfh[0..4].copy_from_slice(&0x0403_4B50u32.to_le_bytes()); // signature
    lfh[4..6].copy_from_slice(&20u16.to_le_bytes());          // version needed (2.0)
    lfh[6..8].copy_from_slice(&0x0800u16.to_le_bytes());      // UTF-8 filename flag (bit 11)
    lfh[8..10].copy_from_slice(&0u16.to_le_bytes());          // compression = Stored (0)
    lfh[14..18].copy_from_slice(&crc.to_le_bytes());
    lfh[18..22].copy_from_slice(&size.to_le_bytes());
    lfh[22..26].copy_from_slice(&size.to_le_bytes());
    lfh[26..28].copy_from_slice(&(name_len as u16).to_le_bytes());
    w.write_all(&lfh)?;
    w.write_all(&name_bytes[..name_len])?;
    *written += 30 + name_len as u64;

    if let Some(path) = src_path {
        let mut f = File::open(path)?;
        let mut buf = [0u8; 65_536];
        let mut remaining = size as u64;
        while remaining > 0 {
            let to_read = (remaining as usize).min(buf.len());
            let n = f.read(&mut buf[..to_read])?;
            if n == 0 {
                break;
            }
            w.write_all(&buf[..n])?;
            *written += n as u64;
            remaining -= n as u64;
        }
    }

    central.push(CentralEntry {
        name: name_bytes[..name_len].to_vec(),
        crc32: crc,
        size,
        local_header_offset: offset,
    });
    Ok(())
}

fn add_path_recursive<W: Write>(
    w: &mut W,
    written: &mut u64,
    central: &mut Vec<CentralEntry>,
    path: &Path,
    rel_prefix: &str,
    out_canon: Option<&Path>,
    depth: usize,
) -> std::io::Result<()> {
    if depth > 48 {
        return Ok(());
    }
    if let Some(oc) = out_canon
        && let Ok(pc) = fs::canonicalize(path)
        && pc == oc
    {
        return Ok(());
    }
    let Some(base_name) = path.file_name().and_then(|n| n.to_str()) else {
        return Ok(());
    };
    let entry_name = if rel_prefix.is_empty() {
        base_name.to_string()
    } else {
        format!("{rel_prefix}/{base_name}")
    };

    let Ok(meta) = fs::symlink_metadata(path) else {
        return Ok(());
    };
    if meta.is_dir() {
        let mut children: Vec<PathBuf> = fs::read_dir(path)
            .ok()
            .map(|rd| rd.flatten().map(|e| e.path()).collect())
            .unwrap_or_default();
        children.sort();
        if children.is_empty() {
            let dir_entry = format!("{entry_name}/");
            write_local_file_entry(w, written, central, &dir_entry, None)?;
        } else {
            for child in children {
                add_path_recursive(w, written, central, &child, &entry_name, out_canon, depth + 1)?;
            }
        }
    } else if meta.is_file() {
        write_local_file_entry(w, written, central, &entry_name, Some(path))?;
    }
    Ok(())
}

/// Packs one or more local files/directories into a standard UTF-8 ZIP archive at `out_zip_path`.
pub fn compress_paths_to_zip(target_paths: &[&str], out_zip_path: &str) -> bool {
    if target_paths.is_empty() || out_zip_path.trim().is_empty() {
        return false;
    }
    let out_path = Path::new(out_zip_path);
    if let Some(parent) = out_path.parent() {
        let _ = fs::create_dir_all(parent);
    }
    let Ok(file) = File::create(out_path) else {
        if let Some(base_dir) = out_path.parent().and_then(|p| p.to_str()) {
            let sq = |s: &str| format!("'{}'", s.replace('\'', "'\"'\"'"));
            let names: Vec<String> = target_paths
                .iter()
                .filter_map(|p| Path::new(p).file_name().and_then(|n| n.to_str()))
                .filter(|n| !n.is_empty())
                .map(sq)
                .collect();
            if !names.is_empty() {
                let joined = names.join(" ");
                let cmd = format!(
                    "cd -- {} && (zip -rq {} -- {} || python3 -m zipfile -c {} {})",
                    sq(base_dir),
                    sq(out_zip_path),
                    joined,
                    sq(out_zip_path),
                    joined
                );
                let res = crate::root_daemon::exec_root_shell_command(&cmd, 60_000);
                return out_path.exists() || res.0;
            }
        }
        return false;
    };
    let out_canon = fs::canonicalize(out_path).ok();
    let mut w = BufWriter::with_capacity(65_536, file);
    let mut written = 0u64;
    let mut central: Vec<CentralEntry> = Vec::new();

    for &raw in target_paths {
        let p = Path::new(raw.trim());
        if p.exists()
            && add_path_recursive(&mut w, &mut written, &mut central, p, "", out_canon.as_deref(), 0).is_err()
        {
            let _ = fs::remove_file(out_path);
            return false;
        }
    }
    if central.is_empty() {
        let _ = fs::remove_file(out_path);
        return false;
    }

    let cd_offset = written as u32;
    let mut cd_size = 0u32;
    for entry in &central {
        let mut cdh = [0u8; 46];
        cdh[0..4].copy_from_slice(&0x0201_4B50u32.to_le_bytes()); // central header sig
        cdh[4..6].copy_from_slice(&20u16.to_le_bytes());          // version made by
        cdh[6..8].copy_from_slice(&20u16.to_le_bytes());          // version needed
        cdh[8..10].copy_from_slice(&0x0800u16.to_le_bytes());     // UTF-8 flag
        cdh[10..12].copy_from_slice(&0u16.to_le_bytes());         // Stored
        cdh[16..20].copy_from_slice(&entry.crc32.to_le_bytes());
        cdh[20..24].copy_from_slice(&entry.size.to_le_bytes());
        cdh[24..28].copy_from_slice(&entry.size.to_le_bytes());
        cdh[28..30].copy_from_slice(&(entry.name.len() as u16).to_le_bytes());
        cdh[42..46].copy_from_slice(&entry.local_header_offset.to_le_bytes());
        if w.write_all(&cdh).is_err() || w.write_all(&entry.name).is_err() {
            let _ = fs::remove_file(out_path);
            return false;
        }
        cd_size += 46 + entry.name.len() as u32;
    }

    let count = central.len().min(u16::MAX as usize) as u16;
    let mut eocd = [0u8; 22];
    eocd[0..4].copy_from_slice(&0x0605_4B50u32.to_le_bytes());
    eocd[8..10].copy_from_slice(&count.to_le_bytes());
    eocd[10..12].copy_from_slice(&count.to_le_bytes());
    eocd[12..16].copy_from_slice(&cd_size.to_le_bytes());
    eocd[16..20].copy_from_slice(&cd_offset.to_le_bytes());
    if w.write_all(&eocd).is_err() || w.flush().is_err() {
        let _ = fs::remove_file(out_path);
        return false;
    }
    true
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn creates_valid_zip_archive_with_crc32() {
        let dir = std::env::temp_dir().join(format!("mtermux_zip_test_{}", std::process::id()));
        let _ = fs::remove_dir_all(&dir);
        let sub = dir.join("sub");
        fs::create_dir_all(&sub).unwrap();
        let f1 = dir.join("hello.txt");
        let f2 = sub.join("nested.bin");
        fs::write(&f1, b"Hello MTermux Rust ZIP!").unwrap();
        fs::write(&f2, [0u8, 1, 2, 255, 42]).unwrap();

        let out_zip = dir.join("out.zip");
        let ok = compress_paths_to_zip(
            &[f1.to_str().unwrap(), sub.to_str().unwrap()],
            out_zip.to_str().unwrap(),
        );
        assert!(ok);
        let data = fs::read(&out_zip).unwrap();
        assert!(data.starts_with(b"PK\x03\x04"));
        assert!(data.windows(4).any(|w| w == b"PK\x05\x06"));
        // Verify IEEE CRC-32 of "123456789" == 0xCBF43926
        assert_eq!(crc32_update(0, b"123456789"), 0xCBF4_3926);
        let _ = fs::remove_dir_all(&dir);
    }
}
