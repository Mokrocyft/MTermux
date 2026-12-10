//! Pure Rust `mtermux-clip` (`libmtermux-clip.so`): emits OSC 52 clipboard sequences.

use std::env;
use std::fs::OpenOptions;
use std::io::{self, IsTerminal, Read, Write};
use std::process::ExitCode;

use mtermux_core_rs::security::base64_encode;

const MAX_CLIP_BYTES: usize = 1024 * 1024;

fn main() -> ExitCode {
    let args: Vec<String> = env::args().skip(1).collect();
    for arg in &args {
        if arg == "-version" || arg == "--version" || arg == "-v" {
            let _ = io::stdout().write_all(b"xclip version 0.13\n");
            return ExitCode::SUCCESS;
        }
        if arg == "-o" || arg == "-out" {
            return ExitCode::SUCCESS;
        }
    }

    let mut input: Vec<u8> = Vec::new();
    let stdin = io::stdin();
    if !stdin.is_terminal() {
        let mut handle = stdin.lock().take(MAX_CLIP_BYTES as u64);
        let _ = handle.read_to_end(&mut input);
    } else {
        for arg in &args {
            if arg.starts_with('-') {
                continue;
            }
            if !input.is_empty() {
                input.push(b' ');
            }
            input.extend_from_slice(arg.as_bytes());
            if input.len() >= MAX_CLIP_BYTES {
                input.truncate(MAX_CLIP_BYTES);
                break;
            }
        }
    }

    if !input.is_empty() {
        let seq = format!("\x1b]52;c;{}\x07", base64_encode(&input));
        if let Ok(mut tty) = OpenOptions::new().write(true).open("/dev/tty") {
            let _ = tty.write_all(seq.as_bytes());
        } else {
            let _ = io::stdout().write_all(seq.as_bytes());
        }
    }
    ExitCode::SUCCESS
}
