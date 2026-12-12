#pragma once

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

// Rust LD_PRELOAD redirect FFI symbols (`rust/mtermux-core-rs/src/redirect.rs`)
bool mtermux_rs_is_container_parent_dir(const char* path);
bool mtermux_rs_redirect_resolve_path(const char* in_path, char* out_buf, size_t out_cap);
bool mtermux_rs_redirect_patch_file_at(int32_t dirfd, const char* path, uint32_t mode, size_t file_size);
bool mtermux_rs_is_dpkg_process(void);
int32_t mtermux_rs_redirect_exec_resolved(const char* filename, char* const* argv, char* const* envp);
int32_t mtermux_rs_redirect_exec_path(const char* file, char* const* argv, char* const* envp);
size_t mtermux_rs_replace_all_16(uint8_t* data, size_t len, const uint8_t* needle, const uint8_t* repl);

#ifdef __cplusplus
}
#endif
