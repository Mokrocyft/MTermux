//! Pure Rust VT100/ANSI SGR, 256-Color Palette, OSC 0/2/52/777 Security Parser,
//! and ColorOS 17 Lollipop Text-Selection Geometry Engine.

use crate::vt_helpers;

// Must match cell style bit positions in app/src/main/cpp/termux_core.cpp
// (bits 8 and 9 are reserved for FLAG_WIDE_LEAD and FLAG_WIDE_TRAIL).
pub const FLAG_BOLD: u16 = 1 << 0;
pub const FLAG_DIM: u16 = 1 << 1;
pub const FLAG_ITALIC: u16 = 1 << 2;
pub const FLAG_UNDERLINE: u16 = 1 << 3;
pub const FLAG_BLINK: u16 = 1 << 4;
pub const FLAG_INVERSE: u16 = 1 << 5;
pub const FLAG_INVISIBLE: u16 = 1 << 6;
pub const FLAG_STRIKETHROUGH: u16 = 1 << 7;
pub const FLAG_UNDERCURL: u16 = 1 << 10;
pub const FLAG_DOUBLE_UNDERLINE: u16 = 1 << 11;

/// Initializes the 256-color xterm palette (OneDark-inspired base16 + 6x6x6 cube + 24 grayscale).
pub fn init_xterm_palette(palette: &mut [u32; 256]) {
    const BASE16: [u32; 16] = [
        0xFF00_0000, 0xFFE0_6C75, 0xFF98_C379, 0xFFE5_C07B,
        0xFF61_AFEF, 0xFFC6_78DD, 0xFF56_B6C2, 0xFFAB_B2BF,
        0xFF5C_6370, 0xFFFF_7A85, 0xFFB5_E890, 0xFFFF_D68A,
        0xFF82_C8FF, 0xFFDE_98F5, 0xFF70_D6E3, 0xFFFF_FFFF,
    ];
    palette[..16].copy_from_slice(&BASE16);

    const CUBE: [u8; 6] = [0, 95, 135, 175, 215, 255];
    for i in 0..216usize {
        let r = CUBE[(i / 36) % 6] as u32;
        let g = CUBE[(i / 6) % 6] as u32;
        let b = CUBE[i % 6] as u32;
        palette[16 + i] = 0xFF00_0000 | (r << 16) | (g << 8) | b;
    }

    for i in 0..24usize {
        let v = (8 + i * 10) as u32;
        palette[232 + i] = 0xFF00_0000 | (v << 16) | (v << 8) | v;
    }
}

/// Applies VT100/ANSI SGR attributes (0..=107, colon subparams for undercurl/double-underline,
/// 256-color `38;5;n`/`48;5;n`, and 24-bit TrueColor `38;2;r;g;b` / `38:2::r:g:b`).
#[allow(clippy::too_many_arguments)]
pub fn apply_sgr(
    params: &[i32],
    colon_subparams: &[u8],
    palette: &[u32; 256],
    default_fg: u32,
    default_bg: u32,
    cur_fg: &mut u32,
    cur_bg: &mut u32,
    cur_flags: &mut u16,
) {
    if params.is_empty() {
        *cur_fg = default_fg;
        *cur_bg = default_bg;
        *cur_flags = 0;
        return;
    }

    let mut i = 0usize;
    while i < params.len() {
        let p = params[i];
        match p {
            ..=0 => {
                *cur_fg = default_fg;
                *cur_bg = default_bg;
                *cur_flags = 0;
            }
            1 => *cur_flags |= FLAG_BOLD,
            2 => *cur_flags |= FLAG_DIM,
            3 => *cur_flags |= FLAG_ITALIC,
            4 => {
                if i + 1 < params.len()
                    && i + 1 < colon_subparams.len()
                    && colon_subparams[i + 1] != 0
                {
                    i += 1;
                    let sub = params[i];
                    *cur_flags &= !(FLAG_UNDERLINE | FLAG_UNDERCURL | FLAG_DOUBLE_UNDERLINE);
                    match sub {
                        1 | 4 | 5 => *cur_flags |= FLAG_UNDERLINE,
                        2 => *cur_flags |= FLAG_DOUBLE_UNDERLINE,
                        3 => *cur_flags |= FLAG_UNDERCURL,
                        _ => {}
                    }
                } else {
                    *cur_flags |= FLAG_UNDERLINE;
                }
            }
            5 | 6 => *cur_flags |= FLAG_BLINK,
            7 => *cur_flags |= FLAG_INVERSE,
            8 => *cur_flags |= FLAG_INVISIBLE,
            9 => *cur_flags |= FLAG_STRIKETHROUGH,
            21 => *cur_flags |= FLAG_DOUBLE_UNDERLINE,
            22 => *cur_flags &= !(FLAG_BOLD | FLAG_DIM),
            23 => *cur_flags &= !FLAG_ITALIC,
            24 => *cur_flags &= !(FLAG_UNDERLINE | FLAG_UNDERCURL | FLAG_DOUBLE_UNDERLINE),
            25 => *cur_flags &= !FLAG_BLINK,
            27 => *cur_flags &= !FLAG_INVERSE,
            28 => *cur_flags &= !FLAG_INVISIBLE,
            29 => *cur_flags &= !FLAG_STRIKETHROUGH,
            30..=37 => *cur_fg = palette[(p - 30) as usize],
            39 => *cur_fg = default_fg,
            40..=47 => *cur_bg = palette[(p - 40) as usize],
            49 => *cur_bg = default_bg,
            59 => {} // Reset underline color
            90..=97 => *cur_fg = palette[(8 + (p - 90)) as usize],
            100..=107 => *cur_bg = palette[(8 + (p - 100)) as usize],
            38 | 48 | 58 => {
                let is_fg = p == 38;
                let is_bg = p == 48;
                if i + 1 < params.len() {
                    let mode = params[i + 1];
                    if mode == 5 && i + 2 < params.len() {
                        let idx = params[i + 2].clamp(0, 255) as usize;
                        if is_fg {
                            *cur_fg = palette[idx];
                        } else if is_bg {
                            *cur_bg = palette[idx];
                        }
                        i += 2;
                    } else if mode == 2 && i + 4 < params.len() {
                        let mut r_idx = i + 2;
                        if i + 5 < params.len()
                            && i + 5 < colon_subparams.len()
                            && colon_subparams[i + 2] != 0
                            && colon_subparams[i + 3] != 0
                            && colon_subparams[i + 4] != 0
                            && colon_subparams[i + 5] != 0
                        {
                            r_idx = i + 3;
                        }
                        if r_idx + 2 < params.len() {
                            let r = params[r_idx].clamp(0, 255) as u32;
                            let g = params[r_idx + 1].clamp(0, 255) as u32;
                            let b = params[r_idx + 2].clamp(0, 255) as u32;
                            let color = 0xFF00_0000 | (r << 16) | (g << 8) | b;
                            if is_fg {
                                *cur_fg = color;
                            } else if is_bg {
                                *cur_bg = color;
                            }
                            i = r_idx + 2;
                        }
                    }
                }
            }
            _ => {}
        }
        i += 1;
    }
}

