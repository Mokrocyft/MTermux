//! VT100/xterm terminal screen buffer, scrollback, reflow, CSI/OSC/UTF-8 parser,
//! text selection, search, and row render packing.

use std::collections::VecDeque;

use crate::vt_core::{
    self, CellExtra, VtCell, FLAG_WIDE_LEAD, FLAG_WIDE_TRAIL,
};
use crate::vt_helpers;

pub const DEFAULT_FG: u32 = 0xFFD0D6E0;
pub const DEFAULT_BG: u32 = 0xFF000000;

pub const MODE_APP_CURSOR_KEYS: i32 = 1 << 0;
pub const MODE_BRACKETED_PASTE: i32 = 1 << 1;
pub const MODE_ALT_SCREEN: i32 = 1 << 2;
pub const MODE_MOUSE_TRACKING: i32 = 1 << 3;
pub const MODE_MOUSE_SGR: i32 = 1 << 4;
pub const MODE_BELL_TRIGGERED: i32 = 1 << 5;
pub const MODE_AUTOWRAP: i32 = 1 << 6;
pub const MODE_SYNC_OUTPUT: i32 = 1 << 7;
pub const MODE_FOCUS_EVENTS: i32 = 1 << 8;
pub const MODE_ORIGIN: i32 = 1 << 9;
pub const MODE_INSERT: i32 = 1 << 10;

#[inline]
fn blank_cell(fg: u32, bg: u32, flags: u16) -> VtCell {
    VtCell {
        codepoint: ' ' as u32,
        fg,
        bg,
        flags,
        extra_id: 0,
    }
}

#[inline]
fn is_default_blank(c: &VtCell) -> bool {
    c.codepoint == ' ' as u32 && c.bg == DEFAULT_BG && c.flags == 0
}

#[inline]
fn is_word_char(cp: u32) -> bool {
    if cp <= 0x20 {
        return false;
    }
    if cp < 128 {
        let b = cp as u8;
        return b.is_ascii_alphanumeric()
            || matches!(
                b,
                b'_' | b'-' | b'.' | b'/' | b':' | b'~' | b'@' | b'%' | b'+' | b'=' | b'?' | b'&' | b'#'
            );
    }
    true
}

#[derive(Clone)]
pub struct VtRow {
    pub cells: Vec<VtCell>,
    pub wrapped: bool,
    pub dirty: bool,
}

impl VtRow {
    pub fn new(cols: usize) -> Self {
        let n = cols.max(1);
        Self {
            cells: vec![blank_cell(DEFAULT_FG, DEFAULT_BG, 0); n],
            wrapped: false,
            dirty: true,
        }
    }

    pub fn resize(&mut self, new_cols: usize) {
        let n = new_cols.max(1);
        let old = self.cells.len();
        self.cells.resize(n, blank_cell(DEFAULT_FG, DEFAULT_BG, 0));
        if n > old {
            for c in &mut self.cells[old..n] {
                *c = blank_cell(DEFAULT_FG, DEFAULT_BG, 0);
            }
        }
        self.dirty = true;
    }

    pub fn clear(&mut self, fg: u32, bg: u32, flags: u16) {
        for c in &mut self.cells {
            *c = blank_cell(fg, bg, flags);
        }
        self.wrapped = false;
        self.dirty = true;
    }
}

#[derive(Clone, Copy, PartialEq, Eq)]
enum ParserState {
    Normal,
    Esc,
    Csi,
    Osc,
    OscEsc,
    Dcs,
    DcsEsc,
    Apc,
    ApcEsc,
    Charset,
}

pub struct VtEngine {
    pub rows: i32,
    pub cols: i32,
    pub cell_width_px: i32,
    pub cell_height_px: i32,
    pub max_scrollback: usize,

    primary_grid: Vec<VtRow>,
    alt_grid: Vec<VtRow>,
    scrollback: VecDeque<VtRow>,
    row_pool: Vec<VtRow>,

    pub cursor_row: i32,
    pub cursor_col: i32,
    pub cursor_shape: i32,
    pub default_cursor_shape: i32,
    pub cursor_visible: bool,
    pending_wrap: bool,

    saved_row_primary: i32,
    saved_col_primary: i32,
    saved_row_alt: i32,
    saved_col_alt: i32,
    saved_fg: u32,
    saved_bg: u32,
    saved_flags: u16,

    scroll_top: i32,
    scroll_bottom: i32,

    cur_fg: u32,
    cur_bg: u32,
    cur_flags: u16,
    cur_underline_rgb565: u16,
    saved_underline_rgb565: u16,
    kitty_stack_primary: Vec<u8>,
    kitty_stack_alt: Vec<u8>,

    pub modes: i32,
    palette: [u32; 256],

    // Logical-row text selection & handle drag state
    pub sel_active: bool,
    pub sel_x1: i32,
    pub sel_y1: i32,
    pub sel_x2: i32,
    pub sel_y2: i32,
    drag_handle: i32,
    pub pre_delete_count: i32,
    drag_offset_x: f32,
    drag_offset_y: f32,

    // Stream parser state
    state: ParserState,
    csi_prefix: u8,
    csi_intermediate: u8,
    csi_params: Vec<i32>,
    csi_colon_subparam: Vec<u8>,
    next_param_is_sub: bool,
    cur_param: i32,
    osc_buffer: Vec<u8>,
    charset_target: u8,
    g0_line_drawing: bool,
    g1_line_drawing: bool,
    use_g1: bool,
    last_graphic_char: u32,
    mouse_mode_mask: u8,
    default_fg: u32,
    default_bg: u32,
    cursor_color: u32,

    utf8_codepoint: u32,
    utf8_bytes_needed: i32,

    pub window_title: String,
    pub title_changed: bool,
    pub osc52_clipboard: String,
    pub osc52_changed: bool,
    cur_hyperlink_id: u16,
    hyperlinks: Vec<String>,
    cell_extras: Vec<CellExtra>,
    cur_extra_id: u16,
    pub cwd: String,
    pub last_exit_code: i32,
    prompt_rows: Vec<i32>,
    pub frame_dirty: bool,
}

impl VtEngine {
    pub fn new(rows: i32, cols: i32, max_scrollback: i32, default_cursor_shape: i32) -> Self {
        let r = rows.max(2);
        let c = cols.max(4);
        let max_sb = max_scrollback.max(100) as usize;
        let shape = default_cursor_shape.clamp(0, 2);

        let mut palette = [0u32; 256];
        vt_core::init_xterm_palette(&mut palette);

        let mut primary_grid = Vec::with_capacity(r as usize);
        let mut alt_grid = Vec::with_capacity(r as usize);
        for _ in 0..r {
            primary_grid.push(VtRow::new(c as usize));
            alt_grid.push(VtRow::new(c as usize));
        }

        Self {
            rows: r,
            cols: c,
            cell_width_px: 18,
            cell_height_px: 36,
            max_scrollback: max_sb,
            primary_grid,
            alt_grid,
            scrollback: VecDeque::with_capacity(256),
            row_pool: Vec::with_capacity(16),
            cursor_row: 0,
            cursor_col: 0,
            cursor_shape: shape,
            default_cursor_shape: shape,
            cursor_visible: true,
            pending_wrap: false,
            saved_row_primary: 0,
            saved_col_primary: 0,
            saved_row_alt: 0,
            saved_col_alt: 0,
            saved_fg: DEFAULT_FG,
            saved_bg: DEFAULT_BG,
            saved_flags: 0,
            scroll_top: 0,
            scroll_bottom: r - 1,
            cur_fg: DEFAULT_FG,
            cur_bg: DEFAULT_BG,
            cur_flags: 0,
            cur_underline_rgb565: 0,
            saved_underline_rgb565: 0,
            kitty_stack_primary: Vec::new(),
            kitty_stack_alt: Vec::new(),
            modes: MODE_AUTOWRAP,
            palette,
            sel_active: false,
            sel_x1: -1,
            sel_y1: -1,
            sel_x2: -1,
            sel_y2: -1,
            drag_handle: 0,
            pre_delete_count: 0,
            drag_offset_x: 0.0,
            drag_offset_y: 0.0,
            state: ParserState::Normal,
            csi_prefix: 0,
            csi_intermediate: 0,
            csi_params: Vec::with_capacity(16),
            csi_colon_subparam: Vec::with_capacity(16),
            next_param_is_sub: false,
            cur_param: -1,
            osc_buffer: Vec::with_capacity(256),
            charset_target: 0,
            g0_line_drawing: false,
            g1_line_drawing: false,
            use_g1: false,
            last_graphic_char: ' ' as u32,
            mouse_mode_mask: 0,
            default_fg: DEFAULT_FG,
            default_bg: DEFAULT_BG,
            cursor_color: 0xFFFFFFFF,
            utf8_codepoint: 0,
            utf8_bytes_needed: 0,
            window_title: String::new(),
            title_changed: false,
            osc52_clipboard: String::new(),
            osc52_changed: false,
            cur_hyperlink_id: 0,
            hyperlinks: Vec::new(),
            cell_extras: Vec::new(),
            cur_extra_id: 0,
            cwd: String::new(),
            last_exit_code: 0,
            prompt_rows: Vec::new(),
            frame_dirty: true,
        }
    }

    #[inline]
    fn is_alt(&self) -> bool {
        (self.modes & MODE_ALT_SCREEN) != 0
    }

    #[inline]
    fn sync_cur_extra_id(&mut self) {
        if self.cur_hyperlink_id == 0 && self.cur_underline_rgb565 == 0 {
            self.cur_extra_id = 0;
            return;
        }
        let target = CellExtra {
            hyperlink_id: self.cur_hyperlink_id,
            underline_rgb565: self.cur_underline_rgb565,
        };
        if let Some(pos) = self.cell_extras.iter().position(|e| *e == target) {
            self.cur_extra_id = (pos + 1) as u16;
        } else if self.cell_extras.len() < 8192 {
            self.cell_extras.push(target);
            self.cur_extra_id = self.cell_extras.len() as u16;
        }
    }

    pub fn get_cwd(&self) -> &str {
        &self.cwd
    }

    pub fn last_exit_code(&self) -> i32 {
        self.last_exit_code
    }

    /// Finds the nearest OSC 133 prompt logical row before (`direction < 0`) or after (`direction > 0`)
    /// `from_logical_row`. Returns `-1` if none exists.
    pub fn find_prompt_row(&self, from_logical_row: i32, direction: i32) -> i32 {
        if direction < 0 {
            self.prompt_rows.iter().rev().copied().find(|&r| r < from_logical_row).unwrap_or(-1)
        } else {
            self.prompt_rows.iter().copied().find(|&r| r > from_logical_row).unwrap_or(-1)
        }
    }

    /// Returns active Kitty Keyboard Protocol enhancement flags (top of primary/alt stack).
    pub fn kitty_keyboard_flags(&self) -> u8 {
        if self.is_alt() {
            self.kitty_stack_alt.last().copied().unwrap_or(0)
        } else {
            self.kitty_stack_primary.last().copied().unwrap_or(0)
        }
    }

    #[inline]
    fn active_grid(&self) -> &Vec<VtRow> {
        if self.is_alt() { &self.alt_grid } else { &self.primary_grid }
    }

    #[inline]
    fn active_grid_mut(&mut self) -> &mut Vec<VtRow> {
        if (self.modes & MODE_ALT_SCREEN) != 0 {
            &mut self.alt_grid
        } else {
            &mut self.primary_grid
        }
    }

    pub fn mark_all_dirty(&mut self) {
        for r in &mut self.primary_grid {
            r.dirty = true;
        }
        for r in &mut self.alt_grid {
            r.dirty = true;
        }
        self.frame_dirty = true;
    }

    pub fn consume_frame_dirty(&mut self) -> bool {
        let d = self.frame_dirty;
        self.frame_dirty = false;
        d
    }

    pub fn consume_osc52_clipboard(&mut self) -> Option<String> {
        if !self.osc52_changed {
            return None;
        }
        self.osc52_changed = false;
        Some(std::mem::take(&mut self.osc52_clipboard))
    }

    pub fn is_row_dirty(&self, screen_row: i32) -> bool {
        if screen_row >= 0 && screen_row < self.rows {
            self.active_grid()[screen_row as usize].dirty
        } else {
            false
        }
    }

    pub fn clear_dirty_flags(&mut self) {
        for r in self.active_grid_mut() {
            r.dirty = false;
        }
    }

    pub fn get_scrollback_count(&self) -> i32 {
        if self.is_alt() { 0 } else { self.scrollback.len() as i32 }
    }

    pub fn get_cursor_state(&self) -> i32 {
        if !self.cursor_visible {
            return -1;
        }
        ((self.cursor_shape & 3) << 29)
            | ((self.cursor_row & 0x1FFF) << 16)
            | (self.cursor_col & 0xFFFF)
    }

    pub fn set_default_cursor_shape(&mut self, shape: i32) {
        let s = shape.clamp(0, 2);
        self.default_cursor_shape = s;
        self.cursor_shape = s;
        self.mark_all_dirty();
    }

    fn get_row_by_logical_y(&self, logical_y: i32) -> &VtRow {
        let sb_len = self.scrollback.len() as i32;
        if self.is_alt() || logical_y >= 0 || sb_len == 0 {
            let r = logical_y.clamp(0, self.rows - 1) as usize;
            &self.active_grid()[r]
        } else {
            let sb_idx = (sb_len + logical_y).clamp(0, sb_len - 1) as usize;
            &self.scrollback[sb_idx]
        }
    }

