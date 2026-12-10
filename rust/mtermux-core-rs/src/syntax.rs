//! Multi-Language Code Syntax Highlighter Lexer operating on UTF-16 code units.
//! Emits packed triples: [start_utf16_idx, end_utf16_idx, token_category].
//! Categories:
//!   1 = Keyword / Control Flow
//!   2 = String / Char / Template Literal
//!   3 = Comment (Line / Block / XML)
//!   4 = Number / Hex / Boolean / Null
//!   5 = Function Call / Shell Variable ($VAR) / Builtin / Type
//!   6 = Preprocessor (#include) / Decorator (@Annot) / CLI Flag (--flag)
//!   7 = Markup Tag (<tag>) / Config Key ("key":) / Markdown Heading (###)

const MAX_CODE_UNITS: usize = 131_072;
const MAX_TRIPLES: usize = 8_192;

#[inline]
fn is_ident_start(ch: u16) -> bool {
    (b'a' as u16..=b'z' as u16).contains(&ch)
        || (b'A' as u16..=b'Z' as u16).contains(&ch)
        || ch == b'_' as u16
}

#[inline]
fn is_digit(ch: u16) -> bool {
    (b'0' as u16..=b'9' as u16).contains(&ch)
}

#[inline]
fn is_ident_cont(ch: u16) -> bool {
    is_ident_start(ch) || is_digit(ch)
}

#[inline]
fn is_hex_digit(ch: u16) -> bool {
    is_digit(ch)
        || (b'a' as u16..=b'f' as u16).contains(&ch)
        || (b'A' as u16..=b'F' as u16).contains(&ch)
        || ch == b'_' as u16
}

fn classify_identifier(buf: &[u16], start: usize, end: usize) -> i32 {
    let len = end - start;
    if !(2..=20).contains(&len) {
        return 0;
    }
    let mut w = [0u8; 20];
    for (idx, &c) in buf[start..end].iter().enumerate() {
        if c > 127 {
            return 0;
        }
        w[idx] = c as u8;
    }
    let word = match std::str::from_utf8(&w[..len]) {
        Ok(s) => s,
        Err(_) => return 0,
    };

    match word {
        "true" | "false" | "null" | "nullptr" | "None" | "True" | "False" | "nil"
        | "undefined" | "NaN" => 4,

        "if" | "else" | "elif" | "fi" | "then" | "for" | "while" | "do" | "done" | "until"
        | "case" | "esac" | "in" | "function" | "return" | "break" | "continue" | "switch"
        | "default" | "try" | "catch" | "finally" | "throw" | "raise" | "except" | "with"
        | "as" | "import" | "from" | "export" | "package" | "class" | "struct" | "enum"
        | "interface" | "trait" | "impl" | "pub" | "priv" | "private" | "protected"
        | "public" | "internal" | "open" | "final" | "abstract" | "override" | "virtual"
        | "static" | "const" | "constexpr" | "val" | "var" | "let" | "mut" | "fn" | "fun"
        | "def" | "lambda" | "async" | "await" | "yield" | "match" | "where" | "type"
        | "typedef" | "typename" | "template" | "namespace" | "using" | "new" | "delete"
        | "this" | "super" | "self" | "sizeof" | "typeof" | "instanceof" | "is" | "when"
        | "object" | "companion" | "init" | "defer" | "go" | "chan" | "select"
        | "fallthrough" | "local" | "readonly" | "declare" | "typeset" | "unset" | "shift"
        | "exit" | "source" | "unsafe" | "extern" | "crate" | "mod" | "ref" | "move" => 1,

        "void" | "int" | "long" | "short" | "char" | "float" | "double" | "bool" | "boolean"
        | "byte" | "usize" | "isize" | "u8" | "u16" | "u32" | "u64" | "i8" | "i16" | "i32"
        | "i64" | "f32" | "f64" | "size_t" | "ssize_t" | "uint8_t" | "uint16_t" | "uint32_t"
        | "uint64_t" | "int8_t" | "int16_t" | "int32_t" | "int64_t" | "String" | "Int"
        | "Long" | "Float" | "Double" | "Boolean" | "Unit" | "Any" | "List" | "Map" | "Set"
        | "Array" | "Vec" | "Option" | "Result" | "Some" | "Ok" | "Err" | "std" | "string"
        | "vector" | "auto" | "echo" | "printf" | "read" | "cd" | "pwd" | "ls" | "cat"
        | "grep" | "sed" | "awk" | "find" | "xargs" | "chmod" | "chown" | "mkdir" | "rm"
        | "cp" | "mv" | "ln" | "tar" | "curl" | "wget" | "ssh" | "scp" | "sftp" | "git"
        | "apt" | "pkg" | "dpkg" | "su" | "sudo" | "print" | "len" | "range" | "str"
        | "dict" | "list" | "set" | "tuple" => 5,

        _ => 0,
    }
}

