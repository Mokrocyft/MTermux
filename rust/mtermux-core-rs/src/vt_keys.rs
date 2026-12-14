//! Pure Rust VT100 / xterm KeyEvent & Codepoint Escape Sequence Encoder.

// Android KeyEvent constants
const AKEYCODE_ENTER: i32 = 66;
const AKEYCODE_NUMPAD_ENTER: i32 = 160;
const AKEYCODE_DEL: i32 = 67;
const AKEYCODE_FORWARD_DEL: i32 = 112;
const AKEYCODE_INSERT: i32 = 124;
const AKEYCODE_TAB: i32 = 61;
const AKEYCODE_ESCAPE: i32 = 111;
const AKEYCODE_DPAD_UP: i32 = 19;
const AKEYCODE_DPAD_DOWN: i32 = 20;
const AKEYCODE_DPAD_LEFT: i32 = 21;
const AKEYCODE_DPAD_RIGHT: i32 = 22;
const AKEYCODE_MOVE_HOME: i32 = 122;
const AKEYCODE_MOVE_END: i32 = 123;
const AKEYCODE_PAGE_UP: i32 = 92;
const AKEYCODE_PAGE_DOWN: i32 = 93;
const AKEYCODE_F1: i32 = 131;
const AKEYCODE_F2: i32 = 132;
const AKEYCODE_F3: i32 = 133;
const AKEYCODE_F4: i32 = 134;
const AKEYCODE_F5: i32 = 135;
const AKEYCODE_F6: i32 = 136;
const AKEYCODE_F7: i32 = 137;
const AKEYCODE_F8: i32 = 138;
const AKEYCODE_F9: i32 = 139;
const AKEYCODE_F10: i32 = 140;
const AKEYCODE_F11: i32 = 141;
const AKEYCODE_F12: i32 = 142;

const AMETA_SHIFT_ON: i32 = 0x1;
const AMETA_ALT_ON: i32 = 0x2;
const AMETA_CTRL_ON: i32 = 0x1000;

fn write_bytes(out: &mut [u8], src: &[u8]) -> usize {
    let n = src.len().min(out.len());
    out[..n].copy_from_slice(&src[..n]);
    n
}

#[inline]
fn push_byte(out: &mut [u8], pos: &mut usize, b: u8) {
    if *pos < out.len() {
        out[*pos] = b;
        *pos += 1;
    }
}

#[inline]
fn push_u32(out: &mut [u8], pos: &mut usize, val: u32) {
    let mut num = std::fmt::NumBuffer::new();
    let bytes = val.format_into(&mut num).as_bytes();
    let n = bytes.len().min(out.len().saturating_sub(*pos));
    out[*pos..*pos + n].copy_from_slice(&bytes[..n]);
    *pos += n;
}

fn write_csi_tilde(out: &mut [u8], code: u8, modifier: i32) -> usize {
    let mut pos = 0;
    push_byte(out, &mut pos, 0x1B);
    push_byte(out, &mut pos, b'[');
    push_u32(out, &mut pos, code as u32);
    if modifier > 1 {
        push_byte(out, &mut pos, b';');
        push_u32(out, &mut pos, modifier as u32);
    }
    push_byte(out, &mut pos, b'~');
    pos
}

fn write_cursor_key(out: &mut [u8], letter: char, app_cursor: bool, modifier: i32) -> usize {
    let mut pos = 0;
    push_byte(out, &mut pos, 0x1B);
    if modifier > 1 {
        push_byte(out, &mut pos, b'[');
        push_byte(out, &mut pos, b'1');
        push_byte(out, &mut pos, b';');
        push_u32(out, &mut pos, modifier as u32);
        push_byte(out, &mut pos, letter as u8);
    } else if app_cursor {
        push_byte(out, &mut pos, b'O');
        push_byte(out, &mut pos, letter as u8);
    } else {
        push_byte(out, &mut pos, b'[');
        push_byte(out, &mut pos, letter as u8);
    }
    pos
}