    pub fn has_root_prompt(&self) -> bool {
        if self.is_alt() {
            return false;
        }
        let cr = self.cursor_row.clamp(0, self.rows - 1) as usize;
        let cc = self.cursor_col.clamp(0, self.cols - 1) as usize;
        let row = &self.primary_grid[cr];
        if row.cells.is_empty() {
            return false;
        }
        let limit = cc.min(48).min(row.cells.len() - 1);
        for c in (1..=limit).rev() {
            if row.cells[c].codepoint == '#' as u32 {
                let prev = row.cells[c - 1].codepoint;
                let next = if c + 1 < row.cells.len() {
                    row.cells[c + 1].codepoint
                } else {
                    ' ' as u32
                };
                let prev_ok = prev == ' ' as u32
                    || prev == '~' as u32
                    || prev == '/' as u32
                    || prev == '$' as u32
                    || prev == ']' as u32
                    || prev == ')' as u32
                    || (prev < 128 && (prev as u8).is_ascii_alphanumeric());
                if next == ' ' as u32 && prev_ok {
                    return true;
                }
            }
        }
        false
    }

    pub fn set_pre_delete_count(&mut self, count: i32) {
        let mut max_deletable = 0i32;
        if self.cursor_row >= 0 && self.cursor_row < self.rows {
            let row = &self.active_grid()[self.cursor_row as usize];
            let start_c = vt_core::find_prompt_end_col(&row.cells, self.cursor_col);
            max_deletable = (self.cursor_col - start_c).max(0);
        }
        let clamped = count.clamp(0, max_deletable);
        if self.pre_delete_count != clamped {
            self.pre_delete_count = clamped;
            if self.cursor_row >= 0 && self.cursor_row < self.rows {
                let cr = self.cursor_row as usize;
                self.active_grid_mut()[cr].dirty = true;
            }
            self.frame_dirty = true;
        }
    }

    pub fn get_input_line_before_cursor(&self) -> String {
        let mut out = String::new();
        if self.cursor_row >= 0 && self.cursor_row < self.rows {
            let row = &self.active_grid()[self.cursor_row as usize];
            let start_c = vt_core::find_prompt_end_col(&row.cells, self.cursor_col);
            let end_c = self.cursor_col.min(row.cells.len() as i32);
            for c in start_c.max(0)..end_c {
                let cell = &row.cells[c as usize];
                if (cell.flags & FLAG_WIDE_TRAIL) != 0 {
                    continue;
                }
                if let Some(ch) = char::from_u32(cell.codepoint) {
                    out.push(ch);
                }
            }
        }
        out
    }

    pub fn pack_row_render(
        &self,
        screen_row: i32,
        scroll_offset: i32,
        out_bg_runs: &mut [i32],
        out_glyphs: &mut [i32],
    ) -> i32 {
        let max_bg_runs = (out_bg_runs.len() / 3) as i32;
        let max_glyphs = (out_glyphs.len() / 4) as i32;
        if max_bg_runs <= 0 || max_glyphs <= 0 {
            return 0;
        }
        let sb_len = self.scrollback.len() as i32;
        let clamped_offset = if self.is_alt() { 0 } else { scroll_offset.clamp(0, sb_len) };
        let logical_y = screen_row - clamped_offset;
        let in_bounds = if self.is_alt() {
            logical_y >= 0 && logical_y < self.rows
        } else {
            logical_y >= -sb_len && logical_y < self.rows
        };
        if !in_bounds {
            return 0;
        }
        let row = self.get_row_by_logical_y(logical_y);
        let cols = (self.cols as usize).min(row.cells.len());

        let (sel_start, sel_end) = if self.sel_active && logical_y >= self.sel_y1 && logical_y <= self.sel_y2 {
            if self.sel_y1 == self.sel_y2 {
                (self.sel_x1, self.sel_x2)
            } else if logical_y == self.sel_y1 {
                (self.sel_x1, self.cols - 1)
            } else if logical_y == self.sel_y2 {
                (0, self.sel_x2)
            } else {
                (0, self.cols - 1)
            }
        } else {
            (-1, -1)
        };

        vt_core::pack_row_render(
            &row.cells[..cols],
            &self.cell_extras,
            sel_start,
            sel_end,
            logical_y == self.cursor_row,
            self.cursor_col,
            self.pre_delete_count,
            out_bg_runs,
            max_bg_runs,
            out_glyphs,
            max_glyphs,
        )
    }

    pub fn start_selection_at(&mut self, scroll_offset: i32, screen_col: i32, screen_row: i32) {
        let max_sb = if self.is_alt() { 0 } else { self.scrollback.len() as i32 };
        let clamped_offset = if self.is_alt() { 0 } else { scroll_offset.clamp(0, max_sb) };
        let logical_y = (screen_row - clamped_offset).clamp(-max_sb, self.rows - 1);
        let col = screen_col.clamp(0, self.cols - 1);

        let (x1, x2) = {
            let row = self.get_row_by_logical_y(logical_y);
            let mut a = col;
            let mut b = col;
            let len = row.cells.len() as i32;
            if col < len && is_word_char(row.cells[col as usize].codepoint) {
                while a > 0 && is_word_char(row.cells[(a - 1) as usize].codepoint) {
                    a -= 1;
                }
                while b + 1 < len && is_word_char(row.cells[(b + 1) as usize].codepoint) {
                    b += 1;
                }
            }
            (a, b)
        };

        self.sel_x1 = x1;
        self.sel_x2 = x2;
        self.sel_y1 = logical_y;
        self.sel_y2 = logical_y;
        self.sel_active = true;
        self.drag_handle = 0;
        self.mark_all_dirty();
    }

    pub fn update_selection_handle(&mut self, is_start_handle: bool, col: i32, logical_y: i32) {
        if !self.sel_active {
            return;
        }
        let max_sb = if self.is_alt() { 0 } else { self.scrollback.len() as i32 };
        let col = col.clamp(0, self.cols - 1);
        let logical_y = logical_y.clamp(-max_sb, self.rows - 1);

        if is_start_handle {
            self.sel_x1 = col;
            self.sel_y1 = logical_y;
            if self.sel_y1 > self.sel_y2 || (self.sel_y1 == self.sel_y2 && self.sel_x1 > self.sel_x2) {
                std::mem::swap(&mut self.sel_x1, &mut self.sel_x2);
                std::mem::swap(&mut self.sel_y1, &mut self.sel_y2);
                if self.drag_handle == 1 {
                    self.drag_handle = 2;
                }
            }
            let x1 = self.sel_x1;
            let row = self.get_row_by_logical_y(logical_y);
            if x1 > 0 && (x1 as usize) < row.cells.len() && (row.cells[x1 as usize].flags & FLAG_WIDE_TRAIL) != 0 {
                self.sel_x1 -= 1;
            }
        } else {
            self.sel_x2 = col;
            self.sel_y2 = logical_y;
            if self.sel_y2 < self.sel_y1 || (self.sel_y1 == self.sel_y2 && self.sel_x2 < self.sel_x1) {
                std::mem::swap(&mut self.sel_x1, &mut self.sel_x2);
                std::mem::swap(&mut self.sel_y1, &mut self.sel_y2);
                if self.drag_handle == 2 {
                    self.drag_handle = 1;
                }
            }
            let x2 = self.sel_x2;
            let row = self.get_row_by_logical_y(logical_y);
            if x2 + 1 < self.cols && (x2 as usize) < row.cells.len() && (row.cells[x2 as usize].flags & FLAG_WIDE_LEAD) != 0 {
                self.sel_x2 += 1;
            }
        }
        self.mark_all_dirty();
    }

    pub fn compute_selection_geometry(
        &self,
        scroll_offset: i32,
        cell_w: f32,
        cell_h: f32,
        view_w: f32,
        view_h: f32,
        radius_px: f32,
    ) -> Option<[f32; 14]> {
        if !self.sel_active {
            return None;
        }
        let sb_len = self.scrollback.len() as i32;
        let clamped_offset = if self.is_alt() { 0 } else { scroll_offset.clamp(0, sb_len) };
        let mut out = [0.0f32; 14];
        vt_core::compute_selection_geometry(
            self.sel_x1,
            self.sel_y1,
            self.sel_x2,
            self.sel_y2,
            clamped_offset,
            cell_w,
            cell_h,
            view_w,
            view_h,
            radius_px,
            &mut out,
        );
        Some(out)
    }

    #[allow(clippy::too_many_arguments)]
    pub fn on_selection_touch(
        &mut self,
        action: i32,
        scroll_offset: i32,
        touch_x: f32,
        touch_y: f32,
        cell_w: f32,
        cell_h: f32,
        view_w: f32,
        view_h: f32,
        radius_px: f32,
    ) -> i32 {
        if !self.sel_active || !touch_x.is_finite() || !touch_y.is_finite() {
            return 0;
        }
        let cw = cell_w.max(1.0);
        let ch = cell_h.max(1.0);
        let Some(geom) = self.compute_selection_geometry(scroll_offset, cw, ch, view_w, view_h, radius_px) else {
            return 0;
        };

        if action == 0 {
            let dx1 = touch_x - geom[3];
            let dy1 = touch_y - geom[4];
            let mut d1_sq = dx1 * dx1 + dy1 * dy1;
            let stem_mid1_y = 0.5 * (geom[1] + geom[2]);
            let d1_stem_sq = (touch_x - geom[0]).powi(2) + (touch_y - stem_mid1_y).powi(2);
            d1_sq = d1_sq.min(d1_stem_sq);

            let dx2 = touch_x - geom[8];
            let dy2 = touch_y - geom[9];
            let mut d2_sq = dx2 * dx2 + dy2 * dy2;
            let stem_mid2_y = 0.5 * (geom[6] + geom[7]);
            let d2_stem_sq = (touch_x - geom[5]).powi(2) + (touch_y - stem_mid2_y).powi(2);
            d2_sq = d2_sq.min(d2_stem_sq);

            let hit_rad = radius_px * 3.6;
            let hit_rad_sq = hit_rad * hit_rad;
            if d1_sq <= hit_rad_sq || d2_sq <= hit_rad_sq {
                if d1_sq <= d2_sq {
                    self.drag_handle = 1;
                    self.drag_offset_x = touch_x - (geom[0] + cw * 0.5);
                    self.drag_offset_y = touch_y - stem_mid1_y;
                } else {
                    self.drag_handle = 2;
                    self.drag_offset_x = touch_x - (geom[5] - cw * 0.5);
                    self.drag_offset_y = touch_y - stem_mid2_y;
                }
                return 1;
            }
            self.drag_handle = 0;
            return 0;
        } else if action == 2 {
            if self.drag_handle == 0 {
                return 0;
            }
            let max_sb = if self.is_alt() { 0 } else { self.scrollback.len() as i32 };
            let clamped_offset = if self.is_alt() { 0 } else { scroll_offset.clamp(0, max_sb) };
            let target_x = touch_x - self.drag_offset_x;
            let target_y = touch_y - self.drag_offset_y;
            let screen_col = ((target_x / cw) as i32).clamp(0, self.cols - 1);
            let screen_row = (target_y / ch).floor() as i32;
            let logical_y = (screen_row - clamped_offset).clamp(-max_sb, self.rows - 1);
            self.update_selection_handle(self.drag_handle == 1, screen_col, logical_y);
            return 1;
        } else if (action == 1 || action == 3)
            && self.drag_handle != 0 {
                self.drag_handle = 0;
                return 2;
            }
        0
    }

    pub fn stop_selection(&mut self) -> bool {
        if !self.sel_active {
            return false;
        }
        self.sel_active = false;
        self.drag_handle = 0;
        self.sel_x1 = -1;
        self.sel_y1 = -1;
        self.sel_x2 = -1;
        self.sel_y2 = -1;
        self.mark_all_dirty();
        true
    }

    pub fn select_all(&mut self) {
        let max_sb = if self.is_alt() { 0 } else { self.scrollback.len() as i32 };
        let top_y = -max_sb;
        let mut last_non_empty = top_y;
        for y in (top_y..self.rows).rev() {
            let row = self.get_row_by_logical_y(y);
            let has_text = row.cells.iter().any(|c| c.codepoint != ' ' as u32);
            if has_text {
                last_non_empty = y;
                break;
            }
        }
        self.sel_active = true;
        self.sel_x1 = 0;
        self.sel_y1 = top_y;
        self.sel_x2 = self.cols - 1;
        self.sel_y2 = last_non_empty;
        self.drag_handle = 0;
        self.mark_all_dirty();
    }

    pub fn extract_selected_text(&self) -> String {
        if !self.sel_active {
            return String::new();
        }
        let mut out = String::with_capacity(4096);
        for y in self.sel_y1..=self.sel_y2 {
            let row = self.get_row_by_logical_y(y);
            let x_start = if y == self.sel_y1 { self.sel_x1.max(0) } else { 0 };
            let x_end = if y == self.sel_y2 {
                self.sel_x2.min(self.cols - 1)
            } else {
                self.cols - 1
            };
            let mut last_non_space = x_start - 1;
            for c in (x_start..=x_end).rev() {
                if (c as usize) < row.cells.len() {
                    let cell = &row.cells[c as usize];
                    if cell.codepoint != ' ' as u32 && (cell.flags & FLAG_WIDE_TRAIL) == 0 {
                        last_non_space = c;
                        break;
                    }
                }
            }
            if y == self.sel_y2 && last_non_space < x_end && (x_end as usize) < row.cells.len()
                && self.sel_y1 == self.sel_y2 && last_non_space < x_start
            {
                last_non_space = x_end;
            }
            for c in x_start..=last_non_space {
                if (c as usize) < row.cells.len() {
                    let cell = &row.cells[c as usize];
                    if (cell.flags & FLAG_WIDE_TRAIL) != 0 {
                        continue;
                    }
                    if let Some(ch) = char::from_u32(cell.codepoint) {
                        out.push(ch);
                    }
                }
            }
            if y < self.sel_y2 && !row.wrapped {
                out.push('\n');
            }
        }
        out
    }

