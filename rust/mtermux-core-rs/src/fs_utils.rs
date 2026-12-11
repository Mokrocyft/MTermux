//! Filesystem utilities: chmod converter, recursive directory weight calculator,
//! custom font discovery, and O(N log N) SFTP remote directory listing parser.

use std::collections::HashSet;
use std::fs;
use std::path::Path;

pub fn convert_chmod_info(input: &str, is_dir: bool, bit_mask_override: i32) -> String {
    let mask: i32 = if bit_mask_override >= 0 {
        bit_mask_override & 0o777
    } else {
        let s = input.trim();
        let all_octal = s.len() >= 3 && s.bytes().all(|b| (b'0'..=b'7').contains(&b));
        if all_octal {
            let b = s.as_bytes();
            let n = b.len();
            (((b[n - 3] - b'0') as i32) << 6)
                | (((b[n - 2] - b'0') as i32) << 3)
                | ((b[n - 1] - b'0') as i32)
        } else {
            let rwx = if s.len() >= 10 {
                &s.as_bytes()[1..10]
            } else if s.len() == 9 {
                s.as_bytes()
            } else {
                &[]
            };
            if rwx.len() == 9 {
                let mut m = 0i32;
                for g in 0..3 {
                    let mut d = 0i32;
                    if rwx[g * 3] == b'r' {
                        d |= 4;
                    }
                    if rwx[g * 3 + 1] == b'w' {
                        d |= 2;
                    }
                    if matches!(rwx[g * 3 + 2], b'x' | b's' | b't') {
                        d |= 1;
                    }
                    m |= d << ((2 - g) * 3);
                }
                m
            } else if is_dir {
                0o755
            } else {
                0o644
            }
        }
    };

    let u = (mask >> 6) & 7;
    let g = (mask >> 3) & 7;
    let o = mask & 7;
    let mut sym = String::with_capacity(10);
    sym.push(if is_dir { 'd' } else { '-' });
    for grp in [u, g, o] {
        sym.push(if (grp & 4) != 0 { 'r' } else { '-' });
        sym.push(if (grp & 2) != 0 { 'w' } else { '-' });
        sym.push(if (grp & 1) != 0 { 'x' } else { '-' });
    }
    format!("{u}{g}{o}\t{sym}\t{mask}")
}

fn sum_dir_recursive(dir: &Path, depth: u32, total_bytes: &mut i64, file_count: &mut i64) {
    if depth > 24 || *file_count > 150_000 {
        return;
    }
    let Ok(entries) = fs::read_dir(dir) else {
        return;
    };
    for entry in entries.flatten() {
        if *file_count > 150_000 {
            break;
        }
        let path = entry.path();
        let Ok(meta) = fs::symlink_metadata(&path) else {
            continue;
        };
        let ft = meta.file_type();
        if ft.is_file() {
            *total_bytes = total_bytes.saturating_add(meta.len() as i64);
            *file_count += 1;
        } else if ft.is_dir() && !ft.is_symlink() {
            sum_dir_recursive(&path, depth + 1, total_bytes, file_count);
        }
    }
}

pub fn calculate_dir_weight(dir_path: &str) -> (i64, i64) {
    if dir_path.is_empty() {
        return (0, 0);
    }
    let mut total_bytes = 0i64;
    let mut file_count = 0i64;
    sum_dir_recursive(Path::new(dir_path), 0, &mut total_bytes, &mut file_count);
    (total_bytes, file_count)
}

pub fn discover_custom_fonts() -> String {
    const SEARCH_DIRS: &[&str] = &[
        "/data/data/com.mtermux/file/home/.termux",
        "/data/data/com.mtermux/file/home",
        "/sdcard/Download",
        "/sdcard/Fonts",
        "/sdcard/Documents",
    ];
    let mut out = String::new();
    for dir_path in SEARCH_DIRS {
        let Ok(entries) = fs::read_dir(dir_path) else {
            continue;
        };
        for entry in entries.flatten() {
            let name_os = entry.file_name();
            let Some(name) = name_os.to_str() else {
                continue;
            };
            if name.len() < 5 {
                continue;
            }
            let lower_ext = &name[name.len() - 4..].to_ascii_lowercase();
            if lower_ext == ".ttf" || lower_ext == ".otf" {
                let full_path = format!("{dir_path}/{name}");
                if let Ok(meta) = fs::metadata(&full_path) {
                    if meta.is_file() && meta.len() > 4096 {
                        out.push_str(name);
                        out.push('\t');
                        out.push_str(&full_path);
                        out.push('\n');
                    }
                }
            }
        }
    }
    out
}

struct RemoteItem {
    name: String,
    lower_name: String,
    full_path: String,
    is_dir: bool,
    size_bytes: i64,
    mtime_ms: i64,
    perms: String,
}

