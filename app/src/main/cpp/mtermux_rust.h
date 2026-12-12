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

// Adaptive power, power-saver and idle WakeLock policy
typedef struct MtermuxPowerDecision {
    int32_t poll_timeout_ms;
    int32_t nice_level;
    int32_t max_drain_batches;
    int32_t notify_ui;
} MtermuxPowerDecision;

void mtermux_rs_power_set_background(bool in_background);
bool mtermux_rs_power_is_background(void);
void mtermux_rs_power_set_power_save(bool power_save);
void mtermux_rs_power_record_activity_ms(int64_t now_ms);
bool mtermux_rs_power_should_auto_release_wakelock(int64_t now_ms, int32_t active_sessions);
void mtermux_rs_power_decide(
    bool in_background,
    bool sync_output,
    bool is_burst,
    MtermuxPowerDecision* out_decision
);

// OKLCH dynamic theme palette generator (writes 14 ARGB ints)
void mtermux_rs_generate_theme_palette(
    uint32_t seed_argb,
    int32_t style_index,
    int32_t* out_tokens
);

// Loading indicator polygon morphing (writes 240 floats)
void mtermux_rs_compute_m3_loading_polygon(
    float phase,
    float pull_progress,
    bool is_refreshing,
    float radius_px,
    float* out_coords
);

// Unified Animation Engine & Liquid Pill Physics
float mtermux_rs_eval_anim_curve(int32_t curve_type, float raw_t);
void mtermux_rs_compute_liquid_pill_step(
    float raw_t,
    bool moving_right,
    float start_left,
    float start_right,
    float end_left,
    float end_right,
    float live_outer_w,
    float live_tab_w,
    float min_pill_w,
    float* out_xyz
);

// Filesystem & SFTP utilities
char* mtermux_rs_convert_chmod_info(const char* input_ptr, bool is_dir, int32_t bit_mask_override);
void mtermux_rs_calculate_dir_weight(
    const char* dir_path_ptr,
    int64_t* out_total_bytes,
    int64_t* out_file_count
);
char* mtermux_rs_discover_custom_fonts(void);
char* mtermux_rs_parse_sftp_listing(
    const char* raw_out_ptr,
    size_t raw_out_len,
    const char* initial_remote_dir_ptr,
    const char* search_query_ptr
);

// Pure Rust SSH / SFTP Networking Stack (Zero-shell argv execution, AskPass, Key Staging)
char* mtermux_rs_stage_private_key_secure(const char* raw_input_ptr);
char* mtermux_rs_create_one_shot_askpass_env(int32_t auth_type, const char* secret_ptr);
char* mtermux_rs_run_remote_sftp_command(
    const char* host_ptr,
    int32_t port,
    const char* user_ptr,
    int32_t auth_type,
    const char* secret_ptr,
    const char* jump_host_ptr,
    const char* remote_sh_ptr,
    bool* out_ok
);

// SSH Command Builder, Parser & FileZilla XML Parser
char* mtermux_rs_build_ssh_command(
    const char* askpass_prefix_ptr,
    const char* host_ptr,
    int32_t port,
    const char* user_ptr,
    int32_t auth_type,
    const char* key_to_use_ptr,
    const char* local_fwds_ptr,
    const char* remote_fwds_ptr,
    const char* dynamic_port_ptr,
    const char* jump_host_ptr,
    int32_t keep_alive_sec,
    bool tunnel_only_n,
    bool compression,
    bool forward_agent,
    bool ipv4_only,
    const char* custom_flags_ptr,
    const char* startup_cmd_ptr
);
char* mtermux_rs_parse_ssh_command(const char* raw_cmd_ptr);
char* mtermux_rs_parse_filezilla_xml_raw(const char* xml_ptr);

// Terminal Unicode, VT Key/Codepoint Encoder, Procedural Box-Drawing & Base64
int32_t mtermux_rs_char_display_width(uint32_t cp);
bool mtermux_rs_is_word_char(uint32_t cp);
size_t mtermux_rs_encode_key_event(
    int32_t key_code,
    int32_t meta_state,
    bool app_cursor,
    uint8_t* out_buf,
    size_t out_cap
);
size_t mtermux_rs_encode_codepoint(
    uint32_t cp,
    bool ctrl_down,
    bool alt_down,
    uint8_t* out_buf,
    size_t out_cap
);
size_t mtermux_rs_emit_box_or_block(uint32_t cp, uint32_t* out_rects_4);
char* mtermux_rs_base64_decode(const char* input_ptr, size_t input_len, size_t* out_len);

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

