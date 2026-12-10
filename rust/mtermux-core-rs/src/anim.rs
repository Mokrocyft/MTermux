//! Unified Animation Engine & Liquid Pill Physics (Material 3 Expressive).

use std::f32::consts::PI;

#[inline]
fn eval_cubic_bezier_y_for_x(x_target: f32, x1: f32, y1: f32, x2: f32, y2: f32) -> f32 {
    let x = x_target.clamp(0.0, 1.0);
    if x <= 0.0 {
        return 0.0;
    }
    if x >= 1.0 {
        return 1.0;
    }
    let mut t = x;
    for _ in 0..6 {
        let inv = 1.0 - t;
        let bx = 3.0 * inv * inv * t * x1 + 3.0 * inv * t * t * x2 + t * t * t;
        let dbx = 3.0 * inv * inv * x1 + 6.0 * inv * t * (x2 - x1) + 3.0 * t * t * (1.0 - x2);
        if dbx.abs() > 1e-5 {
            t = (t - (bx - x) / dbx).clamp(0.0, 1.0);
        }
    }
    let inv = 1.0 - t;
    3.0 * inv * inv * t * y1 + 3.0 * inv * t * t * y2 + t * t * t
}

pub fn eval_anim_curve(curve_type: i32, raw_t: f32) -> f32 {
    let t = raw_t.clamp(0.0, 1.0);
    match curve_type {
        // CURVE_SPATIAL: PathInterpolator(0.22, 1.0, 0.36, 1.0)
        0 => eval_cubic_bezier_y_for_x(t, 0.22, 1.0, 0.36, 1.0),
        // CURVE_PREDICTIVE: PathInterpolator(0.18, 1.0, 0.30, 1.0)
        1 => eval_cubic_bezier_y_for_x(t, 0.18, 1.0, 0.30, 1.0),
        // CURVE_OVERSHOOT_SOFT (tension = 1.9)
        2 => {
            let u = t - 1.0;
            u * u * ((1.9 + 1.0) * u + 1.9) + 1.0
        }
        // CURVE_OVERSHOOT_BOUNCE (tension = 2.2)
        3 => {
            let u = t - 1.0;
            u * u * ((2.2 + 1.0) * u + 2.2) + 1.0
        }
        // CURVE_LIQUID_LEAD
        4 => {
            let inv = 1.0 - t;
            1.0 - inv * inv * inv * inv
        }
        // CURVE_LIQUID_TRAIL
        5 => {
            if t < 0.26 {
                let r = t / 0.26;
                return r * r * 0.16;
            }
            let p = (t - 0.26) / 0.74;
            let spring = 1.0 - (-4.8 * p).exp() * (4.6 * p).cos();
            (0.16 + 0.84 * spring).clamp(0.0, 1.03)
        }
        _ => t,
    }
}

#[allow(clippy::too_many_arguments)]
pub fn compute_liquid_pill_step(
    raw_t: f32,
    moving_right: bool,
    start_left: f32,
    start_right: f32,
    end_left: f32,
    end_right: f32,
    live_outer_w: f32,
    live_tab_w: f32,
    min_pill_w: f32,
) -> [f32; 3] {
    let t = raw_t.clamp(0.0, 1.0);
    let outer_w = live_outer_w.max(24.0);
    let tab_w = live_tab_w.max(1.0);
    let e_left = end_left.clamp(0.0, (outer_w - tab_w).max(0.0));
    let e_right = end_right.clamp(e_left + 1.0, (e_left + 1.0).max(outer_w));

    let mut cur_left = e_left;
    let mut cur_right = e_right;
    let mut scale_y = 1.0f32;

    if t < 0.999 {
        let s_left = start_left.clamp(0.0, (outer_w - 1.0).max(0.0));
        let s_right = start_right.clamp(s_left + 1.0, (s_left + 1.0).max(outer_w));
        let lead_t = eval_anim_curve(4, t);
        let trail_t = eval_anim_curve(5, t);
        if moving_right {
            cur_left = s_left + (e_left - s_left) * trail_t;
            cur_right = s_right + (e_right - s_right) * lead_t;
        } else {
            cur_left = s_left + (e_left - s_left) * lead_t;
            cur_right = s_right + (e_right - s_right) * trail_t;
        }
        let raw_w = (cur_right - cur_left).max(1.0);
        let stretch_ratio = (raw_w / tab_w).clamp(0.86, 1.75);
        let settle_bounce = if t > 0.65 {
            0.03 * (((t - 0.65) / 0.35) * PI).sin()
        } else {
            0.0
        };
        scale_y = ((1.0 / stretch_ratio.sqrt()).clamp(0.90, 1.02) + settle_bounce).clamp(0.90, 1.04);
    }

    let clamped_left = cur_left.clamp(0.0, (outer_w - 1.0).max(0.0));
    let min_right = (clamped_left + min_pill_w.max(12.0)).min(outer_w);
    let clamped_right = cur_right.clamp(min_right, min_right.max(outer_w));
    let cur_w = (clamped_right - clamped_left).max(1.0);

    [clamped_left, cur_w, scale_y]
}
