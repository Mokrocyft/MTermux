//! Native RFC 8259 JSON serializer/parser for MTermux settings & SSH profile backups.
//!
//! Eliminates `org.json.JSONObject` / `JSONArray` from Kotlin while staying 100% compatible
//! with existing `mtermux_backup.json` files.

use std::fs;
use std::path::Path;

const GS: char = '\x1D';
const RS: char = '\x1E';
const US: char = '\x1F';

fn push_json_str(out: &mut String, s: &str) {
    out.push('"');
    for ch in s.chars() {
        match ch {
            '"' => out.push_str("\\\""),
            '\\' => out.push_str("\\\\"),
            '\n' => out.push_str("\\n"),
            '\r' => out.push_str("\\r"),
            '\t' => out.push_str("\\t"),
            '\x08' => out.push_str("\\b"),
            '\x0C' => out.push_str("\\f"),
            c if (c as u32) < 0x20 => {
                use std::fmt::Write;
                let _ = write!(out, "\\u{:04x}", c as u32);
            }
            c => out.push(c),
        }
    }
    out.push('"');
}

/// Writes `mtermux_backup.json` from unit-separated (`\x1F`) / record-separated (`\x1E`)
/// preference and SSH profile tables.
pub fn export_backup_json(prefs_records: &str, ssh_records: &str, out_path: &str) -> bool {
    let path = Path::new(out_path.trim());
    if out_path.trim().is_empty() {
        return false;
    }
    if let Some(parent) = path.parent() {
        let _ = fs::create_dir_all(parent);
    }

    let mut out = String::with_capacity(prefs_records.len() + ssh_records.len() + 256);
    out.push_str("{\n");
    let mut first_top = true;

    for rec in prefs_records.split(RS) {
        if rec.is_empty() {
            continue;
        }
        let mut parts = rec.splitn(3, US);
        let (Some(ty), Some(key), Some(val)) = (parts.next(), parts.next(), parts.next()) else {
            continue;
        };
        if key.is_empty() || key.starts_with("ssh_servers_") {
            continue;
        }
        if !first_top {
            out.push_str(",\n");
        }
        first_top = false;
        out.push_str("  ");
        push_json_str(&mut out, key);
        out.push_str(": {\"t\": ");
        push_json_str(&mut out, ty);
        out.push_str(", \"v\": ");
        match ty {
            "b" => out.push_str(if val == "true" { "true" } else { "false" }),
            "i" | "l" => {
                if val.parse::<i64>().is_ok() {
                    out.push_str(val);
                } else {
                    out.push('0');
                }
            }
            "f" => {
                if val.parse::<f64>().is_ok_and(|x| x.is_finite()) {
                    out.push_str(val);
                } else {
                    out.push('0');
                }
            }
            _ => push_json_str(&mut out, val),
        }
        out.push('}');
    }

    if !first_top {
        out.push_str(",\n");
    }
    out.push_str("  \"_ssh_profiles\": [\n");
    let mut first_ssh = true;
    for rec in ssh_records.split(RS) {
        if rec.is_empty() {
            continue;
        }
        let f: Vec<&str> = rec.split(US).collect();
        if f.len() < 18 {
            continue;
        }
        if !first_ssh {
            out.push_str(",\n");
        }
        first_ssh = false;
        out.push_str("    {");
        let str_fields: [(&str, &str); 11] = [
            ("id", f[0]),
            ("label", f[1]),
            ("host", f[2]),
            ("username", f[4]),
            ("keyPath", f[6]),
            ("startupCommand", f[7]),
            ("localForwards", f[10]),
            ("remoteForwards", f[11]),
            ("dynamicSocksPort", f[12]),
            ("jumpHost", f[13]),
            ("customFlags", f[17]),
        ];
        let mut first_k = true;
        for (k, v) in str_fields {
            if !first_k {
                out.push_str(", ");
            }
            first_k = false;
            push_json_str(&mut out, k);
            out.push_str(": ");
            push_json_str(&mut out, v);
        }
        let int_fields: [(&str, &str); 3] = [("port", f[3]), ("authType", f[5]), ("keepAliveSec", f[14])];
        for (k, v) in int_fields {
            out.push_str(", ");
            push_json_str(&mut out, k);
            out.push_str(": ");
            if v.parse::<i64>().is_ok() {
                out.push_str(v);
            } else {
                out.push('0');
            }
        }
        let bool_fields: [(&str, &str); 4] = [
            ("useCompression", f[8]),
            ("forwardAgent", f[9]),
            ("tunnelOnlyN", f[15]),
            ("ipv4Only", f[16]),
        ];
        for (k, v) in bool_fields {
            out.push_str(", ");
            push_json_str(&mut out, k);
            out.push_str(": ");
            out.push_str(if v == "true" { "true" } else { "false" });
        }
        out.push('}');
    }
    out.push_str("\n  ]\n}\n");

    fs::write(path, out.as_bytes()).is_ok()
}

