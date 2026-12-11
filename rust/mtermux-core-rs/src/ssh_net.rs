//! Pure Rust Native SSH / SFTP Networking Stack for MTermux (`com.mtermux`).
//!
//! Replaces C++ `stagePrivateKeySecureCpp26`, `createOneShotAskPassEnvCpp`, and
//! `runRemoteSftpCommandInternalCpp26` with:
//! - Direct `argv` execution (zero `sh -c` shell injection)
//! - TOCTOU-safe `create_new(true)` + `0700` one-shot self-deleting AskPass helper
//! - Atomic `0600` private key staging with CRLF -> LF normalization
//! - Hardened OpenSSH ControlMaster multiplexing + bounded concurrent I/O + 14s watchdog

use std::fs::{self, OpenOptions};
use std::io::{Read, Write};
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::sync::atomic::{AtomicU64, Ordering};
use std::thread;
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

#[cfg(unix)]
use std::os::unix::fs::{OpenOptionsExt, PermissionsExt};

const HOME_PATH: &str = "/data/data/com.mtermux/file/home";
const PREFIX_PATH: &str = "/data/data/com.mtermux/file/usr";
const BIN_PATH: &str = "/data/data/com.mtermux/file/usr/bin";
const LIB_PATH: &str = "/data/data/com.mtermux/file/usr/lib";
const TMP_PATH: &str = "/data/data/com.mtermux/file/usr/tmp";

static ASKPASS_COUNTER: AtomicU64 = AtomicU64::new(1);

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

fn sanitize_ssh_token(raw: &str) -> String {
    let mut out: String = raw
        .trim()
        .chars()
        .filter(|&c| {
            let u = c as u32;
            u > 0x20
                && u != 0x7F
                && !matches!(c, ';' | '&' | '|' | '$' | '`' | '\'' | '"')
        })
        .collect();
    while out.starts_with('-') {
        out.remove(0);
    }
    out
}

fn read_key_file_if_valid(path: &Path) -> Option<String> {
    let meta = fs::metadata(path).ok()?;
    if !meta.is_file() || meta.len() <= 32 || meta.len() > 128 * 1024 {
        return None;
    }
    let bytes = fs::read(path).ok()?;
    let text = String::from_utf8_lossy(&bytes).into_owned();
    if text.contains("PRIVATE KEY") {
        Some(text)
    } else {
        None
    }
}

/// Copies or writes an SSH private key into `~/.ssh/.staged_<tag>` with strict `0600` permissions
/// and normalized LF line endings required by OpenSSH `libcrypto`.
pub fn stage_private_key_secure(raw_input: &str) -> String {
    let trimmed = raw_input.trim();
    let ssh_dir = PathBuf::from(HOME_PATH).join(".ssh");
    let _ = fs::create_dir_all(&ssh_dir);
    #[cfg(unix)]
    let _ = fs::set_permissions(&ssh_dir, fs::Permissions::from_mode(0o700));

    let mut key_content = String::new();
    let mut tag = "default".to_string();

    if trimmed.contains("-----BEGIN ") && trimmed.contains("PRIVATE KEY") {
        key_content = trimmed.to_string();
        tag = "inline".to_string();
    } else {
        let mut candidates: Vec<PathBuf> = Vec::new();
        if !trimmed.is_empty() {
            candidates.push(PathBuf::from(trimmed));
            if let Some(base) = trimmed.rsplit(['/', '\\']).next()
                && !base.is_empty()
            {
                candidates.push(ssh_dir.join(base));
                candidates.push(PathBuf::from("/sdcard/Download").join(base));
                candidates.push(PathBuf::from("/sdcard").join(base));
                candidates.push(PathBuf::from("/storage/emulated/0/Download").join(base));
            }
        }
        candidates.push(ssh_dir.join("id_ed25519"));
        candidates.push(ssh_dir.join("id_rsa"));
        candidates.push(PathBuf::from("/sdcard/Download/id_ed25519"));
        candidates.push(PathBuf::from("/sdcard/id_ed25519"));

        for cand in candidates {
            if let Some(content) = read_key_file_if_valid(&cand) {
                key_content = content;
                tag = cand
                    .file_name()
                    .and_then(|n| n.to_str())
                    .unwrap_or("id_ed25519")
                    .to_string();
                break;
            }
        }
    }

    if key_content.is_empty() {
        return String::new();
    }

    let mut normalized = String::with_capacity(key_content.len() + 2);
    for ch in key_content.chars() {
        if ch != '\r' {
            normalized.push(ch);
        }
    }
    if !normalized.ends_with('\n') {
        normalized.push('\n');
    }

    let safe_tag: String = tag
        .chars()
        .filter(|c| c.is_ascii_alphanumeric() || *c == '_' || *c == '-')
        .collect();
    let safe_tag = if safe_tag.is_empty() {
        "id_ed25519".to_string()
    } else {
        safe_tag
    };

    let staged_path = ssh_dir.join(format!(".staged_{safe_tag}"));
    let mut opts = OpenOptions::new();
    opts.write(true).create(true).truncate(true);
    #[cfg(unix)]
    opts.mode(0o600);

    let Ok(mut f) = opts.open(&staged_path) else {
        return String::new();
    };
    if f.write_all(normalized.as_bytes()).is_err() {
        return String::new();
    }
    #[cfg(unix)]
    let _ = fs::set_permissions(&staged_path, fs::Permissions::from_mode(0o600));

    staged_path.to_string_lossy().into_owned()
}

