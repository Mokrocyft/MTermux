use std::ffi::{CStr, CString, OsStr};
use std::fs::File;
use std::io::Read;
use std::os::unix::ffi::OsStrExt;
use std::path::Path;

const REAL_BIN_DIR: &str = "/data/data/com.mtermux/file/usr/bin/.mtermux-real";
const USR_SH: &str = "/data/data/com.mtermux/file/usr/bin/.mtermux-real/sh";
const USR_SH_FALLBACK: &str = "/data/data/com.mtermux/file/usr/bin/sh";
const LINKER64: &str = "/system/bin/linker64";

unsafe extern "C" {
    fn access(pathname: *const std::ffi::c_char, mode: std::ffi::c_int) -> std::ffi::c_int;
    fn execv(
        pathname: *const std::ffi::c_char,
        argv: *const *const std::ffi::c_char,
    ) -> std::ffi::c_int;
}

const R_OK: std::ffi::c_int = 4;

fn is_readable(path: &str) -> bool {
    let Ok(cpath) = CString::new(path) else {
        return false;
    };
    unsafe { access(cpath.as_ptr(), R_OK) == 0 }
}

fn get_basename(p: &OsStr) -> String {
    let bytes = p.as_bytes();
    let start = bytes
        .iter()
        .rposition(|&b| b == b'/')
        .map(|i| i + 1)
        .unwrap_or(0);
    let mut base = &bytes[start..];
    if base.len() > 1 && base[0] == b'-' {
        base = &base[1..];
    }
    String::from_utf8_lossy(base).into_owned()
}

fn is_elf_file(path: &str) -> bool {
    let Ok(mut f) = File::open(Path::new(path)) else {
        return false;
    };
    let mut magic = [0u8; 4];
    matches!(f.read(&mut magic), Ok(4)) && magic == [0x7F, b'E', b'L', b'F']
}

fn do_execv(program: &str, args: &[CString]) {
    let Ok(prog) = CString::new(program) else {
        return;
    };
    let mut ptrs: Vec<*const std::ffi::c_char> = args.iter().map(|s| s.as_ptr()).collect();
    ptrs.push(std::ptr::null());
    unsafe {
        execv(prog.as_ptr(), ptrs.as_ptr());
    }
}

fn parse_shebang(script_path: &str) -> (String, Option<String>) {
    let Ok(mut f) = File::open(Path::new(script_path)) else {
        return (String::new(), None);
    };
    let mut hdr = [0u8; 512];
    let n = f.read(&mut hdr).unwrap_or(0);
    if n < 2 || hdr[0] != b'#' || hdr[1] != b'!' {
        return (String::new(), None);
    }
    let slice = &hdr[2..n];
    let end = slice
        .iter()
        .position(|&b| b == b'\n' || b == b'\r' || b == 0)
        .unwrap_or(slice.len());
    let line = String::from_utf8_lossy(&slice[..end]);
    let trimmed = line.trim();
    if trimmed.is_empty() {
        return (String::new(), None);
    }
    let mut parts = trimmed.splitn(2, char::is_whitespace);
    let interp = parts.next().unwrap_or("").trim().to_string();
    let opt = parts
        .next()
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .map(str::to_string);
    (interp, opt)
}

fn exec_script(script_path: &str, extra_args: &[CString]) {
    let (mut interp, opt_arg) = parse_shebang(script_path);
    if interp.is_empty()
        || interp == "/bin/sh"
        || interp == "/usr/bin/sh"
        || interp == "/data/data/com.termux/files/usr/bin/sh"
        || interp == "/data/data/com.mtermux/file/usr/bin/sh"
    {
        interp = if is_readable(USR_SH) {
            USR_SH.to_string()
        } else {
            USR_SH_FALLBACK.to_string()
        };
    } else if interp == "/usr/bin/env" || interp == "/bin/env" {
        let real_env = format!("{REAL_BIN_DIR}/env");
        if is_readable(&real_env) {
            interp = real_env;
        }
    }

    let mut args: Vec<CString> = Vec::with_capacity(extra_args.len() + 4);
    let exec_target = if is_elf_file(&interp) {
        if let Ok(c) = CString::new(LINKER64) {
            args.push(c);
        }
        if let Ok(c) = CString::new(interp.as_str()) {
            args.push(c);
        }
        LINKER64.to_string()
    } else {
        if let Ok(c) = CString::new(interp.as_str()) {
            args.push(c);
        }
        interp.clone()
    };

    if let Some(opt) = opt_arg
        && let Ok(c) = CString::new(opt)
    {
        args.push(c);
    }
    if let Ok(c) = CString::new(script_path) {
        args.push(c);
    }
    args.extend_from_slice(extra_args);
    do_execv(&exec_target, &args);
}

fn main() {
    let raw_args: Vec<std::ffi::OsString> = std::env::args_os().collect();
    if raw_args.is_empty() {
        std::process::exit(127);
    }

    let mut arg_idx = 1usize;
    let mut base = get_basename(&raw_args[0]);
    if base.is_empty() || base == "libmtermux-exec.so" || base == "mtermux-exec" {
        if raw_args.len() < 2 {
            std::process::exit(127);
        }
        base = get_basename(&raw_args[1]);
        arg_idx = 2;
    }

    let real_path = format!("{REAL_BIN_DIR}/{base}");
    if !is_readable(&real_path) {
        std::process::exit(127);
    }

    let tail_args: Vec<CString> = raw_args[arg_idx..]
        .iter()
        .filter_map(|a| {
            let b = a.as_bytes();
            CStr::from_bytes_until_nul(b)
                .map(|c| c.to_owned())
                .ok()
                .or_else(|| CString::new(b).ok())
        })
        .collect();

    if is_elf_file(&real_path) {
        let mut linker_args: Vec<CString> = Vec::with_capacity(tail_args.len() + 2);
        if let Ok(c) = CString::new(LINKER64) {
            linker_args.push(c);
        }
        if let Ok(c) = CString::new(real_path.as_str()) {
            linker_args.push(c);
        }
        linker_args.extend_from_slice(&tail_args);
        do_execv(LINKER64, &linker_args);

        let mut direct_args: Vec<CString> = Vec::with_capacity(tail_args.len() + 1);
        if let Ok(c) = CString::new(real_path.as_str()) {
            direct_args.push(c);
        }
        direct_args.extend_from_slice(&tail_args);
        do_execv(&real_path, &direct_args);
        std::process::exit(126);
    }

    exec_script(&real_path, &tail_args);
    std::process::exit(126);
}
