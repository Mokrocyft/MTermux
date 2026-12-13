//! Typed native filesystem operations and Termux storage symlink setup.
//!
//! Replaces Kotlin-side shell-string assembly (`rm -rf`, `cp -rf`, `mv`, `mkdir -p`, `touch`)
//! and `android.system.Os.symlink` loops with direct Rust syscalls (`std::fs` + `std::os::unix::fs`)
//! and automatic fallback to the persistent `root_daemon` when elevated privileges are required.

use std::fs::{self, OpenOptions};
use std::os::unix::fs::symlink;
use std::path::Path;

use crate::app_logic;
use crate::root_daemon;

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

fn sanitize_octal_mode(mode: &str) -> Option<&str> {
    let m = mode.trim();
    if (3..=4).contains(&m.len()) && m.bytes().all(|b| (b'0'..=b'7').contains(&b)) {
        Some(m)
    } else {
        None
    }
}

fn copy_recursive(src: &Path, dst: &Path) -> std::io::Result<()> {
    let meta = fs::symlink_metadata(src)?;
    if meta.file_type().is_symlink() {
        let target = fs::read_link(src)?;
        let _ = fs::remove_file(dst);
        symlink(target, dst)?;
        return Ok(());
    }
    if meta.is_dir() {
        fs::create_dir_all(dst)?;
        for entry in fs::read_dir(src)? {
            let entry = entry?;
            let child_src = entry.path();
            let child_dst = dst.join(entry.file_name());
            copy_recursive(&child_src, &child_dst)?;
        }
        Ok(())
    } else {
        if let Some(parent) = dst.parent() {
            let _ = fs::create_dir_all(parent);
        }
        fs::copy(src, dst)?;
        Ok(())
    }
}

/// Deletes a file, symlink, or directory tree via direct syscalls, falling back to `root_daemon`
/// when `allow_root_fallback` is true and direct deletion fails (e.g. `EACCES`).
pub fn fs_delete(path: &str, allow_root_fallback: bool) -> bool {
    let p = path.trim();
    if p.is_empty() || p == "/" {
        return false;
    }
    let path_obj = Path::new(p);
    let direct_ok = match fs::symlink_metadata(path_obj) {
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => return true,
        Ok(meta) => {
            if meta.file_type().is_symlink() || !meta.is_dir() {
                fs::remove_file(path_obj).is_ok()
            } else {
                fs::remove_dir_all(path_obj).is_ok()
            }
        }
        Err(_) => false,
    };
    if direct_ok {
        return true;
    }
    if allow_root_fallback {
        let cmd = format!("rm -rf -- {}", shell_escape_single(p));
        let _ = root_daemon::exec_root_shell_command(&cmd, 20_000);
        return fs::symlink_metadata(path_obj).is_err();
    }
    false
}

/// Copies or moves a file, symlink, or directory tree.
/// For moves on the same filesystem, performs an O(1) atomic `rename(2)` first.
pub fn fs_copy_move(src: &str, dst: &str, is_move: bool, allow_root_fallback: bool) -> bool {
    let s = src.trim();
    let d = dst.trim();
    if s.is_empty() || d.is_empty() || s == d {
        return false;
    }
    let src_p = Path::new(s);
    let dst_p = Path::new(d);

    let direct_ok = if is_move {
        if fs::rename(src_p, dst_p).is_ok() {
            true
        } else if copy_recursive(src_p, dst_p).is_ok() {
            match fs::symlink_metadata(src_p) {
                Ok(m) if !m.file_type().is_symlink() && m.is_dir() => {
                    fs::remove_dir_all(src_p).is_ok()
                }
                Ok(_) => fs::remove_file(src_p).is_ok(),
                Err(_) => true,
            }
        } else {
            false
        }
    } else {
        copy_recursive(src_p, dst_p).is_ok()
    };

    if direct_ok {
        return true;
    }
    if allow_root_fallback {
        let op = if is_move { "mv -f" } else { "cp -rf" };
        let cmd = format!("{op} -- {} {}", shell_escape_single(s), shell_escape_single(d));
        let _ = root_daemon::exec_root_shell_command(&cmd, 30_000);
        return fs::symlink_metadata(dst_p).is_ok();
    }
    false
}

/// Renames a file or directory atomically, falling back to `root_daemon` if permitted.
pub fn fs_rename(src: &str, dst: &str, allow_root_fallback: bool) -> bool {
    let s = src.trim();
    let d = dst.trim();
    if s.is_empty() || d.is_empty() || s == d {
        return false;
    }
    if fs::rename(s, d).is_ok() {
        return true;
    }
    if allow_root_fallback {
        let cmd = format!("mv -f -- {} {}", shell_escape_single(s), shell_escape_single(d));
        let _ = root_daemon::exec_root_shell_command(&cmd, 15_000);
        return fs::symlink_metadata(d).is_ok();
    }
    false
}

