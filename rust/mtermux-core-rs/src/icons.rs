//! Pure-Rust Material 3 Vector Icon Geometry Generator (`M3Icon` 0..=40).
//!
//! Emits a flat `Vec<f32>` command stream in normalized 24×24 icon coordinates so
//! Android's `MaterialIconView` only executes a tiny Canvas loop with zero geometry logic.
//!
//! Command opcodes:
//! - `0.0, x1, y1, x2, y2`                      : stroke line
//! - `1.0, cx, cy, r, mode, alpha`              : circle (`mode`: 0=stroke, 1=fill(tint), 2=fill(alpha)+stroke, 3=fill(surfaceBg)+stroke)
//! - `2.0, l, t, r, b, rx, mode, alpha`         : round rect (`mode`: 0=stroke, 1=fill(alpha)+stroke)
//! - `3.0, l, t, r, b`                          : oval (stroke)
//! - `4.0, l, t, r, b, start_deg, sweep_deg`    : arc (stroke)
//! - `5.0, x, y`                                : path move_to
//! - `6.0, x, y`                                : path line_to
//! - `7.0, cx, cy, x, y`                        : path quad_to
//! - `8.0`                                      : path close
//! - `9.0, mode, alpha`                         : flush path (`mode`: 0=stroke, 1=fill(alpha)+stroke) & reset
//! - `10.0, l, t, r, b, r_top, r_bot, alpha`    : asymmetric round rect (fill(alpha) + stroke)

const OP_LINE: f32 = 0.0;
const OP_CIRCLE: f32 = 1.0;
const OP_ROUND_RECT: f32 = 2.0;
const OP_OVAL: f32 = 3.0;
const OP_ARC: f32 = 4.0;
const OP_MOVE: f32 = 5.0;
const OP_LINE_TO: f32 = 6.0;
const OP_QUAD_TO: f32 = 7.0;
const OP_CLOSE: f32 = 8.0;
const OP_FLUSH_PATH: f32 = 9.0;
const OP_ASYM_ROUND_RECT: f32 = 10.0;

pub const ICON_COUNT: i32 = 41;

struct Builder(Vec<f32>);

impl Builder {
    fn new() -> Self {
        Self(Vec::with_capacity(64))
    }
    #[inline]
    fn line(&mut self, x1: f32, y1: f32, x2: f32, y2: f32) {
        self.0.extend_from_slice(&[OP_LINE, x1, y1, x2, y2]);
    }
    #[inline]
    fn circle_stroke(&mut self, cx: f32, cy: f32, r: f32) {
        self.0.extend_from_slice(&[OP_CIRCLE, cx, cy, r, 0.0, 255.0]);
    }
    #[inline]
    fn circle_fill(&mut self, cx: f32, cy: f32, r: f32) {
        self.0.extend_from_slice(&[OP_CIRCLE, cx, cy, r, 1.0, 255.0]);
    }
    #[inline]
    fn circle_fill_stroke(&mut self, cx: f32, cy: f32, r: f32, alpha: u8) {
        self.0.extend_from_slice(&[OP_CIRCLE, cx, cy, r, 2.0, alpha as f32]);
    }
    #[inline]
    fn circle_bg_stroke(&mut self, cx: f32, cy: f32, r: f32) {
        self.0.extend_from_slice(&[OP_CIRCLE, cx, cy, r, 3.0, 255.0]);
    }
    #[inline]
    fn rrect_stroke(&mut self, l: f32, t: f32, r: f32, b: f32, rx: f32) {
        self.0.extend_from_slice(&[OP_ROUND_RECT, l, t, r, b, rx, 0.0, 0.0]);
    }
    #[inline]
    fn rrect_fill_stroke(&mut self, l: f32, t: f32, r: f32, b: f32, rx: f32, alpha: u8) {
        self.0.extend_from_slice(&[OP_ROUND_RECT, l, t, r, b, rx, 1.0, alpha as f32]);
    }
    #[inline]
    fn oval_stroke(&mut self, l: f32, t: f32, r: f32, b: f32) {
        self.0.extend_from_slice(&[OP_OVAL, l, t, r, b]);
    }
    #[inline]
    fn arc_stroke(&mut self, l: f32, t: f32, r: f32, b: f32, start_deg: f32, sweep_deg: f32) {
        self.0.extend_from_slice(&[OP_ARC, l, t, r, b, start_deg, sweep_deg]);
    }
    #[inline]
    fn move_to(&mut self, x: f32, y: f32) {
        self.0.extend_from_slice(&[OP_MOVE, x, y]);
    }
    #[inline]
    fn line_to(&mut self, x: f32, y: f32) {
        self.0.extend_from_slice(&[OP_LINE_TO, x, y]);
    }
    #[inline]
    fn quad_to(&mut self, cx: f32, cy: f32, x: f32, y: f32) {
        self.0.extend_from_slice(&[OP_QUAD_TO, cx, cy, x, y]);
    }
    #[inline]
    fn close(&mut self) {
        self.0.push(OP_CLOSE);
    }
    #[inline]
    fn stroke_path(&mut self) {
        self.0.extend_from_slice(&[OP_FLUSH_PATH, 0.0, 0.0]);
    }
    #[inline]
    fn fill_stroke_path(&mut self, alpha: u8) {
        self.0.extend_from_slice(&[OP_FLUSH_PATH, 1.0, alpha as f32]);
    }
    #[inline]
    fn asym_rrect_fill_stroke(&mut self, l: f32, t: f32, r: f32, b: f32, r_top: f32, r_bot: f32, alpha: u8) {
        self.0.extend_from_slice(&[OP_ASYM_ROUND_RECT, l, t, r, b, r_top, r_bot, alpha as f32]);
    }
}