// LD_PRELOAD redirect path-rewriting, container parent classifier, and 16-byte ELF patcher
bool mtermux_rs_is_container_parent_dir(const char* path_ptr);
bool mtermux_rs_rewrite_termux_path(const char* in_ptr, char* out_buf, size_t out_cap);
bool mtermux_rs_replace_all_16(
    uint8_t* data_ptr,
    size_t data_len,
    const uint8_t* old_tok_ptr,
    const uint8_t* new_tok_ptr
);

// Happy-Eyeballs Concurrent TCP Ping
int32_t mtermux_rs_ping_host_ms(const char* host_ptr, int32_t port, int32_t timeout_ms);

// Custom Extra-Keys & SGR 1006 Mouse Encoder
size_t mtermux_rs_encode_custom_key(
    const char* label_ptr,
    bool ctrl,
    bool alt,
    bool app_cursor,
    uint8_t* out_buf,
    size_t out_cap
);
size_t mtermux_rs_encode_sgr_mouse(
    int32_t button,
    int32_t col,
    int32_t row,
    int32_t max_cols,
    int32_t max_rows,
    bool pressed,
    uint8_t* out_buf,
    size_t out_cap
);

// Local Directory Listing & O(N log N) Root stat Parser
char* mtermux_rs_list_local_dir(
    const char* dir_path_ptr,
    bool show_hidden,
    const char* search_query_ptr,
    bool* out_opened_ok,
    size_t* out_count
);
char* mtermux_rs_parse_local_stat_lines(
    const char* raw_out_ptr,
    size_t raw_out_len,
    const char* dir_path_ptr,
    const char* search_query_ptr
);

// Zip-Slip relative path validator
bool mtermux_rs_is_safe_zip_entry(const char* entry_ptr);


// Pure Rust Bootstrap ZIP Extractor & Android 17 Environment Initializer
typedef bool (*MtermuxInflateRawFn)(
    const uint8_t* src,
    size_t src_len,
    uint8_t* dst,
    size_t dst_len
);
bool mtermux_rs_extract_bootstrap_zip(
    const uint8_t* zip_data_ptr,
    size_t zip_len,
    MtermuxInflateRawFn inflate_raw
);
void mtermux_rs_initialize_environment(const char* native_lib_dir_ptr, bool just_extracted);

// Pure Rust VT100/ANSI Palette, SGR, OSC 0/2/52/777 & Selection Geometry
void mtermux_rs_init_xterm_palette(uint32_t* out_palette_256);
void mtermux_rs_apply_sgr(
    const int32_t* params_ptr,
    size_t params_len,
    const uint8_t* colon_ptr,
    size_t colon_len,
    const uint32_t* palette_ptr,
    uint32_t default_fg,
    uint32_t default_bg,
    uint32_t* cur_fg,
    uint32_t* cur_bg,
    uint16_t* cur_flags
);
char* mtermux_rs_parse_osc_sequence(const char* osc_ptr, size_t osc_len, int32_t* out_kind);
void mtermux_rs_compute_selection_geometry(
    int32_t sel_x1,
    int32_t sel_y1,
    int32_t sel_x2,
    int32_t sel_y2,
    int32_t clamped_offset,
    float cell_w,
    float cell_h,
    float view_w,
    float view_h,
    float radius_px,
    float* out_geom_14
);


// Pure Rust Persistent Root Daemon, Static i18n, Row Packer & Redirect Env Sanitizer
char* mtermux_rs_shell_escape_single(const char* s_ptr);
char* mtermux_rs_exec_root_shell(const char* shell_cmd_ptr, int32_t timeout_ms);
void mtermux_rs_close_root_daemon(void);
char* mtermux_rs_translate_ui(const char* lang_ptr, const char* ru_ptr, const char* en_ptr);
int32_t mtermux_rs_find_prompt_end_col(const void* cells_ptr, size_t cols, int32_t cursor_col);
int32_t mtermux_rs_pack_row_render(
    const void* cells_ptr,
    size_t cols,
    int32_t sel_start_col,
    int32_t sel_end_col,
    bool is_cursor_row,
    int32_t cursor_col,
    int32_t pre_delete_count,
    int32_t* out_bg_runs,
    int32_t max_bg_runs,
    int32_t* out_glyphs,
    int32_t max_glyphs
);
bool mtermux_rs_is_proot_or_chroot_exec(const char* target_path_ptr);
bool mtermux_rs_is_dpkg_process(void);
char* mtermux_rs_sanitize_env(const char* const* envp, const char* target_path_ptr);
bool mtermux_rs_redirect_resolve_path(const char* in_ptr, char* out_buf, size_t out_cap);
void mtermux_rs_redirect_patch_file_at(int dirfd, const char* path_ptr, uint32_t orig_perms, size_t file_size);
int mtermux_rs_redirect_exec_resolved(const char* filename, char* const argv[], char* const envp[]);
int mtermux_rs_redirect_exec_path(const char* file, char* const argv[], char* const envp[]);

