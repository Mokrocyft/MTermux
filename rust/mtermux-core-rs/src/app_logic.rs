//! Pure-Rust application helpers offloaded from Kotlin UI controllers:
//! - Extra-keys token parser (`parse_extra_key_token`)
//! - Human-readable byte size formatter (`format_byte_size`)
//! - UTC timestamp formatter (`format_timestamp_utc`)
//! - IME local-buffer diff calculator (`compute_ime_diff`)
//! - i18n language code resolution & picker labels (`resolve_lang_code`, `language_picker_labels`)
//! - File & SSH key classifiers (`is_image_file_name`, `detect_syntax_language_badge`, `list_ssh_vault_keys`, `detect_ssh_key_algorithm_badge`)

use std::fs;
use std::path::Path;
use std::time::UNIX_EPOCH;

/// Parses an extra-key spec token (`"LABEL::ACTION"` or shorthand like `"UP"`/`"SPACE"`).
/// Returns `"display\taction"`.
pub fn parse_extra_key_token(raw: &str) -> String {
    let trimmed = raw.trim();
    if let Some(sep_idx) = trimmed.find("::")
        && sep_idx > 0
        && sep_idx + 2 < trimmed.len()
    {
        let disp = trimmed[..sep_idx].trim();
        let act = trimmed[sep_idx + 2..].trim();
        return format!("{disp}\t{act}");
    }
    let disp = match trimmed.to_ascii_uppercase().as_str() {
        "UP" => "▲",
        "DOWN" => "▼",
        "LEFT" => "◀",
        "RIGHT" => "▶",
        "SPACE" => "SPC",
        _ => trimmed,
    };
    format!("{disp}\t{disp}")
}

/// Formats a byte count into a human-readable string (`B`, `KB`, `MB`, `GB`).
pub fn format_byte_size(bytes: i64) -> String {
    if bytes < 1024 {
        return format!("{bytes} B");
    }
    let kb = bytes as f64 / 1024.0;
    if kb < 1024.0 {
        return format!("{kb:.1} KB");
    }
    let mb = kb / 1024.0;
    if mb < 1024.0 {
        return format!("{mb:.2} MB");
    }
    let gb = mb / 1024.0;
    format!("{gb:.2} GB")
}

/// Formats a Unix epoch timestamp in milliseconds as `YYYY-MM-DD HH:MM` (UTC) using
/// Howard Hinnant's civil-from-days algorithm (zero libc timezone/SimpleDateFormat overhead).
pub fn format_timestamp_utc(epoch_ms: i64) -> String {
    if epoch_ms <= 0 {
        return String::new();
    }
    let total_secs = epoch_ms / 1000;
    let days = total_secs.div_euclid(86_400);
    let secs_of_day = total_secs.rem_euclid(86_400);
    let hour = secs_of_day / 3600;
    let minute = (secs_of_day % 3600) / 60;

    // Howard Hinnant civil_from_days
    let z = days + 719_468;
    let era = if z >= 0 { z } else { z - 146_096 } / 146_097;
    let doe = (z - era * 146_097) as u64; // [0, 146096]
    let yoe = (doe - doe / 1460 + doe / 36524 - doe / 146_096) / 365; // [0, 399]
    let y = yoe as i64 + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100); // [0, 365]
    let mp = (5 * doy + 2) / 153; // [0, 11]
    let d = doy - (153 * mp + 2) / 5 + 1; // [1, 31]
    let m = if mp < 10 { mp + 3 } else { mp - 9 }; // [1, 12]
    let year = y + i64::from(m <= 2);

    format!("{year:04}-{m:02}-{d:02} {hour:02}:{minute:02}")
}

/// Computes the minimal UTF-16 backspace count & insertion offset between `sent` and `current`.
/// Returns `[del_count, common_u16_len, has_newline (0/1), last_nl_u16_idx]`.
pub fn compute_ime_diff(sent: &[u16], current: &[u16], grid_len: i32) -> [i32; 4] {
    let min_len = sent.len().min(current.len());
    let mut common = 0usize;
    while common < min_len && sent[common] == current[common] {
        common += 1;
    }

    let mut last_nl: i32 = -1;
    for (idx, &u) in current.iter().enumerate() {
        if u == b'\n' as u16 || u == b'\r' as u16 {
            last_nl = idx as i32;
        }
    }

    let raw_del = (sent.len() as i32 - common as i32).max(0);
    let del_count = if last_nl >= 0 {
        raw_del
    } else {
        let max_safe = (sent.len() as i32).max(grid_len).max(0);
        raw_del.clamp(0, max_safe)
    };

    [
        del_count,
        common as i32,
        if last_nl >= 0 { 1 } else { 0 },
        last_nl,
    ]
}