/// Encodes an Android `KeyEvent` into VT100/xterm bytes inside `out`. Returns byte length (0 if unhandled).
pub fn encode_key_event(key_code: i32, meta_state: i32, app_cursor: bool, out: &mut [u8]) -> usize {
    let shift = (meta_state & AMETA_SHIFT_ON) != 0;
    let alt = (meta_state & AMETA_ALT_ON) != 0;
    let ctrl = (meta_state & AMETA_CTRL_ON) != 0;
    let modifier = 1 + if shift { 1 } else { 0 } + if alt { 2 } else { 0 } + if ctrl { 4 } else { 0 };

    match key_code {
        AKEYCODE_ENTER | AKEYCODE_NUMPAD_ENTER => {
            write_bytes(out, if alt { b"\x1b\r" } else { b"\r" })
        }
        AKEYCODE_DEL => write_bytes(
            out,
            if alt {
                b"\x1b\x7f"
            } else if ctrl {
                b"\x08"
            } else {
                b"\x7f"
            },
        ),
        AKEYCODE_FORWARD_DEL => write_csi_tilde(out, 3, modifier),
        AKEYCODE_INSERT => write_csi_tilde(out, 2, modifier),
        AKEYCODE_TAB => write_bytes(out, if shift { b"\x1b[Z" } else { b"\t" }),
        AKEYCODE_ESCAPE => write_bytes(out, b"\x1b"),
        AKEYCODE_DPAD_UP => write_cursor_key(out, 'A', app_cursor, modifier),
        AKEYCODE_DPAD_DOWN => write_cursor_key(out, 'B', app_cursor, modifier),
        AKEYCODE_DPAD_RIGHT => write_cursor_key(out, 'C', app_cursor, modifier),
        AKEYCODE_DPAD_LEFT => write_cursor_key(out, 'D', app_cursor, modifier),
        AKEYCODE_MOVE_HOME => write_cursor_key(out, 'H', app_cursor, modifier),
        AKEYCODE_MOVE_END => write_cursor_key(out, 'F', app_cursor, modifier),
        AKEYCODE_PAGE_UP => write_csi_tilde(out, 5, modifier),
        AKEYCODE_PAGE_DOWN => write_csi_tilde(out, 6, modifier),
        AKEYCODE_F1 => if modifier > 1 { write_cursor_key(out, 'P', false, modifier) } else { write_bytes(out, b"\x1bOP") },
        AKEYCODE_F2 => if modifier > 1 { write_cursor_key(out, 'Q', false, modifier) } else { write_bytes(out, b"\x1bOQ") },
        AKEYCODE_F3 => if modifier > 1 { write_cursor_key(out, 'R', false, modifier) } else { write_bytes(out, b"\x1bOR") },
        AKEYCODE_F4 => if modifier > 1 { write_cursor_key(out, 'S', false, modifier) } else { write_bytes(out, b"\x1bOS") },
        AKEYCODE_F5 => write_csi_tilde(out, 15, modifier),
        AKEYCODE_F6 => write_csi_tilde(out, 17, modifier),
        AKEYCODE_F7 => write_csi_tilde(out, 18, modifier),
        AKEYCODE_F8 => write_csi_tilde(out, 19, modifier),
        AKEYCODE_F9 => write_csi_tilde(out, 20, modifier),
        AKEYCODE_F10 => write_csi_tilde(out, 21, modifier),
        AKEYCODE_F11 => write_csi_tilde(out, 23, modifier),
        AKEYCODE_F12 => write_csi_tilde(out, 24, modifier),
        144..=153 => {
            let d = b'0' + (key_code - 144) as u8;
            write_bytes(out, &[d])
        }
        154 => write_bytes(out, b"/"),
        155 => write_bytes(out, b"*"),
        156 => write_bytes(out, b"-"),
        157 => write_bytes(out, b"+"),
        158 => write_bytes(out, b"."),
        161 => write_bytes(out, b"="),
        _ => 0,
    }
}

