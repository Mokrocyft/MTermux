//! Material 3 LoadingIndicator 6-Shape Tangent-Fillet RoundedPolygon Morphing Engine.

use std::f32::consts::PI;
use std::sync::LazyLock;

pub const M3_POLYGON_VERTICES: usize = 120;

#[derive(Clone, Copy)]
struct Pt {
    x: f32,
    y: f32,
}

#[derive(Clone, Copy)]
struct ArcSeg {
    t1: Pt,
    t2: Pt,
    c: Pt,
    rc: f32,
    a1: f32,
    da: f32,
}

#[inline]
fn m3_loading_morph_spring(u_normalized: f32) -> f32 {
    let u = u_normalized.clamp(0.0, 1.0);
    if u < 0.12 {
        return 0.0;
    }
    let t_sec = ((u - 0.12) / 0.88) * 0.65;
    let decay = (-8.4852814 * t_sec).exp();
    let angle = 11.3137085 * t_sec;
    1.0 - decay * (angle.cos() + 0.75 * angle.sin())
}

#[inline]
fn m3_step_rotation_progress(u_normalized: f32) -> f32 {
    let u = u_normalized.clamp(0.0, 1.0);
    if u < 0.12 {
        return 0.0;
    }
    let t_ms = ((u - 0.12) / 0.88) * 650.0;
    if t_ms >= 194.0 {
        return 1.0;
    }
    let s = t_ms / 194.0;
    let inv = 1.0 - s;
    3.0 * inv * inv * s * 0.08 + 3.0 * inv * s * s * 0.91 + s * s * s
}

#[inline]
fn smooth_step(a: f32, b: f32, x: f32) -> f32 {
    let f = ((x - a) / (b - a)).clamp(0.0, 1.0);
    f * f * (3.0 - 2.0 * f)
}

#[inline]
fn m3_scale_bounce_keyframes(u_normalized: f32) -> f32 {
    let t_ms = u_normalized.clamp(0.0, 1.0) * 650.0;
    if t_ms < 75.0 {
        1.0 + (0.985 - 1.0) * smooth_step(0.0, 75.0, t_ms)
    } else if t_ms < 175.0 {
        0.985 + (1.10 - 0.985) * smooth_step(75.0, 175.0, t_ms)
    } else if t_ms < 400.0 {
        1.10 + (0.975 - 1.10) * smooth_step(175.0, 400.0, t_ms)
    } else if t_ms < 500.0 {
        0.975 + (1.0 - 0.975) * smooth_step(400.0, 500.0, t_ms)
    } else {
        1.0
    }
}

fn build_tangent_rounded_star_radii(
    n_peaks: usize,
    r_out: f32,
    r_in: f32,
    round_out: f32,
    round_in: f32,
    rot_offset: f32,
) -> [f32; M3_POLYGON_VERTICES] {
    let m = if r_in < 0.0 { n_peaks } else { n_peaks * 2 };
    let mut verts = Vec::with_capacity(m);
    let mut radii = Vec::with_capacity(m);

    if r_in < 0.0 {
        for i in 0..n_peaks {
            let ang = rot_offset + (i as f32) * (2.0 * PI / (n_peaks as f32));
            verts.push(Pt { x: r_out * ang.cos(), y: r_out * ang.sin() });
            radii.push(round_out);
        }
    } else {
        for i in 0..m {
            let ang = rot_offset + (i as f32) * (PI / (n_peaks as f32));
            let r = if i % 2 == 0 { r_out } else { r_in };
            verts.push(Pt { x: r * ang.cos(), y: r * ang.sin() });
            radii.push(if i % 2 == 0 { round_out } else { round_in });
        }
    }

    let mut arcs = Vec::with_capacity(m);
    for i in 0..m {
        let p_prev = verts[(i + m - 1) % m];
        let p_curr = verts[i];
        let p_next = verts[(i + 1) % m];

        let (v1x, v1y) = (p_prev.x - p_curr.x, p_prev.y - p_curr.y);
        let (v2x, v2y) = (p_next.x - p_curr.x, p_next.y - p_curr.y);
        let l1 = v1x.hypot(v1y);
        let l2 = v2x.hypot(v2y);
        let (u1x, u1y) = (v1x / l1, v1y / l1);
        let (u2x, u2y) = (v2x / l2, v2y / l2);

        let dot = (u1x * u2x + u1y * u2y).clamp(-0.99999, 0.99999);
        let half_ang = 0.5 * dot.acos();
        let tan_half = half_ang.tan();
        let sin_half = half_ang.sin();

        let max_d = 0.495 * l1.min(l2);
        let mut rc = radii[i];
        let mut d = if tan_half > 1e-5 { rc / tan_half } else { 0.0 };
        if d > max_d {
            d = max_d;
            rc = d * tan_half;
        }

        let t1 = Pt { x: p_curr.x + u1x * d, y: p_curr.y + u1y * d };
        let t2 = Pt { x: p_curr.x + u2x * d, y: p_curr.y + u2y * d };

        let (mut bx, mut by) = (u1x + u2x, u1y + u2y);
        let bl = bx.hypot(by);
        bx /= bl;
        by /= bl;
        let center_dist = if sin_half > 1e-5 { rc / sin_half } else { 0.0 };
        let c = Pt { x: p_curr.x + bx * center_dist, y: p_curr.y + by * center_dist };

        let a1 = (t1.y - c.y).atan2(t1.x - c.x);
        let a2 = (t2.y - c.y).atan2(t2.x - c.x);
        let da = ((a2 - a1 + 3.0 * PI) % (2.0 * PI)) - PI;
        arcs.push(ArcSeg { t1, t2, c, rc, a1, da });
    }

    let mut dense = Vec::with_capacity(m * 40);
    for i in 0..m {
        let a = arcs[i];
        const ARC_STEPS: usize = 24;
        for s in 0..=ARC_STEPS {
            let ang = a.a1 + a.da * (s as f32 / ARC_STEPS as f32);
            dense.push(Pt { x: a.c.x + a.rc * ang.cos(), y: a.c.y + a.rc * ang.sin() });
        }
        let next_t1 = arcs[(i + 1) % m].t1;
        const LINE_STEPS: usize = 12;
        for s in 1..LINE_STEPS {
            let u = s as f32 / LINE_STEPS as f32;
            dense.push(Pt {
                x: a.t2.x + (next_t1.x - a.t2.x) * u,
                y: a.t2.y + (next_t1.y - a.t2.y) * u,
            });
        }
    }

    let nd = dense.len();
    let mut out = [0.80f32; M3_POLYGON_VERTICES];
    for (k, slot) in out.iter_mut().enumerate() {
        let theta = -0.5 * PI + (k as f32) * (2.0 * PI / M3_POLYGON_VERTICES as f32);
        let (dx, dy) = (theta.cos(), theta.sin());
        for j in 0..nd {
            let p1 = dense[j];
            let p2 = dense[(j + 1) % nd];
            let (sx, sy) = (p2.x - p1.x, p2.y - p1.y);
            let det = -dx * sy + dy * sx;
            if det.abs() > 1e-7 {
                let t_ray = (-p1.x * sy + p1.y * sx) / det;
                let u_seg = (dx * p1.y - dy * p1.x) / det;
                if t_ray > 0.0 && (-1e-4..=1.0001).contains(&u_seg) {
                    *slot = t_ray;
                    break;
                }
            }
        }
    }
    out
}