    pub fn search_terminal(&self, query: &str) -> String {
        if query.is_empty() {
            return String::new();
        }
        let q_lower = query.to_ascii_lowercase();
        let sb_count = self.get_scrollback_count();
        let mut out = String::new();
        let mut matches = 0usize;
        for logical_y in (-sb_count)..self.rows {
            let row = self.get_row_by_logical_y(logical_y);
            let mut line = String::with_capacity(row.cells.len());
            for cell in &row.cells {
                if (cell.flags & FLAG_WIDE_TRAIL) != 0 {
                    continue;
                }
                if let Some(ch) = char::from_u32(cell.codepoint) {
                    line.push(ch);
                }
            }
            let trimmed = line.trim_end();
            if trimmed.to_ascii_lowercase().contains(&q_lower) {
                let scroll_offset = (0 - logical_y).max(0);
                out.push_str(&format!("{}\t{}\n", scroll_offset, trimmed));
                matches += 1;
                if matches >= 200 {
                    break;
                }
            }
        }
        out
    }

    pub fn reset(&mut self) {
        self.cur_fg = DEFAULT_FG;
        self.cur_bg = DEFAULT_BG;
        self.cur_flags = 0;
        self.cur_underline_rgb565 = 0;
        self.saved_underline_rgb565 = 0;
        self.kitty_stack_primary.clear();
        self.kitty_stack_alt.clear();
        self.cur_hyperlink_id = 0;
        self.cur_extra_id = 0;
        self.cell_extras.clear();
        self.prompt_rows.clear();
        self.cursor_row = 0;
        self.cursor_col = 0;
        self.cursor_shape = self.default_cursor_shape;
        self.cursor_visible = true;
        self.pending_wrap = false;
        self.scroll_top = 0;
        self.scroll_bottom = self.rows - 1;
        self.modes = MODE_AUTOWRAP;
        self.state = ParserState::Normal;
        self.utf8_bytes_needed = 0;
        self.sel_active = false;
        self.drag_handle = 0;
        for r in &mut self.primary_grid {
            r.clear(DEFAULT_FG, DEFAULT_BG, 0);
        }
        for r in &mut self.alt_grid {
            r.clear(DEFAULT_FG, DEFAULT_BG, 0);
        }
        self.frame_dirty = true;
    }

    const MAX_ROW_POOL: usize = 64;

    #[inline]
    fn recycle_row(&mut self, row: VtRow) {
        if self.row_pool.len() < Self::MAX_ROW_POOL && row.cells.capacity() <= 512 {
            self.row_pool.push(row);
        }
    }

    #[inline]
    fn take_blank_row(&mut self, cols: usize, fg: u32, bg: u32) -> VtRow {
        let n = cols.max(1);
        if let Some(mut row) = self.row_pool.pop() {
            if row.cells.len() != n {
                row.cells.resize(n, blank_cell(fg, bg, 0));
            }
            row.clear(fg, bg, 0);
            row
        } else {
            let mut row = VtRow::new(n);
            if fg != DEFAULT_FG || bg != DEFAULT_BG {
                row.clear(fg, bg, 0);
            }
            row
        }
    }

    fn push_scrollback_row(&mut self, row: VtRow) {
        if self.is_alt() {
            self.recycle_row(row);
            return;
        }
        if self.scrollback.len() >= self.max_scrollback
            && let Some(evicted) = self.scrollback.pop_front()
        {
            self.recycle_row(evicted);
        }
        self.scrollback.push_back(row);
    }

    fn reflow_primary_and_scrollback(&mut self, new_rows: i32, new_cols: i32) {
        self.sel_active = false;
        self.drag_handle = 0;

        let mut max_active_primary = self.cursor_row;
        for r in ((self.cursor_row + 1)..self.rows).rev() {
            let row = &self.primary_grid[r as usize];
            let non_empty = row.wrapped || row.cells.iter().any(|c| !is_default_blank(c));
            if non_empty {
                max_active_primary = r;
                break;
            }
        }

        let sb_count = self.scrollback.len() as i32;
        let total_input_rows = sb_count + max_active_primary + 1;
        let cursor_input_row = sb_count + self.cursor_row;

        let mut new_cursor_global_row = 0i32;
        let mut new_cursor_col = self.cursor_col;
        let mut cursor_mapped = false;

        let mut out_rows: Vec<VtRow> = Vec::with_capacity((total_input_rows + 32) as usize);
        let mut logical_line: Vec<VtCell> = Vec::with_capacity((self.cols.max(new_cols) * 4) as usize);

        let mut idx = 0i32;
        while idx < total_input_rows {
            logical_line.clear();
            let mut cursor_offset_in_logical: i32 = -1;

            while idx < total_input_rows {
                let r = if idx < sb_count {
                    &self.scrollback[idx as usize]
                } else {
                    &self.primary_grid[(idx - sb_count) as usize]
                };
                let is_cursor_row = idx == cursor_input_row;
                let row_cols = r.cells.len() as i32;

                let mut effective_len = row_cols;
                if !r.wrapped {
                    effective_len = 0;
                    for c in (0..row_cols).rev() {
                        if !is_default_blank(&r.cells[c as usize]) {
                            effective_len = c + 1;
                            break;
                        }
                    }
                    if is_cursor_row {
                        effective_len = effective_len.max(self.cursor_col.min(row_cols));
                    }
                }
                if is_cursor_row {
                    cursor_offset_in_logical = logical_line.len() as i32 + self.cursor_col.min(row_cols);
                }
                logical_line.extend_from_slice(&r.cells[..(effective_len as usize)]);
                let wrapped = r.wrapped;
                idx += 1;
                if !wrapped {
                    break;
                }
            }

            if logical_line.is_empty() {
                if cursor_offset_in_logical >= 0 && !cursor_mapped {
                    new_cursor_global_row = out_rows.len() as i32;
                    new_cursor_col = 0;
                    cursor_mapped = true;
                }
                out_rows.push(VtRow::new(new_cols as usize));
                continue;
            }

            let mut pos = 0usize;
            let total_cells = logical_line.len();
            while pos < total_cells {
                let mut slice = VtRow::new(new_cols as usize);
                let mut dst_col = 0i32;
                while pos < total_cells && dst_col < new_cols {
                    let cell = logical_line[pos];
                    if (cell.flags & FLAG_WIDE_LEAD) != 0 && dst_col == new_cols - 1 {
                        break;
                    }
                    if cursor_offset_in_logical >= 0 && !cursor_mapped && (cursor_offset_in_logical as usize) == pos {
                        new_cursor_global_row = out_rows.len() as i32;
                        new_cursor_col = dst_col;
                        cursor_mapped = true;
                    }
                    slice.cells[dst_col as usize] = cell;
                    dst_col += 1;
                    pos += 1;
                }
                if cursor_offset_in_logical >= 0 && !cursor_mapped && (cursor_offset_in_logical as usize) <= pos {
                    new_cursor_global_row = out_rows.len() as i32;
                    new_cursor_col = dst_col.min(new_cols - 1);
                    cursor_mapped = true;
                }
                slice.wrapped = pos < total_cells;
                slice.dirty = true;
                out_rows.push(slice);
            }
        }

        self.scrollback.clear();
        self.row_pool.clear();
        self.primary_grid = (0..new_rows).map(|_| VtRow::new(new_cols as usize)).collect();

        let total_out = out_rows.len() as i32;
        if total_out <= new_rows {
            for (r, row) in out_rows.into_iter().enumerate() {
                self.primary_grid[r] = row;
            }
            self.cursor_row = new_cursor_global_row.clamp(0, new_rows - 1);
        } else {
            let sb_new = (total_out - new_rows) as usize;
            let mut iter = out_rows.into_iter();
            for _ in 0..sb_new {
                if let Some(row) = iter.next() {
                    self.push_scrollback_row(row);
                }
            }
            for (r, row) in iter.enumerate() {
                if r < new_rows as usize {
                    self.primary_grid[r] = row;
                }
            }
            self.cursor_row = (new_cursor_global_row - sb_new as i32).clamp(0, new_rows - 1);
        }
        self.cursor_col = new_cursor_col.clamp(0, new_cols - 1);
    }

    pub fn resize(&mut self, new_rows: i32, new_cols: i32, cell_w: i32, cell_h: i32) {
        let nr = new_rows.max(2);
        let nc = new_cols.max(4);
        self.cell_width_px = cell_w.max(4);
        self.cell_height_px = cell_h.max(8);

        if nr != self.rows || nc != self.cols {
            self.reflow_primary_and_scrollback(nr, nc);
            self.alt_grid.resize_with(nr as usize, || VtRow::new(nc as usize));
            for r in &mut self.alt_grid {
                r.resize(nc as usize);
            }
            self.rows = nr;
            self.cols = nc;
            self.scroll_top = 0;
            self.scroll_bottom = self.rows - 1;
            self.cursor_row = self.cursor_row.clamp(0, self.rows - 1);
            self.cursor_col = self.cursor_col.clamp(0, self.cols - 1);
            self.pending_wrap = false;
            self.mark_all_dirty();
        }
    }

    fn scroll_up(&mut self, top: i32, bottom: i32, count: i32) {
        let top = top.clamp(0, self.rows - 1);
        let bottom = bottom.clamp(top, self.rows - 1);
        let count = count.clamp(1, bottom - top + 1);
        let is_alt = self.is_alt();
        let cols = self.cols as usize;
        let fg = self.cur_fg;
        let bg = self.cur_bg;
        let top_u = top as usize;
        let bot_u = bottom as usize;

        if top == 0 && bottom == self.rows - 1 && !is_alt {
            for _ in 0..count {
                let blank = self.take_blank_row(cols, fg, bg);
                let top_row = std::mem::replace(&mut self.primary_grid[0], blank);
                self.primary_grid[0..=bot_u].rotate_left(1);
                for row in &mut self.primary_grid[0..=bot_u] {
                    row.dirty = true;
                }
                self.push_scrollback_row(top_row);
                if self.sel_active {
                    self.sel_y1 -= 1;
                    self.sel_y2 -= 1;
                    if self.sel_y1 < -(self.scrollback.len() as i32) {
                        self.sel_active = false;
                        self.drag_handle = 0;
                    }
                }
            }
        } else {
            let grid = self.active_grid_mut();
            let shift = (count as usize).min(bot_u - top_u + 1);
            grid[top_u..=bot_u].rotate_left(shift);
            let clear_start = bot_u + 1 - shift;
            for row in &mut grid[top_u..clear_start] {
                row.dirty = true;
            }
            for row in &mut grid[clear_start..=bot_u] {
                row.clear(fg, bg, 0);
            }
        }
    }

    fn scroll_down(&mut self, top: i32, bottom: i32, count: i32) {
        let top = top.clamp(0, self.rows - 1);
        let bottom = bottom.clamp(top, self.rows - 1);
        let count = count.clamp(1, bottom - top + 1);
        let fg = self.cur_fg;
        let bg = self.cur_bg;
        let top_u = top as usize;
        let bot_u = bottom as usize;

        let grid = self.active_grid_mut();
        let shift = (count as usize).min(bot_u - top_u + 1);
        grid[top_u..=bot_u].rotate_right(shift);
        let keep_start = top_u + shift;
        for row in &mut grid[top_u..keep_start] {
            row.clear(fg, bg, 0);
        }
        for row in &mut grid[keep_start..=bot_u] {
            row.dirty = true;
        }
    }

    fn line_feed(&mut self) {
        self.pending_wrap = false;
        if self.cursor_row == self.scroll_bottom {
            self.scroll_up(self.scroll_top, self.scroll_bottom, 1);
        } else if self.cursor_row < self.rows - 1 {
            self.cursor_row += 1;
        }
        let cr = self.cursor_row as usize;
        self.active_grid_mut()[cr].dirty = true;
    }

    fn reverse_index(&mut self) {
        self.pending_wrap = false;
        if self.cursor_row == self.scroll_top {
            self.scroll_down(self.scroll_top, self.scroll_bottom, 1);
        } else if self.cursor_row > 0 {
            self.cursor_row -= 1;
        }
        let cr = self.cursor_row as usize;
        self.active_grid_mut()[cr].dirty = true;
    }

    fn clear_wide_pair_if_split(row: &mut VtRow, col: i32) {
        let n_cols = row.cells.len() as i32;
        if col < 0 || col >= n_cols {
            return;
        }
        let fl = row.cells[col as usize].flags;
        if (fl & FLAG_WIDE_TRAIL) != 0 && col > 0 {
            row.cells[(col - 1) as usize] = blank_cell(DEFAULT_FG, DEFAULT_BG, 0);
        } else if (fl & FLAG_WIDE_LEAD) != 0 && col + 1 < n_cols {
            row.cells[(col + 1) as usize] = blank_cell(DEFAULT_FG, DEFAULT_BG, 0);
        }
    }

    fn dec_special_graphics(cp: u32) -> u32 {
        match cp {
            0x5F => 0x00A0, // blank
            0x60 => 0x25C6, // ◆
            0x61 => 0x2592, // ▒
            0x62 => 0x2409,
            0x63 => 0x240C,
            0x64 => 0x240D,
            0x65 => 0x240A,
            0x66 => 0x00B0, // °
            0x67 => 0x00B1, // ±
            0x68 => 0x2424,
            0x69 => 0x240B,
            0x6A => 0x2518, // ┘
            0x6B => 0x2510, // ┐
            0x6C => 0x250C, // ┌
            0x6D => 0x2514, // └
            0x6E => 0x253C, // ┼
            0x6F => 0x23BA,
            0x70 => 0x23BB,
            0x71 => 0x2500, // ─
            0x72 => 0x23BC,
            0x73 => 0x23BD,
            0x74 => 0x251C, // ├
            0x75 => 0x2524, // ┤
            0x76 => 0x2534, // ┴
            0x77 => 0x252C, // ┬
            0x78 => 0x2502, // │
            0x79 => 0x2264, // ≤
            0x7A => 0x2265, // ≥
            0x7B => 0x03C0, // π
            0x7C => 0x2260, // ≠
            0x7D => 0x00A3, // £
            0x7E => 0x00B7, // ·
            _ => cp,
        }
    }