// =========================================================================
// Minimal RFC 8259 JSON parser (zero external crates)
// =========================================================================

enum JsonVal {
    Null,
    Bool(bool),
    Num(String),
    Str(String),
    Arr(Vec<JsonVal>),
    Obj(Vec<(String, JsonVal)>),
}

impl JsonVal {
    fn as_str(&self) -> Option<&str> {
        match self {
            JsonVal::Str(s) => Some(s),
            _ => None,
        }
    }
    fn as_bool(&self) -> Option<bool> {
        match self {
            JsonVal::Bool(b) => Some(*b),
            _ => None,
        }
    }
    fn as_num_str(&self) -> Option<&str> {
        match self {
            JsonVal::Num(s) => Some(s),
            _ => None,
        }
    }
    fn get(&self, key: &str) -> Option<&JsonVal> {
        match self {
            JsonVal::Obj(entries) => entries.iter().find(|(k, _)| k == key).map(|(_, v)| v),
            _ => None,
        }
    }
}

struct JsonParser<'a> {
    b: &'a [u8],
    i: usize,
}

impl<'a> JsonParser<'a> {
    fn skip_ws(&mut self) {
        while self.i < self.b.len() && matches!(self.b[self.i], b' ' | b'\t' | b'\n' | b'\r') {
            self.i += 1;
        }
    }

    fn parse_val(&mut self, depth: usize) -> Option<JsonVal> {
        if depth > 32 {
            return None;
        }
        self.skip_ws();
        let &ch = self.b.get(self.i)?;
        match ch {
            b'"' => self.parse_str().map(JsonVal::Str),
            b'{' => self.parse_obj(depth + 1),
            b'[' => self.parse_arr(depth + 1),
            b't' if self.b[self.i..].starts_with(b"true") => {
                self.i += 4;
                Some(JsonVal::Bool(true))
            }
            b'f' if self.b[self.i..].starts_with(b"false") => {
                self.i += 5;
                Some(JsonVal::Bool(false))
            }
            b'n' if self.b[self.i..].starts_with(b"null") => {
                self.i += 4;
                Some(JsonVal::Null)
            }
            b'-' | b'0'..=b'9' => {
                let start = self.i;
                while self.i < self.b.len()
                    && matches!(
                        self.b[self.i],
                        b'-' | b'+' | b'.' | b'e' | b'E' | b'0'..=b'9'
                    )
                {
                    self.i += 1;
                }
                std::str::from_utf8(&self.b[start..self.i])
                    .ok()
                    .map(|s| JsonVal::Num(s.to_string()))
            }
            _ => None,
        }
    }

    fn parse_hex4(&mut self) -> Option<u16> {
        let slice = self.b.get(self.i..self.i + 4)?;
        self.i += 4;
        let s = std::str::from_utf8(slice).ok()?;
        u16::from_str_radix(s, 16).ok()
    }