/// Creates a TOCTOU-safe (`create_new(true)`, mode `0700`) one-shot self-deleting AskPass helper.
/// Returns the path to the helper script, or `None` if password auth is not applicable.
pub fn create_one_shot_askpass_file(auth_type: i32, secret: &str) -> Option<PathBuf> {
    if auth_type != 0 || secret.is_empty() {
        return None;
    }
    if secret.contains("PRIVATE KEY") || secret.contains("/id_") {
        return None;
    }

    let tmp_dir = Path::new(TMP_PATH);
    let _ = fs::create_dir_all(tmp_dir);
    #[cfg(unix)]
    let _ = fs::set_permissions(tmp_dir, fs::Permissions::from_mode(0o700));

    let pid = std::process::id();
    let nanos = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap_or_default()
        .as_nanos();
    let seq = ASKPASS_COUNTER.fetch_add(1, Ordering::Relaxed);

    for attempt in 0..8u64 {
        let candidate = tmp_dir.join(format!(".ssh_ap_{pid}_{nanos:x}_{seq}_{attempt}"));
        let mut opts = OpenOptions::new();
        opts.write(true).create_new(true);
        #[cfg(unix)]
        opts.mode(0o700);
        if let Ok(mut f) = opts.open(&candidate) {
            let script = format!(
                "#!/system/bin/sh\nrm -f -- \"$0\" 2>/dev/null || true\nprintf '%s\\n' {}\n",
                shell_escape_single(secret)
            );
            if f.write_all(script.as_bytes()).is_ok() {
                #[cfg(unix)]
                let _ = fs::set_permissions(&candidate, fs::Permissions::from_mode(0o700));
                return Some(candidate);
            }
            let _ = fs::remove_file(&candidate);
        }
    }
    None
}

/// Returns the `DISPLAY=:0 SSH_ASKPASS='...' SSH_ASKPASS_REQUIRE=force ` shell prefix for interactive SSH.
pub fn create_one_shot_askpass_env(auth_type: i32, secret: &str) -> String {
    match create_one_shot_askpass_file(auth_type, secret) {
        Some(path) => format!(
            "DISPLAY=:0 SSH_ASKPASS={} SSH_ASKPASS_REQUIRE=force ",
            shell_escape_single(&path.to_string_lossy())
        ),
        None => String::new(),
    }
}

fn read_bounded(mut reader: impl Read, max_bytes: usize) -> Vec<u8> {
    let mut out = Vec::with_capacity(max_bytes.min(16384));
    let mut chunk = [0u8; 8192];
    while out.len() < max_bytes {
        match reader.read(&mut chunk) {
            Ok(0) => break,
            Ok(n) => {
                let take = n.min(max_bytes - out.len());
                out.extend_from_slice(&chunk[..take]);
            }
            Err(ref e) if e.kind() == std::io::ErrorKind::Interrupted => continue,
            Err(_) => break,
        }
    }
    out
}