pub fn tokenize_code_syntax_utf16(chars: &[u16], file_name: &str) -> Vec<i32> {
    if chars.is_empty() {
        return Vec::new();
    }
    let fname = file_name.to_ascii_lowercase();
    let ends_with = |suffix: &str| fname.ends_with(suffix);

    let is_xml_or_svg = ends_with(".xml")
        || ends_with(".html")
        || ends_with(".htm")
        || ends_with(".svg")
        || ends_with(".plist")
        || ends_with(".xhtml");
    let is_markdown = ends_with(".md") || ends_with(".markdown");
    let is_config = ends_with(".json")
        || ends_with(".yaml")
        || ends_with(".yml")
        || ends_with(".toml")
        || ends_with(".ini")
        || ends_with(".conf")
        || ends_with(".cfg")
        || ends_with(".properties");
    let is_shell_or_py = ends_with(".sh")
        || ends_with(".bash")
        || ends_with(".zsh")
        || ends_with(".py")
        || ends_with(".pyw")
        || ends_with(".rb")
        || ends_with(".pl")
        || ends_with(".env")
        || is_config
        || fname == ".bashrc"
        || fname == ".profile"
        || fname == "makefile"
        || fname == "dockerfile"
        || fname == "cmakelists.txt";

    let limit = chars.len().min(MAX_CODE_UNITS);
    let mut out = Vec::with_capacity(2048 * 3);

    #[inline]
    fn push_token(out: &mut Vec<i32>, s: usize, e: usize, cat: i32) {
        if e > s && (out.len() / 3) < MAX_TRIPLES {
            out.push(s as i32);
            out.push(e as i32);
            out.push(cat);
        }
    }

    let mut i = 0usize;
    let mut at_line_start = true;

    while i < limit && (out.len() / 3) < MAX_TRIPLES {
        let c = chars[i];
        if c == b'\n' as u16 || c == b'\r' as u16 {
            at_line_start = true;
            i += 1;
            continue;
        }
        if c == b' ' as u16 || c == b'\t' as u16 {
            i += 1;
            continue;
        }

        // 1. Markdown headings / inline & fenced code
        if is_markdown {
            if at_line_start && c == b'#' as u16 {
                let s = i;
                while i < limit && chars[i] != b'\n' as u16 {
                    i += 1;
                }
                push_token(&mut out, s, i, 7);
                at_line_start = false;
                continue;
            }
            if c == b'`' as u16 {
                let s = i;
                i += 1;
                if i + 1 < limit && chars[i] == b'`' as u16 && chars[i + 1] == b'`' as u16 {
                    i += 2;
                    while i + 2 < limit
                        && !(chars[i] == b'`' as u16
                            && chars[i + 1] == b'`' as u16
                            && chars[i + 2] == b'`' as u16)
                    {
                        i += 1;
                    }
                    i = if i + 2 < limit { i + 3 } else { limit };
                } else {
                    while i < limit && chars[i] != b'`' as u16 && chars[i] != b'\n' as u16 {
                        i += 1;
                    }
                    if i < limit && chars[i] == b'`' as u16 {
                        i += 1;
                    }
                }
                push_token(&mut out, s, i, 2);
                at_line_start = false;
                continue;
            }
        }

        // 2. XML / HTML / SVG comments and tags
        let is_xml_comment_start = c == b'<' as u16
            && i + 3 < limit
            && chars[i + 1] == b'!' as u16
            && chars[i + 2] == b'-' as u16
            && chars[i + 3] == b'-' as u16;
        if is_xml_or_svg || is_xml_comment_start {
            if is_xml_comment_start {
                let s = i;
                i += 4;
                while i + 2 < limit
                    && !(chars[i] == b'-' as u16
                        && chars[i + 1] == b'-' as u16
                        && chars[i + 2] == b'>' as u16)
                {
                    i += 1;
                }
                i = if i + 2 < limit { i + 3 } else { limit };
                push_token(&mut out, s, i, 3);
                at_line_start = false;
                continue;
            }
            if is_xml_or_svg && c == b'<' as u16 {
                let s = i;
                i += 1;
                if i < limit
                    && (chars[i] == b'/' as u16 || chars[i] == b'?' as u16 || chars[i] == b'!' as u16)
                {
                    i += 1;
                }
                while i < limit
                    && (is_ident_cont(chars[i]) || chars[i] == b':' as u16 || chars[i] == b'-' as u16)
                {
                    i += 1;
                }
                push_token(&mut out, s, i, 7);
                while i < limit && chars[i] != b'>' as u16 {
                    if chars[i] == b'"' as u16 || chars[i] == b'\'' as u16 {
                        let q = chars[i];
                        let qs = i;
                        i += 1;
                        while i < limit && chars[i] != q {
                            if chars[i] == b'\\' as u16 && i + 1 < limit {
                                i += 1;
                            }
                            i += 1;
                        }
                        if i < limit {
                            i += 1;
                        }
                        push_token(&mut out, qs, i, 2);
                    } else if is_ident_start(chars[i]) {
                        let a_start = i;
                        i += 1;
                        while i < limit
                            && (is_ident_cont(chars[i])
                                || chars[i] == b'-' as u16
                                || chars[i] == b':' as u16)
                        {
                            i += 1;
                        }
                        push_token(&mut out, a_start, i, 6);
                    } else if chars[i] == b'/' as u16
                        && i + 1 < limit
                        && chars[i + 1] == b'>' as u16
                    {
                        push_token(&mut out, i, i + 2, 7);
                        i += 2;
                        break;
                    } else {
                        i += 1;
                    }
                }
                if i < limit && chars[i] == b'>' as u16 {
                    push_token(&mut out, i, i + 1, 7);
                    i += 1;
                }
                at_line_start = false;
                continue;
            }
        }

        // 3. C/C++/JS/Kotlin/Go/Rust Comments
        if c == b'/' as u16 && i + 1 < limit {
            if chars[i + 1] == b'/' as u16 {
                let s = i;
                i += 2;
                while i < limit && chars[i] != b'\n' as u16 {
                    i += 1;
                }
                push_token(&mut out, s, i, 3);
                at_line_start = false;
                continue;
            }
            if chars[i + 1] == b'*' as u16 {
                let s = i;
                i += 2;
                while i + 1 < limit
                    && !(chars[i] == b'*' as u16 && chars[i + 1] == b'/' as u16)
                {
                    i += 1;
                }
                i = if i + 1 < limit { i + 2 } else { limit };
                push_token(&mut out, s, i, 3);
                at_line_start = false;
                continue;
            }
        }

        // 4. Hash (#): Shebang / Preprocessor / Comment
        if c == b'#' as u16 {
            if i == 0 && i + 1 < limit && chars[i + 1] == b'!' as u16 {
                let s = i;
                while i < limit && chars[i] != b'\n' as u16 {
                    i += 1;
                }
                push_token(&mut out, s, i, 6);
                at_line_start = false;
                continue;
            }
            if !is_shell_or_py && at_line_start {
                let s = i;
                i += 1;
                while i < limit && (chars[i] == b' ' as u16 || chars[i] == b'\t' as u16) {
                    i += 1;
                }
                while i < limit && is_ident_cont(chars[i]) {
                    i += 1;
                }
                push_token(&mut out, s, i, 6);
                at_line_start = false;
                continue;
            }
            let s = i;
            while i < limit && chars[i] != b'\n' as u16 {
                i += 1;
            }
            push_token(&mut out, s, i, 3);
            at_line_start = false;
            continue;
        }

        // 5. INI / TOML section headers
        if is_config && at_line_start && c == b'[' as u16 {
            let s = i;
            i += 1;
            while i < limit && chars[i] != b']' as u16 && chars[i] != b'\n' as u16 {
                i += 1;
            }
            if i < limit && chars[i] == b']' as u16 {
                i += 1;
            }
            push_token(&mut out, s, i, 7);
            at_line_start = false;
            continue;
        }

        // 6. Strings
        if c == b'"' as u16 || c == b'\'' as u16 || c == b'`' as u16 {
            let q = c;
            let s = i;
            i += 1;
            if (q == b'"' as u16 || q == b'\'' as u16)
                && i + 1 < limit
                && chars[i] == q
                && chars[i + 1] == q
            {
                i += 2;
                while i + 2 < limit && !(chars[i] == q && chars[i + 1] == q && chars[i + 2] == q) {
                    if chars[i] == b'\\' as u16 && i + 1 < limit {
                        i += 1;
                    }
                    i += 1;
                }
                i = if i + 2 < limit { i + 3 } else { limit };
                push_token(&mut out, s, i, 2);
            } else {
                while i < limit && chars[i] != q && (q == b'`' as u16 || chars[i] != b'\n' as u16) {
                    if chars[i] == b'\\' as u16 && i + 1 < limit {
                        i += 1;
                    }
                    i += 1;
                }
                if i < limit && chars[i] == q {
                    i += 1;
                }
                let mut look = i;
                while look < limit && (chars[look] == b' ' as u16 || chars[look] == b'\t' as u16) {
                    look += 1;
                }
                let cat = if q == b'"' as u16 && look < limit && chars[look] == b':' as u16 {
                    7
                } else {
                    2
                };
                push_token(&mut out, s, i, cat);
            }
            at_line_start = false;
            continue;
        }

        // 7. Shell Variables
        if c == b'$' as u16 && i + 1 < limit {
            let nx = chars[i + 1];
            if nx == b'{' as u16 {
                let s = i;
                i += 2;
                while i < limit && chars[i] != b'}' as u16 && chars[i] != b'\n' as u16 {
                    i += 1;
                }
                if i < limit && chars[i] == b'}' as u16 {
                    i += 1;
                }
                push_token(&mut out, s, i, 5);
                at_line_start = false;
                continue;
            }
            if is_ident_start(nx)
                || is_digit(nx)
                || nx == b'@' as u16
                || nx == b'?' as u16
                || nx == b'#' as u16
                || nx == b'*' as u16
            {
                let s = i;
                i += 2;
                while i < limit && is_ident_cont(chars[i]) {
                    i += 1;
                }
                push_token(&mut out, s, i, 5);
                at_line_start = false;
                continue;
            }
        }

        // 8. Annotations / Decorators
        if c == b'@' as u16 && i + 1 < limit && is_ident_start(chars[i + 1]) {
            let s = i;
            i += 2;
            while i < limit && (is_ident_cont(chars[i]) || chars[i] == b'.' as u16) {
                i += 1;
            }
            push_token(&mut out, s, i, 6);
            at_line_start = false;
            continue;
        }

        // 9. CLI flags
        if c == b'-' as u16
            && i + 1 < limit
            && (i == 0 || chars[i - 1] == b' ' as u16 || chars[i - 1] == b'\t' as u16)
            && (chars[i + 1] == b'-' as u16 || is_ident_start(chars[i + 1]))
        {
            let s = i;
            i += 1;
            if i < limit && chars[i] == b'-' as u16 {
                i += 1;
            }
            while i < limit && (is_ident_cont(chars[i]) || chars[i] == b'-' as u16) {
                i += 1;
            }
            if i > s + 1 {
                push_token(&mut out, s, i, 6);
                at_line_start = false;
                continue;
            }
        }

        // 10. Numbers
        if is_digit(c) {
            let s = i;
            i += 1;
            if c == b'0' as u16
                && i < limit
                && (chars[i] == b'x' as u16
                    || chars[i] == b'X' as u16
                    || chars[i] == b'b' as u16
                    || chars[i] == b'B' as u16)
            {
                i += 1;
                while i < limit && is_hex_digit(chars[i]) {
                    i += 1;
                }
            } else {
                while i < limit
                    && (is_digit(chars[i]) || chars[i] == b'.' as u16 || chars[i] == b'_' as u16)
                {
                    i += 1;
                }
                if i < limit && (chars[i] == b'e' as u16 || chars[i] == b'E' as u16) {
                    i += 1;
                    if i < limit && (chars[i] == b'+' as u16 || chars[i] == b'-' as u16) {
                        i += 1;
                    }
                    while i < limit && is_digit(chars[i]) {
                        i += 1;
                    }
                }
            }
            while i < limit
                && matches!(
                    chars[i] as u8,
                    b'f' | b'F' | b'L' | b'u' | b'U'
                )
            {
                i += 1;
            }
            push_token(&mut out, s, i, 4);
            at_line_start = false;
            continue;
        }

        // 11. Identifiers, Keywords, Types, Config Keys, Function Calls
        if is_ident_start(c) {
            let s = i;
            i += 1;
            while i < limit && (is_ident_cont(chars[i]) || (is_config && chars[i] == b'-' as u16)) {
                i += 1;
            }
            let mut look = i;
            while look < limit && (chars[look] == b' ' as u16 || chars[look] == b'\t' as u16) {
                look += 1;
            }
            if at_line_start
                && is_config
                && look < limit
                && (chars[look] == b':' as u16 || chars[look] == b'=' as u16)
            {
                push_token(&mut out, s, i, 7);
            } else {
                let mut cat = classify_identifier(chars, s, i);
                if cat == 0 && look < limit && chars[look] == b'(' as u16 {
                    cat = 5;
                } else if cat == 0 && (b'A' as u16..=b'Z' as u16).contains(&chars[s]) {
                    cat = 5;
                }
                if cat != 0 {
                    push_token(&mut out, s, i, cat);
                }
            }
            at_line_start = false;
            continue;
        }

        at_line_start = false;
        i += 1;
    }

    out
}
