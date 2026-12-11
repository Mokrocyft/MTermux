//! Pure Rust Happy-Eyeballs Concurrent Multi-IP TCP Ping (RFC 8305 style).

use std::net::{SocketAddr, TcpStream, ToSocketAddrs};
use std::sync::{Arc, Condvar, Mutex};
use std::thread;
use std::time::{Duration, Instant};

/// Measures low-latency TCP connect RTT (in milliseconds) to `host:port` with a bounded timeout.
/// Races up to 6 resolved IPv4/IPv6 addresses concurrently and returns the fastest RTT (>= 1 ms),
/// or `-1` on failure/timeout.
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

    let addrs: Vec<SocketAddr> = match (host, target_port).to_socket_addrs() {
        Ok(it) => it.take(6).collect(),
        Err(_) => return -1,
    };
    if addrs.is_empty() {
        return -1;
    }

    let t0 = Instant::now();
    if addrs.len() == 1 {
        return match TcpStream::connect_timeout(&addrs[0], max_wait) {
            Ok(stream) => {
                let _ = stream.set_nodelay(true);
                let ms = ((t0.elapsed().as_nanos() + 500_000) / 1_000_000) as i32;
                ms.max(1)
            }
            Err(_) => -1,
        };
    }

    // Concurrent race across up to 6 candidate addresses
    let state = Arc::new((Mutex::new((None::<i32>, addrs.len())), Condvar::new()));
    for addr in addrs {
        let st = Arc::clone(&state);
        thread::spawn(move || {
            let res = TcpStream::connect_timeout(&addr, max_wait).ok().map(|s| {
                let _ = s.set_nodelay(true);
                let ms = ((t0.elapsed().as_nanos() + 500_000) / 1_000_000) as i32;
                ms.max(1)
            });
            let (lock, cvar) = &*st;
            if let Ok(mut guard) = lock.lock() {
                if let Some(rtt) = res
                    && guard.0.is_none()
                {
                    guard.0 = Some(rtt);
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
    guard.0.unwrap_or(-1)
}
