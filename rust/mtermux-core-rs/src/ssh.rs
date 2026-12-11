//! SSH command parser (IPv6-native), shell escaper, forward-spec normalizer,
//! FileZilla XML parser, and hardened 2026 interactive SSH command builder.

pub fn shell_escape_single(s: &str) -> String {
    let mut out = String::with_capacity(s.len() + 2);
    out.push('\'');
    for ch in s.chars() {
        if ch == '\'' {
            out.push_str("'\\''");
        } else {
            out.push(ch);
        }
    }
    out.push('\'');
    out
}

pub fn sanitize_target_token(s: &str) -> String {
    let filtered: String = s
        .chars()
        .filter(|&c| {
            let b = c as u32;
            b > 0x20
                && b != 0x7F
                && !matches!(c, ';' | '&' | '|' | '$' | '`' | '\'' | '"')
        })
        .collect();
    filtered.trim_start_matches('-').to_string()
}

pub fn normalize_forward_spec(raw: &str) -> String {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return String::new();
    }
    let parts: Vec<&str> = trimmed.split(':').collect();
    if parts.len() == 2 && !parts[0].is_empty() && !parts[1].is_empty() {
        format!("{}:127.0.0.1:{}", parts[0].trim(), parts[1].trim())
    } else {
        trimmed.to_string()
    }
}

pub fn parse_ssh_command(raw_cmd: &str) -> String {
    let raw = raw_cmd.trim();
    let mut tokens: Vec<String> = Vec::new();
    let mut cur = String::new();
    let mut quote: Option<char> = None;

    for c in raw.chars() {
        if let Some(q) = quote {
            if c == q {
                quote = None;
            } else {
                cur.push(c);
            }
        } else if c == '\'' || c == '"' {
            quote = Some(c);
        } else if c.is_ascii_whitespace() {
            if !cur.is_empty() {
                tokens.push(std::mem::take(&mut cur));
            }
        } else {
            cur.push(c);
        }
    }
    if !cur.is_empty() {
        tokens.push(cur);
    }

    let mut host = String::new();
    let mut port = String::from("22");
    let mut user = String::from("root");
    let mut local_fwds = String::new();
    let mut remote_fwds = String::new();
    let mut dynamic_port = String::new();
    let mut jump_host = String::new();
    let mut key_path = String::new();
    let mut tunnel_only_n = false;
    let mut compression = false;
    let mut forward_agent = false;
    let mut ipv4_only = false;
    let mut custom_flags = String::new();

    let mut i = 0;
    while i < tokens.len() {
        let t = &tokens[i];
        if i == 0 && t == "ssh" {
            i += 1;
            continue;
        }
        match t.as_str() {
            "-p" if i + 1 < tokens.len() => {
                i += 1;
                port = tokens[i].clone();
            }
            "-l" if i + 1 < tokens.len() => {
                i += 1;
                user = tokens[i].clone();
            }
            "-L" if i + 1 < tokens.len() => {
                i += 1;
                if !local_fwds.is_empty() {
                    local_fwds.push_str(", ");
                }
                local_fwds.push_str(&normalize_forward_spec(&tokens[i]));
            }
            "-R" if i + 1 < tokens.len() => {
                i += 1;
                if !remote_fwds.is_empty() {
                    remote_fwds.push_str(", ");
                }
                remote_fwds.push_str(&normalize_forward_spec(&tokens[i]));
            }
            "-D" if i + 1 < tokens.len() => {
                i += 1;
                dynamic_port = tokens[i].clone();
            }
            "-J" if i + 1 < tokens.len() => {
                i += 1;
                jump_host = tokens[i].clone();
            }
            "-i" if i + 1 < tokens.len() => {
                i += 1;
                key_path = tokens[i].clone();
            }
            "-N" => tunnel_only_n = true,
            "-C" => compression = true,
            "-A" => forward_agent = true,
            "-4" => ipv4_only = true,
            _ if !t.is_empty() && !t.starts_with('-') && host.is_empty() => {
                if let Some((u, h)) = t.split_once('@') {
                    user = u.to_string();
                    host = h.to_string();
                } else {
                    host = t.clone();
                }
                // IPv6-native host:port parsing: `[2001:db8::1]:2222`, bare `2001:db8::1`, or `host:2222`
                if host.starts_with('[') {
                    if let Some(end_bracket) = host.find(']') {
                        let ip6 = host[1..end_bracket].to_string();
                        let tail = &host[end_bracket + 1..];
                        if port == "22"
                            && let Some(p_str) = tail.strip_prefix(':')
                            && !p_str.is_empty()
                        {
                            port = p_str.to_string();
                        }
                        host = ip6;
                    }
                } else if port == "22" && host.matches(':').count() == 1 {
                    if let Some((h, p)) = host.split_once(':') {
                        port = p.to_string();
                        host = h.to_string();
                    }
                }
            }
            _ => {
                if !custom_flags.is_empty() {
                    custom_flags.push(' ');
                }
                custom_flags.push_str(t);
            }
        }
        i += 1;
    }

    format!(
        "{}\t{}\t{}\t{}\t{}\t{}\t{}\t{}\t{}\t{}\t{}\t{}\t{}",
        host,
        port,
        user,
        local_fwds,
        remote_fwds,
        dynamic_port,
        jump_host,
        key_path,
        if tunnel_only_n { "1" } else { "0" },
        if compression { "1" } else { "0" },
        if forward_agent { "1" } else { "0" },
        if ipv4_only { "1" } else { "0" },
        custom_flags
    )
}