    fn emit_codepoint(&mut self, mut cp: u32) {
        let line_draw = if self.use_g1 { self.g1_line_drawing } else { self.g0_line_drawing };
        if line_draw && (0x5F..=0x7E).contains(&cp) {
            cp = Self::dec_special_graphics(cp);
        }
        let w = vt_helpers::char_display_width(cp);
        if w <= 0 {
            return;
        }
        self.last_graphic_char = cp;
        let autowrap = (self.modes & MODE_AUTOWRAP) != 0;
        if self.pending_wrap && autowrap {
            let cr = self.cursor_row as usize;
            self.active_grid_mut()[cr].wrapped = true;
            self.cursor_col = 0;
            self.line_feed();
        }
        if w == 2 && self.cursor_col == self.cols - 1 {
            let cr = self.cursor_row as usize;
            let cc = self.cursor_col;
            let (fg, bg, fl) = (self.cur_fg, self.cur_bg, self.cur_flags);
            {
                let row = &mut self.active_grid_mut()[cr];
                Self::clear_wide_pair_if_split(row, cc);
                row.cells[cc as usize] = blank_cell(fg, bg, fl);
                row.dirty = true;
            }
            if autowrap {
                self.active_grid_mut()[cr].wrapped = true;
                self.cursor_col = 0;
                self.line_feed();
            }
        }

        let cr = self.cursor_row as usize;
        let cc = self.cursor_col;
        let cols = self.cols;
        let (fg, bg, fl, ex) = (self.cur_fg, self.cur_bg, self.cur_flags, self.cur_extra_id);
        let insert_mode = (self.modes & MODE_INSERT) != 0;
        {
            let row = &mut self.active_grid_mut()[cr];
            row.dirty = true;
            if insert_mode {
                let shift = (w as usize).min((cols - cc) as usize);
                let ccu = cc as usize;
                let colsu = cols as usize;
                Self::clear_wide_pair_if_split(row, cc);
                for i in ((ccu + shift)..colsu).rev() {
                    row.cells[i] = row.cells[i - shift];
                }
            }
            Self::clear_wide_pair_if_split(row, cc);
            if w == 2 && cc + 1 < cols {
                Self::clear_wide_pair_if_split(row, cc + 1);
            }
            row.cells[cc as usize] = VtCell {
                codepoint: cp,
                fg,
                bg,
                flags: fl | if w == 2 { FLAG_WIDE_LEAD } else { 0 },
                extra_id: ex,
            };
            if w == 2 && cc + 1 < cols {
                row.cells[(cc + 1) as usize] = VtCell {
                    codepoint: ' ' as u32,
                    fg,
                    bg,
                    flags: fl | FLAG_WIDE_TRAIL,
                    extra_id: ex,
                };
            }
        }

        if w == 2 && cc + 1 < cols {
            if cc + 2 < cols {
                self.cursor_col += 2;
            } else {
                self.cursor_col = cols - 1;
                self.pending_wrap = true;
            }
        } else if cc + 1 < cols {
            self.cursor_col += 1;
        } else {
            self.pending_wrap = true;
        }
    }

    fn handle_control_char(&mut self, b: u8) {
        match b {
            0x07 => self.modes |= MODE_BELL_TRIGGERED,
            0x08 => {
                self.pending_wrap = false;
                if self.cursor_col > 0 {
                    self.cursor_col -= 1;
                }
            }
            0x09 => {
                self.pending_wrap = false;
                self.cursor_col = (self.cols - 1).min((self.cursor_col & !7) + 8);
            }
            0x0A..=0x0C => self.line_feed(),
            0x0D => {
                self.pending_wrap = false;
                self.cursor_col = 0;
            }
            0x0E => self.use_g1 = true,
            0x0F => self.use_g1 = false,
            0x1B => self.state = ParserState::Esc,
            _ => {}
        }
    }

    fn set_dec_private_mode(&mut self, mode: i32, enabled: bool) {
        let mut set_bit = |bit: i32| {
            if enabled {
                self.modes |= bit;
            } else {
                self.modes &= !bit;
            }
        };
        match mode {
            1 => set_bit(MODE_APP_CURSOR_KEYS),
            6 => {
                set_bit(MODE_ORIGIN);
                self.cursor_row = if enabled { self.scroll_top } else { 0 };
                self.cursor_col = 0;
                self.pending_wrap = false;
            }
            7 => set_bit(MODE_AUTOWRAP),
            25 => self.cursor_visible = enabled,
            1048 => {
                if enabled {
                    if self.is_alt() {
                        self.saved_row_alt = self.cursor_row;
                        self.saved_col_alt = self.cursor_col;
                    } else {
                        self.saved_row_primary = self.cursor_row;
                        self.saved_col_primary = self.cursor_col;
                    }
                    self.saved_fg = self.cur_fg;
                    self.saved_bg = self.cur_bg;
                    self.saved_flags = self.cur_flags;
                    self.saved_underline_rgb565 = self.cur_underline_rgb565;
                } else {
                    if self.is_alt() {
                        self.cursor_row = self.saved_row_alt.clamp(0, self.rows - 1);
                        self.cursor_col = self.saved_col_alt.clamp(0, self.cols - 1);
                    } else {
                        self.cursor_row = self.saved_row_primary.clamp(0, self.rows - 1);
                        self.cursor_col = self.saved_col_primary.clamp(0, self.cols - 1);
                    }
                    self.cur_fg = self.saved_fg;
                    self.cur_bg = self.saved_bg;
                    self.cur_flags = self.saved_flags;
                    self.cur_underline_rgb565 = self.saved_underline_rgb565;
                    self.sync_cur_extra_id();
                    self.pending_wrap = false;
                }
            }
            47 | 1047 | 1049 => {
                let currently_alt = self.is_alt();
                if enabled && !currently_alt {
                    if mode == 1049 {
                        self.saved_row_primary = self.cursor_row;
                        self.saved_col_primary = self.cursor_col;
                        self.saved_fg = self.cur_fg;
                        self.saved_bg = self.cur_bg;
                        self.saved_flags = self.cur_flags;
                        self.saved_underline_rgb565 = self.cur_underline_rgb565;
                    }
                    self.modes |= MODE_ALT_SCREEN;
                    for r in &mut self.alt_grid {
                        r.clear(self.default_fg, self.default_bg, 0);
                    }
                    self.cursor_row = if (self.modes & MODE_ORIGIN) != 0 { self.scroll_top } else { 0 };
                    self.cursor_col = 0;
                    self.pending_wrap = false;
                    self.mark_all_dirty();
                } else if !enabled && currently_alt {
                    self.modes &= !MODE_ALT_SCREEN;
                    if mode == 1049 {
                        self.cursor_row = self.saved_row_primary.clamp(0, self.rows - 1);
                        self.cursor_col = self.saved_col_primary.clamp(0, self.cols - 1);
                        self.cur_fg = self.saved_fg;
                        self.cur_bg = self.saved_bg;
                        self.cur_flags = self.saved_flags;
                        self.cur_underline_rgb565 = self.saved_underline_rgb565;
                        self.sync_cur_extra_id();
                    }
                    self.pending_wrap = false;
                    self.mark_all_dirty();
                }
            }
            1000 | 1002 | 1003 => {
                let bit: u8 = match mode {
                    1000 => 1,
                    1002 => 2,
                    _ => 4,
                };
                if enabled {
                    self.mouse_mode_mask |= bit;
                } else {
                    self.mouse_mode_mask &= !bit;
                }
                if self.mouse_mode_mask != 0 {
                    self.modes |= MODE_MOUSE_TRACKING;
                } else {
                    self.modes &= !MODE_MOUSE_TRACKING;
                }
            }
            1004 => set_bit(MODE_FOCUS_EVENTS),
            1006 => set_bit(MODE_MOUSE_SGR),
            2004 => set_bit(MODE_BRACKETED_PASTE),
            2026 => {
                if enabled {
                    self.modes |= MODE_SYNC_OUTPUT;
                } else {
                    self.modes &= !MODE_SYNC_OUTPUT;
                    self.frame_dirty = true;
                }
            }
            _ => {}
        }
    }

