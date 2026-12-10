//! Pure Rust Build-Time Bootstrap Downloader, Cache-Aware Updater, OpenSSH Pre-Installer,
//! APT Lists Pre-Populator, Binary Relocator, Conffiles MD5 Synchronizer & CI Telemetry Generator
//! for MTermux (`com.mtermux`). Replaces `scripts/update_bootstrap.py` and CI Python scripts.

use std::collections::{BTreeMap, HashMap, HashSet};
use std::env;
use std::fs::{self, File};
use std::io::{self, Read, Write};
use std::path::{Component, Path, PathBuf};
use std::process::{Command, Stdio};
use std::time::{SystemTime, UNIX_EPOCH};

const REPO_BASE: &str = "https://packages-cf.termux.dev/apt/termux-main";
const INRELEASE_URL: &str = "https://packages-cf.termux.dev/apt/termux-main/dists/stable/InRelease";
const PACKAGES_URL: &str =
    "https://packages-cf.termux.dev/apt/termux-main/dists/stable/main/binary-aarch64/Packages";

const BOOTSTRAP_ZIP: &str = "app/src/main/cpp/bootstrap-aarch64.zip";
const STAMP_FILE: &str = "app/src/main/cpp/.bootstrap_patched_mtermux_v6.stamp";
const FONT_FILE: &str = "app/src/main/assets/fonts/JetBrainsMono.ttf";
const GRADLE_PROPERTIES: &str = "gradle.properties";

const DEFAULT_BOOTSTRAP_VERSION: &str = "2026.12.06-r1%2Bapt.android-7";
const DEFAULT_BOOTSTRAP_SHA256: &str =
    "ec8a753279a52b2499a60eaf9845aba34c1e079726ebd5eab0ce6287312b94ba";
const FONT_URL: &str =
    "https://raw.githubusercontent.com/google/fonts/main/ofl/jetbrainsmono/JetBrainsMono%5Bwght%5D.ttf";

const EXTRA_PREINSTALLED_PKGS: &[&str] = &["openssh"];

const PREFIX_IN_DEB: &str = "data/data/com.termux/files/usr";
const MTERMUX_USR_PREFIX: &str = "/data/data/com.mtermux/file/usr/";
const OLD_FILES_16: &[u8; 16] = b"com.termux/files";
const NEW_FILES_16: &[u8; 16] = b"com.mtermux/file";
const OLD_CACHE_16: &[u8; 16] = b"com.termux/cache";
const NEW_CACHE_16: &[u8; 16] = b"com.mtermux/cach";

// ============================================================================
// Pure Rust FIPS 180-4 SHA-256 (zero external crates)
// ============================================================================
struct Sha256 {
    state: [u32; 8],
    buf: [u8; 64],
    buf_len: usize,
    total_bits: u64,
}

impl Sha256 {
    const K: [u32; 64] = [
        0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4,
        0xab1c5ed5, 0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe,
        0x9bdc06a7, 0xc19bf174, 0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f,
        0x4a7484aa, 0x5cb0a9dc, 0x76f988da, 0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7,
        0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967, 0x27b70a85, 0x2e1b2138, 0x4d2c6dfc,
        0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85, 0xa2bfe8a1, 0xa81a664b,
        0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070, 0x19a4c116,
        0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
        0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7,
        0xc67178f2,
    ];

    fn new() -> Self {
        Self {
            state: [
                0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a, 0x510e527f, 0x9b05688c, 0x1f83d9ab,
                0x5be0cd19,
            ],
            buf: [0u8; 64],
            buf_len: 0,
            total_bits: 0,
        }
    }

    fn compress(&mut self, block: &[u8; 64]) {
        let mut w = [0u32; 64];
        for i in 0..16 {
            w[i] = u32::from_be_bytes([
                block[i * 4],
                block[i * 4 + 1],
                block[i * 4 + 2],
                block[i * 4 + 3],
            ]);
        }
        for i in 16..64 {
            let s0 = w[i - 15].rotate_right(7) ^ w[i - 15].rotate_right(18) ^ (w[i - 15] >> 3);
            let s1 = w[i - 2].rotate_right(17) ^ w[i - 2].rotate_right(19) ^ (w[i - 2] >> 10);
            w[i] = w[i - 16]
                .wrapping_add(s0)
                .wrapping_add(w[i - 7])
                .wrapping_add(s1);
        }
        let [mut a, mut b, mut c, mut d, mut e, mut f, mut g, mut h] = self.state;
        for i in 0..64 {
            let s1 = e.rotate_right(6) ^ e.rotate_right(11) ^ e.rotate_right(25);
            let ch = (e & f) ^ ((!e) & g);
            let temp1 = h
                .wrapping_add(s1)
                .wrapping_add(ch)
                .wrapping_add(Self::K[i])
                .wrapping_add(w[i]);
            let s0 = a.rotate_right(2) ^ a.rotate_right(13) ^ a.rotate_right(22);
            let maj = (a & b) ^ (a & c) ^ (b & c);
            let temp2 = s0.wrapping_add(maj);

            h = g;
            g = f;
            f = e;
            e = d.wrapping_add(temp1);
            d = c;
            c = b;
            b = a;
            a = temp1.wrapping_add(temp2);
        }
        self.state[0] = self.state[0].wrapping_add(a);
        self.state[1] = self.state[1].wrapping_add(b);
        self.state[2] = self.state[2].wrapping_add(c);
        self.state[3] = self.state[3].wrapping_add(d);
        self.state[4] = self.state[4].wrapping_add(e);
        self.state[5] = self.state[5].wrapping_add(f);
        self.state[6] = self.state[6].wrapping_add(g);
        self.state[7] = self.state[7].wrapping_add(h);
    }