fn extract_xml_tag<'a>(block: &'a str, tag: &str) -> &'a str {
    let open = format!("<{tag}");
    let close = format!("</{tag}>");
    let Some(p1) = block.find(&open) else {
        return "";
    };
    let Some(gt_rel) = block[p1..].find('>') else {
        return "";
    };
    let body_start = p1 + gt_rel + 1;
    let Some(p2_rel) = block[body_start..].find(&close) else {
        return "";
    };
    block[body_start..body_start + p2_rel].trim()
}

/// Parses FileZilla `<Server>...</Server>` blocks into raw TSV lines:
/// `name\thost\tport\tuser\tkeyfile\tpass\n`
pub fn parse_filezilla_xml_raw(input: &str) -> String {
    let mut out = String::new();
    let mut rest = input;
    while let Some(s1) = rest.find("<Server>") {
        let after_open = &rest[s1 + 8..];
        let Some(s2) = after_open.find("</Server>") else {
            break;
        };
        let block = &after_open[..s2];
        let host = extract_xml_tag(block, "Host");
        if !host.is_empty() {
            let port = {
                let p = extract_xml_tag(block, "Port");
                if p.is_empty() { "22" } else { p }
            };
            let user = {
                let u = extract_xml_tag(block, "User");
                if u.is_empty() { "root" } else { u }
            };
            let keyfile = extract_xml_tag(block, "Keyfile");
            let pass = extract_xml_tag(block, "Pass");
            let raw_name = extract_xml_tag(block, "Name");
            let name = if raw_name.is_empty() {
                format!("{user}@{host}")
            } else {
                raw_name.to_string()
            };
            out.push_str(&name);
            out.push('\t');
            out.push_str(host);
            out.push('\t');
            out.push_str(port);
            out.push('\t');
            out.push_str(user);
            out.push('\t');
            out.push_str(keyfile);
            out.push('\t');
            out.push_str(pass);
            out.push('\n');
        }
        rest = &after_open[s2 + 9..];
    }
    out
}

fn is_forbidden_ssh_option(lower: &str) -> bool {
    lower.contains("proxycommand")
        || lower.contains("localcommand")
        || lower.contains("remotecommand")
        || lower.contains("knownhostscommand")
        || lower.contains("permitlocalcommand")
}