char* mtermux_rs_get_installed_packages(const char* prefix_ptr);
char* mtermux_rs_list_remote_sftp_dir(
    const char* host_ptr,
    int32_t port,
    const char* user_ptr,
    int32_t auth_type,
    const char* secret_ptr,
    const char* jump_host_ptr,
    const char* remote_dir_ptr,
    bool show_hidden,
    const char* search_query_ptr
);
char* mtermux_rs_stage_key_or_parse_filezilla(const char* input_ptr, bool is_filezilla_xml);


// Opaque Rust VT100/xterm Terminal Engine (`vt_engine.rs`)
typedef struct MTermuxVtEngine MTermuxVtEngine;
MTermuxVtEngine* mtermux_rs_vt_new(int32_t rows, int32_t cols, int32_t max_scrollback, int32_t default_cursor_shape);
void mtermux_rs_vt_free(MTermuxVtEngine* ptr);
uint8_t* mtermux_rs_vt_process_stream(MTermuxVtEngine* ptr, const uint8_t* data, size_t len, size_t* out_reply_len);
void mtermux_rs_vt_free_bytes(uint8_t* ptr, size_t len);
void mtermux_rs_vt_resize(MTermuxVtEngine* ptr, int32_t new_rows, int32_t new_cols, int32_t cell_w, int32_t cell_h);
void mtermux_rs_vt_reset(MTermuxVtEngine* ptr);
void mtermux_rs_vt_mark_all_dirty(MTermuxVtEngine* ptr);
bool mtermux_rs_vt_consume_frame_dirty(MTermuxVtEngine* ptr);
char* mtermux_rs_vt_consume_osc52(MTermuxVtEngine* ptr);
int32_t mtermux_rs_vt_get_modes(const MTermuxVtEngine* ptr);
int32_t mtermux_rs_vt_get_rows(const MTermuxVtEngine* ptr);
int32_t mtermux_rs_vt_get_cols(const MTermuxVtEngine* ptr);
int32_t mtermux_rs_vt_get_scrollback(const MTermuxVtEngine* ptr);
int32_t mtermux_rs_vt_get_cursor_state(const MTermuxVtEngine* ptr);
void mtermux_rs_vt_set_default_cursor_shape(MTermuxVtEngine* ptr, int32_t shape);
bool mtermux_rs_vt_is_row_dirty(const MTermuxVtEngine* ptr, int32_t screen_row);
void mtermux_rs_vt_clear_dirty_flags(MTermuxVtEngine* ptr);
int32_t mtermux_rs_vt_pack_row_render(
    const MTermuxVtEngine* ptr,
    int32_t screen_row,
    int32_t scroll_offset,
    int32_t* out_bg_runs,
    size_t bg_cap_ints,
    int32_t* out_glyphs,
    size_t glyph_cap_ints
);
bool mtermux_rs_vt_has_root_prompt(const MTermuxVtEngine* ptr);
void mtermux_rs_vt_set_pre_delete_count(MTermuxVtEngine* ptr, int32_t count);
char* mtermux_rs_vt_get_input_line_before_cursor(const MTermuxVtEngine* ptr);
void mtermux_rs_vt_start_selection(MTermuxVtEngine* ptr, int32_t scroll_offset, int32_t screen_col, int32_t screen_row);
int32_t mtermux_rs_vt_on_selection_touch(
    MTermuxVtEngine* ptr,
    int32_t action,
    int32_t scroll_offset,
    float touch_x,
    float touch_y,
    float cell_w,
    float cell_h,
    float view_w,
    float view_h,
    float radius_px
);
bool mtermux_rs_vt_compute_selection_geometry(
    const MTermuxVtEngine* ptr,
    int32_t scroll_offset,
    float cell_w,
    float cell_h,
    float view_w,
    float view_h,
    float radius_px,
    float* out_geom_14
);
bool mtermux_rs_vt_is_selection_active(const MTermuxVtEngine* ptr);
bool mtermux_rs_vt_stop_selection(MTermuxVtEngine* ptr);
void mtermux_rs_vt_select_all(MTermuxVtEngine* ptr);
char* mtermux_rs_vt_extract_selected_text(const MTermuxVtEngine* ptr);
char* mtermux_rs_vt_search(const MTermuxVtEngine* ptr, const char* query_ptr);

void mtermux_rs_vt_select_visible_page(MTermuxVtEngine* ptr, int32_t scroll_offset);
char* mtermux_rs_vt_get_transcript_text(const MTermuxVtEngine* ptr);
void mtermux_rs_vt_set_max_scrollback(MTermuxVtEngine* ptr, int32_t max_lines);
void mtermux_rs_vt_clear_sync_output(MTermuxVtEngine* ptr);