    fn dispatch_csi(&mut self, final_byte: u8, reply: &mut Vec<u8>) {
        if self.cur_param >= 0 || !self.csi_params.is_empty() {
            self.csi_params.push(self.cur_param.max(0));
            self.csi_colon_subparam.push(if self.next_param_is_sub { 1 } else { 0 });
        }
        let param = |params: &[i32], idx: usize, def_val: i32| -> i32 {
            if idx >= params.len() || params[idx] <= 0 {
                def_val
            } else {
                params[idx]
            }
        };

        if self.csi_intermediate == b' ' && final_byte == b'q' {
            let style = param(&self.csi_params, 0, 1);
            if style <= 2 {
                self.cursor_shape = self.default_cursor_shape;
            } else if style <= 4 {
                self.cursor_shape = 1;
            } else if style <= 6 {
                self.cursor_shape = 2;
            }
            return;
        }

        if self.csi_prefix == b'>' && final_byte == b'q' {
            reply.extend_from_slice(b"\x1bP>|MTermux(7.7)\x1b\\");
            return;
        }

        // Kitty Keyboard Protocol (CSI > flags u, CSI < n u, CSI = flags;mode u, CSI ? u)
        if final_byte == b'u' && matches!(self.csi_prefix, b'>' | b'<' | b'=' | b'?') {
            match self.csi_prefix {
                b'?' => {
                    let flags = self.kitty_keyboard_flags();
                    reply.extend_from_slice(format!("[?{flags}u").as_bytes());
                }
                b'>' => {
                    let flags = (self.csi_params.first().copied().unwrap_or(0) & 0x1F) as u8;
                    let stack = if self.is_alt() { &mut self.kitty_stack_alt } else { &mut self.kitty_stack_primary };
                    if stack.len() >= 16 {
                        stack.remove(0);
                    }
                    stack.push(flags);
                }
                b'<' => {
                    let n = param(&self.csi_params, 0, 1).max(1) as usize;
                    let stack = if self.is_alt() { &mut self.kitty_stack_alt } else { &mut self.kitty_stack_primary };
                    let new_len = stack.len().saturating_sub(n);
                    stack.truncate(new_len);
                }
                b'=' => {
                    let flags = (self.csi_params.first().copied().unwrap_or(0) & 0x1F) as u8;
                    let mode = param(&self.csi_params, 1, 1);
                    let stack = if self.is_alt() { &mut self.kitty_stack_alt } else { &mut self.kitty_stack_primary };
                    if stack.is_empty() {
                        stack.push(0);
                    }
                    if let Some(top) = stack.last_mut() {
                        match mode {
                            1 => *top = flags,
                            2 => *top |= flags,
                            3 => *top &= !flags,
                            _ => {}
                        }
                    }
                }
                _ => {}
            }
            return;
        }

        if self.csi_intermediate == b'!' && final_byte == b'p' {
            // DECSTR: Soft Terminal Reset
            self.cursor_visible = true;
            self.modes = MODE_AUTOWRAP;
            self.mouse_mode_mask = 0;
            self.scroll_top = 0;
            self.scroll_bottom = self.rows - 1;
            self.cur_fg = self.default_fg;
            self.cur_bg = self.default_bg;
            self.cur_flags = 0;
            self.cur_underline_rgb565 = 0;
            self.cur_hyperlink_id = 0;
            self.g0_line_drawing = false;
            self.g1_line_drawing = false;
            self.use_g1 = false;
            self.sync_cur_extra_id();
            return;
        }

        if self.csi_prefix == b'?' {
            if final_byte == b'h' || final_byte == b'l' {
                let en = final_byte == b'h';
                let params_copy = self.csi_params.clone();
                for p in params_copy {
                    self.set_dec_private_mode(p, en);
                }
            } else if self.csi_intermediate == b'$' && final_byte == b'p' {
                // DECRQM: Request DEC Private Mode
                let mode = self.csi_params.first().copied().unwrap_or(0);
                let status = match mode {
                    1 => if (self.modes & MODE_APP_CURSOR_KEYS) != 0 { 1 } else { 2 },
                    6 => if (self.modes & MODE_ORIGIN) != 0 { 1 } else { 2 },
                    7 => if (self.modes & MODE_AUTOWRAP) != 0 { 1 } else { 2 },
                    25 => if self.cursor_visible { 1 } else { 2 },
                    47 | 1047 | 1049 => if self.is_alt() { 1 } else { 2 },
                    1000 => if (self.mouse_mode_mask & 1) != 0 { 1 } else { 2 },
                    1002 => if (self.mouse_mode_mask & 2) != 0 { 1 } else { 2 },
                    1003 => if (self.mouse_mode_mask & 4) != 0 { 1 } else { 2 },
                    1004 => if (self.modes & MODE_FOCUS_EVENTS) != 0 { 1 } else { 2 },
                    1006 => if (self.modes & MODE_MOUSE_SGR) != 0 { 1 } else { 2 },
                    2004 => if (self.modes & MODE_BRACKETED_PASTE) != 0 { 1 } else { 2 },
                    2026 => if (self.modes & MODE_SYNC_OUTPUT) != 0 { 1 } else { 2 },
                    _ => 0,
                };
                reply.extend_from_slice(format!("\x1b[?{mode};{status}$y").as_bytes());
            } else if final_byte == b'n' && self.csi_params.first().copied().unwrap_or(0) == 6 {
                // DECXCPR
                let r = if (self.modes & MODE_ORIGIN) != 0 {
                    (self.cursor_row - self.scroll_top).max(0) + 1
                } else {
                    self.cursor_row + 1
                };
                reply.extend_from_slice(format!("\x1b[?{r};{}R", self.cursor_col + 1).as_bytes());
            }
            return;
        }

        let p0_1 = param(&self.csi_params, 0, 1);
        let p0_0 = param(&self.csi_params, 0, 0);
        let p1_1 = param(&self.csi_params, 1, 1);
        let fg = self.cur_fg;
        let bg = self.cur_bg;

        match final_byte {
            b'A' => {
                self.pending_wrap = false;
                let min_r = if self.cursor_row >= self.scroll_top { self.scroll_top } else { 0 };
                self.cursor_row = min_r.max(self.cursor_row - p0_1);
            }
            b'B' | b'e' => {
                self.pending_wrap = false;
                let max_r = if self.cursor_row <= self.scroll_bottom { self.scroll_bottom } else { self.rows - 1 };
                self.cursor_row = max_r.min(self.cursor_row + p0_1);
            }
            b'C' | b'a' => {
                self.pending_wrap = false;
                self.cursor_col = (self.cols - 1).min(self.cursor_col + p0_1);
            }
            b'D' => {
                self.pending_wrap = false;
                self.cursor_col = 0.max(self.cursor_col - p0_1);
            }
            b'E' => {
                self.pending_wrap = false;
                self.cursor_col = 0;
                let max_r = if self.cursor_row <= self.scroll_bottom { self.scroll_bottom } else { self.rows - 1 };
                self.cursor_row = max_r.min(self.cursor_row + p0_1);
            }
            b'F' => {
                self.pending_wrap = false;
                self.cursor_col = 0;
                let min_r = if self.cursor_row >= self.scroll_top { self.scroll_top } else { 0 };
                self.cursor_row = min_r.max(self.cursor_row - p0_1);
            }
            b'G' | b'`' => {
                self.pending_wrap = false;
                self.cursor_col = (p0_1 - 1).clamp(0, self.cols - 1);
            }
            b'H' | b'f' => {
                self.pending_wrap = false;
                if (self.modes & MODE_ORIGIN) != 0 {
                    self.cursor_row = (self.scroll_top + p0_1 - 1).clamp(self.scroll_top, self.scroll_bottom);
                } else {
                    self.cursor_row = (p0_1 - 1).clamp(0, self.rows - 1);
                }
                self.cursor_col = (p1_1 - 1).clamp(0, self.cols - 1);
            }
            b'd' => {
                self.pending_wrap = false;
                if (self.modes & MODE_ORIGIN) != 0 {
                    self.cursor_row = (self.scroll_top + p0_1 - 1).clamp(self.scroll_top, self.scroll_bottom);
                } else {
                    self.cursor_row = (p0_1 - 1).clamp(0, self.rows - 1);
                }
            }
            b'b' => {
                // REP: Repeat preceding graphic character
                let count = p0_1.min(self.cols * self.rows).max(1);
                let ch = self.last_graphic_char;
                for _ in 0..count {
                    self.emit_codepoint(ch);
                }
            }
            b'h' | b'l' => {
                let en = final_byte == b'h';
                for &pm in &self.csi_params {
                    if pm == 4 {
                        if en {
                            self.modes |= MODE_INSERT;
                        } else {
                            self.modes &= !MODE_INSERT;
                        }
                    }
                }
            }
            b'J' => {
                let mode = self.csi_params.first().copied().unwrap_or(0);
                let rows = self.rows as usize;
                let cols = self.cols as usize;
                let cr = (self.cursor_row.max(0) as usize).min(rows.saturating_sub(1));
                let cc_u = (self.cursor_col.max(0) as usize).min(cols);
                let cc = cc_u as i32;
                if mode == 0 {
                    let grid = self.active_grid_mut();
                    Self::clear_wide_pair_if_split(&mut grid[cr], cc);
                    grid[cr].cells[cc_u..cols].fill(blank_cell(fg, bg, 0));
                    grid[cr].dirty = true;
                    for row in grid.iter_mut().take(rows).skip(cr + 1) {
                        row.clear(fg, bg, 0);
                    }
                } else if mode == 1 {
                    let grid = self.active_grid_mut();
                    for row in grid.iter_mut().take(cr) {
                        row.clear(fg, bg, 0);
                    }
                    Self::clear_wide_pair_if_split(&mut grid[cr], cc);
                    let end = (cc as usize + 1).min(cols);
                    grid[cr].cells[..end].fill(blank_cell(fg, bg, 0));
                    grid[cr].dirty = true;
                } else if mode == 2 {
                    let grid = self.active_grid_mut();
                    for row in grid.iter_mut().take(rows) {
                        row.clear(fg, bg, 0);
                    }
                } else if mode == 3 {
                    self.scrollback.clear();
                }
            }
            b'K' => {
                let mode = self.csi_params.first().copied().unwrap_or(0);
                let rows = self.rows as usize;
                let cols = self.cols as usize;
                let cr = (self.cursor_row.max(0) as usize).min(rows.saturating_sub(1));
                let cc_u = (self.cursor_col.max(0) as usize).min(cols);
                let cc = cc_u as i32;
                let cur = &mut self.active_grid_mut()[cr];
                cur.dirty = true;
                if mode == 0 {
                    Self::clear_wide_pair_if_split(cur, cc);
                    cur.cells[cc_u..cols].fill(blank_cell(fg, bg, 0));
                } else if mode == 1 {
                    Self::clear_wide_pair_if_split(cur, cc);
                    let end = (cc as usize + 1).min(cols);
                    cur.cells[..end].fill(blank_cell(fg, bg, 0));
                } else if mode == 2 {
                    cur.clear(fg, bg, 0);
                }
            }
            b'L' => {
                if self.cursor_row >= self.scroll_top && self.cursor_row <= self.scroll_bottom {
                    self.scroll_down(self.cursor_row, self.scroll_bottom, p0_1);
                }
            }
            b'M' => {
                if self.cursor_row >= self.scroll_top && self.cursor_row <= self.scroll_bottom {
                    self.scroll_up(self.cursor_row, self.scroll_bottom, p0_1);
                }
            }
            b'@' => {
                let rows = self.rows as usize;
                let cols = self.cols as usize;
                let cr = (self.cursor_row.max(0) as usize).min(rows.saturating_sub(1));
                let cc = (self.cursor_col.max(0) as usize).min(cols);
                let count = (p0_1.max(0) as usize).min(cols.saturating_sub(cc));
                let cur = &mut self.active_grid_mut()[cr];
                cur.dirty = true;
                Self::clear_wide_pair_if_split(cur, cc as i32);
                for c in ((cc + count)..cols).rev() {
                    cur.cells[c] = cur.cells[c - count];
                }
                cur.cells[cc..(cc + count).min(cols)].fill(blank_cell(fg, bg, 0));
            }
            b'P' => {
                let rows = self.rows as usize;
                let cols = self.cols as usize;
                let cr = (self.cursor_row.max(0) as usize).min(rows.saturating_sub(1));
                let cc = (self.cursor_col.max(0) as usize).min(cols);
                let count = (p0_1.max(0) as usize).min(cols.saturating_sub(cc));
                let cur = &mut self.active_grid_mut()[cr];
                cur.dirty = true;
                Self::clear_wide_pair_if_split(cur, cc as i32);
                if cc + count < cols {
                    Self::clear_wide_pair_if_split(cur, (cc + count) as i32);
                }
                for c in cc..cols.saturating_sub(count) {
                    cur.cells[c] = cur.cells[c + count];
                }
                cur.cells[cols.saturating_sub(count)..cols].fill(blank_cell(fg, bg, 0));
            }
            b'X' => {
                let rows = self.rows as usize;
                let cols = self.cols as usize;
                let cr = (self.cursor_row.max(0) as usize).min(rows.saturating_sub(1));
                let cc = (self.cursor_col.max(0) as usize).min(cols);
                let count = (p0_1.max(0) as usize).min(cols.saturating_sub(cc));
                let cur = &mut self.active_grid_mut()[cr];
                cur.dirty = true;
                Self::clear_wide_pair_if_split(cur, cc as i32);
                if count > 0 && cc + count - 1 < cols {
                    Self::clear_wide_pair_if_split(cur, (cc + count - 1) as i32);
                }
                cur.cells[cc..(cc + count).min(cols)].fill(blank_cell(fg, bg, 0));
            }
            b'S' => self.scroll_up(self.scroll_top, self.scroll_bottom, p0_1),
            b'T' => self.scroll_down(self.scroll_top, self.scroll_bottom, p0_1),
            b'r' => {
                let top = (p0_1 - 1).clamp(0, self.rows - 1);
                let bottom = (param(&self.csi_params, 1, self.rows) - 1).clamp(0, self.rows - 1);
                if top < bottom {
                    self.scroll_top = top;
                    self.scroll_bottom = bottom;
                    self.cursor_row = 0;
                    self.cursor_col = 0;
                    self.pending_wrap = false;
                }
            }
            b'm' => {
                vt_core::apply_sgr(
                    &self.csi_params,
                    &self.csi_colon_subparam,
                    &self.palette,
                    DEFAULT_FG,
                    DEFAULT_BG,
                    &mut self.cur_fg,
                    &mut self.cur_bg,
                    &mut self.cur_flags,
                    &mut self.cur_underline_rgb565,
                );
                self.sync_cur_extra_id();
            }
            b's' => {
                if self.is_alt() {
                    self.saved_row_alt = self.cursor_row;
                    self.saved_col_alt = self.cursor_col;
                } else {
                    self.saved_row_primary = self.cursor_row;
                    self.saved_col_primary = self.cursor_col;
                }
            }
            b'u' => {
                if self.is_alt() {
                    self.cursor_row = self.saved_row_alt.clamp(0, self.rows - 1);
                    self.cursor_col = self.saved_col_alt.clamp(0, self.cols - 1);
                } else {
                    self.cursor_row = self.saved_row_primary.clamp(0, self.rows - 1);
                    self.cursor_col = self.saved_col_primary.clamp(0, self.cols - 1);
                }
                self.pending_wrap = false;
            }
            b'n' => {
                if p0_0 == 5 {
                    reply.extend_from_slice(b"\x1b[0n");
                } else if p0_0 == 6 {
                    reply.extend_from_slice(
                        format!("\x1b[{};{}R", self.cursor_row + 1, self.cursor_col + 1).as_bytes(),
                    );
                }
            }
            b't' => {
                if p0_0 == 14 {
                    reply.extend_from_slice(
                        format!("\x1b[4;{};{}t", self.rows * self.cell_height_px, self.cols * self.cell_width_px)
                            .as_bytes(),
                    );
                } else if p0_0 == 16 {
                    reply.extend_from_slice(
                        format!("\x1b[6;{};{}t", self.cell_height_px, self.cell_width_px).as_bytes(),
                    );
                } else if p0_0 == 18 {
                    reply.extend_from_slice(format!("\x1b[8;{};{}t", self.rows, self.cols).as_bytes());
                }
            }
            b'c' => {
                if self.csi_prefix == 0 {
                    reply.extend_from_slice(b"\x1b[?62;22c");
                } else if self.csi_prefix == b'>' {
                    reply.extend_from_slice(b"\x1b[>41;350;0c");
                }
            }
            _ => {}
        }
    }

    fn format_osc_rgb(argb: u32) -> String {
        let r = (argb >> 16) & 0xFF;
        let g = (argb >> 8) & 0xFF;
        let b = argb & 0xFF;
        format!("rgb:{r:02x}{r:02x}/{g:02x}{g:02x}/{b:02x}{b:02x}")
    }

    fn parse_osc_color(spec: &str) -> Option<u32> {
        let s = spec.trim();
        if let Some(hex) = s.strip_prefix('#') {
            if !hex.is_ascii() {
                return None;
            }
            if hex.len() == 6 {
                return u32::from_str_radix(hex, 16).ok().map(|v| 0xFF000000 | v);
            }
            if hex.len() == 12 {
                let r = u32::from_str_radix(&hex[0..2], 16).ok()?;
                let g = u32::from_str_radix(&hex[4..6], 16).ok()?;
                let b = u32::from_str_radix(&hex[8..10], 16).ok()?;
                return Some(0xFF000000 | (r << 16) | (g << 8) | b);
            }
        } else if let Some(rgb) = s.strip_prefix("rgb:") {
            let mut it = rgb.split('/');
            let parse_comp = |part: &str| -> Option<u32> {
                if part.is_empty() || part.len() > 4 {
                    return None;
                }
                let v = u32::from_str_radix(part, 16).ok()?;
                Some(match part.len() {
                    1 => v * 17,
                    2 => v,
                    3 => v >> 4,
                    _ => v >> 8,
                })
            };
            let r = parse_comp(it.next()?)?;
            let g = parse_comp(it.next()?)?;
            let b = parse_comp(it.next()?)?;
            return Some(0xFF000000 | (r << 16) | (g << 8) | b);
        }
        None
    }

