//! Pure-Rust SVG document, `<path d="...">`, viewport, and CSS color parser.
//! Replaces all Kotlin SVG regex/XML/path parsing in `SvgRenderer.kt`.
//!
//! `parse_svg_document` packed command stream (`Vec<f32>`):
//! - Header (7 floats): `[1.0, vb_x, vb_y, vb_w, vb_h, bmp_w, bmp_h]` (empty if invalid)
//! - Commands:
//!   - `0.0, x, y`                                       -> path.moveTo(x, y)
//!   - `1.0, x, y`                                       -> path.lineTo(x, y)
//!   - `2.0, x1, y1, x2, y2, x, y`                       -> path.cubicTo(x1, y1, x2, y2, x, y)
//!   - `3.0, x1, y1, x, y`                               -> path.quadTo(x1, y1, x, y)
//!   - `4.0`                                             -> path.close()
//!   - `5.0, x, y, w, h, rx`                             -> path.addRoundRect(x, y, x+w, y+h, rx, rx)
//!   - `6.0, cx, cy, r`                                  -> path.addCircle(cx, cy, r)
//!   - `7.0, cx, cy, rx, ry`                             -> path.addOval(cx-rx, cy-ry, cx+rx, cy+ry)
//!   - `8.0, fill_hi, fill_lo, stroke_hi, stroke_lo, sw` -> draw path (fill/stroke) & reset

pub const OP_MOVE: f32 = 0.0;
pub const OP_LINE: f32 = 1.0;
pub const OP_CUBIC: f32 = 2.0;
pub const OP_QUAD: f32 = 3.0;
pub const OP_CLOSE: f32 = 4.0;
pub const OP_ROUND_RECT: f32 = 5.0;
pub const OP_CIRCLE: f32 = 6.0;
pub const OP_OVAL: f32 = 7.0;
pub const OP_FLUSH_SHAPE: f32 = 8.0;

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

pub fn parse_svg_path_data_into(d: &str, out: &mut Vec<f32>) {
    let bytes = d.as_bytes();
    let n = bytes.len();
    let mut i = 0usize;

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
}

pub fn parse_svg_path_data(d: &str) -> Vec<f32> {
    let mut out = Vec::with_capacity(64);
    parse_svg_path_data_into(d, &mut out);
    out
}

fn find_ascii_ci(haystack: &[u8], needle: &[u8]) -> Option<usize> {
    if needle.is_empty() || needle.len() > haystack.len() {
        return None;
    }
    haystack
        .windows(needle.len())
        .position(|w| w.eq_ignore_ascii_case(needle))
}

fn extract_attr_value<'a>(tag: &'a str, name: &str) -> Option<&'a str> {
    let bytes = tag.as_bytes();
    let nbytes = name.as_bytes();
    let mut pos = 0usize;
    while pos + nbytes.len() < bytes.len() {
        let rel = find_ascii_ci(&bytes[pos..], nbytes)?;
        let idx = pos + rel;
        let prev_ok =
            idx == 0 || (!bytes[idx - 1].is_ascii_alphanumeric() && bytes[idx - 1] != b'-');
        let mut after = idx + nbytes.len();
        if prev_ok {
            while after < bytes.len() && bytes[after].is_ascii_whitespace() {
                after += 1;
            }
            if after < bytes.len() && bytes[after] == b'=' {
                after += 1;
                while after < bytes.len() && bytes[after].is_ascii_whitespace() {
                    after += 1;
                }
                if after < bytes.len() && (bytes[after] == b'"' || bytes[after] == b'\'') {
                    let q = bytes[after];
                    let start = after + 1;
                    if let Some(end_rel) = bytes[start..].iter().position(|&b| b == q) {
                        return tag.get(start..start + end_rel);
                    }
                }
            }
        }
        pos = idx + 1;
    }
    None
}