/// Encodes a Unicode codepoint with Ctrl/Alt modifiers into UTF-8 PTY bytes.
pub fn encode_codepoint(mut cp: u32, ctrl_down: bool, alt_down: bool, out: &mut [u8]) -> usize {
    if ctrl_down {
        cp = match cp {
            0x61..=0x7A => cp - 0x61 + 1, // 'a'..'z'
            0x41..=0x5A => cp - 0x41 + 1, // 'A'..'Z'
            0x20 | 0x32 | 0x40 => 0,      // Space / '2' / '@'
            0x5B | 0x33 => 27,            // '[' / '3'
            0x5C | 0x34 => 28,            // '\\' / '4'
            0x5D | 0x35 => 29,            // ']' / '5'
            0x5E | 0x36 => 30,            // '^' / '6'
            0x5F | 0x2F | 0x37 => 31,     // '_' / '/' / '7'
            0x38 | 0x3F => 127,           // '8' / '?'
            _ => cp,
        };
    }
    let mut len = 0usize;
    if alt_down && len < out.len() {
        out[len] = 0x1B;
        len += 1;
    }
    if let Some(ch) = char::from_u32(cp) {
        let mut tmp = [0u8; 4];
        let encoded = ch.encode_utf8(&mut tmp).as_bytes();
        let copy_n = encoded.len().min(out.len().saturating_sub(len));
        out[len..len + copy_n].copy_from_slice(&encoded[..copy_n]);
        len += copy_n;
    }
    len
}

/// Encodes an Android `KeyEvent` using the Kitty Keyboard Protocol (`CSI u`) when
/// `kitty_flags & 1 != 0` (disambiguate escape codes), falling back to legacy xterm encoding.
pub fn encode_key_event_kitty(
    key_code: i32,
    meta_state: i32,
    app_cursor: bool,
    kitty_flags: u8,
    out: &mut [u8],
) -> usize {
    if (kitty_flags & 1) == 0 {
        return encode_key_event(key_code, meta_state, app_cursor, out);
    }
    let shift = (meta_state & AMETA_SHIFT_ON) != 0;
    let alt = (meta_state & AMETA_ALT_ON) != 0;
    let ctrl = (meta_state & AMETA_CTRL_ON) != 0;
    let modifier = 1 + if shift { 1 } else { 0 } + if alt { 2 } else { 0 } + if ctrl { 4 } else { 0 };
    let csi_u_code: Option<u32> = match key_code {
        AKEYCODE_ESCAPE => Some(27),
        AKEYCODE_ENTER | AKEYCODE_NUMPAD_ENTER if modifier > 1 => Some(13),
        AKEYCODE_TAB if modifier > 1 => Some(9),
        AKEYCODE_DEL if modifier > 1 => Some(127),
        _ => None,
    };
    if let Some(cp) = csi_u_code {
        let mut pos = 0;
        push_byte(out, &mut pos, 0x1B);
        push_byte(out, &mut pos, b'[');
        push_u32(out, &mut pos, cp);
        if modifier > 1 {
            push_byte(out, &mut pos, b';');
            push_u32(out, &mut pos, modifier as u32);
        }
        push_byte(out, &mut pos, b'u');
        return pos;
    }
    encode_key_event(key_code, meta_state, app_cursor, out)
}

/// Encodes a Unicode codepoint using Kitty Keyboard Protocol (`CSI <cp>;<mod>u`) when
/// `kitty_flags & 1 != 0` and Ctrl or Alt is active, falling back to legacy encoding otherwise.
pub fn encode_codepoint_kitty(
    cp: u32,
    ctrl_down: bool,
    alt_down: bool,
    kitty_flags: u8,
    out: &mut [u8],
) -> usize {
    if (kitty_flags & 1) != 0 && (ctrl_down || alt_down) && cp >= 0x20 {
        let base_cp = if (b'A' as u32..=b'Z' as u32).contains(&cp) {
            cp + 32
        } else {
            cp
        };
        let shift = (b'A' as u32..=b'Z' as u32).contains(&cp);
        let modifier = 1 + if shift { 1 } else { 0 } + if alt_down { 2 } else { 0 } + if ctrl_down { 4 } else { 0 };
        let mut pos = 0;
        push_byte(out, &mut pos, 0x1B);
        push_byte(out, &mut pos, b'[');
        push_u32(out, &mut pos, base_cp);
        push_byte(out, &mut pos, b';');
        push_u32(out, &mut pos, modifier as u32);
        push_byte(out, &mut pos, b'u');
        return pos;
    }
    encode_codepoint(cp, ctrl_down, alt_down, out)
}