    fn handle_osc_complete(&mut self, reply: &mut Vec<u8>) {
        let osc_str = String::from_utf8_lossy(&self.osc_buffer).into_owned();
        if let Some(rest) = osc_str.strip_prefix("10;") {
            if rest.trim() == "?" {
                reply.extend_from_slice(
                    format!("\x1b]10;{}\x1b\\", Self::format_osc_rgb(self.default_fg)).as_bytes(),
                );
            } else if let Some(c) = Self::parse_osc_color(rest) {
                self.default_fg = c;
            }
            return;
        }
        if let Some(rest) = osc_str.strip_prefix("11;") {
            if rest.trim() == "?" {
                reply.extend_from_slice(
                    format!("\x1b]11;{}\x1b\\", Self::format_osc_rgb(self.default_bg)).as_bytes(),
                );
            } else if let Some(c) = Self::parse_osc_color(rest) {
                self.default_bg = c;
            }
            return;
        }
        if let Some(rest) = osc_str.strip_prefix("12;") {
            if rest.trim() == "?" {
                reply.extend_from_slice(
                    format!("\x1b]12;{}\x1b\\", Self::format_osc_rgb(self.cursor_color)).as_bytes(),
                );
            } else if let Some(c) = Self::parse_osc_color(rest) {
                self.cursor_color = c;
            }
            return;
        }
        if let Some(rest) = osc_str.strip_prefix("4;") {
            let mut it = rest.split(';');
            while let (Some(idx_s), Some(spec)) = (it.next(), it.next()) {
                if let Ok(idx) = idx_s.trim().parse::<usize>()
                    && idx < 256
                {
                    if spec.trim() == "?" {
                        reply.extend_from_slice(
                            format!("\x1b]4;{idx};{}\x1b\\", Self::format_osc_rgb(self.palette[idx]))
                                .as_bytes(),
                        );
                    } else if let Some(c) = Self::parse_osc_color(spec) {
                        self.palette[idx] = c;
                    }
                }
            }
            return;
        }
        if osc_str == "104" || osc_str.starts_with("104;") {
            vt_core::init_xterm_palette(&mut self.palette);
            return;
        }
        if osc_str == "110" || osc_str.starts_with("110;") {
            self.default_fg = DEFAULT_FG;
            return;
        }
        if osc_str == "111" || osc_str.starts_with("111;") {
            self.default_bg = DEFAULT_BG;
            return;
        }
        if osc_str == "112" || osc_str.starts_with("112;") {
            self.cursor_color = 0xFFFFFFFF;
            return;
        }
        if let Some(rest) = osc_str.strip_prefix("7;") {
            // OSC 7: Current Working Directory (file://host/path with %XX percent-encoding)
            if let Some(after_scheme) = rest.trim().strip_prefix("file://")
                && let Some(slash_idx) = after_scheme.find('/')
            {
                let raw_path = &after_scheme[slash_idx..];
                let mut decoded = Vec::with_capacity(raw_path.len());
                let bytes = raw_path.as_bytes();
                let mut k = 0;
                while k < bytes.len() {
                    if bytes[k] == b'%'
                        && k + 2 < bytes.len()
                        && let (Some(hi), Some(lo)) = (
                            (bytes[k + 1] as char).to_digit(16),
                            (bytes[k + 2] as char).to_digit(16),
                        )
                    {
                        decoded.push(((hi << 4) | lo) as u8);
                        k += 3;
                    } else {
                        decoded.push(bytes[k]);
                        k += 1;
                    }
                }
                if let Ok(path_str) = String::from_utf8(decoded)
                    && !path_str.is_empty()
                    && path_str.len() <= 4096
                {
                    self.cwd = path_str;
                }
            }
            return;
        }
        if let Some(rest) = osc_str.strip_prefix("133;") {
            // OSC 133: FinalTerm / Shell Integration (A=prompt start, D;code=command exit)
            let mut parts = rest.split(';');
            match parts.next().unwrap_or("") {
                "A" => {
                    let logical_row = self.scrollback.len() as i32 + self.cursor_row;
                    if self.prompt_rows.last().copied() != Some(logical_row) {
                        if self.prompt_rows.len() >= 1024 {
                            self.prompt_rows.remove(0);
                        }
                        self.prompt_rows.push(logical_row);
                    }
                }
                "D" => {
                    if let Some(code_str) = parts.next()
                        && let Ok(code) = code_str.trim().parse::<i32>()
                    {
                        self.last_exit_code = code;
                    } else {
                        self.last_exit_code = 0;
                    }
                }
                _ => {}
            }
            return;
        }
        if let Some(rest) = osc_str.strip_prefix("8;") {
            if let Some((_, uri)) = rest.split_once(';') {
                let uri = uri.trim();
                if uri.is_empty() {
                    self.cur_hyperlink_id = 0;
                } else if uri.len() <= 2048
                    && (uri.starts_with("https://")
                        || uri.starts_with("http://")
                        || uri.starts_with("file://"))
                {
                    if let Some(idx) = self.hyperlinks.iter().position(|u| u == uri) {
                        self.cur_hyperlink_id = (idx + 1) as u16;
                    } else if self.hyperlinks.len() < 4096 {
                        self.hyperlinks.push(uri.to_string());
                        self.cur_hyperlink_id = self.hyperlinks.len() as u16;
                    }
                }
                self.sync_cur_extra_id();
            }
            return;
        }
        let (kind, payload) = vt_core::parse_osc_sequence(&osc_str);
        if kind == 1 {
            self.window_title = payload;
            self.title_changed = true;
        } else if kind == 2 && !payload.is_empty() {
            self.osc52_clipboard = payload;
            self.osc52_changed = true;
        }
    }


/// Counts leading printable ASCII bytes (`0x20..=0x7E`) using ARM64 NEON (16 bytes/step)
/// or 64-bit SWAR (8 bytes/step) on non-ARM64 hosts.
#[inline(always)]
fn count_printable_ascii(bytes: &[u8]) -> usize {
    let len = bytes.len();
    let mut i = 0usize;

    std::cfg_select! {
        target_arch = "aarch64" => {
            use std::arch::aarch64::{vandq_u8, vcgeq_u8, vcleq_u8, vdupq_n_u8, vld1q_u8, vminvq_u8};
            unsafe {
                let lo = vdupq_n_u8(0x20);
                let hi = vdupq_n_u8(0x7E);
                while i + 16 <= len {
                    let v = vld1q_u8(bytes.as_ptr().add(i));
                    let ok = vandq_u8(vcgeq_u8(v, lo), vcleq_u8(v, hi));
                    if vminvq_u8(ok) == 0xFF {
                        i += 16;
                    } else {
                        break;
                    }
                }
            }
        }
        _ => {
            while i + 8 <= len {
                let Ok(arr) = <[u8; 8]>::try_from(&bytes[i..i + 8]) else { break };
                let word = u64::from_ne_bytes(arr);
                // Check high bit clear (< 0x80), >= 0x20, and != 0x7F across all 8 lanes in parallel
                let has_high = word & 0x8080_8080_8080_8080;
                let below_space = word.wrapping_sub(0x2020_2020_2020_2020) & !word & 0x8080_8080_8080_8080;
                let is_del = (word ^ 0x7F7F_7F7F_7F7F_7F7F)
                    .wrapping_sub(0x0101_0101_0101_0101)
                    & !(word ^ 0x7F7F_7F7F_7F7F_7F7F)
                    & 0x8080_8080_8080_8080;
                if (has_high | below_space | is_del) == 0 {
                    i += 8;
                } else {
                    break;
                }
            }
        }
    }

    while i < len && (0x20..=0x7E).contains(&bytes[i]) {
        i += 1;
    }
    i
}

/// Counts leading non-control OSC/DCS/APC payload bytes (excluding BEL `0x07`, CAN `0x18`,
/// SUB `0x1A`, ESC `0x1B`) using ARM64 NEON (16 bytes/step) or 64-bit SWAR (8 bytes/step).
#[inline(always)]
fn count_osc_body_bytes(bytes: &[u8]) -> usize {
    let len = bytes.len();
    let mut i = 0usize;

    std::cfg_select! {
        target_arch = "aarch64" => {
            use std::arch::aarch64::{vceqq_u8, vdupq_n_u8, vld1q_u8, vmaxvq_u8, vorrq_u8};
            unsafe {
                let bel = vdupq_n_u8(0x07);
                let can = vdupq_n_u8(0x18);
                let sub = vdupq_n_u8(0x1A);
                let esc = vdupq_n_u8(0x1B);
                while i + 16 <= len {
                    let v = vld1q_u8(bytes.as_ptr().add(i));
                    let m1 = vorrq_u8(vceqq_u8(v, bel), vceqq_u8(v, esc));
                    let m2 = vorrq_u8(vceqq_u8(v, can), vceqq_u8(v, sub));
                    if vmaxvq_u8(vorrq_u8(m1, m2)) == 0 {
                        i += 16;
                    } else {
                        break;
                    }
                }
            }
        }
        _ => {
            #[inline(always)]
            fn has_byte(word: u64, needle: u8) -> bool {
                let x = word ^ (needle as u64).wrapping_mul(0x0101_0101_0101_0101);
                ((x.wrapping_sub(0x0101_0101_0101_0101)) & !x & 0x8080_8080_8080_8080) != 0
            }
            while i + 8 <= len {
                let Ok(arr) = <[u8; 8]>::try_from(&bytes[i..i + 8]) else { break };
                let word = u64::from_ne_bytes(arr);
                if !has_byte(word, 0x07)
                    && !has_byte(word, 0x1B)
                    && !has_byte(word, 0x18)
                    && !has_byte(word, 0x1A)
                {
                    i += 8;
                } else {
                    break;
                }
            }
        }
    }

    while i < len && !matches!(bytes[i], 0x07 | 0x18 | 0x1A | 0x1B) {
        i += 1;
    }
    i
}

