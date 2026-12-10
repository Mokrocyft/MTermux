//! Pure Rust `mtermux-open` (`libmtermux-open.so`): emits sanitized OSC 777 open-url sequences.

use std::env;
use std::fs::OpenOptions;
use std::io::{self, Write};
use std::process::ExitCode;

use mtermux_core_rs::security::sanitize_osc_url;

fn main() -> ExitCode {
    let mut raw_url: Option<String> = None;
    let mut args = env::args().skip(1);
    while let Some(arg) = args.next() {
        if arg == "--" {
            raw_url = args.next();
            break;
        }
        if arg.starts_with('-') {
            continue;
        }
        raw_url = Some(arg);
        break;
    }

    let Some(raw) = raw_url.filter(|s| !s.is_empty()) else {
        let _ = io::stderr().write_all(b"Usage: termux-open-url <url>\n");
        return ExitCode::from(1);
    };

    let Some(sanitized) = sanitize_osc_url(&raw) else {
        let _ = io::stderr().write_all(b"Error: invalid URL\n");
        return ExitCode::from(1);
    };

    let seq = format!("\x1b]777;open;{sanitized}\x07");
    if let Ok(mut tty) = OpenOptions::new().write(true).open("/dev/tty") {
        let _ = tty.write_all(seq.as_bytes());
    } else {
        let _ = io::stdout().write_all(seq.as_bytes());
    }
    ExitCode::SUCCESS
}
