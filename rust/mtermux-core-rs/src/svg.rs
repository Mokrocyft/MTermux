//! Pure-Rust SVG `<path d="...">` parser and CSS color parser.
//! Replaces Kotlin regex/char-loop path parsing in `SvgRenderer.kt`.
//!
//! Packed command stream (`Vec<f32>`):
//! - `0.0, x, y`                   -> moveTo(x, y)
//! - `1.0, x, y`                   -> lineTo(x, y)
//! - `2.0, x1, y1, x2, y2, x, y`   -> cubicTo(x1, y1, x2, y2, x, y)
//! - `3.0, x1, y1, x, y`           -> quadTo(x1, y1, x, y)
//! - `4.0`                         -> close()

pub const OP_MOVE: f32 = 0.0;
pub const OP_LINE: f32 = 1.0;
pub const OP_CUBIC: f32 = 2.0;
pub const OP_QUAD: f32 = 3.0;
pub const OP_CLOSE: f32 = 4.0;

pub fn parse_svg_color(raw: &str, fallback: i32) -> i32 {
    let s = raw.trim();
    if s.is_empty()
        || s.eq_ignore_ascii_case("none")
        || s.eq_ignore_ascii_case("transparent")
    {
        return 0;
    }
    if s.eq_ignore_ascii_case("currentcolor") || s.eq_ignore_ascii_case("white") {
        return -1; // 0xFFFFFFFF
    }
    if s.eq_ignore_ascii_case("black") {
        return 0xFF00_0000u32 as i32;
    }
    if let Some(hex) = s.strip_prefix('#') {
        let bytes = hex.as_bytes();
        let hex_val = |b: u8| -> Option<u32> {
            match b {
                b'0'..=b'9' => Some((b - b'0') as u32),
                b'a'..=b'f' => Some((b - b'a' + 10) as u32),
                b'A'..=b'F' => Some((b - b'A' + 10) as u32),
                _ => None,
            }
        };
        if bytes.len() == 3 {
            if let (Some(r), Some(g), Some(b)) =
                (hex_val(bytes[0]), hex_val(bytes[1]), hex_val(bytes[2]))
            {
                let argb = 0xFF00_0000u32 | ((r * 17) << 16) | ((g * 17) << 8) | (b * 17);
                return argb as i32;
            }
        } else if bytes.len() == 6 {
            let mut v = 0u32;
            for &b in bytes {
                if let Some(d) = hex_val(b) {
                    v = (v << 4) | d;
                } else {
                    return fallback;
                }
            }
            return (0xFF00_0000u32 | v) as i32;
        } else if bytes.len() == 8 {
            let mut v = 0u32;
            for &b in bytes {
                if let Some(d) = hex_val(b) {
                    v = (v << 4) | d;
                } else {
                    return fallback;
                }
            }
            return v as i32;
        }
    }
    match s.to_ascii_lowercase().as_str() {
        "red" => 0xFFFF_0000u32 as i32,
        "green" => 0xFF00_8000u32 as i32,
        "blue" => 0xFF00_00FFu32 as i32,
        "yellow" => 0xFFFF_FF00u32 as i32,
        "cyan" | "aqua" => 0xFF00_FFFFu32 as i32,
        "magenta" | "fuchsia" => 0xFFFF_00FFu32 as i32,
        "gray" | "grey" => 0xFF80_8080u32 as i32,
        "silver" => 0xFFC0_C0C0u32 as i32,
        "orange" => 0xFFFF_A500u32 as i32,
        "purple" => 0xFF80_0080u32 as i32,
        _ => fallback,
    }
}