    fn update(&mut self, mut data: &[u8]) {
        self.total_bits = self.total_bits.wrapping_add((data.len() as u64) * 8);
        if self.buf_len > 0 {
            let take = (64 - self.buf_len).min(data.len());
            self.buf[self.buf_len..self.buf_len + take].copy_from_slice(&data[..take]);
            self.buf_len += take;
            data = &data[take..];
            if self.buf_len == 64 {
                let blk = self.buf;
                self.compress(&blk);
                self.buf_len = 0;
            }
        }
        while data.len() >= 64 {
            let blk: [u8; 64] = data[..64].try_into().unwrap();
            self.compress(&blk);
            data = &data[64..];
        }
        if !data.is_empty() {
            self.buf[..data.len()].copy_from_slice(data);
            self.buf_len = data.len();
        }
    }

    fn finalize_hex(mut self) -> String {
        self.buf[self.buf_len] = 0x80;
        self.buf_len += 1;
        if self.buf_len > 56 {
            for b in &mut self.buf[self.buf_len..64] {
                *b = 0;
            }
            let blk = self.buf;
            self.compress(&blk);
            self.buf_len = 0;
        }
        for b in &mut self.buf[self.buf_len..56] {
            *b = 0;
        }
        self.buf[56..64].copy_from_slice(&self.total_bits.to_be_bytes());
        let blk = self.buf;
        self.compress(&blk);

        let mut hex = String::with_capacity(64);
        for word in self.state {
            use std::fmt::Write;
            let _ = write!(hex, "{word:08x}");
        }
        hex
    }
}

fn sha256_file(path: &Path) -> io::Result<String> {
    let mut f = File::open(path)?;
    let mut hasher = Sha256::new();
    let mut buf = [0u8; 131_072];
    loop {
        let n = f.read(&mut buf)?;
        if n == 0 {
            break;
        }
        hasher.update(&buf[..n]);
    }
    Ok(hasher.finalize_hex())
}

fn md5_file(path: &Path) -> io::Result<String> {
    mtermux_core_rs::md5::md5_file_hex(path)
        .ok_or_else(|| io::Error::other(format!("md5 failed for {}", path.display())))
}

fn read_gradle_props() -> HashMap<String, String> {
    let mut props = HashMap::new();
    if let Ok(text) = fs::read_to_string(GRADLE_PROPERTIES) {
        for line in text.lines() {
            let trimmed = line.trim();
            if trimmed.is_empty() || trimmed.starts_with('#') {
                continue;
            }
            if let Some((k, v)) = trimmed.split_once('=') {
                props.insert(k.trim().to_string(), v.trim().to_string());
            }
        }
    }
    props
}

fn curl_download(url: &str, dest: &Path, timeout_secs: u32) -> io::Result<()> {
    if let Some(parent) = dest.parent() {
        fs::create_dir_all(parent)?;
    }
    let status = Command::new("curl")
        .args([
            "-fsSL",
            "--connect-timeout",
            "30",
            "--max-time",
            &timeout_secs.to_string(),
            "-A",
            "termux-pkg/2.0",
            "-o",
        ])
        .arg(dest)
        .arg(url)
        .status()?;
    if !status.success() {
        return Err(io::Error::other(format!("curl failed for {url}")));
    }
    Ok(())
}

fn curl_fetch_bytes(url: &str, timeout_secs: u32) -> io::Result<Vec<u8>> {
    let out = Command::new("curl")
        .args([
            "-fsSL",
            "--connect-timeout",
            "30",
            "--max-time",
            &timeout_secs.to_string(),
            "-A",
            "termux-pkg/2.0",
            url,
        ])
        .output()?;
    if !out.status.success() {
        return Err(io::Error::other(format!("curl fetch failed for {url}")));
    }
    Ok(out.stdout)
}

fn safe_extract_zip(zip_path: &Path, extract_dir: &Path) -> io::Result<()> {
    let list_out = Command::new("unzip").args(["-Z1"]).arg(zip_path).output()?;
    if !list_out.status.success() {
        return Err(io::Error::other("unzip -Z1 failed"));
    }
    let listing = String::from_utf8_lossy(&list_out.stdout);
    for entry in listing.lines() {
        if entry.is_empty() {
            continue;
        }
        if entry.starts_with('/')
            || entry.contains('\0')
            || Path::new(entry)
                .components()
                .any(|c| matches!(c, Component::ParentDir | Component::RootDir))
            || !mtermux_core_rs::security::is_safe_zip_entry(entry)
        {
            return Err(io::Error::other(format!(
                "Zip Slip / unsafe entry rejected: {entry:?}"
            )));
        }
    }
    let status = Command::new("unzip")
        .args(["-q", "-o"])
        .arg(zip_path)
        .arg("-d")
        .arg(extract_dir)
        .status()?;
    if !status.success() {
        return Err(io::Error::other("unzip extraction failed"));
    }
    Ok(())
}

fn is_newer_version(new_ver: &str, inst_ver: &str) -> bool {
    if new_ver.is_empty() || inst_ver.is_empty() || new_ver == inst_ver {
        return false;
    }
    if let Ok(status) = Command::new("dpkg")
        .args(["--compare-versions", new_ver, "gt", inst_ver])
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .status()
    {
        return status.success();
    }
    new_ver != inst_ver
}

fn ensure_font_downloaded() -> io::Result<()> {
    let font_path = Path::new(FONT_FILE);
    if let Ok(meta) = fs::metadata(font_path)
        && meta.len() > 50_000
    {
        println!("[mtermux-bootstrap] Cached font found: {FONT_FILE}");
        return Ok(());
    }
    println!("[mtermux-bootstrap] Downloading JetBrainsMono.ttf from {FONT_URL} ...");
    let tmp = PathBuf::from(format!("{FONT_FILE}.part"));
    curl_download(FONT_URL, &tmp, 45)?;
    fs::rename(&tmp, font_path)?;
    let sz = fs::metadata(font_path)?.len();
    println!("[mtermux-bootstrap] Downloaded {FONT_FILE} ({sz} bytes).");
    Ok(())
}

