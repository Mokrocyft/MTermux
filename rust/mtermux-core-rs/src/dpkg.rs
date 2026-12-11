//! Parser and sorter for dpkg/status files.

const CORE_PACKAGES: &[&str] = &[
    "apt", "attr", "bash", "bzip2", "ca-certificates", "command-not-found",
    "coreutils", "curl", "dash", "debianutils", "dialog", "diffutils",
    "dos2unix", "dpkg", "ed", "findutils", "gpgv", "grep", "gzip",
    "inetutils", "less", "lsof", "nano", "ncurses", "ncurses-ui-libs",
    "net-tools", "openssl", "patch", "pcre2", "procps", "psmisc",
    "readline", "resolv-conf", "sed", "tar", "termux-am", "termux-am-socket",
    "termux-core", "termux-exec", "termux-keyring", "termux-licenses",
    "termux-tools", "unzip", "util-linux", "xxd", "xz-utils", "zlib",
];

fn is_base_bootstrap_pkg(name: &str) -> bool {
    name.starts_with("lib") || CORE_PACKAGES.binary_search(&name).is_ok()
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PackageEntry {
    pub name: String,
    pub version: String,
    pub size_kb: String,
    pub desc: String,
    pub is_core: bool,
}

pub fn parse_dpkg_status(content: &str) -> String {
    let mut pkgs: Vec<PackageEntry> = Vec::new();

    for block in content.split("\n\n") {
        let mut pkg = "";
        let mut ver = "";
        let mut status = "";
        let mut size_kb = "0";
        let mut desc = "";
        let mut essential = "";
        let mut priority = "";

        for line in block.lines() {
            if let Some(v) = line.strip_prefix("Package: ") {
                pkg = v.trim();
            } else if let Some(v) = line.strip_prefix("Version: ") {
                ver = v.trim();
            } else if let Some(v) = line.strip_prefix("Status: ") {
                status = v.trim();
            } else if let Some(v) = line.strip_prefix("Installed-Size: ") {
                size_kb = v.trim();
            } else if let Some(v) = line.strip_prefix("Description: ") {
                desc = v.trim();
            } else if let Some(v) = line.strip_prefix("Essential: ") {
                essential = v.trim();
            } else if let Some(v) = line.strip_prefix("Priority: ") {
                priority = v.trim();
            }
        }

        if !pkg.is_empty() && status.contains("installed") {
            let is_core = essential == "yes"
                || priority == "required"
                || priority == "important"
                || is_base_bootstrap_pkg(pkg);
            pkgs.push(PackageEntry {
                name: pkg.to_string(),
                version: ver.to_string(),
                size_kb: size_kb.to_string(),
                desc: desc.to_string(),
                is_core,
            });
        }
    }

    // User-installed removable packages first, then alphabetically
    pkgs.sort_by(|a, b| a.is_core.cmp(&b.is_core).then_with(|| a.name.cmp(&b.name)));

    let mut out = String::with_capacity(pkgs.len() * 72);
    for p in pkgs {
        out.push_str(&p.name);
        out.push('\t');
        out.push_str(&p.version);
        out.push('\t');
        out.push_str(&p.size_kb);
        out.push('\t');
        out.push_str(&p.desc);
        out.push('\t');
        out.push(if p.is_core { '1' } else { '0' });
        out.push('\n');
    }
    out
}

/// Reads `<prefix>/var/lib/dpkg/status` and returns parsed TSV package rows.
pub fn get_installed_packages_from_prefix(prefix: &str) -> String {
    let status_path = format!("{}/var/lib/dpkg/status", prefix.trim_end_matches('/'));
    match std::fs::read_to_string(&status_path) {
        Ok(content) if !content.is_empty() => parse_dpkg_status(&content),
        _ => String::new(),
    }
}