/// Parsed OSC sequence result:
/// `0` = Ignore, `1` = Window Title (OSC 0/2), `2` = Clipboard / OpenURL payload (OSC 52 / 777).
pub fn parse_osc_sequence(osc_buf: &str) -> (i32, String) {
    let Some((code_str, rest)) = osc_buf.split_once(';') else {
        return (0, String::new());
    };
    let code: i32 = code_str.trim().parse().unwrap_or(-1);
    match code {
        0 | 2 => (1, rest.to_string()),
        52 => {
            if let Some((_, b64)) = rest.split_once(';') {
                let decoded_bytes = vt_helpers::base64_decode(b64.as_bytes());
                let decoded = String::from_utf8_lossy(&decoded_bytes).into_owned();
                if !decoded.is_empty() && !decoded.starts_with("__MTERMUX_OPEN_URL__:") {
                    return (2, decoded);
                }
            }
            (0, String::new())
        }
        777 => {
            if let Some(url) = rest.strip_prefix("open;")
                && vt_helpers::is_allowed_osc777_url(url)
                && url.len() <= 8192
            {
                return (2, format!("__MTERMUX_OPEN_URL__:{url}"));
            }
            (0, String::new())
        }
        _ => (0, String::new()),
    }
}

/// Computes the 14-float ColorOS 17 Lollipop Selection Geometry (`[x1, top1, bot1, cx1, cy1, x2, top2, bot2, cx2, cy2, left, top, right, bot]`).
#[allow(clippy::too_many_arguments)]
pub fn compute_selection_geometry(
    sel_x1: i32,
    sel_y1: i32,
    sel_x2: i32,
    sel_y2: i32,
    clamped_offset: i32,
    cell_w: f32,
    cell_h: f32,
    view_w: f32,
    view_h: f32,
    radius_px: f32,
    out_geom: &mut [f32; 14],
) {
    let cw = cell_w.max(1.0);
    let ch = cell_h.max(1.0);
    let vw = view_w.max(2.0);
    let vh = view_h.max(2.0);

    let x1 = sel_x1 as f32 * cw;
    let top1 = (sel_y1 + clamped_offset) as f32 * ch;
    let bot1 = top1 + ch;
    let circle_y1 = if top1 >= radius_px * 2.1 {
        top1 - radius_px
    } else {
        bot1 + radius_px
    };

    let x2 = (sel_x2 + 1) as f32 * cw;
    let top2 = (sel_y2 + clamped_offset) as f32 * ch;
    let bot2 = top2 + ch;
    let circle_y2 = if bot2 + radius_px * 2.1 <= vh {
        bot2 + radius_px
    } else {
        top2 - radius_px
    };

    let max_x = (vw - 1.0).max(1.0);
    out_geom[0] = x1.clamp(1.0, max_x);
    out_geom[1] = top1;
    out_geom[2] = bot1;
    out_geom[3] = out_geom[0];
    out_geom[4] = circle_y1;

    out_geom[5] = x2.clamp(1.0, max_x);
    out_geom[6] = top2;
    out_geom[7] = bot2;
    out_geom[8] = out_geom[5];
    out_geom[9] = circle_y2;

    let rect_left = if sel_y1 == sel_y2 { x1.min(x2) } else { 0.0 };
    let rect_right = if sel_y1 == sel_y2 { x1.max(x2) } else { vw };
    let rect_top = top1.min(circle_y1 - radius_px) - radius_px * 0.6;
    let rect_bot = bot2.max(circle_y2 + radius_px) + radius_px * 0.6;

    out_geom[10] = rect_left.clamp(0.0, vw.max(1.0));
    out_geom[11] = rect_top.clamp(0.0, vh.max(1.0));
    let min_r = out_geom[10] + 1.0;
    let min_b = out_geom[11] + 1.0;
    out_geom[12] = rect_right.clamp(min_r, min_r.max(vw));
    out_geom[13] = rect_bot.clamp(min_b, min_b.max(vh));
}