/// Executes a remote SSH/SFTP command directly via OpenSSH without any `sh -c` shell wrapper,
/// with ControlMaster multiplexing, hardened security flags, bounded I/O, and a 14-second watchdog.
#[allow(clippy::too_many_arguments)]
pub fn run_remote_sftp_command(
    host: &str,
    port: i32,
    user: &str,
    auth_type: i32,
    secret: &str,
    jump_host: &str,
    remote_sh: &str,
) -> (bool, String) {
    let ssh_bin = PathBuf::from(BIN_PATH).join("ssh");
    if !ssh_bin.is_file() {
        return (
            false,
            "Бинарный файл ssh ещё не готов. Подождите завершения распаковки окружения или выполните pkg install -y openssh".to_string(),
        );
    }

    let safe_host = sanitize_ssh_token(host);
    if safe_host.is_empty() {
        return (false, "Пустой или некорректный адрес SSH-хоста".to_string());
    }
    let clean_user = {
        let u = sanitize_ssh_token(user);
        if u.is_empty() { "root".to_string() } else { u }
    };
    let safe_jump = sanitize_ssh_token(jump_host);
    let p = if (1..=65535).contains(&port) { port } else { 22 };

    let _ = fs::create_dir_all(TMP_PATH);
    let ssh_dir = PathBuf::from(HOME_PATH).join(".ssh");
    let _ = fs::create_dir_all(&ssh_dir);
    #[cfg(unix)]
    let _ = fs::set_permissions(&ssh_dir, fs::Permissions::from_mode(0o700));

    let staged_key = if auth_type == 1 {
        stage_private_key_secure(secret)
    } else {
        String::new()
    };
    let askpass_file = create_one_shot_askpass_file(auth_type, secret);

    let known_hosts = ssh_dir.join("known_hosts");
    let mux_path = PathBuf::from(TMP_PATH).join(".m_%C");

    let mut args: Vec<String> = vec![
        "-p".to_string(),
        p.to_string(),
        "-o".to_string(),
        "StrictHostKeyChecking=accept-new".to_string(),
        "-o".to_string(),
        format!("UserKnownHostsFile={}", known_hosts.to_string_lossy()),
        "-o".to_string(),
        "LogLevel=ERROR".to_string(),
        "-o".to_string(),
        "ConnectTimeout=8".to_string(),
        "-o".to_string(),
        "ControlMaster=auto".to_string(),
        "-o".to_string(),
        format!("ControlPath={}", mux_path.to_string_lossy()),
        "-o".to_string(),
        "ControlPersist=900".to_string(),
        "-o".to_string(),
        "IPQoS=lowdelay".to_string(),
        "-o".to_string(),
        "TCPKeepAlive=yes".to_string(),
        "-o".to_string(),
        "ServerAliveInterval=15".to_string(),
        "-o".to_string(),
        "ServerAliveCountMax=3".to_string(),
    ];

    if auth_type != 0 || askpass_file.is_none() {
        args.push("-o".to_string());
        args.push("BatchMode=yes".to_string());
    } else {
        args.push("-o".to_string());
        args.push("NumberOfPasswordPrompts=1".to_string());
    }

    if auth_type == 2 {
        args.push("-A".to_string());
    }
    if !staged_key.is_empty() {
        args.push("-i".to_string());
        args.push(staged_key);
    } else if auth_type == 1 && !secret.trim().is_empty() {
        args.push("-i".to_string());
        args.push(secret.trim().to_string());
    }
    if !safe_jump.is_empty() {
        args.push("-J".to_string());
        args.push(safe_jump);
    }

    args.push("--".to_string());
    args.push(format!("{clean_user}@{safe_host}"));
    args.push(remote_sh.to_string());

    let mut cmd = Command::new(&ssh_bin);
    cmd.args(&args)
        .stdin(Stdio::null())
        .stdout(Stdio::piped())
        .stderr(Stdio::piped())
        .env("HOME", HOME_PATH)
        .env("PREFIX", PREFIX_PATH)
        .env("TMPDIR", TMP_PATH)
        .env("TMP", TMP_PATH)
        .env(
            "PATH",
            format!("{BIN_PATH}:{BIN_PATH}/applets:/system/bin:/system/xbin:/sbin"),
        )
        .env("LD_LIBRARY_PATH", LIB_PATH);

    let redirect_so = PathBuf::from(LIB_PATH).join("libmtermux-redirect.so");
    if redirect_so.is_file() {
        cmd.env("LD_PRELOAD", redirect_so);
    }
    if let Some(ref ap) = askpass_file {
        cmd.env("DISPLAY", ":0")
            .env("SSH_ASKPASS", ap)
            .env("SSH_ASKPASS_REQUIRE", "force");
    }

    let mut child = match cmd.spawn() {
        Ok(c) => c,
        Err(e) => {
            if let Some(ap) = askpass_file {
                let _ = fs::remove_file(ap);
            }
            return (false, format!("Ошибка запуска ssh: {e}"));
        }
    };

    let out_handle = child
        .stdout
        .take()
        .map(|s| thread::spawn(move || read_bounded(s, 2 * 1024 * 1024)));
    let err_handle = child
        .stderr
        .take()
        .map(|s| thread::spawn(move || read_bounded(s, 65_536)));

    let deadline = Instant::now() + Duration::from_secs(14);
    let mut exit_code: Option<i32> = None;
    loop {
        match child.try_wait() {
            Ok(Some(st)) => {
                exit_code = st.code();
                break;
            }
            Ok(None) => {
                if Instant::now() >= deadline {
                    let _ = child.kill();
                    let _ = child.wait();
                    break;
                }
                thread::sleep(Duration::from_millis(25));
            }
            Err(_) => break,
        }
    }

    if let Some(ap) = askpass_file {
        let _ = fs::remove_file(ap);
    }

    let stdout_bytes = out_handle
        .and_then(|h| h.join().ok())
        .unwrap_or_default();
    let stderr_bytes = err_handle
        .and_then(|h| h.join().ok())
        .unwrap_or_default();

    let stdout_str = String::from_utf8_lossy(&stdout_bytes).into_owned();
    let stderr_str = String::from_utf8_lossy(&stderr_bytes).into_owned();

    if exit_code == Some(0) {
        (true, stdout_str)
    } else {
        let mut err_msg = stderr_str.trim().to_string();
        if err_msg.is_empty() {
            err_msg = stdout_str.trim().to_string();
        }
        if err_msg.is_empty() {
            err_msg = format!("SSH exit code {}", exit_code.unwrap_or(-1));
        }
        (false, err_msg)
    }
}