/// Resolves the active UI language code from `app_lang_pref` (`0..=10`) and system locale language.
pub fn resolve_lang_code(app_lang_pref: i32, system_lang: &str) -> &'static str {
    match app_lang_pref {
        1 => "ru",
        2 => "uk",
        3 => "en",
        4 => "de",
        5 => "es",
        6 => "fr",
        7 => "pl",
        8 => "pt",
        9 => "tr",
        10 => "zh",
        _ => {
            let sys = system_lang.to_ascii_lowercase();
            if sys.starts_with("uk") {
                "uk"
            } else if sys.starts_with("ru") || sys.starts_with("be") || sys.starts_with("kk") {
                "ru"
            } else if sys.starts_with("de") {
                "de"
            } else if sys.starts_with("es") {
                "es"
            } else if sys.starts_with("fr") {
                "fr"
            } else if sys.starts_with("pl") {
                "pl"
            } else if sys.starts_with("pt") {
                "pt"
            } else if sys.starts_with("tr") {
                "tr"
            } else if sys.starts_with("zh") {
                "zh"
            } else {
                "en"
            }
        }
    }
}

/// Returns the 11 newline-separated labels for the language picker dialog.
pub fn language_picker_labels(active_lang: &str) -> String {
    let auto_label = match active_lang {
        "ru" => "Системный (Авто)",
        "uk" => "Системна (Авто)",
        "de" => "Systemstandard (Auto)",
        "es" => "Predeterminado del sistema",
        "fr" => "Par défaut du système",
        "pl" => "Domyślny systemowy",
        "pt" => "Padrão do sistema",
        "tr" => "Sistem varsayılanı",
        "zh" => "跟随系统 (自动)",
        _ => "System default",
    };
    format!(
        "{auto_label}\nРусский\nУкраїнська\nEnglish\nDeutsch\nEspañol\nFrançais\nPolski\nPortuguês\nTürkçe\n中文 (简体)"
    )
}

/// Checks whether a filename has a supported previewable image extension.
pub fn is_image_file_name(name: &str) -> bool {
    let lower = name.to_ascii_lowercase();
    lower.ends_with(".png")
        || lower.ends_with(".jpg")
        || lower.ends_with(".jpeg")
        || lower.ends_with(".webp")
        || lower.ends_with(".gif")
        || lower.ends_with(".bmp")
        || lower.ends_with(".ico")
        || lower.ends_with(".svg")
}

/// Detects the human-readable syntax badge label for the code viewer header.
pub fn detect_syntax_language_badge(name: &str) -> &'static str {
    let lower = name.to_ascii_lowercase();
    if lower.ends_with(".sh")
        || lower.ends_with(".bash")
        || lower.ends_with(".zsh")
        || lower == ".bashrc"
        || lower == ".profile"
    {
        "Shell / Bash"
    } else if lower.ends_with(".py") || lower.ends_with(".pyw") {
        "Python"
    } else if lower.ends_with(".cpp")
        || lower.ends_with(".cc")
        || lower.ends_with(".cxx")
        || lower.ends_with(".hpp")
        || lower.ends_with(".h")
        || lower.ends_with(".c")
    {
        "C / C++"
    } else if lower.ends_with(".kt") || lower.ends_with(".kts") {
        "Kotlin"
    } else if lower.ends_with(".rs") {
        "Rust"
    } else if lower.ends_with(".go") {
        "Go"
    } else if lower.ends_with(".java") {
        "Java"
    } else if lower.ends_with(".js")
        || lower.ends_with(".ts")
        || lower.ends_with(".jsx")
        || lower.ends_with(".tsx")
    {
        "JS / TS"
    } else if lower.ends_with(".json") {
        "JSON"
    } else if lower.ends_with(".yaml") || lower.ends_with(".yml") {
        "YAML"
    } else if lower.ends_with(".toml")
        || lower.ends_with(".ini")
        || lower.ends_with(".conf")
        || lower.ends_with(".cfg")
    {
        "Config / INI"
    } else if lower.ends_with(".xml")
        || lower.ends_with(".html")
        || lower.ends_with(".htm")
        || lower.ends_with(".svg")
    {
        "XML / SVG"
    } else if lower.ends_with(".md") || lower.ends_with(".markdown") {
        "Markdown"
    } else {
        "Code"
    }
}