    fn parse_str(&mut self) -> Option<String> {
        if *self.b.get(self.i)? != b'"' {
            return None;
        }
        self.i += 1;
        let mut out = String::new();
        while self.i < self.b.len() {
            let ch = self.b[self.i];
            if ch == b'"' {
                self.i += 1;
                return Some(out);
            }
            if ch == b'\\' {
                self.i += 1;
                let esc = *self.b.get(self.i)?;
                self.i += 1;
                match esc {
                    b'"' => out.push('"'),
                    b'\\' => out.push('\\'),
                    b'/' => out.push('/'),
                    b'b' => out.push('\x08'),
                    b'f' => out.push('\x0C'),
                    b'n' => out.push('\n'),
                    b'r' => out.push('\r'),
                    b't' => out.push('\t'),
                    b'u' => {
                        let u1 = self.parse_hex4()?;
                        if (0xD800..=0xDBFF).contains(&u1)
                            && self.b.get(self.i..self.i + 2) == Some(b"\\u")
                        {
                            self.i += 2;
                            let u2 = self.parse_hex4()?;
                            let cp = 0x10000
                                + (((u1 as u32 - 0xD800) << 10) | (u2 as u32 - 0xDC00));
                            if let Some(c) = char::from_u32(cp) {
                                out.push(c);
                            }
                        } else if let Some(c) = char::from_u32(u1 as u32) {
                            out.push(c);
                        }
                    }
                    _ => return None,
                }
            } else {
                let rest = std::str::from_utf8(&self.b[self.i..]).ok()?;
                let c = rest.chars().next()?;
                out.push(c);
                self.i += c.len_utf8();
            }
        }
        None
    }

    fn parse_obj(&mut self, depth: usize) -> Option<JsonVal> {
        self.i += 1;
        let mut entries = Vec::new();
        self.skip_ws();
        if self.b.get(self.i) == Some(&b'}') {
            self.i += 1;
            return Some(JsonVal::Obj(entries));
        }
        loop {
            self.skip_ws();
            let k = self.parse_str()?;
            self.skip_ws();
            if self.b.get(self.i) != Some(&b':') {
                return None;
            }
            self.i += 1;
            let v = self.parse_val(depth)?;
            entries.push((k, v));
            self.skip_ws();
            match self.b.get(self.i)? {
                b',' => self.i += 1,
                b'}' => {
                    self.i += 1;
                    return Some(JsonVal::Obj(entries));
                }
                _ => return None,
            }
        }
    }

    fn parse_arr(&mut self, depth: usize) -> Option<JsonVal> {
        self.i += 1;
        let mut items = Vec::new();
        self.skip_ws();
        if self.b.get(self.i) == Some(&b']') {
            self.i += 1;
            return Some(JsonVal::Arr(items));
        }
        loop {
            let v = self.parse_val(depth)?;
            items.push(v);
            self.skip_ws();
            match self.b.get(self.i)? {
                b',' => self.i += 1,
                b']' => {
                    self.i += 1;
                    return Some(JsonVal::Arr(items));
                }
                _ => return None,
            }
        }
    }
}