// Pure Rust Session Manager, PTY & Core Dispatcher (`session_mgr.rs`)
typedef void (*MtermuxSurfaceNotifyFn)(void);
typedef bool (*MtermuxInflateRawFn)(const uint8_t* comp_ptr, size_t comp_len, uint8_t* out_ptr, size_t out_len);

void mtermux_rs_mgr_set_callbacks(MtermuxSurfaceNotifyFn notify_cb, MtermuxInflateRawFn inflate_cb);
int32_t mtermux_rs_mgr_init_and_poll_bootstrap(const char* native_lib_dir, const uint8_t* blob_ptr, size_t blob_len);
int32_t mtermux_rs_mgr_new_session(bool as_root, int32_t rows, int32_t cols, int32_t cell_w, int32_t cell_h);
void mtermux_rs_mgr_switch_session(int32_t index);
int32_t mtermux_rs_mgr_close_session(int32_t index);
void mtermux_rs_mgr_destroy_all(void);
int32_t mtermux_rs_mgr_session_count(void);
int32_t mtermux_rs_mgr_active_index(void);
bool mtermux_rs_mgr_is_session_root(int32_t index);
void mtermux_rs_mgr_resize_active(int32_t rows, int32_t cols, int32_t cell_w, int32_t cell_h);
void mtermux_rs_mgr_resize_session_at(int32_t index, int32_t rows, int32_t cols, int32_t cell_w, int32_t cell_h);
bool mtermux_rs_mgr_consume_frame_dirty(int32_t index);
char* mtermux_rs_mgr_consume_osc52(void);
void mtermux_rs_mgr_start_selection(int32_t scroll_offset, int32_t screen_col, int32_t screen_row);
int32_t mtermux_rs_mgr_on_selection_touch(int32_t action, int32_t scroll_offset, float touch_x, float touch_y, float cell_w, float cell_h, float view_w, float view_h, float radius_px);
bool mtermux_rs_mgr_get_selection_geom(int32_t scroll_offset, float cell_w, float cell_h, float view_w, float view_h, float radius_px, float* out_geom);
bool mtermux_rs_mgr_stop_selection(void);
bool mtermux_rs_mgr_is_selecting(void);
void mtermux_rs_mgr_select_all(int32_t scroll_offset);
char* mtermux_rs_mgr_get_selected_text(void);
int32_t mtermux_rs_mgr_dispatch_custom_key(const char* label_ptr);
int32_t mtermux_rs_mgr_modifier_mask(void);
void mtermux_rs_mgr_send_text(const char* text_ptr, bool is_paste);
int32_t mtermux_rs_mgr_send_key_event(int32_t key_code, int32_t unicode_char, int32_t meta_state);
void mtermux_rs_mgr_send_mouse(int32_t button, int32_t col, int32_t row, bool pressed);
int32_t mtermux_rs_mgr_get_scrollback(void);
bool mtermux_rs_mgr_is_row_dirty(int32_t screen_row);
void mtermux_rs_mgr_clear_dirty_flags(void);
int32_t mtermux_rs_mgr_pack_row_render(int32_t index, int32_t scroll_offset, int32_t screen_row, int32_t* out_bg, size_t bg_cap, int32_t* out_gl, size_t gl_cap);
void mtermux_rs_mgr_set_default_cursor_shape(int32_t shape);
void mtermux_rs_mgr_set_max_scrollback(int32_t max_lines);
void mtermux_rs_mgr_set_pre_delete_count(int32_t count);
char* mtermux_rs_mgr_get_input_line_before_cursor(void);
int32_t mtermux_rs_mgr_get_cursor_state(int32_t index);
int32_t mtermux_rs_mgr_get_modes_mask(void);
char* mtermux_rs_mgr_get_transcript_text(void);
bool mtermux_rs_mgr_should_auto_release_wakelock(void);
char* mtermux_rs_mgr_search_terminal(const char* query_ptr, int32_t max_matches);
char* mtermux_rs_mgr_get_url_at_cell(int32_t scroll_offset, int32_t screen_row, int32_t col);
char* mtermux_rs_mgr_list_local_dir_full(const char* dir_path_ptr, bool show_hidden, const char* query_ptr);
char* mtermux_rs_mgr_build_ssh_command_full(
    const char* host_ptr, int32_t port, const char* user_ptr, int32_t auth_type,
    const char* secret_ptr, const char* local_fwds_ptr, const char* remote_fwds_ptr,
    const char* dynamic_port_ptr, const char* jump_host_ptr, int32_t keep_alive_sec,
    bool tunnel_only_n, bool compression, bool forward_agent, bool ipv4_only,
    const char* custom_flags_ptr, const char* startup_cmd_ptr, bool with_askpass
);

#ifdef __cplusplus
} // extern "C"
#endif