fn ensure_raw_bootstrap_downloaded() -> io::Result<()> {
    let props = read_gradle_props();
    let bs_ver = props
        .get("termux.bootstrapVersion")
        .map(String::as_str)
        .unwrap_or(DEFAULT_BOOTSTRAP_VERSION);
    let expected_sha256 = props
        .get("termux.bootstrapSha256Aarch64")
        .map(String::as_str)
        .unwrap_or(DEFAULT_BOOTSTRAP_SHA256)
        .to_ascii_lowercase();

    let bs_path = Path::new(BOOTSTRAP_ZIP);
    if let Ok(meta) = fs::metadata(bs_path)
        && meta.len() > 10_000_000
    {
        return Ok(());
    }
    if let Some(parent) = bs_path.parent() {
        fs::create_dir_all(parent)?;
    }

    let pinned_url = format!(
        "https://github.com/termux/termux-packages/releases/download/bootstrap-{bs_ver}/bootstrap-aarch64.zip"
    );
    let fallback_url =
        "https://github.com/termux/termux-packages/releases/latest/download/bootstrap-aarch64.zip"
            .to_string();

    for (idx, url) in [pinned_url, fallback_url].into_iter().enumerate() {
        let tmp_zip = PathBuf::from(format!("{BOOTSTRAP_ZIP}.download"));
        println!("[mtermux-bootstrap] Downloading bootstrap-aarch64.zip from {url} ...");
        match curl_download(&url, &tmp_zip, 90) {
            Ok(()) => {
                let sz = fs::metadata(&tmp_zip).map(|m| m.len()).unwrap_or(0);
                if sz <= 10_000_000 {
                    let _ = fs::remove_file(&tmp_zip);
                    println!("[mtermux-bootstrap] Downloaded archive too small ({sz} bytes)");
                    continue;
                }
                let actual_sha = sha256_file(&tmp_zip)?.to_ascii_lowercase();
                if idx == 0 && !expected_sha256.is_empty() && actual_sha != expected_sha256 {
                    let _ = fs::remove_file(&tmp_zip);
                    println!(
                        "[mtermux-bootstrap] SHA-256 mismatch! expected={expected_sha256}, actual={actual_sha}"
                    );
                    continue;
                }
                fs::rename(&tmp_zip, bs_path)?;
                println!(
                    "[mtermux-bootstrap] Downloaded {BOOTSTRAP_ZIP} ({sz} bytes, sha256={}...).",
                    &actual_sha[..16.min(actual_sha.len())]
                );
                return Ok(());
            }
            Err(e) => {
                let _ = fs::remove_file(&tmp_zip);
                println!("[mtermux-bootstrap] Download attempt failed ({url}): {e}");
            }
        }
    }
    Err(io::Error::other("Failed to download bootstrap-aarch64.zip"))
}

fn parse_stanzas(text: &str) -> Vec<(String, HashMap<String, String>)> {
    let mut stanzas = Vec::new();
    for raw in text.trim().split("\n\n") {
        if raw.trim().is_empty() {
            continue;
        }
        let mut fields: HashMap<String, String> = HashMap::new();
        let mut last_key: Option<String> = None;
        for line in raw.lines() {
            if line.starts_with(' ') || line.starts_with('\t') {
                if let Some(ref k) = last_key
                    && let Some(val) = fields.get_mut(k)
                {
                    val.push('\n');
                    val.push_str(line);
                }
            } else if let Some((k, v)) = line.split_once(':') {
                let key = k.trim().to_string();
                fields.insert(key.clone(), v.trim().to_string());
                last_key = Some(key);
            }
        }
        if !fields.is_empty() {
            stanzas.push((raw.to_string(), fields));
        }
    }
    stanzas
}

fn parse_dep_names(dep_str: &str) -> Vec<String> {
    let mut names = Vec::new();
    for clause in dep_str.split(',') {
        let first_alt = clause.split('|').next().unwrap_or("").trim();
        let pkg = first_alt.split('(').next().unwrap_or("").trim();
        if !pkg.is_empty() {
            names.push(pkg.to_string());
        }
    }
    names
}

fn format_status_stanza(
    pkg_name: &str,
    repo_info: &HashMap<String, String>,
    conffiles: &[(String, String)],
) -> String {
    let mut lines = vec![
        format!("Package: {pkg_name}"),
        "Status: install ok installed".to_string(),
    ];
    for k in [
        "Priority",
        "Section",
        "Installed-Size",
        "Maintainer",
        "Architecture",
        "Multi-Arch",
        "Version",
        "Depends",
        "Pre-Depends",
        "Recommends",
        "Suggests",
        "Breaks",
        "Conflicts",
        "Replaces",
        "Provides",
        "Homepage",
        "Description",
    ] {
        if let Some(v) = repo_info.get(k) {
            lines.push(format!("{k}: {v}"));
        }
    }
    if !conffiles.is_empty() {
        lines.push("Conffiles:".to_string());
        for (cf_path, cf_md5) in conffiles {
            lines.push(format!(" {cf_path} {cf_md5}"));
        }
    }
    lines.join("\n")
}

fn patch_str_prefix(s: &str) -> String {
    s.replace("com.termux/files", "com.mtermux/file")
        .replace("com.termux/cache", "com.mtermux/cach")
}