/// Parses `mtermux_backup.json` and returns `<prefs_section>\x1D<ssh_section>`,
/// or empty string on error.
pub fn import_backup_json(in_path: &str) -> String {
    let Ok(bytes) = fs::read(in_path.trim()) else {
        return String::new();
    };
    let mut parser = JsonParser { b: &bytes, i: 0 };
    let Some(JsonVal::Obj(entries)) = parser.parse_val(0) else {
        return String::new();
    };

    let mut prefs_out = String::new();
    let mut ssh_out = String::new();

    for (k, v) in &entries {
        if k == "_ssh_profiles" {
            if let JsonVal::Arr(arr) = v {
                for o in arr {
                    let host = o.get("host").and_then(JsonVal::as_str).unwrap_or("").trim();
                    if host.is_empty() {
                        continue;
                    }
                    if !ssh_out.is_empty() {
                        ssh_out.push(RS);
                    }
                    fn get_s<'a>(o: &'a JsonVal, name: &str, def: &'a str) -> &'a str {
                        o.get(name).and_then(JsonVal::as_str).unwrap_or(def)
                    }
                    fn get_i<'a>(o: &'a JsonVal, name: &str, def: &'a str) -> &'a str {
                        o.get(name).and_then(JsonVal::as_num_str).unwrap_or(def)
                    }
                    fn get_b(o: &JsonVal, name: &str) -> &'static str {
                        if o.get(name).and_then(JsonVal::as_bool).unwrap_or(false) {
                            "true"
                        } else {
                            "false"
                        }
                    }
                    let fields = [
                        get_s(o, "id", ""),
                        get_s(o, "label", host),
                        host,
                        get_i(o, "port", "22"),
                        get_s(o, "username", "root"),
                        get_i(o, "authType", "0"),
                        get_s(o, "keyPath", ""),
                        get_s(o, "startupCommand", ""),
                        get_b(o, "useCompression"),
                        get_b(o, "forwardAgent"),
                        get_s(o, "localForwards", ""),
                        get_s(o, "remoteForwards", ""),
                        get_s(o, "dynamicSocksPort", ""),
                        get_s(o, "jumpHost", ""),
                        get_i(o, "keepAliveSec", "0"),
                        get_b(o, "tunnelOnlyN"),
                        get_b(o, "ipv4Only"),
                        get_s(o, "customFlags", ""),
                    ];
                    for (idx, f) in fields.iter().enumerate() {
                        if idx > 0 {
                            ssh_out.push(US);
                        }
                        ssh_out.push_str(f);
                    }
                }
            }
            continue;
        }
        let Some(ty) = v.get("t").and_then(JsonVal::as_str) else {
            continue;
        };
        let val_str: String = match (ty, v.get("v")) {
            ("b", Some(JsonVal::Bool(b))) => if *b { "true" } else { "false" }.to_string(),
            ("i" | "l" | "f", Some(JsonVal::Num(n))) => n.clone(),
            ("s", Some(JsonVal::Str(s))) => s.clone(),
            _ => continue,
        };
        if !prefs_out.is_empty() {
            prefs_out.push(RS);
        }
        prefs_out.push_str(ty);
        prefs_out.push(US);
        prefs_out.push_str(k);
        prefs_out.push(US);
        prefs_out.push_str(&val_str);
    }

    format!("{prefs_out}{GS}{ssh_out}")
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::time::{SystemTime, UNIX_EPOCH};

    #[test]
    fn json_backup_roundtrip_preserves_prefs_and_ssh() {
        let ns = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .map(|d| d.as_nanos())
            .unwrap_or(0);
        let path = std::env::temp_dir().join(format!("mtermux_bak_{}_{ns}.json", std::process::id()));
        let prefs = format!("b{US}keep_on{US}true{RS}i{US}font_sz{US}15{RS}s{US}note{US}a\"b\\c\nd");
        let ssh = format!(
            "id1{US}Prod{US}10.0.0.1{US}2222{US}admin{US}1{US}/k{US}ls{US}true{US}false{US}{US}{US}{US}{US}30{US}false{US}true{US}-v"
        );
        assert!(export_backup_json(&prefs, &ssh, path.to_str().unwrap_or("")));
        let imported = import_backup_json(path.to_str().unwrap_or(""));
        let (p_back, s_back) = imported.split_once(GS).unwrap_or(("", ""));
        assert!(p_back.contains("keep_on"));
        assert!(p_back.contains("a\"b\\c\nd"));
        assert!(s_back.contains("10.0.0.1"));
        assert!(s_back.contains("2222"));
        let _ = fs::remove_file(&path);
    }
}
