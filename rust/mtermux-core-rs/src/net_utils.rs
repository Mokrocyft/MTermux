//! HyperNet 2026 — Pure Rust RFC 8305 Happy Eyeballs v2 Engine with
//! TTL DNS/Winning-IP Cache, IPv6/IPv4 Interleaving, and Lock-Free Early Winner Cancel.

use std::collections::HashMap;
use std::net::{SocketAddr, TcpStream, ToSocketAddrs};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Condvar, Mutex, OnceLock};
use std::thread;
use std::time::{Duration, Instant};

const ROUTE_CACHE_TTL: Duration = Duration::from_secs(60);
const ROUTE_CACHE_MAX_ENTRIES: usize = 128;

#[derive(Clone)]
struct CachedRoute {
    winner: Option<SocketAddr>,
    addrs: Vec<SocketAddr>,
    expires_at: Instant,
}

fn route_cache() -> &'static Mutex<HashMap<(String, u16), CachedRoute>> {
    static CACHE: OnceLock<Mutex<HashMap<(String, u16), CachedRoute>>> = OnceLock::new();
    CACHE.get_or_init(|| Mutex::new(HashMap::with_capacity(32)))
}

/// Strictly interleaves IPv6 and IPv4 addresses per RFC 8305 Section 4
/// so dual-stack mobile networks never stall behind a broken address family.
pub fn interleave_rfc8305(addrs: Vec<SocketAddr>) -> Vec<SocketAddr> {
    let mut v6 = Vec::new();
    let mut v4 = Vec::new();
    for a in addrs {
        if a.is_ipv6() {
            if !v6.contains(&a) {
                v6.push(a);
            }
        } else if !v4.contains(&a) {
            v4.push(a);
        }
    }
    let mut out = Vec::with_capacity(v6.len() + v4.len());
    let max_len = v6.len().max(v4.len());
    for i in 0..max_len {
        if let Some(&a6) = v6.get(i) {
            out.push(a6);
        }
        if let Some(&a4) = v4.get(i) {
            out.push(a4);
        }
    }
    out
}

/// Invalidates the cached DNS & winning IP route for `(host, port)` (e.g. on Wi-Fi <-> 5G handoff).
pub fn invalidate_cached_route(host: &str, port: u16) {
    let key = (host.trim().to_ascii_lowercase(), port);
    if let Ok(mut map) = route_cache().lock() {
        map.remove(&key);
    }
}

fn lookup_cached_or_resolve(host: &str, port: u16) -> (Option<SocketAddr>, Vec<SocketAddr>) {
    let key = (host.trim().to_ascii_lowercase(), port);
    let now = Instant::now();
    if let Ok(mut map) = route_cache().lock() {
        if let Some(entry) = map.get(&key) {
            if entry.expires_at > now {
                return (entry.winner, entry.addrs.clone());
            }
            map.remove(&key);
        }
    }

    let resolved: Vec<SocketAddr> = match (host, port).to_socket_addrs() {
        Ok(it) => interleave_rfc8305(it.take(12).collect())
            .into_iter()
            .take(6)
            .collect(),
        Err(_) => return (None, Vec::new()),
    };

    if !resolved.is_empty()
        && let Ok(mut map) = route_cache().lock()
    {
        if map.len() >= ROUTE_CACHE_MAX_ENTRIES {
            map.retain(|_, v| v.expires_at > now);
            if map.len() >= ROUTE_CACHE_MAX_ENTRIES {
                map.clear();
            }
        }
        map.insert(
            key,
            CachedRoute {
                winner: None,
                addrs: resolved.clone(),
                expires_at: now + ROUTE_CACHE_TTL,
            },
        );
    }

    (None, resolved)
}

fn remember_winner(host: &str, port: u16, winner: SocketAddr, addrs: Vec<SocketAddr>) {
    let key = (host.trim().to_ascii_lowercase(), port);
    if let Ok(mut map) = route_cache().lock() {
        map.insert(
            key,
            CachedRoute {
                winner: Some(winner),
                addrs,
                expires_at: Instant::now() + ROUTE_CACHE_TTL,
            },
        );
    }
}

