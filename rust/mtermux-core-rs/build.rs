use std::env;
use std::fs;
use std::path::PathBuf;

fn main() {
    let manifest_dir = PathBuf::from(env::var("CARGO_MANIFEST_DIR").unwrap());
    let zip_path = manifest_dir
        .join("../../app/src/main/cpp/bootstrap-aarch64.zip")
        .canonicalize();

    let out_dir = PathBuf::from(env::var("OUT_DIR").unwrap());
    let gen_file = out_dir.join("bootstrap_blob_gen.rs");

    println!("cargo:rerun-if-changed=../../app/src/main/cpp/bootstrap-aarch64.zip");

    let target_arch = env::var("CARGO_CFG_TARGET_ARCH").unwrap_or_default();

    let code = match zip_path {
        Ok(abs_zip) if abs_zip.is_file() && target_arch == "aarch64" => {
            let escaped = abs_zip.to_string_lossy().replace('\\', "\\\\").replace('"', "\\\"");
            format!(
                r#"core::arch::global_asm!(
    ".global blob",
    ".global blob_size",
    ".hidden blob",
    ".hidden blob_size",
    ".section .rodata.mtermux_bootstrap_blob,\"a\",@progbits",
    ".balign 16384",
    "blob:",
    ".incbin \"{escaped}\"",
    "1:",
    ".balign 4",
    "blob_size:",
    ".int 1b - blob",
    ".section .note.GNU-stack,\"\",@progbits",
);
"#
            )
        }
        _ => r#"#[repr(C, align(16384))]
pub struct EmptyBootstrapBlob([u8; 16]);

#[unsafe(no_mangle)]
pub static blob: EmptyBootstrapBlob = EmptyBootstrapBlob([0u8; 16]);

#[unsafe(no_mangle)]
pub static blob_size: i32 = 0;
"#
        .to_string(),
    };

    fs::write(&gen_file, code).expect("failed to write bootstrap_blob_gen.rs");
}