/// Lists private SSH key files in `dir`, filtered and sorted newest-first by mtime.
/// Returns newline-separated absolute paths.
pub fn list_ssh_vault_keys(dir: &str) -> String {
    let dir_path = Path::new(dir);
    if !dir_path.exists() {
        let _ = fs::create_dir_all(dir_path);
    }
    let Ok(entries) = fs::read_dir(dir_path) else {
        return String::new();
    };
    let mut keys: Vec<(u128, String)> = Vec::new();
    for entry in entries.flatten() {
        let Ok(meta) = entry.metadata() else {
            continue;
        };
        if !meta.is_file() {
            continue;
        }
        let name = entry.file_name().to_string_lossy().into_owned();
        if name.starts_with('.')
            || name.to_ascii_lowercase().ends_with(".pub")
            || matches!(
                name.as_str(),
                "known_hosts" | "known_hosts.old" | "authorized_keys" | "config" | "environment"
            )
        {
            continue;
        }
        let mtime = meta
            .modified()
            .ok()
            .and_then(|t| t.duration_since(UNIX_EPOCH).ok())
            .map(|d| d.as_millis())
            .unwrap_or(0);
        keys.push((mtime, entry.path().to_string_lossy().into_owned()));
    }
    keys.sort_by(|a, b| b.0.cmp(&a.0).then_with(|| a.1.cmp(&b.1)));
    keys.into_iter()
        .map(|(_, p)| p)
        .collect::<Vec<_>>()
        .join("\n")
}

/// Detects the SSH key algorithm badge (`ED25519` / `RSA` / `ECDSA` / `SSH KEY`) from `<priv_path>.pub` and filename.
pub fn detect_ssh_key_algorithm_badge(priv_path: &str) -> &'static str {
    let pub_path = format!("{priv_path}.pub");
    let pub_txt = fs::read_to_string(&pub_path).unwrap_or_default();
    let name_low = Path::new(priv_path)
        .file_name()
        .map(|n| n.to_string_lossy().to_ascii_lowercase())
        .unwrap_or_default();
    if pub_txt.starts_with("ssh-ed25519") || name_low.contains("ed25519") {
        "ED25519"
    } else if pub_txt.starts_with("ssh-rsa") || name_low.contains("rsa") {
        "RSA"
    } else if pub_txt.starts_with("ecdsa-") || name_low.contains("ecdsa") {
        "ECDSA"
    } else {
        "SSH KEY"
    }
}


/// Changes Unix file permissions directly via `chmod(2)` without spawning `/system/bin/chmod`.
pub fn chmod_path(path: &str, octal: &str) -> bool {
    let trimmed = octal.trim();
    if path.is_empty() || trimmed.is_empty() || trimmed.len() > 4 {
        return false;
    }
    let Ok(mode) = u32::from_str_radix(trimmed, 8) else {
        return false;
    };
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        fs::set_permissions(path, fs::Permissions::from_mode(mode & 0o7777)).is_ok()
    }
    #[cfg(not(unix))]
    {
        let _ = mode;
        false
    }
}

/// Validates a Debian/APT package name (`^[a-zA-Z0-9][a-zA-Z0-9+._-]*$`).
pub fn is_valid_apt_package_name(name: &str) -> bool {
    let bytes = name.as_bytes();
    if bytes.is_empty() || !bytes[0].is_ascii_alphanumeric() {
        return false;
    }
    bytes[1..]
        .iter()
        .all(|&b| b.is_ascii_alphanumeric() || matches!(b, b'+' | b'.' | b'_' | b'-'))
}