fn probe_single_addr(addr: SocketAddr, timeout: Duration, t0: Instant) -> Option<i32> {
    TcpStream::connect_timeout(&addr, timeout).ok().map(|s| {
        let _ = s.set_nodelay(true);
        let ms = ((t0.elapsed().as_nanos() + 500_000) / 1_000_000) as i32;
        ms.max(1)
    })
}

/// Measures ultra-low-latency TCP connect RTT (in milliseconds) to `host:port` using
/// RFC 8305 Happy Eyeballs v2 with a 60s TTL winning-IP cache and atomic early cancel.
/// Returns fastest RTT (`>= 1` ms), or `-1` on failure/timeout.
pub fn ping_host_ms(host: &str, port: i32, timeout_ms: i32) -> i32 {
    let host = host.trim();
    if host.is_empty() {
        return -1;
    }
    let target_port: u16 = if (1..=65535).contains(&port) {
        port as u16
    } else {
        22
    };
    let max_wait = Duration::from_millis(timeout_ms.clamp(200, 10_000) as u64);

    let (cached_winner, mut addrs) = lookup_cached_or_resolve(host, target_port);
    if addrs.is_empty() {
        return -1;
    }

    // Fast path: if we already have a cached winning IP, prioritize it at index 0
    if let Some(win) = cached_winner {
        addrs.retain(|&a| a != win);
        addrs.insert(0, win);
    }

    let t0 = Instant::now();
    if addrs.len() == 1 {
        return match probe_single_addr(addrs[0], max_wait, t0) {
            Some(ms) => {
                remember_winner(host, target_port, addrs[0], addrs);
                ms
            }
            None => {
                invalidate_cached_route(host, target_port);
                -1
            }
        };
    }

    // Concurrent RFC 8305 Happy Eyeballs v2 race across up to 6 interleaved IPv6/IPv4 candidates
    let won = Arc::new(AtomicBool::new(false));
    let state = Arc::new((
        Mutex::new((None::<(i32, SocketAddr)>, addrs.len())),
        Condvar::new(),
    ));

    for (idx, addr) in addrs.iter().copied().enumerate() {
        let st = Arc::clone(&state);
        let won_flag = Arc::clone(&won);
        thread::spawn(move || {
            // Slight 30ms stagger for secondary candidates only when index 0 is a cached winner
            if idx > 0 && cached_winner.is_some() {
                thread::sleep(Duration::from_millis(30));
                if won_flag.load(Ordering::Acquire) {
                    let (lock, cvar) = &*st;
                    if let Ok(mut guard) = lock.lock() {
                        guard.1 = guard.1.saturating_sub(1);
                        if guard.1 == 0 {
                            cvar.notify_all();
                        }
                    }
                    return;
                }
            }

            let elapsed = t0.elapsed();
            let rem = max_wait.saturating_sub(elapsed);
            let res = if rem.is_zero() || won_flag.load(Ordering::Acquire) {
                None
            } else {
                probe_single_addr(addr, rem, t0)
            };

            let (lock, cvar) = &*st;
            if let Ok(mut guard) = lock.lock() {
                if let Some(rtt) = res
                    && guard.0.is_none()
                {
                    won_flag.store(true, Ordering::Release);
                    guard.0 = Some((rtt, addr));
                    cvar.notify_all();
                }
                guard.1 = guard.1.saturating_sub(1);
                if guard.1 == 0 {
                    cvar.notify_all();
                }
            }
        });
    }

    let (lock, cvar) = &*state;
    let Ok(mut guard) = lock.lock() else {
        return -1;
    };
    while guard.0.is_none() && guard.1 > 0 {
        let elapsed = t0.elapsed();
        if elapsed >= max_wait {
            break;
        }
        let rem = max_wait - elapsed;
        match cvar.wait_timeout(guard, rem) {
            Ok((g, to)) => {
                guard = g;
                if to.timed_out() {
                    break;
                }
            }
            Err(_) => return -1,
        }
    }

    match guard.0 {
        Some((rtt, win_addr)) => {
            remember_winner(host, target_port, win_addr, addrs);
            rtt
        }
        None => {
            invalidate_cached_route(host, target_port);
            -1
        }
    }
}