/// Creates a directory (`is_dir = true`) or touches/creates a file (`is_dir = false`)
/// and optionally applies an octal permission mode (e.g. `"755"` or `"644"`).
pub fn fs_mkdir_touch(
    path: &str,
    is_dir: bool,
    octal_mode: &str,
    allow_root_fallback: bool,
) -> bool {
    let p = path.trim();
    if p.is_empty() || p == "/" {
        return false;
    }
    let path_obj = Path::new(p);
    let clean_mode = sanitize_octal_mode(octal_mode);

    let direct_ok = if is_dir {
        fs::create_dir_all(path_obj).is_ok()
    } else {
        if let Some(parent) = path_obj.parent() {
            let _ = fs::create_dir_all(parent);
        }
        OpenOptions::new()
            .create(true)
            .write(true)
            .truncate(false)
            .open(path_obj)
            .is_ok()
    };

    if direct_ok {
        if let Some(m) = clean_mode {
            let _ = app_logic::chmod_path(p, m);
        }
        return true;
    }

    if allow_root_fallback {
        let escaped = shell_escape_single(p);
        let base_cmd = if is_dir {
            format!("mkdir -p -- {escaped}")
        } else {
            format!("touch -- {escaped}")
        };
        let cmd = if let Some(m) = clean_mode {
            format!("{base_cmd} && chmod {m} -- {escaped}")
        } else {
            base_cmd
        };
        let _ = root_daemon::exec_root_shell_command(&cmd, 15_000);
        return fs::symlink_metadata(path_obj).is_ok();
    }
    false
}


/// Applies an octal permission mode (`"755"`, `"0644"`, etc.) directly via `chmod(2)`,
/// falling back to `root_daemon` when `allow_root_fallback` is true and direct chmod fails.
pub fn fs_chmod(path: &str, octal_mode: &str, allow_root_fallback: bool) -> bool {
    let p = path.trim();
    let Some(clean_mode) = sanitize_octal_mode(octal_mode) else {
        return false;
    };
    if p.is_empty() {
        return false;
    }
    if app_logic::chmod_path(p, clean_mode) {
        return true;
    }
    if allow_root_fallback {
        let cmd = format!("chmod {clean_mode} -- {}", shell_escape_single(p));
        return root_daemon::exec_root_shell_command(&cmd, 15_000).0;
    }
    false
}

/// Creates `~/storage` and populates Termux storage symlinks from TSV `name\ttarget\n` lines.
/// Returns the number of symlinks present (newly created or already existing).
pub fn setup_storage_symlinks(home_dir: &str, pairs_tsv: &str) -> i32 {
    let home = home_dir.trim();
    if home.is_empty() {
        return 0;
    }
    let storage_dir = Path::new(home).join("storage");
    if fs::create_dir_all(&storage_dir).is_err() {
        return 0;
    }
    let mut count = 0i32;
    for line in pairs_tsv.lines() {
        let Some((name, target)) = line.split_once('\t') else {
            continue;
        };
        let name = name.trim();
        let target = target.trim();
        if name.is_empty() || target.is_empty() || name.contains('/') || name.contains("..") {
            continue;
        }
        let link_path = storage_dir.join(name);
        if fs::symlink_metadata(&link_path).is_ok() || symlink(target, &link_path).is_ok() {
            count += 1;
        }
    }
    count
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::time::{SystemTime, UNIX_EPOCH};

    fn unique_tmp_dir(tag: &str) -> std::path::PathBuf {
        let ns = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .map(|d| d.as_nanos())
            .unwrap_or(0);
        let dir = std::env::temp_dir().join(format!(
            "mtermux_fs_ops_{tag}_{}_{ns}",
            std::process::id()
        ));
        let _ = fs::create_dir_all(&dir);
        dir
    }

    #[test]
    fn mkdir_touch_copy_move_rename_delete_roundtrip() {
        let root = unique_tmp_dir("roundtrip");
        let sub = root.join("alpha");
        let file = sub.join("note.txt");
        assert!(fs_mkdir_touch(sub.to_str().unwrap_or(""), true, "755", false));
        assert!(fs_mkdir_touch(file.to_str().unwrap_or(""), false, "644", false));
        fs::write(&file, b"hello mtermux").ok();

        let copied = root.join("alpha_copy");
        assert!(fs_copy_move(
            sub.to_str().unwrap_or(""),
            copied.to_str().unwrap_or(""),
            false,
            false
        ));
        assert_eq!(
            fs::read_to_string(copied.join("note.txt")).unwrap_or_default(),
            "hello mtermux"
        );

        let renamed = root.join("alpha_renamed");
        assert!(fs_rename(
            copied.to_str().unwrap_or(""),
            renamed.to_str().unwrap_or(""),
            false
        ));
        assert!(renamed.join("note.txt").is_file());

        let moved = root.join("alpha_moved");
        assert!(fs_copy_move(
            renamed.to_str().unwrap_or(""),
            moved.to_str().unwrap_or(""),
            true,
            false
        ));
        assert!(!renamed.exists());
        assert!(moved.join("note.txt").is_file());

        assert!(fs_delete(root.to_str().unwrap_or(""), false));
        assert!(!root.exists());
    }

    #[test]
    fn setup_storage_symlinks_creates_expected_links() {
        let root = unique_tmp_dir("symlinks");
        let target_dl = root.join("fake_downloads");
        let _ = fs::create_dir_all(&target_dl);
        let tsv = format!(
            "downloads\t{}\ndcim\t{}\nbad/../name\t/tmp\n",
            target_dl.display(),
            root.display()
        );
        let n = setup_storage_symlinks(root.to_str().unwrap_or(""), &tsv);
        assert_eq!(n, 2);
        assert_eq!(
            fs::read_link(root.join("storage/downloads")).ok(),
            Some(target_dl)
        );
        let _ = fs::remove_dir_all(&root);
    }
}