/// Parses `@@PWD@@` and `@@E@@type|size|mtime|perms|name` lines from remote SSH `stat` output.
/// Uses `HashSet` O(1) deduplication and sorts directories first, then case-insensitively by name.
pub fn parse_sftp_listing(raw_out: &str, initial_remote_dir: &str, search_query: &str) -> String {
    let query = search_query.trim().to_ascii_lowercase();
    let mut resolved_pwd = if initial_remote_dir.trim().is_empty() {
        "/".to_string()
    } else {
        initial_remote_dir.trim().to_string()
    };

    let mut seen: HashSet<String> = HashSet::new();
    let mut items: Vec<RemoteItem> = Vec::new();

    for raw_line in raw_out.lines() {
        let line = raw_line.strip_suffix('\r').unwrap_or(raw_line);
        if let Some(pwd_cand) = line.strip_prefix("@@PWD@@") {
            let trimmed = pwd_cand.trim();
            if !trimmed.is_empty() {
                resolved_pwd = trimmed.to_string();
            }
            continue;
        }
        let Some(body) = line.strip_prefix("@@E@@") else {
            continue;
        };

        let mut parts = body.splitn(5, '|');
        let (Some(f_type_raw), Some(sz_str), Some(mt_str), Some(pm_str), Some(name_raw)) = (
            parts.next(),
            parts.next(),
            parts.next(),
            parts.next(),
            parts.next(),
        ) else {
            continue;
        };

        let name_str = name_raw.strip_prefix("./").unwrap_or(name_raw);
        if name_str.is_empty()
            || matches!(name_str, "." | ".." | "*" | ".*")
            || !seen.insert(name_str.to_string())
        {
            continue;
        }

        let lower_name = name_str.to_ascii_lowercase();
        if !query.is_empty() && !lower_name.contains(&query) {
            continue;
        }

        let f_type = f_type_raw.to_ascii_lowercase();
        let is_dir = f_type.contains("dir") || pm_str.starts_with('d');
        let sz = sz_str.trim().parse::<i64>().unwrap_or(0);
        let mt_sec = mt_str.trim().parse::<i64>().unwrap_or(0);
        let full_path = if resolved_pwd == "/" {
            format!("/{name_str}")
        } else {
            format!("{resolved_pwd}/{name_str}")
        };

        items.push(RemoteItem {
            name: name_str.to_string(),
            lower_name,
            full_path,
            is_dir,
            size_bytes: if is_dir { 0 } else { sz },
            mtime_ms: mt_sec.saturating_mul(1000),
            perms: pm_str.to_string(),
        });
    }

    items.sort_by(|a, b| {
        b.is_dir
            .cmp(&a.is_dir)
            .then_with(|| a.lower_name.cmp(&b.lower_name))
    });

    let mut out = String::with_capacity(resolved_pwd.len() + 8 + items.len() * 64);
    out.push_str("OK\n");
    out.push_str(&resolved_pwd);
    out.push('\n');
    for e in items {
        out.push_str(&e.name);
        out.push('\t');
        out.push_str(&e.full_path);
        out.push('\t');
        out.push_str(if e.is_dir { "1\t" } else { "0\t" });
        out.push_str(&e.size_bytes.to_string());
        out.push('\t');
        out.push_str(&e.mtime_ms.to_string());
        out.push('\t');
        out.push_str(&e.perms);
        out.push('\n');
    }
    out
}

fn format_unix_perms(mode: u32, is_dir: bool, is_symlink: bool) -> String {
    let mut s = String::with_capacity(10);
    s.push(if is_dir {
        'd'
    } else if is_symlink {
        'l'
    } else {
        '-'
    });
    let bits = [
        (0o400, 'r'),
        (0o200, 'w'),
        (0o100, 'x'),
        (0o040, 'r'),
        (0o020, 'w'),
        (0o010, 'x'),
        (0o004, 'r'),
        (0o002, 'w'),
        (0o001, 'x'),
    ];
    for (mask, ch) in bits {
        s.push(if (mode & mask) != 0 { ch } else { '-' });
    }
    s
}

