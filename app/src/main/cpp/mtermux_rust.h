#pragma once

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

// Memory management for buffers allocated by Rust
void mtermux_rs_free_string(char* ptr);
void mtermux_rs_free_i32_array(int32_t* ptr, size_t len);

// Material 3 Expressive ColorSpec 2026 OKLCH Dynamic Scheme Engine (writes 14 ARGB ints)
void mtermux_rs_generate_colorspec2026_palette(
    uint32_t seed_argb,
    int32_t style_index,
    int32_t* out_tokens
);

// Material 3 Expressive LoadingIndicator 6-Shape Polygon Morphing Engine (writes 240 floats)
void mtermux_rs_compute_m3_loading_polygon(
    float phase,
    float pull_progress,
    bool is_refreshing,
    float radius_px,
    float* out_coords
);

// Multi-Language UTF-16 Code Syntax Highlighter Lexer (returns packed [start, end, cat] triples)
int32_t* mtermux_rs_tokenize_code_syntax(
    const uint16_t* chars_ptr,
    size_t chars_len,
    const char* file_name_ptr,
    size_t* out_len
);

// RFC 1321 MD5 file digest (writes 32 lowercase hex chars + NUL into out_hex[>=33])
bool mtermux_rs_md5_file_hex(const char* path_ptr, char* out_hex);

// dpkg/status parser & sorter (returns TSV string; free with mtermux_rs_free_string)
char* mtermux_rs_parse_dpkg_status(const char* content_ptr, size_t content_len);

// SSH command parser (returns 13-field TSV; free with mtermux_rs_free_string)
char* mtermux_rs_parse_ssh_command(const char* raw_cmd_ptr);

// FileZilla XML <Server> parser (returns 6-field TSV lines; free with mtermux_rs_free_string)
char* mtermux_rs_parse_filezilla_xml_raw(const char* xml_ptr);

// LD_PRELOAD redirect path-rewriting, container parent classifier, and 16-byte ELF patcher
bool mtermux_rs_is_container_parent_dir(const char* path_ptr);
bool mtermux_rs_rewrite_termux_path(const char* in_ptr, char* out_buf, size_t out_cap);
bool mtermux_rs_replace_all_16(
    uint8_t* data_ptr,
    size_t data_len,
    const uint8_t* old_tok_ptr,
    const uint8_t* new_tok_ptr
);

// Zip-Slip relative path validator
bool mtermux_rs_is_safe_zip_entry(const char* entry_ptr);

#ifdef __cplusplus
} // extern "C"
#endif
