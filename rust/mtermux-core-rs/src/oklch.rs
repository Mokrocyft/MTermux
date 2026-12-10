//! Material 3 Expressive ColorSpec 2026 Perceptual OKLCH Dynamic Scheme Engine.
//! Supports styles: 0 = Tonal Spot, 1 = Neutral, 2 = Vibrant, 3 = Expressive.

use std::f32::consts::PI;

#[derive(Debug, Clone, Copy)]
pub struct OklchColor {
    pub l: f32,
    pub c: f32,
    pub h_deg: f32,
}

#[inline]
fn srgb_to_linear(c: f32) -> f32 {
    if c <= 0.04045 {
        c / 12.92
    } else {
        ((c + 0.055) / 1.055).powf(2.4)
    }
}

#[inline]
fn linear_to_srgb(c: f32) -> f32 {
    let clamped = c.clamp(0.0, 1.0);
    if clamped <= 0.0031308 {
        12.92 * clamped
    } else {
        1.055 * clamped.powf(1.0 / 2.4) - 0.055
    }
}

#[inline]
fn wrap_hue(h: f32) -> f32 {
    let r = h % 360.0;
    if r < 0.0 { r + 360.0 } else { r }
}

pub fn argb_to_oklch(argb: u32) -> OklchColor {
    let r = srgb_to_linear(((argb >> 16) & 0xFF) as f32 / 255.0);
    let g = srgb_to_linear(((argb >> 8) & 0xFF) as f32 / 255.0);
    let b = srgb_to_linear((argb & 0xFF) as f32 / 255.0);

    let l = 0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b;
    let m = 0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b;
    let s = 0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b;

    let l_ = l.cbrt();
    let m_ = m.cbrt();
    let s_ = s.cbrt();

    let cap_l = 0.2104542553 * l_ + 0.7936177850 * m_ - 0.0040720468 * s_;
    let a = 1.9779984951 * l_ - 2.4285922050 * m_ + 0.4505937099 * s_;
    let b_ok = 0.0259040371 * l_ + 0.7827717662 * m_ - 0.8086757660 * s_;

    let c = a.hypot(b_ok);
    let mut h = b_ok.atan2(a) * (180.0 / PI);
    if h < 0.0 {
        h += 360.0;
    }
    OklchColor { l: cap_l, c, h_deg: h }
}

pub fn oklch_to_argb(l: f32, c: f32, h_deg: f32) -> i32 {
    let l = l.clamp(0.0, 1.0);
    let h_rad = h_deg * (PI / 180.0);
    let cos_h = h_rad.cos();
    let sin_h = h_rad.sin();

    let mut cur_c = c.max(0.0);
    let (mut r_lin, mut g_lin, mut b_lin) = (0.0f32, 0.0f32, 0.0f32);

    for _ in 0..6 {
        let a = cur_c * cos_h;
        let b = cur_c * sin_h;

        let l_ = l + 0.3963377774 * a + 0.2158037573 * b;
        let m_ = l - 0.1055613458 * a - 0.0638541728 * b;
        let s_ = l - 0.0894841775 * a - 1.2914855480 * b;

        let lc = l_ * l_ * l_;
        let mc = m_ * m_ * m_;
        let sc = s_ * s_ * s_;

        r_lin = 4.0767416621 * lc - 3.3077115913 * mc + 0.2309699292 * sc;
        g_lin = -1.2684380046 * lc + 2.6097574011 * mc - 0.3413193965 * sc;
        b_lin = -0.0041960863 * lc - 0.7034186147 * mc + 1.7076147010 * sc;

        if (-0.001..=1.001).contains(&r_lin)
            && (-0.001..=1.001).contains(&g_lin)
            && (-0.001..=1.001).contains(&b_lin)
        {
            break;
        }
        cur_c *= 0.82;
    }

    let r = (linear_to_srgb(r_lin) * 255.0).round().clamp(0.0, 255.0) as u32;
    let g = (linear_to_srgb(g_lin) * 255.0).round().clamp(0.0, 255.0) as u32;
    let b = (linear_to_srgb(b_lin) * 255.0).round().clamp(0.0, 255.0) as u32;
    (0xFF00_0000u32 | (r << 16) | (g << 8) | b) as i32
}

pub fn generate_colorspec2026_palette(seed_argb: u32, style_index: i32) -> [i32; 14] {
    let seed = argb_to_oklch(seed_argb);
    let is_monochrome = seed.c < 0.015;
    let h = seed.h_deg;
    let base_c = if is_monochrome {
        0.0
    } else {
        seed.c.clamp(0.06, 0.20)
    };

    let (h_primary, mut c_primary, h_secondary, mut c_secondary, h_tertiary, mut c_tertiary, h_neutral, mut c_neutral) =
        match style_index {
            0 => {
                // Tonal Spot
                let cp = (base_c * 1.08).clamp(0.105, 0.148);
                (h, cp, wrap_hue(h + 15.0), cp * 0.46, wrap_hue(h + 58.0), cp * 0.82, h, 0.016)
            }
            1 => {
                // Neutral
                (h, 0.042, wrap_hue(h + 8.0), 0.026, wrap_hue(h + 32.0), 0.048, h, 0.007)
            }
            2 => {
                // Vibrant
                let cp = (base_c * 1.45).clamp(0.155, 0.215);
                (h, cp, wrap_hue(h + 24.0), 0.092, wrap_hue(h + 46.0), 0.138, wrap_hue(h + 6.0), 0.025)
            }
            _ => {
                // Expressive (3 or default)
                let cp = (base_c * 1.32).clamp(0.142, 0.195);
                (wrap_hue(h + 28.0), cp, wrap_hue(h + 105.0), 0.082, wrap_hue(h + 160.0), 0.135, wrap_hue(h + 14.0), 0.021)
            }
        };

    if is_monochrome {
        c_primary = 0.0;
        c_secondary = 0.0;
        c_tertiary = 0.0;
        c_neutral = 0.0;
    }

    [
        oklch_to_argb(0.79, c_primary, h_primary),              // primary
        oklch_to_argb(0.22, c_primary * 0.55, h_primary),       // onPrimary
        oklch_to_argb(0.31, c_primary * 0.78, h_primary),       // primaryContainer
        oklch_to_argb(0.91, c_primary * 0.42, h_primary),       // onPrimaryContainer
        oklch_to_argb(0.77, c_secondary, h_secondary),          // secondary
        oklch_to_argb(0.29, c_secondary * 0.78, h_secondary),   // secondaryContainer
        oklch_to_argb(0.81, c_tertiary, h_tertiary),            // tertiary
        oklch_to_argb(0.32, c_tertiary * 0.78, h_tertiary),     // tertiaryContainer
        oklch_to_argb(0.135, c_neutral, h_neutral),             // surface
        oklch_to_argb(0.185, c_neutral * 1.15, h_neutral),      // surfaceContainerLow
        oklch_to_argb(0.215, c_neutral * 1.25, h_neutral),      // surfaceContainer
        oklch_to_argb(0.265, c_neutral * 1.35, h_neutral),      // surfaceContainerHigh
        oklch_to_argb(0.325, c_neutral * 1.45, h_neutral),      // outlineVariant
        oklch_to_argb(0.195, c_neutral * 1.20, h_neutral),      // previewSquare
    ]
}