/// Sanitizes a filename/SSH-key name to `[a-zA-Z0-9._-]`, returning `fallback` if empty or `.`/`..`.
pub fn sanitize_safe_filename(raw: &str, fallback: &str) -> String {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return fallback.to_string();
    }
    let cleaned: String = trimmed
        .chars()
        .map(|c| {
            if c.is_ascii_alphanumeric() || matches!(c, '.' | '_' | '-') {
                c
            } else {
                '_'
            }
        })
        .collect();
    if cleaned.is_empty() || cleaned == "." || cleaned == ".." {
        fallback.to_string()
    } else {
        cleaned
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_extra_key_tokens() {
        assert_eq!(parse_extra_key_token("UP"), "▲\t▲");
        assert_eq!(parse_extra_key_token("space"), "SPC\tSPC");
        assert_eq!(parse_extra_key_token("LS::ls -la\\n"), "LS\tls -la\\n");
    }

    #[test]
    fn formats_byte_sizes() {
        assert_eq!(format_byte_size(512), "512 B");
        assert_eq!(format_byte_size(1536), "1.5 KB");
        assert_eq!(format_byte_size(2 * 1024 * 1024), "2.00 MB");
    }

    #[test]
    fn formats_utc_timestamps() {
        assert_eq!(format_timestamp_utc(0), "");
        assert_eq!(format_timestamp_utc(1_700_000_000_000), "2023-11-14 22:13");
        assert_eq!(format_timestamp_utc(1_709_164_800_000), "2024-02-29 00:00");
    }

    #[test]
    fn computes_ime_diff_cleanly() {
        let sent: Vec<u16> = "echo hi".encode_utf16().collect();
        let cur: Vec<u16> = "echo hello".encode_utf16().collect();
        assert_eq!(compute_ime_diff(&sent, &cur, 7), [1, 6, 0, -1]);

        let nl: Vec<u16> = "ls -la\n".encode_utf16().collect();
        assert_eq!(compute_ime_diff(&[], &nl, 0), [0, 0, 1, 6]);
    }

    #[test]
    fn resolves_languages_and_picker_labels() {
        assert_eq!(resolve_lang_code(1, "en"), "ru");
        assert_eq!(resolve_lang_code(0, "be"), "ru");
        assert_eq!(resolve_lang_code(0, "uk_UA"), "uk");
        assert_eq!(resolve_lang_code(0, "ja"), "en");
        let raw_labels = language_picker_labels("ru");
        let labels: Vec<&str> = raw_labels.lines().collect();
        assert_eq!(labels.len(), 11);
        assert_eq!(labels[0], "Системный (Авто)");
    }

    #[test]
    fn classifies_files_and_ssh_keys() {
        assert!(is_image_file_name("logo.SVG"));
        assert!(!is_image_file_name("main.rs"));
        assert_eq!(detect_syntax_language_badge("main.rs"), "Rust");
        assert_eq!(detect_syntax_language_badge(".bashrc"), "Shell / Bash");
        assert_eq!(detect_ssh_key_algorithm_badge("/tmp/id_ed25519"), "ED25519");
        assert_eq!(detect_ssh_key_algorithm_badge("/tmp/my_rsa_key"), "RSA");
        assert_eq!(detect_ssh_key_algorithm_badge("/tmp/unknown_key"), "SSH KEY");
    }

    #[test]
    fn chmod_apt_and_filename_sanitizers() {
        assert!(is_valid_apt_package_name("ripgrep"));
        assert!(is_valid_apt_package_name("g++"));
        assert!(!is_valid_apt_package_name("-rf"));
        assert!(!is_valid_apt_package_name("pkg;rm"));
        assert_eq!(sanitize_safe_filename("my key/1!.pem", "id_ed25519"), "my_key_1_.pem");
        assert_eq!(sanitize_safe_filename("  ", "id_rsa"), "id_rsa");
        assert_eq!(sanitize_safe_filename("..", "fallback"), "fallback");

        let tmp = "/tmp/mtermux_chmod_unit_test.tmp";
        let _ = fs::write(tmp, b"x");
        assert!(chmod_path(tmp, "600"));
        assert!(!chmod_path(tmp, "999"));
        let _ = fs::remove_file(tmp);
    }
}
