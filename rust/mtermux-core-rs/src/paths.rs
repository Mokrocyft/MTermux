//! Single source of truth for MTermux application directory paths.
//!
//! Initialized once at startup from Android `Context.filesDir` (supporting multi-user /
//! Work Profiles like `/data/user/10/com.mtermux/files` and custom `applicationId`s).
//! In standalone CLI child processes (e.g. `libmtermux-redirect.so` via `LD_PRELOAD`),
//! auto-detects from `MTERMUX_APP_ROOT` or `PREFIX` (stripping trailing `/usr`), falling
//! back to `/data/data/com.mtermux/file` when neither is set (e.g. host unit tests).

use std::ffi::CString;
use std::path::PathBuf;
use std::sync::OnceLock;

const DEFAULT_ROOT: &str = "/data/data/com.mtermux/file";

pub struct AppPaths {
    pub root: String,
    pub home: String,
    pub home_termux: String,
    pub prefix: String,
    pub bin: String,
    pub bin_slash: String,
    pub lib: String,
    pub tmp: String,
    pub tmp_slash: String,
    pub etc: String,
    pub ssh_dir: String,
    pub redirect_so: String,
    pub sh_bin: String,
    pub env_bin: String,
    pub bash_bin: String,
    pub zsh_bin: String,
    pub su_bin: String,
    pub login_bin: String,
    pub gh_bin: String,
    pub browser_bin: String,
    pub dpkg_status: String,
    pub native_lib_marker: String,
    pub prefix_env: String,
    pub prefix_cstr: CString,
    pub home_cstr: CString,
    pub sh_cstr: CString,
    pub gh_cstr: CString,
    pub native_lib_marker_cstr: CString,
}

fn cstr_safe(s: &str) -> CString {
    CString::new(s).unwrap_or_else(|_| CString::new("/").unwrap_or_default())
}

impl AppPaths {
    fn from_root(raw_root: &str) -> Self {
        let raw = raw_root.trim().trim_end_matches('/');
        let root_owned: String = if raw.is_empty() {
            DEFAULT_ROOT.to_string()
        } else if let Some(rest) = raw.strip_prefix("/data/user/0/") {
            format!("/data/data/{rest}")
        } else {
            raw.to_string()
        };
        let root = root_owned.as_str();
        let home = format!("{root}/home");
        let home_termux = format!("{home}/.termux");
        let prefix = format!("{root}/usr");
        let bin = format!("{prefix}/bin");
        let bin_slash = format!("{bin}/");
        let lib = format!("{prefix}/lib");
        let tmp = format!("{prefix}/tmp");
        let tmp_slash = format!("{tmp}/");
        let etc = format!("{prefix}/etc");
        let ssh_dir = format!("{home}/.ssh");
        let redirect_so = format!("{lib}/libmtermux-redirect.so");
        let sh_bin = format!("{bin}/sh");
        let env_bin = format!("{bin}/env");
        let bash_bin = format!("{bin}/bash");
        let zsh_bin = format!("{bin}/zsh");
        let su_bin = format!("{bin}/su");
        let login_bin = format!("{bin}/login");
        let gh_bin = format!("{bin}/gh");
        let browser_bin = format!("{bin}/termux-open-url");
        let dpkg_status = format!("{prefix}/var/lib/dpkg/status");
        let native_lib_marker = format!("{etc}/.mtermux_native_lib_dir");
        let prefix_env = format!("PREFIX={prefix}");
        let prefix_cstr = cstr_safe(&prefix);
        let home_cstr = cstr_safe(&home);
        let sh_cstr = cstr_safe(&sh_bin);
        let gh_cstr = cstr_safe(&gh_bin);
        let native_lib_marker_cstr = cstr_safe(&native_lib_marker);

        Self {
            root: root.to_string(),
            home,
            home_termux,
            prefix,
            bin,
            bin_slash,
            lib,
            tmp,
            tmp_slash,
            etc,
            ssh_dir,
            redirect_so,
            sh_bin,
            env_bin,
            bash_bin,
            zsh_bin,
            su_bin,
            login_bin,
            gh_bin,
            browser_bin,
            dpkg_status,
            native_lib_marker,
            prefix_env,
            prefix_cstr,
            home_cstr,
            sh_cstr,
            gh_cstr,
            native_lib_marker_cstr,
        }
    }

    fn detect_from_env() -> Self {
        if let Ok(r) = std::env::var("MTERMUX_APP_ROOT") {
            let trimmed = r.trim();
            if !trimmed.is_empty() && trimmed.starts_with('/') {
                return Self::from_root(trimmed);
            }
        }
        if let Ok(p) = std::env::var("PREFIX") {
            let trimmed = p.trim().trim_end_matches('/');
            if let Some(root) = trimmed.strip_suffix("/usr")
                && !root.is_empty()
                && root.starts_with('/')
            {
                return Self::from_root(root);
            }
        }
        Self::from_root(DEFAULT_ROOT)
    }
}

static APP_PATHS: OnceLock<AppPaths> = OnceLock::new();

/// Initializes the global app paths from the Android runtime root directory (idempotent).
pub fn init_app_paths(root_dir: &str) {
    let trimmed = root_dir.trim();
    if trimmed.is_empty() {
        return;
    }
    let _ = APP_PATHS.set(AppPaths::from_root(trimmed));
}

#[inline]
pub fn get() -> &'static AppPaths {
    APP_PATHS.get_or_init(AppPaths::detect_from_env)
}

#[inline]
pub fn root_str() -> &'static str {
    &get().root
}

#[inline]
pub fn home_str() -> &'static str {
    &get().home
}

#[inline]
pub fn prefix_str() -> &'static str {
    &get().prefix
}

#[inline]
pub fn bin_str() -> &'static str {
    &get().bin
}

#[inline]
pub fn lib_str() -> &'static str {
    &get().lib
}

#[inline]
pub fn tmp_str() -> &'static str {
    &get().tmp
}

#[inline]
pub fn ssh_dir_path() -> PathBuf {
    PathBuf::from(&get().ssh_dir)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn canonicalizes_user_zero_to_data_data() {
        let p0 = AppPaths::from_root("/data/user/0/com.mtermux/file/");
        assert_eq!(p0.root, "/data/data/com.mtermux/file");
        assert_eq!(p0.home, "/data/data/com.mtermux/file/home");
        let p10 = AppPaths::from_root("/data/user/10/com.mtermux/file/");
        assert_eq!(p10.root, "/data/user/10/com.mtermux/file");
    }

    #[test]
    fn builds_consistent_app_paths() {
        let p = AppPaths::from_root("/data/user/10/com.mtermux/file/");
        assert_eq!(p.root, "/data/user/10/com.mtermux/file");
        assert_eq!(p.home, "/data/user/10/com.mtermux/file/home");
        assert_eq!(p.prefix, "/data/user/10/com.mtermux/file/usr");
        assert_eq!(p.bin, "/data/user/10/com.mtermux/file/usr/bin");
        assert_eq!(p.lib, "/data/user/10/com.mtermux/file/usr/lib");
        assert_eq!(p.tmp, "/data/user/10/com.mtermux/file/usr/tmp");
        assert_eq!(p.ssh_dir, "/data/user/10/com.mtermux/file/home/.ssh");
        assert_eq!(p.sh_bin, "/data/user/10/com.mtermux/file/usr/bin/sh");
        assert_eq!(
            p.redirect_so,
            "/data/user/10/com.mtermux/file/usr/lib/libmtermux-redirect.so"
        );
    }
}