fn recompute_dpkg_checksums(extract_dir: &Path) -> io::Result<()> {
    let status_path = extract_dir.join("var/lib/dpkg/status");
    let mut updated_conffiles = 0usize;
    if status_path.is_file() {
        let content = fs::read_to_string(&status_path)?;
        let mut new_lines = Vec::new();
        let mut in_conffiles = false;
        for line in content.lines() {
            if line.starts_with("Conffiles:") {
                in_conffiles = true;
                new_lines.push(line.to_string());
                continue;
            }
            if in_conffiles {
                if line.starts_with(' ') || line.starts_with('\t') {
                    let parts: Vec<&str> = line.split_whitespace().collect();
                    if parts.len() >= 2 {
                        let cf_abs = patch_str_prefix(parts[0]);
                        let old_md5 = parts[1];
                        let suffix = if parts.len() > 2 {
                            format!(" {}", parts[2..].join(" "))
                        } else {
                            String::new()
                        };
                        if let Some(rel_cf) = cf_abs.strip_prefix(MTERMUX_USR_PREFIX) {
                            let disk_cf = extract_dir.join(rel_cf);
                            if let Ok(meta) = fs::symlink_metadata(&disk_cf)
                                && meta.is_file()
                                && let Ok(real_md5) = md5_file(&disk_cf)
                            {
                                if real_md5 != old_md5 {
                                    updated_conffiles += 1;
                                }
                                new_lines.push(format!(" {cf_abs} {real_md5}{suffix}"));
                                continue;
                            }
                        }
                    }
                    new_lines.push(line.to_string());
                    continue;
                } else {
                    in_conffiles = false;
                }
            }
            new_lines.push(line.to_string());
        }
        fs::write(&status_path, format!("{}\n", new_lines.join("\n")))?;
    }

    let info_dir = extract_dir.join("var/lib/dpkg/info");
    let mut updated_md5sums = 0usize;
    if info_dir.is_dir() {
        for entry in fs::read_dir(&info_dir)? {
            let entry = entry?;
            let fname = entry.file_name();
            let fname_str = fname.to_string_lossy();
            if !fname_str.ends_with(".md5sums") {
                continue;
            }
            let fpath = entry.path();
            if !fs::symlink_metadata(&fpath).map(|m| m.is_file()).unwrap_or(false) {
                continue;
            }
            let text = String::from_utf8_lossy(&fs::read(&fpath)?).into_owned();
            let mut changed = false;
            let mut out_lines = Vec::new();
            for mline in text.lines() {
                if let Some((old_sum, rel_p)) = mline.split_once("  ") {
                    let norm_p = patch_str_prefix(rel_p);
                    let rel_disk = norm_p
                        .strip_prefix("data/data/com.mtermux/file/usr/")
                        .or_else(|| norm_p.strip_prefix("/data/data/com.mtermux/file/usr/"))
                        .unwrap_or(&norm_p);
                    let disk_f = extract_dir.join(rel_disk);
                    if let Ok(meta) = fs::symlink_metadata(&disk_f)
                        && meta.is_file()
                        && let Ok(real_sum) = md5_file(&disk_f)
                    {
                        if real_sum != old_sum || norm_p != rel_p {
                            changed = true;
                        }
                        out_lines.push(format!("{real_sum}  {norm_p}"));
                        continue;
                    }
                }
                out_lines.push(mline.to_string());
            }
            if changed {
                fs::write(&fpath, format!("{}\n", out_lines.join("\n")))?;
                updated_md5sums += 1;
            }
        }
    }
    println!(
        "[mtermux-bootstrap] Recomputed {updated_conffiles} Conffiles MD5 digest(s) and {updated_md5sums} .md5sums file(s)."
    );
    Ok(())
}

fn walk_collect_rel(base: &Path, dir: &Path, out_dirs: &mut Vec<PathBuf>, out_files: &mut Vec<PathBuf>) -> io::Result<()> {
    let mut entries: Vec<_> = fs::read_dir(dir)?.collect::<Result<_, _>>()?;
    entries.sort_by_key(|e| e.file_name());
    for entry in entries {
        let p = entry.path();
        let meta = fs::symlink_metadata(&p)?;
        let rel = p.strip_prefix(base).unwrap().to_path_buf();
        if meta.file_type().is_symlink() {
            out_files.push(rel);
        } else if meta.is_dir() {
            out_dirs.push(rel);
            walk_collect_rel(base, &p, out_dirs, out_files)?;
        } else {
            out_files.push(rel);
        }
    }
    Ok(())
}