fn build_oval_radii(rx: f32, ry: f32, tilt_rad: f32) -> [f32; M3_POLYGON_VERTICES] {
    let (ct, st) = (tilt_rad.cos(), tilt_rad.sin());
    let mut out = [rx; M3_POLYGON_VERTICES];
    for (k, slot) in out.iter_mut().enumerate() {
        let theta = -0.5 * PI + (k as f32) * (2.0 * PI / M3_POLYGON_VERTICES as f32);
        let (dx, dy) = (theta.cos(), theta.sin());
        let lx = dx * ct + dy * st;
        let ly = -dx * st + dy * ct;
        let denom = (lx / rx).hypot(ly / ry);
        *slot = if denom > 1e-5 { 1.0 / denom } else { rx };
    }
    out
}

fn shape_table() -> &'static [[f32; M3_POLYGON_VERTICES]; 6] {
    static TABLE: LazyLock<[[f32; M3_POLYGON_VERTICES]; 6]> = LazyLock::new(|| {
        [
            build_tangent_rounded_star_radii(10, 0.96, 0.65, 0.105, 0.115, -0.5 * PI),
            build_tangent_rounded_star_radii(9, 0.90, 0.76, 0.16, 0.16, -0.5 * PI),
            build_tangent_rounded_star_radii(5, 0.95, -1.0, 0.30, 0.0, -0.5 * PI - 0.12),
            build_tangent_rounded_star_radii(4, 1.04, 0.60, 0.32, 0.24, -0.25 * PI + 0.12),
            build_oval_radii(0.61, 0.92, -0.28),
            build_tangent_rounded_star_radii(10, 0.96, 0.65, 0.105, 0.115, -0.5 * PI + 0.18),
        ]
    });
    &TABLE
}

pub fn compute_m3_loading_polygon(
    phase: f32,
    pull_progress: f32,
    is_refreshing: bool,
    radius_px: f32,
    out_coords: &mut [f32; M3_POLYGON_VERTICES * 2],
) {
    let table = shape_table();

    let (shape_a, shape_b, morph_t, rot_rad, scale_pulse) = if !is_refreshing {
        let p = pull_progress.clamp(0.0, 1.25);
        (0usize, 0usize, 0.0f32, (p * 90.0) * (PI / 180.0), 0.85 + 0.15 * p.clamp(0.0, 1.0))
    } else {
        let clean_phase = phase.max(0.0);
        let step_idx = clean_phase.floor() as usize;
        let u = clean_phase - (step_idx as f32);
        let sa = step_idx % 6;
        let sb = (step_idx + 1) % 6;
        let mt = m3_loading_morph_spring(u);
        let total_time_ms = clean_phase * 650.0;
        let global_rot_deg = (total_time_ms / 4666.0) * 360.0;
        let step_rot_deg = (step_idx as f32 + m3_step_rotation_progress(u)) * 60.0;
        let rr = (global_rot_deg + step_rot_deg) * (PI / 180.0);
        let sp = m3_scale_bounce_keyframes(u);
        (sa, sb, mt, rr, sp)
    };

    let eff_radius = radius_px * scale_pulse;
    let angle_step = (2.0 * PI) / (M3_POLYGON_VERTICES as f32);

    let base_angle = (-0.5f32).algebraic_mul(PI).algebraic_add(rot_rad);
    for i in 0..M3_POLYGON_VERTICES {
        let r_a = table[shape_a][i];
        let r_b = table[shape_b][i];
        let r = r_a
            .algebraic_add(r_b.algebraic_sub(r_a).algebraic_mul(morph_t))
            .clamp(0.35, 1.12)
            .algebraic_mul(eff_radius);
        let (sin_a, cos_a) = base_angle.algebraic_add((i as f32).algebraic_mul(angle_step)).sin_cos();
        out_coords[i * 2] = r.algebraic_mul(cos_a);
        out_coords[i * 2 + 1] = r.algebraic_mul(sin_a);
    }
}