    pub fn process_stream(&mut self, data: &[u8]) -> Vec<u8> {
        self.pre_delete_count = 0;
        let mut reply = Vec::new();
        let mut i = 0usize;
        let len = data.len();

        while i < len {
            if self.state == ParserState::Normal && self.utf8_bytes_needed == 0 {
                // SIMD/SWAR bulk printable ASCII run with hoisted row & cell template
                if i < len && !self.pending_wrap && self.cursor_col + 1 < self.cols {
                    let avail_cols = (self.cols - 1 - self.cursor_col) as usize;
                    let max_run = (len - i).min(avail_cols);
                    let run = Self::count_printable_ascii(&data[i..i + max_run]);
                    if run > 0 {
                        let cr = self.cursor_row as usize;
                        let start_cc = self.cursor_col as usize;
                        let (fg, bg, fl, ex) =
                            (self.cur_fg, self.cur_bg, self.cur_flags, self.cur_extra_id);
                        let row = &mut self.active_grid_mut()[cr];
                        row.dirty = true;
                        Self::clear_wide_pair_if_split(row, start_cc as i32);
                        if run > 1 {
                            Self::clear_wide_pair_if_split(row, (start_cc + run - 1) as i32);
                        }
                        let dst = &mut row.cells[start_cc..start_cc + run];
                        let src = &data[i..i + run];
                        for (cell, &b) in dst.iter_mut().zip(src.iter()) {
                            *cell = VtCell {
                                codepoint: b as u32,
                                fg,
                                bg,
                                flags: fl,
                                extra_id: ex,
                            };
                        }
                        self.cursor_col += run as i32;
                        i += run;
                    }
                }
                if i >= len {
                    break;
                }
                let b = data[i];
                if (0x20..=0x7E).contains(&b) {
                    self.emit_codepoint(b as u32);
                    i += 1;
                    continue;
                } else if b < 0x20 || b == 0x7F {
                    if b != 0x7F {
                        self.handle_control_char(b);
                    }
                    i += 1;
                    continue;
                }
            }

            let b = data[i];
            i += 1;

            if self.state == ParserState::Normal {
                if (b & 0x80) == 0 {
                    self.utf8_bytes_needed = 0;
                    if b < 0x20 {
                        self.handle_control_char(b);
                    } else if b < 0x7F {
                        self.emit_codepoint(b as u32);
                    }
                } else if (b & 0xC0) == 0x80 {
                    if self.utf8_bytes_needed > 0 {
                        self.utf8_codepoint = (self.utf8_codepoint << 6) | ((b & 0x3F) as u32);
                        self.utf8_bytes_needed -= 1;
                        if self.utf8_bytes_needed == 0 {
                            let cp = self.utf8_codepoint;
                            self.emit_codepoint(cp);
                        }
                    }
                } else if (b & 0xE0) == 0xC0 {
                    self.utf8_codepoint = (b & 0x1F) as u32;
                    self.utf8_bytes_needed = 1;
                } else if (b & 0xF0) == 0xE0 {
                    self.utf8_codepoint = (b & 0x0F) as u32;
                    self.utf8_bytes_needed = 2;
                } else if (b & 0xF8) == 0xF0 {
                    self.utf8_codepoint = (b & 0x07) as u32;
                    self.utf8_bytes_needed = 3;
                } else {
                    self.utf8_bytes_needed = 0;
                }
                continue;
            }

            match self.state {
                ParserState::Esc => {
                    if b == b'[' {
                        self.state = ParserState::Csi;
                        self.csi_prefix = 0;
                        self.csi_intermediate = 0;
                        self.csi_params.clear();
                        self.csi_colon_subparam.clear();
                        self.next_param_is_sub = false;
                        self.cur_param = -1;
                    } else if b == b']' {
                        self.state = ParserState::Osc;
                        self.osc_buffer.clear();
                    } else if b == b'P' {
                        self.state = ParserState::Dcs;
                    } else if matches!(b, b'_' | b'^' | b'X') {
                        self.state = ParserState::Apc;
                    } else if matches!(b, b'(' | b')' | b'*' | b'+') {
                        self.charset_target = b;
                        self.state = ParserState::Charset;
                    } else {
                        match b {
                            b'7' => {
                                if self.is_alt() {
                                    self.saved_row_alt = self.cursor_row;
                                    self.saved_col_alt = self.cursor_col;
                                } else {
                                    self.saved_row_primary = self.cursor_row;
                                    self.saved_col_primary = self.cursor_col;
                                }
                                self.saved_fg = self.cur_fg;
                                self.saved_bg = self.cur_bg;
                                self.saved_flags = self.cur_flags;
                                self.saved_underline_rgb565 = self.cur_underline_rgb565;
                            }
                            b'8' => {
                                if self.is_alt() {
                                    self.cursor_row = self.saved_row_alt.clamp(0, self.rows - 1);
                                    self.cursor_col = self.saved_col_alt.clamp(0, self.cols - 1);
                                } else {
                                    self.cursor_row = self.saved_row_primary.clamp(0, self.rows - 1);
                                    self.cursor_col = self.saved_col_primary.clamp(0, self.cols - 1);
                                }
                                self.cur_fg = self.saved_fg;
                                self.cur_bg = self.saved_bg;
                                self.cur_flags = self.saved_flags;
                                self.cur_underline_rgb565 = self.saved_underline_rgb565;
                                self.sync_cur_extra_id();
                                self.pending_wrap = false;
                            }
                            b'D' => self.line_feed(),
                            b'E' => {
                                self.cursor_col = 0;
                                self.line_feed();
                            }
                            b'M' => self.reverse_index(),
                            b'c' => self.reset(),
                            _ => {}
                        }
                        self.state = ParserState::Normal;
                    }
                }
                ParserState::Charset => {
                    if self.charset_target == b'(' {
                        self.g0_line_drawing = b == b'0';
                    } else if self.charset_target == b')' {
                        self.g1_line_drawing = b == b'0';
                    }
                    self.state = ParserState::Normal;
                }
                ParserState::Csi => {
                    if b == 0x1B {
                        self.state = ParserState::Esc;
                    } else if b.is_ascii_digit() {
                        let mut cur = self.cur_param.max(0);
                        if cur < 65535 {
                            cur = (cur * 10 + (b - b'0') as i32).min(65535);
                        }
                        self.cur_param = cur;
                    } else if b == b';' || b == b':' {
                        if self.csi_params.len() < 32 {
                            self.csi_params.push(self.cur_param.max(0));
                            self.csi_colon_subparam.push(if self.next_param_is_sub { 1 } else { 0 });
                        }
                        self.next_param_is_sub = b == b':';
                        self.cur_param = -1;
                    } else if (b'<'..=b'?').contains(&b) {
                        self.csi_prefix = b;
                    } else if (0x20..=0x2F).contains(&b) {
                        self.csi_intermediate = b;
                    } else if (0x40..=0x7E).contains(&b) {
                        self.dispatch_csi(b, &mut reply);
                        self.state = ParserState::Normal;
                    } else if b < 0x20 {
                        self.handle_control_char(b);
                    }
                }
                ParserState::Osc => {
                    if b == 0x07 {
                        self.handle_osc_complete(&mut reply);
                        self.state = ParserState::Normal;
                    } else if b == 0x1B {
                        self.state = ParserState::OscEsc;
                    } else {
                        if self.osc_buffer.len() < 131_072 {
                            self.osc_buffer.push(b);
                        }
                        if i < len {
                            let run = Self::count_osc_body_bytes(&data[i..]);
                            if run > 0 {
                                let rem = 131_072usize.saturating_sub(self.osc_buffer.len());
                                if rem > 0 {
                                    let take = run.min(rem);
                                    self.osc_buffer.extend_from_slice(&data[i..i + take]);
                                }
                                i += run;
                            }
                        }
                    }
                }
                ParserState::OscEsc => {
                    if b == b'\\' || b == 0x07 {
                        self.handle_osc_complete(&mut reply);
                        self.state = ParserState::Normal;
                    } else {
                        self.state = ParserState::Osc;
                    }
                }
                ParserState::Dcs => {
                    if b == 0x1B {
                        self.state = ParserState::DcsEsc;
                    } else if b == 0x18 || b == 0x1A {
                        self.state = ParserState::Normal;
                    } else if i < len {
                        i += Self::count_osc_body_bytes(&data[i..]);
                    }
                }
                ParserState::DcsEsc => {
                    if b == b'\\' {
                        self.state = ParserState::Normal;
                    } else if b != 0x1B {
                        self.state = ParserState::Dcs;
                    }
                }
                ParserState::Apc => {
                    if b == 0x1B {
                        self.state = ParserState::ApcEsc;
                    } else if b == 0x07 || b == 0x18 || b == 0x1A {
                        self.state = ParserState::Normal;
                    } else if i < len {
                        i += Self::count_osc_body_bytes(&data[i..]);
                    }
                }
                ParserState::ApcEsc => {
                    if b == b'\\' {
                        self.state = ParserState::Normal;
                    } else if b != 0x1B {
                        self.state = ParserState::Apc;
                    }
                }
                ParserState::Normal => {}
            }
        }

        if (self.modes & MODE_SYNC_OUTPUT) == 0 {
            self.frame_dirty = true;
        }
        reply
    }

    pub fn select_visible_page(&mut self, scroll_offset: i32) {
        let max_sb = if self.is_alt() { 0 } else { self.scrollback.len() as i32 };
        let clamped_offset = if self.is_alt() { 0 } else { scroll_offset.clamp(0, max_sb) };
        self.sel_active = true;
        self.sel_y1 = -clamped_offset;
        self.sel_x1 = 0;
        self.sel_y2 = self.rows - 1 - clamped_offset;
        self.sel_x2 = self.cols - 1;
        self.drag_handle = 0;
        self.mark_all_dirty();
    }

    pub fn get_transcript_text(&self) -> String {
        let sb_count = self.get_scrollback_count();
        let mut out = String::with_capacity(16384);
        for i in (-sb_count)..self.rows {
            let row = self.get_row_by_logical_y(i);
            let mut last_non_space: i32 = -1;
            for c in (0..row.cells.len()).rev() {
                if row.cells[c].codepoint != ' ' as u32 && (row.cells[c].flags & FLAG_WIDE_TRAIL) == 0 {
                    last_non_space = c as i32;
                    break;
                }
            }
            for c in 0..=last_non_space {
                let cell = &row.cells[c as usize];
                if (cell.flags & FLAG_WIDE_TRAIL) != 0 {
                    continue;
                }
                if let Some(ch) = char::from_u32(cell.codepoint) {
                    out.push(ch);
                }
            }
            if !row.wrapped && i < self.rows - 1 {
                out.push('\n');
            }
        }
        out
    }

    pub fn set_max_scrollback(&mut self, max_lines: i32) {
        let clamped = if max_lines <= 0 || max_lines >= 1_000_000 {
            2_000_000usize
        } else {
            max_lines.clamp(500, 1_000_000) as usize
        };
        while self.scrollback.len() > clamped {
            if let Some(evicted) = self.scrollback.pop_front() {
                self.recycle_row(evicted);
            }
        }
        self.max_scrollback = clamped;
    }

    pub fn clear_sync_output(&mut self) {
        self.modes &= !MODE_SYNC_OUTPUT;
        self.frame_dirty = true;
    }

    /// Case-insensitive substring search across scrollback and active screen.
    /// Returns matches newest-first as `(logical_row, start_col, match_len)`.
    pub fn search_text(&self, query: &str, max_matches: usize) -> Vec<(i32, i32, i32)> {
        let q: Vec<char> = query.chars().flat_map(|c| c.to_lowercase()).collect();
        if q.is_empty() || max_matches == 0 {
            return Vec::new();
        }
        let sb_count = self.get_scrollback_count();
        let mut results = Vec::new();
        let mut row_chars: Vec<char> = Vec::with_capacity(self.cols as usize);
        let mut row_cols: Vec<i32> = Vec::with_capacity(self.cols as usize);

        for logical_y in ((-sb_count)..self.rows).rev() {
            let row = self.get_row_by_logical_y(logical_y);
            row_chars.clear();
            row_cols.clear();
            for (c_idx, cell) in row.cells.iter().enumerate() {
                if (cell.flags & FLAG_WIDE_TRAIL) != 0 {
                    continue;
                }
                let ch = char::from_u32(cell.codepoint).unwrap_or(' ');
                for lc in ch.to_lowercase() {
                    row_chars.push(lc);
                    row_cols.push(c_idx as i32);
                }
            }
            if row_chars.len() < q.len() {
                continue;
            }
            let mut pos = row_chars.len() - q.len();
            loop {
                if row_chars[pos..pos + q.len()] == q[..] {
                    let start_col = row_cols[pos];
                    let end_col = row_cols[pos + q.len() - 1];
                    let span = (end_col - start_col + 1).max(1);
                    results.push((logical_y, start_col, span));
                    if results.len() >= max_matches {
                        return results;
                    }
                    if pos < q.len() {
                        break;
                    }
                    pos -= q.len();
                } else {
                    if pos == 0 {
                        break;
                    }
                    pos -= 1;
                }
            }
        }
        results
    }