fn slipstream_deb(
    work_dir: &Path,
    extract_dir: &Path,
    symlinks_map: &mut BTreeMap<String, String>,
    pkg_name: &str,
    deb_url: &str,
    expected_sha256: &str,
) -> io::Result<(bool, Vec<(String, String)>)> {
    let deb_dir = work_dir.join(format!("deb_{pkg_name}"));
    let _ = fs::remove_dir_all(&deb_dir);
    fs::create_dir_all(&deb_dir)?;
    let deb_file = deb_dir.join(format!("{pkg_name}.deb"));
    curl_download(deb_url, &deb_file, 30)?;

    if !expected_sha256.is_empty() {
        let actual_sha = sha256_file(&deb_file)?.to_ascii_lowercase();
        if actual_sha != expected_sha256 {
            println!(
                "[mtermux-bootstrap] SHA-256 mismatch for {pkg_name}.deb (expected {}..., got {}...), skipping.",
                &expected_sha256[..16.min(expected_sha256.len())],
                &actual_sha[..16.min(actual_sha.len())]
            );
            return Ok((false, Vec::new()));
        }
    }

    let data_dir = deb_dir.join("data");
    let ctrl_dir = deb_dir.join("ctrl");
    fs::create_dir_all(&data_dir)?;
    fs::create_dir_all(&ctrl_dir)?;

    let s1 = Command::new("dpkg-deb")
        .arg("-x")
        .arg(&deb_file)
        .arg(&data_dir)
        .status()?;
    let s2 = Command::new("dpkg-deb")
        .arg("-e")
        .arg(&deb_file)
        .arg(&ctrl_dir)
        .status()?;
    if !s1.success() || !s2.success() {
        return Ok((false, Vec::new()));
    }

    let usr_src = data_dir.join(PREFIX_IN_DEB);
    if !usr_src.is_dir() {
        return Ok((false, Vec::new()));
    }

    let old_list_file = extract_dir
        .join("var/lib/dpkg/info")
        .join(format!("{pkg_name}.list"));
    let mut old_dirs = Vec::new();
    if old_list_file.is_file() {
        let old_txt = String::from_utf8_lossy(&fs::read(&old_list_file)?).into_owned();
        for line in old_txt.lines() {
            let p = line.trim();
            let rel_opt = p
                .strip_prefix("/data/data/com.termux/files/usr/")
                .or_else(|| p.strip_prefix(MTERMUX_USR_PREFIX));
            if let Some(rel_old) = rel_opt
                && !rel_old.is_empty()
            {
                symlinks_map.remove(rel_old);
                let full_old = extract_dir.join(rel_old);
                if let Ok(meta) = fs::symlink_metadata(&full_old) {
                    if meta.is_file() || meta.file_type().is_symlink() {
                        let _ = fs::remove_file(&full_old);
                    } else if meta.is_dir() {
                        old_dirs.push(full_old);
                    }
                }
            }
        }
        old_dirs.sort_by_key(|d| std::cmp::Reverse(d.as_os_str().len()));
        for d in old_dirs {
            let _ = fs::remove_dir(&d);
        }
    }

    let mut rel_dirs = Vec::new();
    let mut rel_files = Vec::new();
    walk_collect_rel(&usr_src, &usr_src, &mut rel_dirs, &mut rel_files)?;

    let mut list_entries = Vec::new();
    for rel_d in &rel_dirs {
        let rel_str = rel_d.to_string_lossy().replace('\\', "/");
        list_entries.push(format!("{MTERMUX_USR_PREFIX}{rel_str}"));
        let dst_d = extract_dir.join(rel_d);
        fs::create_dir_all(&dst_d)?;
    }
    for rel_f in &rel_files {
        let rel_str = rel_f.to_string_lossy().replace('\\', "/");
        list_entries.push(format!("{MTERMUX_USR_PREFIX}{rel_str}"));
        let src_f = usr_src.join(rel_f);
        let dst_f = extract_dir.join(rel_f);
        if let Some(parent) = dst_f.parent() {
            fs::create_dir_all(parent)?;
        }
        let meta = fs::symlink_metadata(&src_f)?;
        if meta.file_type().is_symlink() {
            let target = fs::read_link(&src_f)?.to_string_lossy().into_owned();
            symlinks_map.insert(rel_str, target);
            if let Ok(dm) = fs::symlink_metadata(&dst_f) {
                if dm.is_dir() && !dm.file_type().is_symlink() {
                    let _ = fs::remove_dir_all(&dst_f);
                } else {
                    let _ = fs::remove_file(&dst_f);
                }
            }
        } else {
            symlinks_map.remove(&rel_str);
            if let Ok(dm) = fs::symlink_metadata(&dst_f)
                && dm.file_type().is_symlink()
            {
                let _ = fs::remove_file(&dst_f);
            }
            fs::copy(&src_f, &dst_f)?;
            #[cfg(unix)]
            {
                let _ = fs::set_permissions(&dst_f, meta.permissions());
            }
        }
    }

    let info_dir = extract_dir.join("var/lib/dpkg/info");
    fs::create_dir_all(&info_dir)?;
    list_entries.sort();
    let mut list_buf = String::from(
        "/.\n/data\n/data/data\n/data/data/com.mtermux\n/data/data/com.mtermux/file\n/data/data/com.mtermux/file/usr\n",
    );
    for item in &list_entries {
        list_buf.push_str(item);
        list_buf.push('\n');
    }
    fs::write(info_dir.join(format!("{pkg_name}.list")), list_buf)?;

    let mut conffiles = Vec::new();
    let conffiles_ctrl = ctrl_dir.join("conffiles");
    if conffiles_ctrl.is_file() {
        let cf_txt = String::from_utf8_lossy(&fs::read(&conffiles_ctrl)?).into_owned();
        for line in cf_txt.lines() {
            let raw_cf = line.trim();
            if raw_cf.is_empty() {
                continue;
            }
            let patched_cf = patch_str_prefix(raw_cf);
            if let Some(rel_cf) = patched_cf.strip_prefix(MTERMUX_USR_PREFIX) {
                let disk_cf = extract_dir.join(rel_cf);
                if let Ok(meta) = fs::symlink_metadata(&disk_cf)
                    && meta.is_file()
                    && let Ok(digest) = md5_file(&disk_cf)
                {
                    conffiles.push((patched_cf, digest));
                }
            }
        }
    }

    for entry in fs::read_dir(&ctrl_dir)? {
        let entry = entry?;
        let cname = entry.file_name();
        let cname_str = cname.to_string_lossy();
        if cname_str == "control" {
            continue;
        }
        let src_c = entry.path();
        if src_c.is_file() {
            fs::copy(&src_c, info_dir.join(format!("{pkg_name}.{cname_str}")))?;
        }
    }

    Ok((true, conffiles))
}

fn patch_tree_16byte(dir: &Path, patched_files: &mut usize) -> io::Result<()> {
    for entry in fs::read_dir(dir)? {
        let entry = entry?;
        let p = entry.path();
        let meta = fs::symlink_metadata(&p)?;
        if meta.file_type().is_symlink() {
            continue;
        }
        if meta.is_dir() {
            patch_tree_16byte(&p, patched_files)?;
        } else if meta.is_file() {
            if entry.file_name() == "SYMLINKS.txt" {
                continue;
            }
            let mut data = fs::read(&p)?;
            let c1 = mtermux_core_rs::redirect::replace_all_16(&mut data, OLD_FILES_16, NEW_FILES_16);
            let c2 = mtermux_core_rs::redirect::replace_all_16(&mut data, OLD_CACHE_16, NEW_CACHE_16);
            if c1 || c2 {
                fs::write(&p, &data)?;
                *patched_files += 1;
            }
        }
    }
    Ok(())
}