#[allow(clippy::too_many_arguments)]
pub fn build_ssh_command(
    askpass_prefix: &str,
    host: &str,
    port: i32,
    user: &str,
    auth_type: i32,
    key_to_use: &str,
    local_fwds: &str,
    remote_fwds: &str,
    dynamic_port: &str,
    jump_host: &str,
    keep_alive_sec: i32,
    tunnel_only_n: bool,
    compression: bool,
    forward_agent: bool,
    ipv4_only: bool,
    custom_flags: &str,
    startup_cmd: &str,
) -> String {
    let mut cmd = String::with_capacity(320);
    if !askpass_prefix.is_empty() {
        cmd.push_str(askpass_prefix);
    }
    cmd.push_str("ssh -o TCPKeepAlive=yes -o IPQoS=lowdelay");

    let p = if (1..=65535).contains(&port) { port } else { 22 };
    if p != 22 {
        cmd.push_str(" -p ");
        cmd.push_str(&p.to_string());
    }
    if ipv4_only {
        cmd.push_str(" -4");
    }
    if compression {
        cmd.push_str(" -C");
    }
    if forward_agent || auth_type == 2 {
        cmd.push_str(" -A");
    }
    if tunnel_only_n {
        cmd.push_str(" -N -o ExitOnForwardFailure=yes");
    }

    let append_fwds = |out: &mut String, flag: &str, raw: &str| {
        for part in raw.split([',', ';', '\n']) {
            let norm = normalize_forward_spec(part);
            if !norm.is_empty() {
                out.push(' ');
                out.push_str(flag);
                out.push(' ');
                out.push_str(&shell_escape_single(&norm));
            }
        }
    };

    if !local_fwds.trim().is_empty() {
        append_fwds(&mut cmd, "-L", local_fwds);
    }
    if !remote_fwds.trim().is_empty() {
        append_fwds(&mut cmd, "-R", remote_fwds);
    }
    if !dynamic_port.trim().is_empty() {
        cmd.push_str(" -D ");
        cmd.push_str(&shell_escape_single(dynamic_port.trim()));
    }
    if !jump_host.trim().is_empty() {
        cmd.push_str(" -J ");
        cmd.push_str(&shell_escape_single(jump_host.trim()));
    }
    if auth_type == 1 && !key_to_use.trim().is_empty() {
        cmd.push_str(" -o IdentitiesOnly=yes -i ");
        cmd.push_str(&shell_escape_single(key_to_use.trim()));
    }
    if keep_alive_sec > 0 {
        cmd.push_str(" -o ServerAliveInterval=");
        cmd.push_str(&keep_alive_sec.to_string());
        cmd.push_str(" -o ServerAliveCountMax=3");
    }

    // Tokenize custom_flags safely, stripping control bytes and blocking command-execution options
    for tok in custom_flags.split_whitespace() {
        let clean: String = tok.chars().filter(|&c| (c as u32) >= 0x20).collect();
        if clean.is_empty() {
            continue;
        }
        let lower = clean.to_ascii_lowercase();
        if !is_forbidden_ssh_option(&lower) {
            cmd.push(' ');
            cmd.push_str(&shell_escape_single(&clean));
        }
    }

    let mut safe_user = sanitize_target_token(user.trim());
    if safe_user.is_empty() {
        safe_user = "root".to_string();
    }
    let safe_host = sanitize_target_token(host.trim());
    let startup_trimmed = startup_cmd.trim();

    if !tunnel_only_n && !startup_trimmed.is_empty() {
        cmd.push_str(" -t");
    }
    cmd.push_str(" -- ");
    cmd.push_str(&shell_escape_single(&format!("{safe_user}@{safe_host}")));
    if !tunnel_only_n && !startup_trimmed.is_empty() {
        cmd.push(' ');
        cmd.push_str(&shell_escape_single(startup_trimmed));
    }
    cmd
}