    /// Extracts an `http://` or `https://` URL covering `(scroll_offset, screen_row, col)`,
    /// automatically joining soft-wrapped continuation rows and stripping trailing punctuation.
    pub fn url_at_cell(&self, scroll_offset: i32, screen_row: i32, col: i32) -> Option<String> {
        if screen_row < 0 || screen_row >= self.rows || col < 0 || col >= self.cols {
            return None;
        }
        let sb_count = self.get_scrollback_count();
        let clamped_off = if self.is_alt() { 0 } else { scroll_offset.clamp(0, sb_count) };
        let target_y = screen_row - clamped_off;
        let target_row = self.get_row_by_logical_y(target_y);
        if let Some(cell) = target_row.cells.get(col as usize)
            && cell.extra_id > 0
            && let Some(ex) = self.cell_extras.get((cell.extra_id - 1) as usize)
            && ex.hyperlink_id > 0
            && let Some(uri) = self.hyperlinks.get((ex.hyperlink_id - 1) as usize)
        {
            return Some(uri.clone());
        }

        // Walk back to first row of a soft-wrapped line (up to 4 rows)
        let mut start_y = target_y;
        let mut steps = 0;
        while start_y > -sb_count && steps < 4 {
            let prev = self.get_row_by_logical_y(start_y - 1);
            if !prev.wrapped {
                break;
            }
            start_y -= 1;
            steps += 1;
        }

        // Walk forward through wrapped continuation rows (up to 8 rows total)
        let mut full = String::new();
        let mut target_byte_idx: Option<usize> = None;
        let mut y = start_y;
        let max_y = (start_y + 8).min(self.rows);
        while y < max_y {
            let row = self.get_row_by_logical_y(y);
            for (c_idx, cell) in row.cells.iter().enumerate() {
                if y == target_y && c_idx as i32 == col {
                    target_byte_idx = Some(full.len());
                }
                if (cell.flags & FLAG_WIDE_TRAIL) != 0 {
                    continue;
                }
                let ch = char::from_u32(cell.codepoint).unwrap_or(' ');
                full.push(ch);
            }
            if !row.wrapped {
                break;
            }
            y += 1;
        }

        let hit = target_byte_idx?;
        if hit >= full.len() {
            return None;
        }

        // Scan all http:// and https:// tokens in `full`
        let bytes = full.as_bytes();
        let mut scan = 0usize;
        while scan < bytes.len() {
            let rest = &full[scan..];
            let rel = match (rest.find("https://"), rest.find("http://")) {
                (Some(a), Some(b)) => a.min(b),
                (Some(a), None) => a,
                (None, Some(b)) => b,
                (None, None) => break,
            };
            let url_start = scan + rel;
            let mut url_end = url_start;
            while url_end < bytes.len() {
                let b = bytes[url_end];
                if b <= 0x20 || b == b'<' || b == b'>' || b == b'"' || b == b'\'' || b == b'`' {
                    break;
                }
                url_end += 1;
            }
            // Strip common trailing punctuation not part of URLs
            while url_end > url_start {
                let last = bytes[url_end - 1];
                if matches!(last, b'.' | b',' | b';' | b':' | b'!' | b'?' | b')' | b']' | b'}') {
                    url_end -= 1;
                } else {
                    break;
                }
            }
            if hit >= url_start && hit < url_end && url_end - url_start >= 10 {
                return Some(full[url_start..url_end].to_string());
            }
            scan = url_end.max(url_start + 1);
        }
        None
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::vt_core::{FLAG_BOLD, FLAG_ITALIC, FLAG_UNDERLINE};

    fn row_text(vt: &VtEngine, logical_y: i32) -> String {
        let r = vt.get_row_by_logical_y(logical_y);
        let mut s = String::new();
        for c in &r.cells {
            if (c.flags & FLAG_WIDE_TRAIL) != 0 {
                continue;
            }
            if let Some(ch) = char::from_u32(c.codepoint) {
                s.push(ch);
            }
        }
        s.trim_end().to_string()
    }

    #[test]
    fn ascii_and_cursor_positioning() {
        let mut vt = VtEngine::new(5, 20, 100, 0);
        vt.process_stream(b"Hello\r\nWorld\x1b[1;7HMTermux");
        assert_eq!(row_text(&vt, 0), "Hello MTermux");
        assert_eq!(row_text(&vt, 1), "World");
        assert_eq!(vt.cursor_row, 0);
        assert_eq!(vt.cursor_col, 13);
    }

    #[test]
    fn wide_cjk_and_emoji_overwrite() {
        let mut vt = VtEngine::new(4, 10, 100, 0);
        vt.process_stream("A界B🚀C".as_bytes());
        assert_eq!(row_text(&vt, 0), "A界B🚀C");
        assert_eq!(vt.cursor_col, 7);
        // Overwrite trailing half of wide char '界' at col 2
        vt.process_stream(b"\x1b[1;3HX");
        let r = vt.get_row_by_logical_y(0);
        assert_eq!(r.cells[1].codepoint, ' ' as u32);
        assert_eq!(r.cells[2].codepoint, 'X' as u32);
    }

    #[test]
    fn scrollback_and_resize_preserve_lines() {
        let mut vt = VtEngine::new(3, 12, 50, 0);
        for i in 0..8 {
            vt.process_stream(format!("line_{}\r\n", i).as_bytes());
        }
        assert!(vt.get_scrollback_count() >= 5);
        assert_eq!(row_text(&vt, -1), "line_5");
        vt.resize(4, 16, 16, 32);
        assert_eq!(vt.rows, 4);
        assert_eq!(vt.cols, 16);
        let tr = vt.get_transcript_text();
        assert!(tr.contains("line_0"));
        assert!(tr.contains("line_7"));
    }

    #[test]
    fn alternate_screen_buffer_isolation() {
        let mut vt = VtEngine::new(4, 16, 100, 0);
        vt.process_stream(b"PRIMARY_TEXT");
        vt.process_stream(b"\x1b[?1049hALT_SCREEN_VIM");
        assert!(vt.is_alt());
        assert_eq!(row_text(&vt, 0), "ALT_SCREEN_VIM");
        vt.process_stream(b"\x1b[?1049l");
        assert!(!vt.is_alt());
        assert_eq!(row_text(&vt, 0), "PRIMARY_TEXT");
    }

    #[test]
    fn sgr_truecolor_and_256_color_and_attributes() {
        let mut vt = VtEngine::new(3, 20, 100, 0);
        vt.process_stream(b"\x1b[1;3;4;38;2;18;52;86;48;5;196mZ\x1b[0m");
        let cell = vt.get_row_by_logical_y(0).cells[0];
        assert_eq!(cell.codepoint, 'Z' as u32);
        assert_eq!(cell.fg, 0xFF123456);
        assert_ne!(cell.bg, 0);
        assert_ne!(cell.flags & FLAG_BOLD, 0);
        assert_ne!(cell.flags & FLAG_ITALIC, 0);
        assert_ne!(cell.flags & FLAG_UNDERLINE, 0);
    }

    #[test]
    fn split_utf8_and_csi_across_chunks() {
        let mut vt = VtEngine::new(4, 20, 100, 0);
        // Cyrillic 'П' is [0xD0, 0x9F]; split across two process_stream calls
        vt.process_stream(&[0xD0]);
        vt.process_stream(&[0x9F, 0x1b]);
        vt.process_stream(b"[1;5HOK");
        assert_eq!(row_text(&vt, 0), "П   OK");
    }

    #[test]
    fn osc_title_and_osc52_clipboard() {
        let mut vt = VtEngine::new(4, 20, 100, 0);
        // "hello" in base64 = "aGVsbG8="
        vt.process_stream(b"\x1b]0;MyTerm\x07\x1b]52;c;aGVsbG8=\x07");
        assert_eq!(vt.window_title, "MyTerm");
        assert!(vt.title_changed);
        assert_eq!(vt.consume_osc52_clipboard().as_deref(), Some("hello"));
        assert_eq!(vt.consume_osc52_clipboard(), None);
    }

    #[test]
    fn search_text_across_scrollback_and_screen() {
        let mut vt = VtEngine::new(3, 24, 100, 0);
        vt.process_stream(b"alpha error one\r\n");
        vt.process_stream(b"normal line\r\n");
        vt.process_stream(b"second ERROR here\r\n");
        vt.process_stream(b"tail Error final");
        let hits = vt.search_text("error", 10);
        assert_eq!(hits.len(), 3);
        // Newest-first order
        assert!(hits[0].0 > hits[1].0 && hits[1].0 > hits[2].0);
        assert_eq!(hits[0].2, 5);
    }

    #[test]
    fn url_detection_with_trailing_punctuation() {
        let mut vt = VtEngine::new(4, 60, 100, 0);
        vt.process_stream(b"Visit (https://github.com/rust-lang/rust). Thanks!");
        // Col 10 is inside "https://github.com/rust-lang/rust"
        let url = vt.url_at_cell(0, 0, 10);
        assert_eq!(url.as_deref(), Some("https://github.com/rust-lang/rust"));
        // Col 0 is "Visit", not a URL
        assert_eq!(vt.url_at_cell(0, 0, 0), None);
    }

    #[test]
    fn selection_visible_page_and_clear() {
        let mut vt = VtEngine::new(3, 12, 100, 0);
        vt.process_stream(b"row1\r\nrow2\r\nrow3");
        vt.select_visible_page(0);
        assert!(vt.sel_active);
        let sel = vt.extract_selected_text();
        assert!(sel.contains("row1"));
        assert!(sel.contains("row3"));
        vt.stop_selection();
        assert!(!vt.sel_active);
    }

    #[test]
    fn osc8_hyperlinks_stored_and_resolved() {
        let mut vt = VtEngine::new(4, 40, 100, 0);
        vt.process_stream(b"See \x1b]8;;https://rust-lang.org/\x07Rust\x1b]8;;\x07 now");
        assert_eq!(vt.url_at_cell(0, 0, 4).as_deref(), Some("https://rust-lang.org/"));
        assert_eq!(vt.url_at_cell(0, 0, 7).as_deref(), Some("https://rust-lang.org/"));
        assert_eq!(vt.url_at_cell(0, 0, 0), None);
        assert_eq!(vt.url_at_cell(0, 0, 9), None);
    }

    #[test]
    fn simd_swar_printable_ascii_scanner_edges() {
        assert_eq!(VtEngine::count_printable_ascii(b""), 0);
        assert_eq!(VtEngine::count_printable_ascii(b"Hello, MTermux 1234567890!@#$%^&*()_+-="), 39);
        assert_eq!(VtEngine::count_printable_ascii(b"0123456789abcdef[31m"), 16);
        assert_eq!(VtEngine::count_printable_ascii(b"0123456789abcde"), 15);
        assert_eq!(VtEngine::count_printable_ascii(b"01234567rest"), 8);
        assert_eq!(VtEngine::count_printable_ascii("0123456789Привет".as_bytes()), 10);

        // Exhaustive parity across lengths 0..=40 and every byte 0x00..=0xFF
        for stop_pos in 0..=40usize {
            for stop_byte in 0u8..=255u8 {
                if (0x20..=0x7E).contains(&stop_byte) {
                    continue;
                }
                let mut buf = vec![b'A'; stop_pos + 17];
                buf[stop_pos] = stop_byte;
                assert_eq!(VtEngine::count_printable_ascii(&buf), stop_pos);
            }
        }
    }

    #[test]
    fn osc_body_simd_swar_scanner_parity() {
        assert_eq!(VtEngine::count_osc_body_bytes(b""), 0);
        assert_eq!(VtEngine::count_osc_body_bytes(b"0;MTermux Title\x07rest"), 15);
        assert_eq!(VtEngine::count_osc_body_bytes(b"52;c;SGVsbG8gd29ybGQ=\x1b\\"), 21);
        for stop_pos in 0..=36usize {
            for &term in &[0x07u8, 0x18, 0x1A, 0x1B] {
                let mut buf = vec![b'x'; stop_pos + 19];
                buf[stop_pos] = term;
                assert_eq!(VtEngine::count_osc_body_bytes(&buf), stop_pos);
            }
        }
    }

    #[test]
    fn row_pool_recycles_evicted_scrollback_rows() {
        let mut vt = VtEngine::new(6, 20, 100, 0);
        for i in 0..160 {
            let line = format!("line-{i:03}\r\n");
            let _ = vt.process_stream(line.as_bytes());
        }
        assert_eq!(vt.get_scrollback_count(), 100);
        // Pool was populated when scrollback hit max_scrollback and immediately reused on scroll_up
        assert!(vt.row_pool.len() <= VtEngine::MAX_ROW_POOL);
        let text = vt.get_transcript_text();
        assert!(text.contains("line-159"));
        assert!(!text.contains("line-000"));
        // Verify scroll_down works without panicking or losing grid height
        let _ = vt.process_stream(b"\x1b[2T");
        assert_eq!(vt.rows, 6);
    }

    #[test]
    fn sgr_58_59_underline_color_and_pack_row() {
        let mut vt = VtEngine::new(4, 20, 100, 0);
        vt.process_stream(b"\x1b[4:3;58:2::255:64:32mERR\x1b[59mOK");
        let mut bg = [0i32; 32 * 3];
        let mut gl = [0i32; 32 * 4];
        let packed = vt.pack_row_render(0, 0, &mut bg, &mut gl);
        let gl_count = (packed & 0xFFFF) as usize;
        assert_eq!(gl_count, 5);
        // 'E' has undercurl + underline color flag + non-zero RGB565 in upper 16 bits
        let flags_e = gl[3];
        assert_ne!(flags_e & (vt_core::FLAG_UNDERCURL as i32), 0);
        assert_ne!(flags_e & (vt_core::FLAG_UNDERLINE_COLOR as i32), 0);
        let rgb565 = ((flags_e as u32) >> 16) as u16;
        assert_eq!(rgb565, vt_core::argb_to_rgb565(0xFFFF_4020));
        // 'O' after SGR 59 has no underline color flag
        let flags_o = gl[3 * 4 + 3];
        assert_eq!(flags_o & (vt_core::FLAG_UNDERLINE_COLOR as i32), 0);
    }

    #[test]
    fn kitty_keyboard_protocol_push_query_pop_and_dec2026() {
        let mut vt = VtEngine::new(4, 20, 100, 0);
        assert_eq!(vt.kitty_keyboard_flags(), 0);
        // Push flags = 1 (disambiguate) and query
        let dec = vt.process_stream(b"\x1b[>1u\x1b[?u");
        assert_eq!(vt.kitty_keyboard_flags(), 1);
        assert_eq!(dec, b"\x1b[?1u");
        // Push flags = 3, pop 1 -> back to 1
        vt.process_stream(b"\x1b[>3u");
        assert_eq!(vt.kitty_keyboard_flags(), 3);
        vt.process_stream(b"\x1b[<1u");
        assert_eq!(vt.kitty_keyboard_flags(), 1);
        // DEC 2026 Synchronized Output suppresses dirty until reset
        vt.consume_frame_dirty();
        vt.process_stream(b"\x1b[?2026hhello");
        assert_ne!(vt.modes & MODE_SYNC_OUTPUT, 0);
        assert!(!vt.consume_frame_dirty());
        vt.process_stream(b"\x1b[?2026l");
        assert_eq!(vt.modes & MODE_SYNC_OUTPUT, 0);
        assert!(vt.consume_frame_dirty());
    }

    #[test]
    fn vtcell_is_16_bytes_and_osc7_osc133_work() {
        assert_eq!(std::mem::size_of::<VtCell>(), 16);
        let mut vt = VtEngine::new(6, 40, 100, 0);
        vt.process_stream(b"\x1b]7;file://localhost/data/data/com.mtermux/my%20dir\x07");
        assert_eq!(vt.get_cwd(), "/data/data/com.mtermux/my dir");
        vt.process_stream(b"\x1b]133;A\x07$ ls\r\nfile1\r\n\x1b]133;D;0\x07\x1b]133;A\x07$ false\r\n\x1b]133;D;1\x07");
        assert_eq!(vt.last_exit_code(), 1);
        assert_eq!(vt.find_prompt_row(3, -1), 2);
        assert_eq!(vt.find_prompt_row(2, -1), 0);
        assert_eq!(vt.find_prompt_row(0, 1), 2);
    }

    #[test]
    fn fuzz_vt_engine_never_panics_on_hostile_streams_and_resizes() {
        let mut vt = VtEngine::new(24, 80, 2000, 0);
        let hostile: &[&[u8]] = &[
            b"\x1b]4;0;#\xf0\x9f\x98\x80\xf0\x9f\x98\x80\xf0\x9f\x98\x80\x07",
            b"\x1b]10;#123456789012\x1b\\",
            b"\x1b]11;?\x07\x1b]12;?\x07\x1b]104\x07\x1b]110\x07",
            b"\x1b[999999999;999999999H\x1b[999999999@\x1b[999999999P\x1b[999999999X",
            b"\x1b[?1049h\x1b[1;1r\x1b[9999S\x1b[9999T\x1b[?1049l",
            b"\x1bP+q544e\x1b\\\x1b_Gi=1;AAAA\x1b\\\x1b^PM\x1b\\\x1bXSOS\x1b\\",
            b"\x1b(0lqqqk\x0ex\x0f\x1b(B\xf0\x9f\x9a\x80\xff\xfe\x80\xc0\xaf",
            b"https://example.com/path?a=1&b=2 \x1b[9999b",
        ];
        for seq in hostile {
            let _ = vt.process_stream(seq);
        }

        // Deterministic xorshift64 stream of 65,536 bytes + interleaved resizes & queries
        let mut seed: u64 = 0xDEAD_BEEF_CAFE_BABE;
        let mut chunk = [0u8; 256];
        for round in 0..256 {
            for b in &mut chunk {
                seed ^= seed << 13;
                seed ^= seed >> 7;
                seed ^= seed << 17;
                *b = (seed & 0xFF) as u8;
            }
            let _ = vt.process_stream(&chunk);
            if round % 16 == 0 {
                let r = ((seed % 60) + 1) as i32;
                let c = (((seed >> 8) % 140) + 1) as i32;
                vt.resize(r, c, 12, 24);
                vt.start_selection_at(0, 0, 0);
                let _ = vt.extract_selected_text();
                let _ = vt.search_text("http", 10);
                let _ = vt.url_at_cell(0, 0, 0);
                vt.stop_selection();
            }
        }
        let _ = vt.get_transcript_text();
    }
}