/// Encodes a custom Extra-Keys label (e.g. "ESC", "TAB", "F1", "CTRL+C", "ALT+BKSP", "\n")
/// into raw VT100/xterm PTY bytes.
pub fn encode_custom_key(label: &str, ctrl: bool, alt: bool, app_cursor: bool) -> Vec<u8> {
    if label.is_empty() {
        return Vec::new();
    }
    let meta = if ctrl { AMETA_CTRL_ON } else { 0 } | if alt { AMETA_ALT_ON } else { 0 };
    let mut buf = [0u8; 32];

    let mapped_kc = match label {
        "ESC" => Some(AKEYCODE_ESCAPE),
        "TAB" => Some(AKEYCODE_TAB),
        "ENTER" | "RET" => Some(AKEYCODE_ENTER),
        "BKSP" => Some(AKEYCODE_DEL),
        "DEL" => Some(AKEYCODE_FORWARD_DEL),
        "INS" => Some(AKEYCODE_INSERT),
        "▲" | "UP" => Some(AKEYCODE_DPAD_UP),
        "▼" | "DOWN" => Some(AKEYCODE_DPAD_DOWN),
        "◀" | "LEFT" => Some(AKEYCODE_DPAD_LEFT),
        "▶" | "RIGHT" => Some(AKEYCODE_DPAD_RIGHT),
        "HOME" => Some(AKEYCODE_MOVE_HOME),
        "END" => Some(AKEYCODE_MOVE_END),
        "PGUP" => Some(AKEYCODE_PAGE_UP),
        "PGDN" => Some(AKEYCODE_PAGE_DOWN),
        "F1" => Some(AKEYCODE_F1),
        "F2" => Some(AKEYCODE_F2),
        "F3" => Some(AKEYCODE_F3),
        "F4" => Some(AKEYCODE_F4),
        "F5" => Some(AKEYCODE_F5),
        "F6" => Some(AKEYCODE_F6),
        "F7" => Some(AKEYCODE_F7),
        "F8" => Some(AKEYCODE_F8),
        "F9" => Some(AKEYCODE_F9),
        "F10" => Some(AKEYCODE_F10),
        "F11" => Some(AKEYCODE_F11),
        "F12" => Some(AKEYCODE_F12),
        _ => None,
    };

    if let Some(kc) = mapped_kc {
        let n = encode_key_event(kc, meta, app_cursor, &mut buf);
        return buf[..n].to_vec();
    }

    if label == "SPACE" || label == "SPC" {
        let n = encode_codepoint(b' ' as u32, ctrl, alt, &mut buf);
        return buf[..n].to_vec();
    }

    if let Some(sub) = label.strip_prefix("CTRL+")
        && !sub.is_empty()
    {
        let cp = if sub == "SPACE" || sub == "SPC" {
            b' ' as u32
        } else {
            sub.chars().next().map(|c| c as u32).unwrap_or(0)
        };
        let n = encode_codepoint(cp, true, alt, &mut buf);
        return buf[..n].to_vec();
    }

    if let Some(sub) = label.strip_prefix("ALT+")
        && !sub.is_empty()
    {
        if sub == "BKSP" || sub == "DEL" {
            let n = encode_key_event(AKEYCODE_DEL, meta | AMETA_ALT_ON, app_cursor, &mut buf);
            return buf[..n].to_vec();
        }
        let cp = sub.chars().next().map(|c| c as u32).unwrap_or(0);
        let n = encode_codepoint(cp, ctrl, true, &mut buf);
        return buf[..n].to_vec();
    }

    // Expand \n, \r, \t, \e escapes
    let mut expanded = String::with_capacity(label.len());
    let mut chars = label.chars().peekable();
    while let Some(c) = chars.next() {
        if c == '\\'
            && let Some(&nx) = chars.peek()
        {
            match nx {
                'n' | 'r' => {
                    expanded.push('\r');
                    chars.next();
                    continue;
                }
                't' => {
                    expanded.push('\t');
                    chars.next();
                    continue;
                }
                'e' => {
                    expanded.push('\x1b');
                    chars.next();
                    continue;
                }
                _ => {}
            }
        }
        expanded.push(c);
    }

    let mut out = Vec::with_capacity(expanded.len() + 4);
    let mut it = expanded.chars();
    if let Some(first) = it.next() {
        let n = encode_codepoint(first as u32, ctrl, alt, &mut buf);
        out.extend_from_slice(&buf[..n]);
        out.extend_from_slice(it.as_str().as_bytes());
    }
    out
}