fn parse_leading_f32(s: &str) -> Option<f32> {
    let s = s.trim_start();
    let bytes = s.as_bytes();
    let mut i = 0usize;
    if i < bytes.len() && (bytes[i] == b'-' || bytes[i] == b'+') {
        i += 1;
    }
    let mut dot = false;
    while i < bytes.len() {
        let c = bytes[i];
        if c.is_ascii_digit() {
            i += 1;
        } else if c == b'.' && !dot {
            dot = true;
            i += 1;
        } else {
            break;
        }
    }
    s.get(..i)?.parse::<f32>().ok()
}

#[inline]
fn argb_hi_lo(argb: i32) -> (f32, f32) {
    let u = argb as u32;
    (((u >> 16) & 0xFFFF) as f32, (u & 0xFFFF) as f32)
}

/// Parses an entire SVG document (`<svg>` viewport + `<path>`, `<rect>`, `<circle>`, `<ellipse>`, `<line>`).
/// Returns an empty `Vec` if no `<svg` tag is found.
pub fn parse_svg_document(svg_text: &str, default_accent: i32, target_max_px: i32) -> Vec<f32> {
    let Some(svg_pos) = find_ascii_ci(svg_text.as_bytes(), b"<svg") else {
        return Vec::new();
    };
    let rest = &svg_text[svg_pos..];
    let head = rest.split('>').next().unwrap_or(rest);

    let mut vb_x = 0.0f32;
    let mut vb_y = 0.0f32;
    let mut vb_w: Option<f32> = None;
    let mut vb_h: Option<f32> = None;

    if let Some(vb) = extract_attr_value(head, "viewBox") {
        let nums: Vec<f32> = vb
            .split(|c: char| c.is_ascii_whitespace() || c == ',')
            .filter(|t| !t.is_empty())
            .filter_map(|t| t.parse::<f32>().ok())
            .collect();
        if nums.len() >= 4 {
            vb_x = nums[0];
            vb_y = nums[1];
            vb_w = Some(nums[2]);
            vb_h = Some(nums[3]);
        }
    }

    let w = vb_w
        .or_else(|| extract_attr_value(head, "width").and_then(parse_leading_f32))
        .unwrap_or(24.0)
        .max(1.0);
    let h = vb_h
        .or_else(|| extract_attr_value(head, "height").and_then(parse_leading_f32))
        .unwrap_or(24.0)
        .max(1.0);

    let aspect = (w / h).clamp(0.1, 10.0);
    let max_px = target_max_px.max(64) as f32;
    let (bmp_w, bmp_h) = if aspect >= 1.0 {
        (max_px, (max_px / aspect).round().max(64.0))
    } else {
        ((max_px * aspect).round().max(64.0), max_px)
    };

    let root_fill = extract_attr_value(head, "fill");
    let root_stroke = extract_attr_value(head, "stroke");

    let mut out = Vec::with_capacity(256);
    out.extend_from_slice(&[1.0, vb_x, vb_y, w, h, bmp_w, bmp_h]);

    let bytes = svg_text.as_bytes();
    let mut i = 0usize;
    while i < bytes.len() {
        let Some(lt_rel) = bytes[i..].iter().position(|&b| b == b'<') else {
            break;
        };
        let lt = i + lt_rel;
        let Some(gt_rel) = bytes[lt..].iter().position(|&b| b == b'>') else {
            break;
        };
        let gt = lt + gt_rel;
        i = gt + 1;

        let inner = svg_text[lt + 1..gt].trim();
        if inner.is_empty()
            || inner.starts_with('/')
            || inner.starts_with('!')
            || inner.starts_with('?')
        {
            continue;
        }
        let name_end = inner
            .find(|c: char| c.is_ascii_whitespace() || c == '/')
            .unwrap_or(inner.len());
        let tag = &inner[..name_end];
        let attrs = &inner[name_end..];

        let mut emitted = false;
        if tag.eq_ignore_ascii_case("path") {
            if let Some(d) = extract_attr_value(attrs, "d") {
                parse_svg_path_data_into(d, &mut out);
                emitted = true;
            }
        } else if tag.eq_ignore_ascii_case("rect") {
            let x = extract_attr_value(attrs, "x").and_then(parse_leading_f32).unwrap_or(0.0);
            let y = extract_attr_value(attrs, "y").and_then(parse_leading_f32).unwrap_or(0.0);
            let rw = extract_attr_value(attrs, "width").and_then(parse_leading_f32).unwrap_or(0.0);
            let rh = extract_attr_value(attrs, "height").and_then(parse_leading_f32).unwrap_or(0.0);
            let rx = extract_attr_value(attrs, "rx").and_then(parse_leading_f32).unwrap_or(0.0);
            if rw > 0.0 && rh > 0.0 {
                out.extend_from_slice(&[OP_ROUND_RECT, x, y, rw, rh, rx]);
                emitted = true;
            }
        } else if tag.eq_ignore_ascii_case("circle") {
            let cx = extract_attr_value(attrs, "cx").and_then(parse_leading_f32).unwrap_or(0.0);
            let cy = extract_attr_value(attrs, "cy").and_then(parse_leading_f32).unwrap_or(0.0);
            let r = extract_attr_value(attrs, "r").and_then(parse_leading_f32).unwrap_or(0.0);
            if r > 0.0 {
                out.extend_from_slice(&[OP_CIRCLE, cx, cy, r]);
                emitted = true;
            }
        } else if tag.eq_ignore_ascii_case("ellipse") {
            let cx = extract_attr_value(attrs, "cx").and_then(parse_leading_f32).unwrap_or(0.0);
            let cy = extract_attr_value(attrs, "cy").and_then(parse_leading_f32).unwrap_or(0.0);
            let rx = extract_attr_value(attrs, "rx").and_then(parse_leading_f32).unwrap_or(0.0);
            let ry = extract_attr_value(attrs, "ry").and_then(parse_leading_f32).unwrap_or(0.0);
            if rx > 0.0 && ry > 0.0 {
                out.extend_from_slice(&[OP_OVAL, cx, cy, rx, ry]);
                emitted = true;
            }
        } else if tag.eq_ignore_ascii_case("line") {
            let x1 = extract_attr_value(attrs, "x1").and_then(parse_leading_f32).unwrap_or(0.0);
            let y1 = extract_attr_value(attrs, "y1").and_then(parse_leading_f32).unwrap_or(0.0);
            let x2 = extract_attr_value(attrs, "x2").and_then(parse_leading_f32).unwrap_or(0.0);
            let y2 = extract_attr_value(attrs, "y2").and_then(parse_leading_f32).unwrap_or(0.0);
            out.extend_from_slice(&[OP_MOVE, x1, y1, OP_LINE, x2, y2]);
            emitted = true;
        }

        if emitted {
            let fill_raw = extract_attr_value(attrs, "fill").or(root_fill);
            let stroke_raw = extract_attr_value(attrs, "stroke").or(root_stroke);
            let fill_col = if fill_raw.is_none() && stroke_raw.is_none() {
                default_accent
            } else {
                parse_svg_color(fill_raw.unwrap_or(""), default_accent)
            };
            let stroke_col = parse_svg_color(stroke_raw.unwrap_or(""), 0);
            let stroke_w = extract_attr_value(attrs, "stroke-width")
                .and_then(parse_leading_f32)
                .unwrap_or(1.8);
            let (f_hi, f_lo) = argb_hi_lo(fill_col);
            let (s_hi, s_lo) = argb_hi_lo(stroke_col);
            out.extend_from_slice(&[OP_FLUSH_SHAPE, f_hi, f_lo, s_hi, s_lo, stroke_w]);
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

    #[test]
    fn parses_full_svg_document() {
        let doc = r##"<svg viewBox="0 0 48 24" stroke="#fff"><rect x="2" y="2" width="10" height="8" rx="1"/><circle cx="24" cy="12" r="5" fill="#1a2b3c"/></svg>"##;
        let stream = parse_svg_document(doc, 0xFF42_85F4u32 as i32, 1024);
        assert!(stream.len() > 15);
        assert_eq!(&stream[0..7], &[1.0, 0.0, 0.0, 48.0, 24.0, 1024.0, 512.0]);
        assert!(stream.iter().all(|v| v.is_finite()));
        assert!(parse_svg_document("not svg", 0, 512).is_empty());
    }
}
