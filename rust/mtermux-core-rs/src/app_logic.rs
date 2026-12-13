//! Pure-Rust application helpers offloaded from Kotlin UI controllers:
//! - Extra-keys token parser (`parse_extra_key_token`)
//! - Human-readable byte size formatter (`format_byte_size`)
//! - IME local-buffer diff calculator (`compute_ime_diff`)
//! - SVG `<svg viewBox/width/height>` viewport parser (`parse_svg_viewport`)

/// Parses an extra-key spec token (`"LABEL::ACTION"` or shorthand like `"UP"`/`"SPACE"`).
/// Returns `"display\taction"`.
pub fn parse_extra_key_token(raw: &str) -> String {
    let trimmed = raw.trim();
    if let Some(sep_idx) = trimmed.find("::")
        && sep_idx > 0
        && sep_idx + 2 < trimmed.len()
    {
        let disp = trimmed[..sep_idx].trim();
        let act = trimmed[sep_idx + 2..].trim();
        return format!("{disp}\t{act}");
    }
    let disp = match trimmed.to_ascii_uppercase().as_str() {
        "UP" => "▲",
        "DOWN" => "▼",
        "LEFT" => "◀",
        "RIGHT" => "▶",
        "SPACE" => "SPC",
        _ => trimmed,
    };
    format!("{disp}\t{disp}")
}

/// Formats a byte count into a human-readable string (`B`, `KB`, `MB`, `GB`).
pub fn format_byte_size(bytes: i64) -> String {
    if bytes < 1024 {
        return format!("{bytes} B");
    }
    let kb = bytes as f64 / 1024.0;
    if kb < 1024.0 {
        return format!("{kb:.1} KB");
    }
    let mb = kb / 1024.0;
    if mb < 1024.0 {
        return format!("{mb:.2} MB");
    }
    let gb = mb / 1024.0;
    format!("{gb:.2} GB")
}

/// Computes the minimal UTF-16 backspace count & insertion offset between `sent` and `current`.
/// Returns `[del_count, common_u16_len, has_newline (0/1), last_nl_u16_idx]`.
pub fn compute_ime_diff(sent: &[u16], current: &[u16], grid_len: i32) -> [i32; 4] {
    let min_len = sent.len().min(current.len());
    let mut common = 0usize;
    while common < min_len && sent[common] == current[common] {
        common += 1;
    }

    let mut last_nl: i32 = -1;
    for (idx, &u) in current.iter().enumerate() {
        if u == b'\n' as u16 || u == b'\r' as u16 {
            last_nl = idx as i32;
        }
    }

    let raw_del = (sent.len() as i32 - common as i32).max(0);
    let del_count = if last_nl >= 0 {
        raw_del
    } else {
        let max_safe = (sent.len() as i32).max(grid_len).max(0);
        raw_del.clamp(0, max_safe)
    };

    [
        del_count,
        common as i32,
        if last_nl >= 0 { 1 } else { 0 },
        last_nl,
    ]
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
        let prev_ok = idx == 0 || !bytes[idx - 1].is_ascii_alphanumeric() && bytes[idx - 1] != b'-';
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

/// Parses `<svg ...>` `viewBox`, `width`, `height` and computes bitmap dimensions.
/// Returns `[valid (1/0), vbX, vbY, vbW, vbH, bmpW, bmpH]`.
pub fn parse_svg_viewport(svg_text: &str, target_max_px: i32) -> [f32; 7] {
    let Some(svg_pos) = find_ascii_ci(svg_text.as_bytes(), b"<svg") else {
        return [0.0; 7];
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

    [1.0, vb_x, vb_y, w, h, bmp_w, bmp_h]
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_extra_key_tokens() {
        assert_eq!(parse_extra_key_token("UP"), "▲\t▲");
        assert_eq!(parse_extra_key_token("space"), "SPC\tSPC");
        assert_eq!(parse_extra_key_token("LS::ls -la\\n"), "LS\tls -la\\n");
    }

    #[test]
    fn formats_byte_sizes() {
        assert_eq!(format_byte_size(512), "512 B");
        assert_eq!(format_byte_size(1536), "1.5 KB");
        assert_eq!(format_byte_size(2 * 1024 * 1024), "2.00 MB");
    }

    #[test]
    fn computes_ime_diff_cleanly() {
        let sent: Vec<u16> = "echo hi".encode_utf16().collect();
        let cur: Vec<u16> = "echo hello".encode_utf16().collect();
        assert_eq!(compute_ime_diff(&sent, &cur, 7), [1, 6, 0, -1]);

        let nl: Vec<u16> = "ls -la\n".encode_utf16().collect();
        assert_eq!(compute_ime_diff(&[], &nl, 0), [0, 0, 1, 6]);
    }

    #[test]
    fn parses_svg_viewbox_and_dimensions() {
        let vp = parse_svg_viewport(r#"<svg viewBox="0 0 48 24" width="100">"#, 1024);
        assert_eq!(vp[0], 1.0);
        assert_eq!(vp[3], 48.0);
        assert_eq!(vp[4], 24.0);
        assert_eq!(vp[5], 1024.0);
        assert_eq!(vp[6], 512.0);
    }
}
