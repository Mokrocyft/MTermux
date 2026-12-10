// 16 KB page-aligned bootstrap payload (`blob` & `blob_size`), replacing termux-bootstrap-zip.S.
include!(concat!(env!("OUT_DIR"), "/bootstrap_blob_gen.rs"));