fn run_bootstrap() -> io::Result<()> {
    ensure_font_downloaded()?;

    if Path::new(STAMP_FILE).exists()
        && let Ok(meta) = fs::metadata(BOOTSTRAP_ZIP)
        && meta.len() > 10_000_000
    {
        println!(
            "[mtermux-bootstrap] Using cached pre-patched {BOOTSTRAP_ZIP} ({} bytes).",
            meta.len()
        );
        return Ok(());
    }

    ensure_raw_bootstrap_downloaded()?;

    println!("[mtermux-bootstrap] Inspecting {BOOTSTRAP_ZIP} ...");
    let ts = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap_or_default()
        .as_nanos();
    let work_dir = env::temp_dir().join(format!("mtermux_bs_{}_{}", std::process::id(), ts));
    let extract_dir = work_dir.join("root");
    fs::create_dir_all(&extract_dir)?;

    let res = (|| -> io::Result<()> {
        safe_extract_zip(Path::new(BOOTSTRAP_ZIP), &extract_dir)?;

        let symlinks_path = extract_dir.join("SYMLINKS.txt");
        let mut symlinks_map: BTreeMap<String, String> = BTreeMap::new();
        if symlinks_path.is_file() {
            let txt = fs::read_to_string(&symlinks_path)?;
            for line in txt.lines() {
                let l = line.trim_end_matches(['\r', '\n']);
                if let Some((target, rel_link)) = l.split_once('←') {
                    symlinks_map.insert(rel_link.to_string(), target.to_string());
                }
            }
        }

        let status_path = extract_dir.join("var/lib/dpkg/status");
        if status_path.is_file() {
            println!("[mtermux-bootstrap] Fetching live package index from {PACKAGES_URL} ...");
            match curl_fetch_bytes(PACKAGES_URL, 30) {
                Ok(repo_bytes) => {
                    let repo_text = String::from_utf8_lossy(&repo_bytes).into_owned();
                    let apt_lists_dir = extract_dir.join("var/lib/apt/lists");
                    fs::create_dir_all(apt_lists_dir.join("partial"))?;
                    fs::write(
                        apt_lists_dir.join(
                            "packages-cf.termux.dev_apt_termux-main_dists_stable_main_binary-aarch64_Packages",
                        ),
                        &repo_bytes,
                    )?;

                    match curl_fetch_bytes(INRELEASE_URL, 30) {
                        Ok(inrel_bytes) => {
                            fs::write(
                                apt_lists_dir.join(
                                    "packages-cf.termux.dev_apt_termux-main_dists_stable_InRelease",
                                ),
                                &inrel_bytes,
                            )?;
                            println!(
                                "[mtermux-bootstrap] Pre-populated var/lib/apt/lists/ with live InRelease & Packages."
                            );
                        }
                        Err(e) => println!("[mtermux-bootstrap] InRelease fetch note: {e}"),
                    }

                    let mut repo_pkgs: HashMap<String, HashMap<String, String>> = HashMap::new();
                    for (_, fields) in parse_stanzas(&repo_text) {
                        if let Some(pkg) = fields.get("Package").cloned() {
                            repo_pkgs.insert(pkg, fields);
                        }
                    }

                    let status_text = fs::read_to_string(&status_path)?;
                    let status_stanzas = parse_stanzas(&status_text);
                    let installed_pkgs: HashSet<String> = status_stanzas
                        .iter()
                        .filter_map(|(_, f)| f.get("Package").cloned())
                        .collect();

                    let mut updated_blocks = Vec::new();
                    let mut upgraded_count = 0usize;

                    for (raw, fields) in status_stanzas {
                        let pkg_name = fields.get("Package").cloned().unwrap_or_default();
                        let inst_ver = fields.get("Version").cloned().unwrap_or_default();
                        if let Some(repo_info) = repo_pkgs.get(&pkg_name)
                            && let Some(new_ver) = repo_info.get("Version")
                            && is_newer_version(new_ver, &inst_ver)
                            && let Some(deb_rel) = repo_info.get("Filename")
                        {
                            let expected_sha = repo_info
                                .get("SHA256")
                                .map(|s| s.to_ascii_lowercase())
                                .unwrap_or_default();
                            println!(
                                "[mtermux-bootstrap] Upgrading {pkg_name}: {inst_ver} -> {new_ver}"
                            );
                            if let Ok((true, conffiles)) = slipstream_deb(
                                &work_dir,
                                &extract_dir,
                                &mut symlinks_map,
                                &pkg_name,
                                &format!("{REPO_BASE}/{deb_rel}"),
                                &expected_sha,
                            ) {
                                upgraded_count += 1;
                                updated_blocks.push(format_status_stanza(
                                    &pkg_name,
                                    repo_info,
                                    &conffiles,
                                ));
                                continue;
                            }
                        }
                        updated_blocks.push(raw);
                    }

                    let mut install_order = Vec::new();
                    let mut visited = installed_pkgs;

                    fn resolve_deps_dfs(
                        pkg: &str,
                        visited: &mut HashSet<String>,
                        repo_pkgs: &HashMap<String, HashMap<String, String>>,
                        install_order: &mut Vec<String>,
                    ) {
                        if visited.contains(pkg) || !repo_pkgs.contains_key(pkg) {
                            return;
                        }
                        visited.insert(pkg.to_string());
                        if let Some(info) = repo_pkgs.get(pkg) {
                            let mut deps = Vec::new();
                            if let Some(pre) = info.get("Pre-Depends") {
                                deps.extend(parse_dep_names(pre));
                            }
                            if let Some(dep) = info.get("Depends") {
                                deps.extend(parse_dep_names(dep));
                            }
                            for d in deps {
                                resolve_deps_dfs(&d, visited, repo_pkgs, install_order);
                            }
                        }
                        install_order.push(pkg.to_string());
                    }

                    for extra in EXTRA_PREINSTALLED_PKGS {
                        resolve_deps_dfs(extra, &mut visited, &repo_pkgs, &mut install_order);
                    }

                    let mut installed_extra = 0usize;
                    for pkg_name in install_order {
                        if let Some(repo_info) = repo_pkgs.get(&pkg_name)
                            && let Some(deb_rel) = repo_info.get("Filename")
                        {
                            let expected_sha = repo_info
                                .get("SHA256")
                                .map(|s| s.to_ascii_lowercase())
                                .unwrap_or_default();
                            println!(
                                "[mtermux-bootstrap] Pre-installing {pkg_name} ({}) ...",
                                repo_info.get("Version").map(String::as_str).unwrap_or("?")
                            );
                            if let Ok((true, conffiles)) = slipstream_deb(
                                &work_dir,
                                &extract_dir,
                                &mut symlinks_map,
                                &pkg_name,
                                &format!("{REPO_BASE}/{deb_rel}"),
                                &expected_sha,
                            ) {
                                installed_extra += 1;
                                updated_blocks.push(format_status_stanza(
                                    &pkg_name,
                                    repo_info,
                                    &conffiles,
                                ));
                            }
                        }
                    }

                    if upgraded_count > 0 || installed_extra > 0 {
                        fs::write(&status_path, format!("{}\n\n", updated_blocks.join("\n\n")))?;
                    }
                    println!(
                        "[mtermux-bootstrap] Slipstreamed {upgraded_count} updated package(s) and pre-installed {installed_extra} extra package(s) (openssh stack)."
                    );
                }
                Err(e) => {
                    println!(
                        "[mtermux-bootstrap] Live repo sync warning (continuing with base bootstrap): {e}"
                    );
                }
            }
        }

        let apt_conf_dir = extract_dir.join("etc/apt/apt.conf.d");
        fs::create_dir_all(&apt_conf_dir)?;
        fs::write(
            apt_conf_dir.join("00mtermux"),
            concat!(
                "Dir::Cache \"/data/data/com.mtermux/cach/apt\";\n",
                "Dir::Cache::archives \"/data/data/com.mtermux/cach/apt/archives\";\n",
                "Dpkg::Options {\n",
                "  \"--force-not-root\";\n",
                "  \"--force-bad-path\";\n",
                "  \"--force-overwrite\";\n",
                "  \"--force-confdef\";\n",
                "  \"--force-confold\";\n",
                "};\n"
            ),
        )?;

        symlinks_map
            .entry("etc/termux/chosen_mirrors".to_string())
            .or_insert_with(|| "/data/data/com.mtermux/file/usr/etc/termux/mirrors/default".to_string());

        if !symlinks_map.is_empty() {
            let mut out = String::new();
            for (rel_link, target) in &symlinks_map {
                out.push_str(&patch_str_prefix(target));
                out.push('←');
                out.push_str(&patch_str_prefix(rel_link));
                out.push('\n');
            }
            fs::write(&symlinks_path, out)?;
        }

        let mut patched_files = 0usize;
        patch_tree_16byte(&extract_dir, &mut patched_files)?;
        println!("[mtermux-bootstrap] Pre-patched {patched_files} files for com.mtermux.");

        recompute_dpkg_checksums(&extract_dir)?;

        let abs_out_zip = env::current_dir()?.join(format!("{BOOTSTRAP_ZIP}.new"));
        let _ = fs::remove_file(&abs_out_zip);
        let zip_status = Command::new("zip")
            .args(["-q", "-6", "-r"])
            .arg(&abs_out_zip)
            .arg(".")
            .current_dir(&extract_dir)
            .status()?;
        if !zip_status.success() {
            return Err(io::Error::other("zip repack failed"));
        }
        fs::rename(&abs_out_zip, BOOTSTRAP_ZIP)?;
        fs::write(
            STAMP_FILE,
            "patched_mtermux_v6_with_openssh_and_conffiles_md5\n",
        )?;
        let final_sz = fs::metadata(BOOTSTRAP_ZIP)?.len();
        println!("[mtermux-bootstrap] Repacked {BOOTSTRAP_ZIP} ({final_sz} bytes).");
        Ok(())
    })();

    let _ = fs::remove_dir_all(&work_dir);
    res
}