/// Generates the flat vector draw command list for `M3Icon` ordinal `0..=40`.
pub fn build_m3_icon_commands(ordinal: i32) -> Vec<f32> {
    let mut b = Builder::new();
    match ordinal {
        // 0: ADD
        0 => {
            b.line(12.0, 5.5, 12.0, 18.5);
            b.line(5.5, 12.0, 18.5, 12.0);
        }
        // 1: ROOT_HASH
        1 => {
            b.line(9.5, 4.5, 7.5, 19.5);
            b.line(16.5, 4.5, 14.5, 19.5);
            b.line(4.5, 9.5, 19.5, 9.5);
            b.line(4.5, 14.5, 19.5, 14.5);
        }
        // 2: HUB_GRID
        2 => {
            b.rrect_stroke(3.8, 3.8, 10.5, 10.5, 2.4);
            b.rrect_stroke(13.5, 3.8, 20.2, 10.5, 2.4);
            b.rrect_stroke(3.8, 13.5, 10.5, 20.2, 2.4);
            b.rrect_fill_stroke(13.5, 13.5, 20.2, 20.2, 2.4, 0x3A);
        }
        // 3: SETTINGS
        3 => {
            let deg = std::f32::consts::PI / 180.0;
            for i in 0..6 {
                let a0 = (i as f32 * 60.0 - 13.0) * deg;
                let a1 = (i as f32 * 60.0 + 13.0) * deg;
                let av = (i as f32 * 60.0 + 30.0) * deg;
                let (x0, y0) = (12.0 + 8.5 * a0.cos(), 12.0 + 8.5 * a0.sin());
                let (x1, y1) = (12.0 + 8.5 * a1.cos(), 12.0 + 8.5 * a1.sin());
                let (xv, yv) = (12.0 + 6.4 * av.cos(), 12.0 + 6.4 * av.sin());
                if i == 0 { b.move_to(x0, y0); } else { b.line_to(x0, y0); }
                b.line_to(x1, y1);
                b.line_to(xv, yv);
            }
            b.close();
            b.fill_stroke_path(0x28);
            b.circle_stroke(12.0, 12.0, 3.0);
        }
        // 4: CLOSE
        4 => {
            b.line(6.4, 6.4, 17.6, 17.6);
            b.line(17.6, 6.4, 6.4, 17.6);
        }
        // 5: SEARCH
        5 => {
            b.circle_stroke(10.5, 10.5, 6.0);
            b.line(15.0, 15.0, 20.0, 20.0);
        }
        // 6: TREE
        6 => {
            b.rrect_stroke(3.5, 3.5, 9.5, 8.5, 1.8);
            b.rrect_stroke(14.5, 8.5, 20.5, 13.5, 1.8);
            b.rrect_stroke(14.5, 15.5, 20.5, 20.5, 1.8);
            b.move_to(6.5, 8.5);
            b.line_to(6.5, 18.0);
            b.line_to(14.5, 18.0);
            b.move_to(6.5, 11.0);
            b.line_to(14.5, 11.0);
            b.stroke_path();
        }
        // 7: EYE
        7 => {
            b.oval_stroke(2.5, 6.5, 21.5, 17.5);
            b.circle_fill(12.0, 12.0, 2.4);
        }
        // 8: CREATE_FOLDER
        8 => {
            b.move_to(3.0, 7.0);
            b.line_to(3.0, 18.5);
            b.quad_to(3.0, 20.0, 4.5, 20.0);
            b.line_to(19.5, 20.0);
            b.quad_to(21.0, 20.0, 21.0, 18.5);
            b.line_to(21.0, 9.0);
            b.quad_to(21.0, 7.5, 19.5, 7.5);
            b.line_to(12.0, 7.5);
            b.line_to(9.8, 5.0);
            b.line_to(4.5, 5.0);
            b.quad_to(3.0, 5.0, 3.0, 7.0);
            b.close();
            b.stroke_path();
            b.line(14.5, 11.2, 14.5, 16.2);
            b.line(12.0, 13.7, 17.0, 13.7);
        }
        // 9: REFRESH
        9 => {
            b.arc_stroke(5.0, 5.0, 19.0, 19.0, 42.0, 276.0);
            b.move_to(17.6, 3.6);
            b.line_to(17.6, 8.2);
            b.line_to(13.0, 8.2);
            b.stroke_path();
        }
        // 10: UPLOAD
        10 => {
            b.line(12.0, 15.5, 12.0, 4.5);
            b.move_to(7.2, 9.2);
            b.line_to(12.0, 4.4);
            b.line_to(16.8, 9.2);
            b.stroke_path();
            b.move_to(4.5, 15.5);
            b.line_to(4.5, 18.5);
            b.quad_to(4.5, 20.0, 6.0, 20.0);
            b.line_to(18.0, 20.0);
            b.quad_to(19.5, 20.0, 19.5, 18.5);
            b.line_to(19.5, 15.5);
            b.stroke_path();
        }
        // 11: DOWNLOAD
        11 => {
            b.line(12.0, 4.5, 12.0, 15.5);
            b.move_to(7.2, 10.8);
            b.line_to(12.0, 15.6);
            b.line_to(16.8, 10.8);
            b.stroke_path();
            b.move_to(4.5, 15.5);
            b.line_to(4.5, 18.5);
            b.quad_to(4.5, 20.0, 6.0, 20.0);
            b.line_to(18.0, 20.0);
            b.quad_to(19.5, 20.0, 19.5, 18.5);
            b.line_to(19.5, 15.5);
            b.stroke_path();
        }
        // 12: FOLDER
        12 => {
            b.move_to(2.8, 6.8);
            b.quad_to(2.8, 4.8, 4.8, 4.8);
            b.line_to(9.5, 4.8);
            b.line_to(11.8, 7.4);
            b.line_to(19.2, 7.4);
            b.quad_to(21.2, 7.4, 21.2, 9.4);
            b.line_to(21.2, 17.6);
            b.quad_to(21.2, 19.6, 19.2, 19.6);
            b.line_to(4.8, 19.6);
            b.quad_to(2.8, 19.6, 2.8, 17.6);
            b.close();
            b.fill_stroke_path(0x30);
            b.line(3.0, 9.6, 21.0, 9.6);
        }
        // 13: FOLDER_OPEN
        13 => {
            b.move_to(2.8, 18.5);
            b.line_to(2.8, 6.8);
            b.quad_to(2.8, 4.8, 4.8, 4.8);
            b.line_to(9.4, 4.8);
            b.line_to(11.6, 7.2);
            b.line_to(18.5, 7.2);
            b.quad_to(20.2, 7.2, 20.2, 9.0);
            b.line_to(20.2, 11.0);
            b.stroke_path();
            b.move_to(2.8, 19.2);
            b.line_to(5.4, 11.0);
            b.line_to(21.6, 11.0);
            b.line_to(19.2, 19.2);
            b.close();
            b.fill_stroke_path(0x38);
        }
        // 14: FILE
        14 => {
            b.move_to(5.5, 3.5);
            b.line_to(14.0, 3.5);
            b.line_to(18.5, 8.0);
            b.line_to(18.5, 19.0);
            b.quad_to(18.5, 20.5, 17.0, 20.5);
            b.line_to(5.5, 20.5);
            b.quad_to(4.0, 20.5, 4.0, 19.0);
            b.line_to(4.0, 5.0);
            b.quad_to(4.0, 3.5, 5.5, 3.5);
            b.close();
            b.fill_stroke_path(0x1E);
            b.move_to(13.8, 3.8);
            b.line_to(13.8, 8.2);
            b.line_to(18.2, 8.2);
            b.stroke_path();
            b.line(7.5, 12.5, 15.0, 12.5);
            b.line(7.5, 16.0, 12.5, 16.0);
        }
        // 15: MORE_VERT
        15 => {
            b.circle_fill(12.0, 5.5, 1.85);
            b.circle_fill(12.0, 12.0, 1.85);
            b.circle_fill(12.0, 18.5, 1.85);
        }
        // 16: ARROW_BACK
        16 => {
            b.line(19.5, 12.0, 5.0, 12.0);
            b.move_to(11.0, 6.0);
            b.line_to(4.8, 12.0);
            b.line_to(11.0, 18.0);
            b.stroke_path();
        }
        // 17: CHEVRON_RIGHT
        17 => {
            b.move_to(9.0, 6.0);
            b.line_to(15.0, 12.0);
            b.line_to(9.0, 18.0);
            b.stroke_path();
        }
        // 18: CHEVRON_DOWN
        18 => {
            b.move_to(6.0, 9.0);
            b.line_to(12.0, 15.0);
            b.line_to(18.0, 9.0);
            b.stroke_path();
        }
        // 19: TERMINAL
        19 => {
            b.rrect_stroke(3.0, 4.5, 21.0, 19.5, 3.0);
            b.move_to(7.0, 9.0);
            b.line_to(10.5, 12.0);
            b.line_to(7.0, 15.0);
            b.stroke_path();
            b.line(12.5, 15.0, 17.0, 15.0);
        }
        // 20: PING
        20 => {
            b.move_to(3.0, 12.0);
            b.line_to(7.0, 12.0);
            b.line_to(9.5, 6.0);
            b.line_to(14.5, 18.0);
            b.line_to(17.0, 12.0);
            b.line_to(21.0, 12.0);
            b.stroke_path();
        }
        // 21: KEY
        21 => {
            b.circle_stroke(7.5, 12.0, 4.2);
            b.line(11.7, 12.0, 21.0, 12.0);
            b.line(17.0, 12.0, 17.0, 15.5);
            b.line(20.0, 12.0, 20.0, 16.0);
        }
        // 22: CHECK
        22 => {
            b.circle_fill_stroke(12.0, 12.0, 9.0, 0x2E);
            b.move_to(8.0, 12.3);
            b.line_to(10.8, 15.2);
            b.line_to(16.2, 9.2);
            b.stroke_path();
        }
        // 23: TRASH
        23 => {
            b.line(4.5, 6.5, 19.5, 6.5);
            b.move_to(9.2, 6.5);
            b.line_to(9.2, 4.6);
            b.quad_to(9.2, 3.8, 10.2, 3.8);
            b.line_to(13.8, 3.8);
            b.quad_to(14.8, 3.8, 14.8, 4.6);
            b.line_to(14.8, 6.5);
            b.stroke_path();
            b.move_to(6.5, 6.5);
            b.line_to(7.3, 18.2);
            b.quad_to(7.4, 20.0, 9.2, 20.0);
            b.line_to(14.8, 20.0);
            b.quad_to(16.6, 20.0, 16.7, 18.2);
            b.line_to(17.5, 6.5);
            b.stroke_path();
            b.line(10.2, 10.2, 10.2, 16.2);
            b.line(13.8, 10.2, 13.8, 16.2);
        }
        // 24: ALL_PACKAGES
        24 => {
            b.rrect_stroke(3.5, 3.5, 10.2, 10.2, 1.8);
            b.rrect_stroke(3.5, 13.8, 10.2, 20.5, 1.8);
            b.rrect_stroke(13.8, 13.8, 20.5, 20.5, 1.8);
            b.move_to(17.1, 2.6);
            b.line_to(21.4, 6.9);
            b.line_to(17.1, 11.2);
            b.line_to(12.8, 6.9);
            b.close();
            b.fill_stroke_path(0x3A);
        }
        // 25: STORAGE
        25 => {
            b.move_to(5.2, 5.2);
            b.quad_to(5.2, 3.5, 6.9, 3.5);
            b.line_to(14.8, 3.5);
            b.line_to(18.8, 7.5);
            b.line_to(18.8, 18.8);
            b.quad_to(18.8, 20.5, 17.1, 20.5);
            b.line_to(6.9, 20.5);
            b.quad_to(5.2, 20.5, 5.2, 18.8);
            b.close();
            b.fill_stroke_path(0x26);
            b.line(8.5, 6.8, 8.5, 10.0);
            b.line(11.5, 6.8, 11.5, 10.0);
            b.line(14.5, 6.8, 14.5, 10.0);
        }
        // 26: CURSOR
        26 => {
            b.rrect_fill_stroke(4.0, 5.0, 12.5, 19.0, 2.2, 0x38);
            b.line(17.5, 5.0, 17.5, 19.0);
            b.line(15.0, 5.0, 20.0, 5.0);
            b.line(15.0, 19.0, 20.0, 19.0);
        }
        // 27: KEYBOARD
        27 => {
            b.rrect_stroke(2.5, 5.5, 21.5, 18.5, 2.6);
            for cx in [6.5f32, 10.2, 13.8, 17.5] {
                b.circle_fill(cx, 9.5, 1.05);
                b.circle_fill(cx, 12.5, 1.05);
            }
            b.line(8.0, 15.6, 16.0, 15.6);
        }
        // 28: VIBRATION
        28 => {
            b.rrect_stroke(7.5, 4.5, 16.5, 19.5, 2.2);
            b.line(4.5, 8.0, 4.5, 16.0);
            b.line(2.0, 10.0, 2.0, 14.0);
            b.line(19.5, 8.0, 19.5, 16.0);
            b.line(22.0, 10.0, 22.0, 14.0);
        }
        // 29: PALETTE
        29 => {
            b.circle_stroke(12.0, 12.0, 8.5);
            b.circle_fill(8.2, 10.2, 1.4);
            b.circle_fill(11.2, 7.6, 1.4);
            b.circle_fill(15.0, 8.8, 1.4);
            b.circle_stroke(14.5, 14.2, 2.1);
        }
        // 30: SLIDERS
        30 => {
            b.line(4.0, 6.5, 20.0, 6.5);
            b.line(4.0, 12.0, 20.0, 12.0);
            b.line(4.0, 17.5, 20.0, 17.5);
            b.circle_bg_stroke(9.0, 6.5, 2.3);
            b.circle_bg_stroke(15.5, 12.0, 2.3);
            b.circle_bg_stroke(11.0, 17.5, 2.3);
        }
        // 31: SERVER
        31 => {
            b.rrect_stroke(3.5, 4.5, 20.5, 10.5, 2.0);
            b.rrect_stroke(3.5, 13.5, 20.5, 19.5, 2.0);
            b.circle_fill(7.2, 7.5, 1.2);
            b.circle_fill(7.2, 16.5, 1.2);
            b.line(11.5, 7.5, 17.2, 7.5);
            b.line(11.5, 16.5, 17.2, 16.5);
        }
        // 32: EDIT
        32 => {
            b.move_to(4.5, 19.5);
            b.line_to(8.5, 18.5);
            b.line_to(18.8, 8.2);
            b.line_to(15.8, 5.2);
            b.line_to(5.5, 15.5);
            b.close();
            b.stroke_path();
        }
        // 33: COPY
        33 => {
            b.rrect_stroke(8.5, 8.5, 19.5, 20.0, 2.0);
            b.move_to(15.5, 8.5);
            b.line_to(15.5, 5.8);
            b.quad_to(15.5, 4.0, 13.7, 4.0);
            b.line_to(6.3, 4.0);
            b.quad_to(4.5, 4.0, 4.5, 5.8);
            b.line_to(4.5, 14.2);
            b.quad_to(4.5, 16.0, 6.3, 16.0);
            b.line_to(8.5, 16.0);
            b.stroke_path();
        }
        // 34: FONT
        34 => {
            b.move_to(3.8, 18.5);
            b.line_to(8.8, 5.5);
            b.line_to(13.8, 18.5);
            b.stroke_path();
            b.line(5.5, 14.2, 12.1, 14.2);
            b.circle_stroke(17.8, 15.2, 2.8);
            b.line(20.6, 12.2, 20.6, 18.5);
        }
        // 35: SELECT_ALL
        35 => {
            b.move_to(15.5, 7.5);
            b.line_to(15.5, 5.6);
            b.quad_to(15.5, 3.8, 13.7, 3.8);
            b.line_to(5.6, 3.8);
            b.quad_to(3.8, 3.8, 3.8, 5.6);
            b.line_to(3.8, 13.7);
            b.quad_to(3.8, 15.5, 5.6, 15.5);
            b.line_to(7.5, 15.5);
            b.stroke_path();
            b.rrect_fill_stroke(7.8, 7.8, 20.2, 20.2, 2.4, 0x2C);
            b.move_to(10.8, 14.1);
            b.line_to(13.1, 16.4);
            b.line_to(17.4, 11.6);
            b.stroke_path();
        }
        // 36: CUT
        36 => {
            b.circle_stroke(6.2, 7.0, 2.5);
            b.circle_stroke(6.2, 17.0, 2.5);
            b.line(8.4, 8.4, 19.8, 17.8);
            b.line(8.4, 15.6, 19.8, 6.2);
        }
        // 37: ARCHIVE_ZIP
        37 => {
            b.rrect_fill_stroke(4.0, 4.0, 20.0, 20.0, 2.6, 0x24);
            b.line(12.0, 4.2, 12.0, 12.8);
            b.line(9.6, 6.8, 14.4, 6.8);
            b.line(9.6, 9.6, 14.4, 9.6);
            b.rrect_stroke(10.0, 12.8, 14.0, 16.8, 1.2);
        }
        // 38: INFO
        38 => {
            b.circle_stroke(12.0, 12.0, 8.6);
            b.circle_fill(12.0, 8.0, 1.3);
            b.line(12.0, 11.4, 12.0, 16.4);
        }
        // 39: SPLIT_SCREEN
        39 => {
            b.asym_rrect_fill_stroke(3.8, 3.6, 20.2, 10.6, 3.4, 1.1, 0x55);
            b.asym_rrect_fill_stroke(3.8, 13.4, 20.2, 20.4, 1.1, 3.4, 0x1C);
        }
        // 40: SWAP_VERT
        40 => {
            b.line(8.5, 18.5, 8.5, 5.5);
            b.move_to(5.1, 9.2);
            b.line_to(8.5, 5.4);
            b.line_to(11.9, 9.2);
            b.stroke_path();
            b.line(15.5, 5.5, 15.5, 18.5);
            b.move_to(12.1, 14.8);
            b.line_to(15.5, 18.6);
            b.line_to(18.9, 14.8);
            b.stroke_path();
        }
        _ => {}
    }
    b.0
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn all_41_icons_emit_finite_commands() {
        for ord in 0..ICON_COUNT {
            let cmds = build_m3_icon_commands(ord);
            assert!(!cmds.is_empty(), "icon {ord} should emit commands");
            assert!(cmds.iter().all(|v| v.is_finite()), "icon {ord} had non-finite coord");
        }
        assert!(build_m3_icon_commands(-1).is_empty());
        assert!(build_m3_icon_commands(ICON_COUNT).is_empty());
    }
}