pub fn parse_svg_path_data(d: &str) -> Vec<f32> {
    let bytes = d.as_bytes();
    let n = bytes.len();
    let mut i = 0usize;
    let mut out = Vec::with_capacity(64);

    let mut cur_x = 0.0f32;
    let mut cur_y = 0.0f32;
    let mut start_x = 0.0f32;
    let mut start_y = 0.0f32;
    let mut last_ctrl_x = 0.0f32;
    let mut last_ctrl_y = 0.0f32;
    let mut cmd: u8 = b' ';

    let skip_sep = |idx: &mut usize| {
        while *idx < n && (bytes[*idx] <= b' ' || bytes[*idx] == b',') {
            *idx += 1;
        }
    };

    let has_next_num = |idx: &mut usize| -> bool {
        skip_sep(idx);
        if *idx >= n {
            return false;
        }
        let c = bytes[*idx];
        c.is_ascii_digit() || c == b'-' || c == b'+' || c == b'.'
    };

    let next_float = |idx: &mut usize| -> f32 {
        skip_sep(idx);
        let start = *idx;
        if *idx < n && (bytes[*idx] == b'-' || bytes[*idx] == b'+') {
            *idx += 1;
        }
        let mut seen_dot = false;
        while *idx < n {
            let c = bytes[*idx];
            if c.is_ascii_digit() {
                *idx += 1;
            } else if c == b'.' && !seen_dot {
                seen_dot = true;
                *idx += 1;
            } else if (c == b'e' || c == b'E') && *idx + 1 < n {
                *idx += 1;
                if bytes[*idx] == b'-' || bytes[*idx] == b'+' {
                    *idx += 1;
                }
            } else {
                break;
            }
        }
        d.get(start..*idx)
            .and_then(|s| s.parse::<f32>().ok())
            .unwrap_or(0.0)
    };

    while i < n {
        skip_sep(&mut i);
        if i >= n {
            break;
        }
        let ch = bytes[i];
        if ch.is_ascii_alphabetic() {
            cmd = ch;
            i += 1;
        }
        match cmd {
            b'M' | b'm' => {
                let x = next_float(&mut i);
                let y = next_float(&mut i);
                cur_x = if cmd == b'm' { cur_x + x } else { x };
                cur_y = if cmd == b'm' { cur_y + y } else { y };
                out.extend_from_slice(&[OP_MOVE, cur_x, cur_y]);
                start_x = cur_x;
                start_y = cur_y;
                last_ctrl_x = cur_x;
                last_ctrl_y = cur_y;
                cmd = if cmd == b'm' { b'l' } else { b'L' };
            }
            b'L' | b'l' => {
                while has_next_num(&mut i) {
                    let x = next_float(&mut i);
                    let y = next_float(&mut i);
                    cur_x = if cmd == b'l' { cur_x + x } else { x };
                    cur_y = if cmd == b'l' { cur_y + y } else { y };
                    out.extend_from_slice(&[OP_LINE, cur_x, cur_y]);
                    last_ctrl_x = cur_x;
                    last_ctrl_y = cur_y;
                }
            }
            b'H' | b'h' => {
                while has_next_num(&mut i) {
                    let x = next_float(&mut i);
                    cur_x = if cmd == b'h' { cur_x + x } else { x };
                    out.extend_from_slice(&[OP_LINE, cur_x, cur_y]);
                    last_ctrl_x = cur_x;
                    last_ctrl_y = cur_y;
                }
            }
            b'V' | b'v' => {
                while has_next_num(&mut i) {
                    let y = next_float(&mut i);
                    cur_y = if cmd == b'v' { cur_y + y } else { y };
                    out.extend_from_slice(&[OP_LINE, cur_x, cur_y]);
                    last_ctrl_x = cur_x;
                    last_ctrl_y = cur_y;
                }
            }
            b'C' | b'c' => {
                while has_next_num(&mut i) {
                    let x1 = next_float(&mut i);
                    let y1 = next_float(&mut i);
                    let x2 = next_float(&mut i);
                    let y2 = next_float(&mut i);
                    let x = next_float(&mut i);
                    let y = next_float(&mut i);
                    let rel = cmd == b'c';
                    let ax1 = if rel { cur_x + x1 } else { x1 };
                    let ay1 = if rel { cur_y + y1 } else { y1 };
                    let ax2 = if rel { cur_x + x2 } else { x2 };
                    let ay2 = if rel { cur_y + y2 } else { y2 };
                    let ax = if rel { cur_x + x } else { x };
                    let ay = if rel { cur_y + y } else { y };
                    out.extend_from_slice(&[OP_CUBIC, ax1, ay1, ax2, ay2, ax, ay]);
                    last_ctrl_x = ax2;
                    last_ctrl_y = ay2;
                    cur_x = ax;
                    cur_y = ay;
                }
            }
            b'S' | b's' => {
                while has_next_num(&mut i) {
                    let x2 = next_float(&mut i);
                    let y2 = next_float(&mut i);
                    let x = next_float(&mut i);
                    let y = next_float(&mut i);
                    let ax1 = 2.0 * cur_x - last_ctrl_x;
                    let ay1 = 2.0 * cur_y - last_ctrl_y;
                    let rel = cmd == b's';
                    let ax2 = if rel { cur_x + x2 } else { x2 };
                    let ay2 = if rel { cur_y + y2 } else { y2 };
                    let ax = if rel { cur_x + x } else { x };
                    let ay = if rel { cur_y + y } else { y };
                    out.extend_from_slice(&[OP_CUBIC, ax1, ay1, ax2, ay2, ax, ay]);
                    last_ctrl_x = ax2;
                    last_ctrl_y = ay2;
                    cur_x = ax;
                    cur_y = ay;
                }
            }
            b'Q' | b'q' => {
                while has_next_num(&mut i) {
                    let x1 = next_float(&mut i);
                    let y1 = next_float(&mut i);
                    let x = next_float(&mut i);
                    let y = next_float(&mut i);
                    let rel = cmd == b'q';
                    let ax1 = if rel { cur_x + x1 } else { x1 };
                    let ay1 = if rel { cur_y + y1 } else { y1 };
                    let ax = if rel { cur_x + x } else { x };
                    let ay = if rel { cur_y + y } else { y };
                    out.extend_from_slice(&[OP_QUAD, ax1, ay1, ax, ay]);
                    last_ctrl_x = ax1;
                    last_ctrl_y = ay1;
                    cur_x = ax;
                    cur_y = ay;
                }
            }
            b'Z' | b'z' => {
                out.push(OP_CLOSE);
                cur_x = start_x;
                cur_y = start_y;
                last_ctrl_x = cur_x;
                last_ctrl_y = cur_y;
            }
            _ => {
                if has_next_num(&mut i) {
                    let _ = next_float(&mut i);
                } else {
                    i += 1;
                }
            }
        }
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_svg_colors() {
        assert_eq!(parse_svg_color("#fff", 123), -1);
        assert_eq!(parse_svg_color("#000", 123), 0xFF00_0000u32 as i32);
        assert_eq!(parse_svg_color("#1a2b3c", 0), 0xFF1A_2B3Cu32 as i32);
        assert_eq!(parse_svg_color("none", 99), 0);
        assert_eq!(parse_svg_color("unknown", 42), 42);
    }

    #[test]
    fn parses_svg_path_commands() {
        let cmds = parse_svg_path_data("M 10 20 l 5 -5 H 20 V 30 Z");
        assert_eq!(
            cmds,
            vec![
                OP_MOVE, 10.0, 20.0,
                OP_LINE, 15.0, 15.0,
                OP_LINE, 20.0, 15.0,
                OP_LINE, 20.0, 30.0,
                OP_CLOSE,
            ]
        );
    }
}