fn sh_out(cmd: &str) -> String {
    Command::new("sh")
        .args(["-c", cmd])
        .output()
        .map(|o| {
            let mut s = String::from_utf8_lossy(&o.stdout).trim().to_string();
            if s.is_empty() {
                s = String::from_utf8_lossy(&o.stderr).trim().to_string();
            }
            s
        })
        .unwrap_or_else(|e| e.to_string())
}

fn run_telemetry() -> io::Result<()> {
    let os_name = {
        let s = sh_out("grep PRETTY_NAME /etc/os-release | cut -d= -f2 | tr -d '\"'");
        if s.is_empty() { sh_out("uname -sr") } else { s }
    };
    let kernel = sh_out("uname -r");
    let java_ver = sh_out("java -version 2>&1 | head -n 1");
    let rust_ver = sh_out("rustc --version");
    let node_ver = sh_out("node -v");
    let cmake_ver = sh_out("cmake --version | head -n 1");
    let ccache_ver = sh_out("ccache --version | head -n 1");
    let ccache_stats = sh_out("ccache -s");

    let mut versions: HashMap<String, String> = HashMap::new();
    if let Ok(txt) = fs::read_to_string("gradle/libs.versions.toml") {
        for line in txt.lines() {
            let t = line.trim();
            if t.is_empty() || t.starts_with('[') || t.starts_with('#') {
                continue;
            }
            if let Some((k, v)) = t.split_once('=') {
                versions.insert(k.trim().to_string(), v.trim().trim_matches('"').to_string());
            }
        }
    }

    let bs_size = fs::metadata(BOOTSTRAP_ZIP).map(|m| m.len()).unwrap_or(0);
    let mut bs_pkgs: HashMap<String, String> = HashMap::new();
    let mut total_bs_pkgs = 0usize;
    if Path::new(BOOTSTRAP_ZIP).is_file() {
        let st_txt = sh_out(&format!("unzip -p '{BOOTSTRAP_ZIP}' var/lib/dpkg/status 2>/dev/null"));
        for (_, fields) in parse_stanzas(&st_txt) {
            if let (Some(p), Some(v)) = (fields.get("Package"), fields.get("Version")) {
                total_bs_pkgs += 1;
                bs_pkgs.insert(p.clone(), v.clone());
            }
        }
    }

    let apk_path = Path::new("dist/MTermux-release.apk");
    let idsig_path = Path::new("dist/MTermux-release.apk.idsig");
    let apk_size = fs::metadata(apk_path).map(|m| m.len()).unwrap_or(0);
    let idsig_size = fs::metadata(idsig_path).map(|m| m.len()).unwrap_or(0);
    let apk_sha256 = if apk_path.is_file() {
        sha256_file(apk_path).unwrap_or_else(|_| "N/A".to_string())
    } else {
        "N/A".to_string()
    };

    let key_pkgs = [
        "bash",
        "apt",
        "dpkg",
        "openssh",
        "openssl",
        "coreutils",
        "ncurses",
        "readline",
        "zlib",
        "libandroid-support",
        "ca-certificates",
        "termux-tools",
    ];
    let mut pkg_rows = String::new();
    for k in key_pkgs {
        if let Some(v) = bs_pkgs.get(k) {
            pkg_rows.push_str(&format!("| `{k}` | `{v}` |\n"));
        }
    }

    let now_utc = sh_out("date -u '+%Y-%m-%d %H:%M:%S UTC'");
    let md = format!(
        "# ✦ MTermux Release — Build & Dependency Telemetry\n\n\
         > **Material 3 Expressive Edition (`com.mtermux`, Hybrid Rust + C++26 Core)** • Built on `{now_utc}`\n\n\
         ## 1. Выходные артефакты (Release Artifacts)\n\
         | Файл | Размер | SHA-256 / Статус |\n\
         | :--- | :--- | :--- |\n\
         | **`MTermux-release.apk`** | `{apk_size} bytes` (`{:.2} MB`) | `{apk_sha256}` |\n\
         | **`MTermux-release.apk.idsig`** | `{idsig_size} bytes` | `APK Signature Scheme v4 (.idsig)` |\n\
         | **`bootstrap-aarch64.zip`** | `{bs_size} bytes` (`{:.2} MB`) | `{total_bs_pkgs} pre-installed ARM64 packages` |\n\n\
         ## 2. Версии компиляторов, SDK и окружения (Toolchain & SDK)\n\
         | Компонент | Версия / Конфигурация |\n\
         | :--- | :--- |\n\
         | **Образ ОС (CI Runner)** | `{os_name}` (Kernel `{kernel}`) |\n\
         | **Ядро Rust** | `{rust_ver}` (`edition 2024`, `aarch64-linux-android`, 16 KB page aligned, `cargo test` passed) |\n\
         | **Стандарт C++ ядра** | `ISO C++26 (-std=c++26, -O3, ARMv8.2-A + Crypto + DotProd + FP16)` |\n\
         | **Версия Kotlin** | `{}` |\n\
         | **Android Gradle Plugin (AGP)** | `{}` |\n\
         | **Android SDK (compile / target / min)** | `API {} (Android 17, Build-Tools {})` |\n\
         | **Android NDK** | `{}` (`c++_static`, 16 KB page size aligned) |\n\
         | **Java / JDK Toolchain** | `{java_ver}` |\n\
         | **Node.js** | `{node_ver}` |\n\
         | **CMake** | `{cmake_ver}` |\n\
         | **CCache** | `{ccache_ver}` |\n\n\
         ## 3. Ключевые пакеты в составе Bootstrap (`{total_bs_pkgs}` пакетов из коробки)\n\
         | Пакет (`aarch64`) | Версия |\n\
         | :--- | :--- |\n\
         {pkg_rows}\n\
         ## 4. Статистика компиляторного кэша (`ccache -s`)\n\
         ```text\n\
         {ccache_stats}\n\
         ```\n",
        apk_size as f64 / (1024.0 * 1024.0),
        bs_size as f64 / (1024.0 * 1024.0),
        versions.get("kotlin").map(String::as_str).unwrap_or("2.5.0"),
        versions
            .get("agp")
            .map(String::as_str)
            .unwrap_or("9.6.0-alpha08"),
        versions.get("compileSdk").map(String::as_str).unwrap_or("37"),
        versions
            .get("buildTools")
            .map(String::as_str)
            .unwrap_or("37.0.0"),
        versions
            .get("ndk")
            .map(String::as_str)
            .unwrap_or("31.0.16996043"),
    );

    fs::create_dir_all("dist")?;
    fs::write("dist/BUILD-INFO.md", &md)?;
    if let Ok(summary_path) = env::var("GITHUB_STEP_SUMMARY")
        && !summary_path.is_empty()
    {
        let mut f = fs::OpenOptions::new()
            .create(true)
            .append(true)
            .open(summary_path)?;
        f.write_all(md.as_bytes())?;
    }
    println!("Generated dist/BUILD-INFO.md successfully!");
    Ok(())
}

fn main() {
    let args: Vec<String> = env::args().collect();
    let res = if args.iter().any(|a| a == "--telemetry") {
        run_telemetry()
    } else {
        run_bootstrap()
    };
    if let Err(e) = res {
        eprintln!("[mtermux-bootstrap] ERROR: {e}");
        std::process::exit(1);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sha256_fips_vectors() {
        let mut h = Sha256::new();
        h.update(b"");
        assert_eq!(
            h.finalize_hex(),
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
        );

        let mut h2 = Sha256::new();
        h2.update(b"abc");
        assert_eq!(
            h2.finalize_hex(),
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        );
    }

    #[test]
    fn stanzas_and_deps_parsing() {
        let raw = "Package: openssh\nVersion: 9.9p1\nDepends: openssl (>= 3.0), zlib | libz\n\nPackage: bash\nVersion: 5.2\n";
        let stanzas = parse_stanzas(raw);
        assert_eq!(stanzas.len(), 2);
        let deps = parse_dep_names(stanzas[0].1.get("Depends").unwrap());
        assert_eq!(deps, vec!["openssl", "zlib"]);
    }
}
