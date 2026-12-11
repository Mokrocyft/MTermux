//! Pure Rust Procedural Unicode Box-Drawing & Block-Elements Geometry Renderer.
//!
//! Emits pixel-crisp 16x16 sub-cell rectangles for U+2500..U+259F (single lines,
//! double lines, rounded corners, T-junctions, crosses, and fractional/quadrant blocks)
//! so `htop`, `btop`, `tmux`, `lazygit`, and `neovim` render razor-sharp at any DPI.

#[inline]
const fn pack_rect(x0: u32, y0: u32, x1: u32, y1: u32) -> u32 {
    ((x0 & 0xFF) << 24) | ((y0 & 0xFF) << 16) | ((x1 & 0xFF) << 8) | (y1 & 0xFF)
}

/// Emits up to 4 packed 16x16 rectangles for a Unicode box-drawing / block-element codepoint.
/// Returns the number of rectangles written (0 if not handled procedurally).
pub fn emit_box_or_block(cp: u32, out_rects: &mut [u32; 4]) -> usize {
    if !(0x2500..=0x259F).contains(&cp) {
        return 0;
    }

    let mut count = 0usize;
    let mut push = |x0: u32, y0: u32, x1: u32, y1: u32| {
        if count < 4 {
            out_rects[count] = pack_rect(x0, y0, x1, y1);
            count += 1;
        }
    };

    match cp {
        // Block elements (U+2580..U+259F)
        0x2580 => push(0, 0, 16, 8),   // ▀
        0x2581 => push(0, 14, 16, 16), // ▁
        0x2582 => push(0, 12, 16, 16), // ▂
        0x2583 => push(0, 10, 16, 16), // ▃
        0x2584 => push(0, 8, 16, 16),  // ▄
        0x2585 => push(0, 6, 16, 16),  // ▅
        0x2586 => push(0, 4, 16, 16),  // ▆
        0x2587 => push(0, 2, 16, 16),  // ▇
        0x2588 => push(0, 0, 16, 16),  // █
        0x2589 => push(0, 0, 14, 16),  // ▉
        0x258A => push(0, 0, 12, 16),  // ▊
        0x258B => push(0, 0, 10, 16),  // ▋
        0x258C => push(0, 0, 8, 16),   // ▌
        0x258D => push(0, 0, 6, 16),   // ▍
        0x258E => push(0, 0, 4, 16),   // ▎
        0x258F => push(0, 0, 2, 16),   // ▏
        0x2590 => push(8, 0, 16, 16),  // ▐
        0x2594 => push(0, 0, 16, 2),   // ▔
        0x2595 => push(14, 0, 16, 16), // ▕
        // Quadrant blocks (U+2596..U+259F)
        0x2596 => push(0, 8, 8, 16),                                    // ▖
        0x2597 => push(8, 8, 16, 16),                                   // ▗
        0x2598 => push(0, 0, 8, 8),                                     // ▘
        0x2599 => { push(0, 0, 8, 16); push(8, 8, 16, 16); }            // ▙
        0x259A => { push(0, 0, 8, 8); push(8, 8, 16, 16); }             // ▚
        0x259B => { push(0, 0, 16, 8); push(0, 8, 8, 16); }             // ▛
        0x259C => { push(0, 0, 16, 8); push(8, 8, 16, 16); }            // ▜
        0x259D => push(8, 0, 16, 8),                                    // ▝
        0x259E => { push(8, 0, 16, 8); push(0, 8, 8, 16); }             // ▞
        0x259F => { push(8, 0, 16, 16); push(0, 8, 8, 16); }            // ▟

        // Single / heavy / rounded box-drawing (U+2500..U+254B, U+256D..U+2570)
        0x2500 | 0x2501 => push(0, 7, 16, 9),
        0x2502 | 0x2503 => push(7, 0, 9, 16),
        0x250C | 0x250F | 0x256D => { push(7, 7, 16, 9); push(7, 7, 9, 16); }
        0x2510 | 0x2513 | 0x256E => { push(0, 7, 9, 9); push(7, 7, 9, 16); }
        0x2514 | 0x2517 | 0x2570 => { push(7, 7, 16, 9); push(7, 0, 9, 9); }
        0x2518 | 0x251B | 0x256F => { push(0, 7, 9, 9); push(7, 0, 9, 9); }
        0x251C | 0x2523 => { push(7, 0, 9, 16); push(7, 7, 16, 9); }
        0x2524 | 0x252B => { push(7, 0, 9, 16); push(0, 7, 9, 9); }
        0x252C | 0x2533 => { push(0, 7, 16, 9); push(7, 7, 9, 16); }
        0x2534 | 0x253B => { push(0, 7, 16, 9); push(7, 0, 9, 9); }
        0x253C | 0x254B => { push(0, 7, 16, 9); push(7, 0, 9, 16); }

        // Double-line box-drawing (U+2550..U+256C)
        0x2550 => { push(0, 5, 16, 7); push(0, 9, 16, 11); } // ═
        0x2551 => { push(5, 0, 7, 16); push(9, 0, 11, 16); } // ║
        0x2554 => {
            push(5, 5, 16, 7);
            push(5, 5, 7, 16);
            push(9, 9, 16, 11);
            push(9, 9, 11, 16);
        } // ╔
        0x2557 => {
            push(0, 5, 11, 7);
            push(9, 5, 11, 16);
            push(0, 9, 7, 11);
            push(5, 9, 7, 16);
        } // ╗
        0x255A => {
            push(5, 0, 7, 11);
            push(5, 9, 16, 11);
            push(9, 0, 11, 7);
            push(9, 5, 16, 7);
        } // ╚
        0x255D => {
            push(9, 0, 11, 11);
            push(0, 9, 11, 11);
            push(5, 0, 7, 7);
            push(0, 5, 7, 7);
        } // ╝
        0x2560 => { push(5, 0, 7, 16); push(9, 0, 11, 7); push(9, 9, 11, 16); push(9, 5, 16, 11); } // ╠
        0x2563 => { push(9, 0, 11, 16); push(5, 0, 7, 7); push(5, 9, 7, 16); push(0, 5, 7, 11); }  // ╣
        0x2566 => { push(0, 5, 16, 7); push(0, 9, 7, 11); push(9, 9, 16, 11); push(5, 9, 11, 16); } // ╦
        0x2569 => { push(0, 9, 16, 11); push(0, 5, 7, 7); push(9, 5, 16, 7); push(5, 0, 11, 7); }  // ╩
        0x256C => { push(0, 5, 16, 7); push(0, 9, 16, 11); push(5, 0, 7, 16); push(9, 0, 11, 16); } // ╬
        _ => {}
    }

    count
}