/// Encodes an SGR 1006 mouse event into `out`.
pub fn encode_sgr_mouse(
    button: i32,
    col: i32,
    row: i32,
    max_cols: i32,
    max_rows: i32,
    pressed: bool,
    out: &mut [u8],
) -> usize {
    let c = col.clamp(1, max_cols.max(1));
    let r = row.clamp(1, max_rows.max(1));
    let mut nb = std::fmt::NumBuffer::new();
    let mut pos = 0usize;
    let mut push = |bytes: &[u8]| {
        let rem = out.len().saturating_sub(pos);
        let n = bytes.len().min(rem);
        out[pos..pos + n].copy_from_slice(&bytes[..n]);
        pos += n;
    };
    push(b"\x1b[<");
    push(button.format_into(&mut nb).as_bytes());
    push(b";");
    push(c.format_into(&mut nb).as_bytes());
    push(b";");
    push(r.format_into(&mut nb).as_bytes());
    push(if pressed { b"M" } else { b"m" });
    pos
}

/// Resolves Android hardware keyboard shortcuts for terminal sessions:
/// 0=none, 1=copy, 2=paste, 3=new session, 4=close session, 5=zoom in, 6=zoom out, 7=reset zoom.
pub fn resolve_shortcut(key_code: i32, ctrl: bool, alt: bool, shift: bool) -> i32 {
    if !ctrl {
        return 0;
    }
    if alt && !shift {
        // Official Termux Ctrl+Alt shortcuts
        return match key_code {
            31 => 3,      // Ctrl+Alt+C -> new session
            50 => 2,      // Ctrl+Alt+V -> paste
            81 | 70 | 157 => 5, // Ctrl+Alt++ -> zoom in
            69 | 156 => 6,      // Ctrl+Alt+- -> zoom out
            _ => 0,
        };
    }
    if alt {
        return 0;
    }
    if shift {
        return match key_code {
            31 => 1,      // KEYCODE_C
            50 => 2,      // KEYCODE_V
            48 => 3,      // KEYCODE_T
            51 => 4,      // KEYCODE_W
            81 | 70 => 5, // KEYCODE_PLUS | KEYCODE_EQUALS
            _ => 0,
        };
    }
    match key_code {
        81 | 70 | 157 => 5, // KEYCODE_PLUS | KEYCODE_EQUALS | KEYCODE_NUMPAD_ADD
        69 | 156 => 6,      // KEYCODE_MINUS | KEYCODE_NUMPAD_SUBTRACT
        7 | 144 => 7,       // KEYCODE_0 | KEYCODE_NUMPAD_0
        _ => 0,
    }
}

#[cfg(test)]
mod shortcut_tests {
    use super::resolve_shortcut;

    #[test]
    fn resolves_hardware_shortcuts() {
        assert_eq!(resolve_shortcut(31, true, false, true), 1);  // Ctrl+Shift+C
        assert_eq!(resolve_shortcut(50, true, false, true), 2);  // Ctrl+Shift+V
        assert_eq!(resolve_shortcut(48, true, false, true), 3);  // Ctrl+Shift+T
        assert_eq!(resolve_shortcut(51, true, false, true), 4);  // Ctrl+Shift+W
        assert_eq!(resolve_shortcut(70, true, false, false), 5); // Ctrl+=
        assert_eq!(resolve_shortcut(69, true, false, false), 6); // Ctrl+-
        assert_eq!(resolve_shortcut(7, true, false, false), 7);  // Ctrl+0
        assert_eq!(resolve_shortcut(31, false, false, true), 0); // no Ctrl
        assert_eq!(resolve_shortcut(31, true, true, true), 0);   // Alt blocks
    }

    #[test]
    fn kitty_csi_u_encodes_escape_and_ctrl_keys() {
        let mut buf = [0u8; 32];
        let n1 = super::encode_key_event_kitty(super::AKEYCODE_ESCAPE, 0, false, 1, &mut buf);
        assert_eq!(&buf[..n1], b"\x1b[27u");
        let n2 = super::encode_codepoint_kitty('i' as u32, true, false, 1, &mut buf);
        assert_eq!(&buf[..n2], b"\x1b[105;5u");
        // Legacy mode unchanged when kitty_flags == 0
        let n3 = super::encode_key_event_kitty(super::AKEYCODE_ESCAPE, 0, false, 0, &mut buf);
        assert_eq!(&buf[..n3], b"\x1b");
    }
}