/// Lists a local directory directly in Rust, returning `(opened_ok, entry_count, tsv_string)`.
pub fn list_local_dir(dir_path: &str, show_hidden: bool, search_query: &str) -> (bool, usize, String) {
    #[cfg(unix)]
    use std::os::unix::fs::MetadataExt;

    let dir = if dir_path.is_empty() { "/" } else { dir_path };
    let query = search_query.trim().to_ascii_lowercase();

    let Ok(rd) = std::fs::read_dir(dir) else {
        return (false, 0, String::new());
    };

    struct LocalEntry {
        name: String,
        lower_name: String,
        full_path: String,
        is_dir: bool,
        size_bytes: i64,
        mtime_ms: i64,
        perms: String,
    }

    let mut entries = Vec::new();
    for ent in rd.flatten() {
        let name = ent.file_name().to_string_lossy().into_owned();
        if name == "." || name == ".." {
            continue;
        }
        if !show_hidden && name.starts_with('.') && query.is_empty() {
            continue;
        }
        let lower_name = name.to_ascii_lowercase();
        if !query.is_empty() && !lower_name.contains(&query) {
            continue;
        }
        let full_path = if dir == "/" {
            format!("/{name}")
        } else {
            format!("{dir}/{name}")
        };
        let meta = match std::fs::metadata(&full_path).or_else(|_| std::fs::symlink_metadata(&full_path)) {
            Ok(m) => m,
            Err(_) => continue,
        };
        let is_dir = meta.is_dir();
        let is_symlink = meta.file_type().is_symlink();
        #[cfg(unix)]
        let (size_bytes, mtime_ms, perms) = (
            if is_dir { 0i64 } else { meta.size() as i64 },
            meta.mtime() * 1000,
            format_unix_perms(meta.mode(), is_dir, is_symlink),
        );
        #[cfg(not(unix))]
        let (size_bytes, mtime_ms, perms) = (
            if is_dir { 0i64 } else { meta.len() as i64 },
            0i64,
            if is_dir { "drwxr-xr-x".to_string() } else { "-rw-r--r--".to_string() },
        );
        entries.push(LocalEntry {
            name,
            lower_name,
            full_path,
            is_dir,
            size_bytes,
            mtime_ms,
            perms,
        });
    }

    entries.sort_by(|a, b| b.is_dir.cmp(&a.is_dir).then_with(|| a.lower_name.cmp(&b.lower_name)));

    let count = entries.len();
    let mut out = String::with_capacity(count * 64);
    for e in entries {
        use std::fmt::Write;
        let _ = writeln!(
            out,
            "{}\t{}\t{}\t{}\t{}\t{}",
            e.name,
            e.full_path,
            if e.is_dir { 1 } else { 0 },
            e.size_bytes,
            e.mtime_ms,
            e.perms
        );
    }
    (true, count, out)
}

/// Parses root `stat -c '@@E@@%F|%s|%Y|%A|%n'` output in O(N log N) using `HashSet` deduplication.
pub fn parse_local_stat_lines(raw_out: &str, dir_path: &str, search_query: &str) -> String {
    let dir = if dir_path.is_empty() { "/" } else { dir_path };
    let query = search_query.trim().to_ascii_lowercase();
    let mut seen: std::collections::HashSet<String> = std::collections::HashSet::new();
    let mut entries: Vec<(bool, String, String, String, i64, i64, String)> = Vec::new();

    for raw_line in raw_out.lines() {
        let line = raw_line.trim_end_matches('\r');
        let Some(rest) = line.strip_prefix("@@E@@") else {
            continue;
        };
        let mut parts = rest.splitn(5, '|');
        let (Some(ftype), Some(sz_s), Some(mt_s), Some(pm), Some(raw_name)) = (
            parts.next(),
            parts.next(),
            parts.next(),
            parts.next(),
            parts.next(),
        ) else {
            continue;
        };
        let name = raw_name.strip_prefix("./").unwrap_or(raw_name);
        if name.is_empty() || name == "." || name == ".." || name == "*" || name == ".*" {
            continue;
        }
        if !seen.insert(name.to_string()) {
            continue;
        }
        let lower_name = name.to_ascii_lowercase();
        if !query.is_empty() && !lower_name.contains(&query) {
            continue;
        }
        let is_dir = ftype.to_ascii_lowercase().contains("dir") || pm.starts_with('d');
        let sz = if is_dir { 0 } else { sz_s.parse::<i64>().unwrap_or(0) };
        let mt_ms = mt_s.parse::<i64>().unwrap_or(0) * 1000;
        let full = if dir == "/" {
            format!("/{name}")
        } else {
            format!("{dir}/{name}")
        };
        entries.push((is_dir, lower_name, name.to_string(), full, sz, mt_ms, pm.to_string()));
    }

    entries.sort_by(|a, b| b.0.cmp(&a.0).then_with(|| a.1.cmp(&b.1)));
    let mut out = String::with_capacity(entries.len() * 64);
    for (is_dir, _, name, full, sz, mt_ms, pm) in entries {
        use std::fmt::Write;
        let _ = writeln!(
            out,
            "{name}\t{full}\t{}\t{sz}\t{mt_ms}\t{pm}",
            if is_dir { 1 } else { 0 }
        );
    }
    out
}
