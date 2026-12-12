//! Pure-Rust RFC 1951 raw DEFLATE decompressor (zero external crates).
//! Replaces Android NDK `libz.so` (`inflateInit2(-MAX_WBITS)`) for bootstrap ZIP extraction.

const MAX_BITS: usize = 15;

const CL_ORDER: [usize; 19] = [
    16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15,
];

const LEN_BASE: [u16; 29] = [
    3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131,
    163, 195, 227, 258,
];

const LEN_EXTRA: [u8; 29] = [
    0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0,
];

const DIST_BASE: [u16; 30] = [
    1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537,
    2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577,
];

const DIST_EXTRA: [u8; 30] = [
    0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13,
    13,
];

struct BitReader<'a> {
    data: &'a [u8],
    pos: usize,
    bit_buf: u64,
    bit_cnt: u32,
}

impl<'a> BitReader<'a> {
    #[inline]
    fn new(data: &'a [u8]) -> Self {
        Self {
            data,
            pos: 0,
            bit_buf: 0,
            bit_cnt: 0,
        }
    }

    #[inline]
    fn refill(&mut self) {
        while self.bit_cnt <= 56 && self.pos < self.data.len() {
            self.bit_buf |= (self.data[self.pos] as u64) << self.bit_cnt;
            self.pos += 1;
            self.bit_cnt += 8;
        }
    }

    #[inline]
    fn read_bits(&mut self, n: u32) -> Option<u32> {
        if n == 0 {
            return Some(0);
        }
        if self.bit_cnt < n {
            self.refill();
            if self.bit_cnt < n {
                return None;
            }
        }
        let val = (self.bit_buf & ((1u64 << n) - 1)) as u32;
        self.bit_buf >>= n;
        self.bit_cnt -= n;
        Some(val)
    }

    #[inline]
    fn align_byte(&mut self) {
        let drop = self.bit_cnt & 7;
        self.bit_buf >>= drop;
        self.bit_cnt -= drop;
    }

    #[inline]
    fn read_u16_le(&mut self) -> Option<u16> {
        self.align_byte();
        let lo = self.read_bits(8)? as u16;
        let hi = self.read_bits(8)? as u16;
        Some(lo | (hi << 8))
    }

    #[inline]
    fn read_exact_bytes(&mut self, out: &mut [u8]) -> bool {
        self.align_byte();
        let mut idx = 0;
        while idx < out.len() && self.bit_cnt >= 8 {
            out[idx] = (self.bit_buf & 0xFF) as u8;
            self.bit_buf >>= 8;
            self.bit_cnt -= 8;
            idx += 1;
        }
        let rem = out.len() - idx;
        if rem > 0 {
            if self.pos + rem > self.data.len() {
                return false;
            }
            out[idx..].copy_from_slice(&self.data[self.pos..self.pos + rem]);
            self.pos += rem;
        }
        true
    }
}

struct HuffTable {
    /// 9-bit fast lookup: `entry = (len << 12) | sym` (0 if > 9 bits or invalid)
    fast: [u16; 512],
    counts: [u16; MAX_BITS + 1],
    symbols: Vec<u16>,
}

impl HuffTable {
    fn build(lengths: &[u8]) -> Option<Self> {
        let mut counts = [0u16; MAX_BITS + 1];
        let mut max_len = 0usize;
        for &l in lengths {
            let l = l as usize;
            if l > MAX_BITS {
                return None;
            }
            if l > 0 {
                counts[l] += 1;
                if l > max_len {
                    max_len = l;
                }
            }
        }
        if max_len == 0 {
            return Some(Self {
                fast: [0; 512],
                counts,
                symbols: Vec::new(),
            });
        }

        let mut left: i32 = 1;
        for &c in &counts[1..=MAX_BITS] {
            left = (left << 1) - (c as i32);
            if left < 0 {
                return None;
            }
        }

        let mut offsets = [0u16; MAX_BITS + 1];
        let mut total = 0u16;
        for bits in 1..=MAX_BITS {
            offsets[bits] = total;
            total = total.checked_add(counts[bits])?;
        }

        let mut symbols = vec![0u16; total as usize];
        let mut fast = [0u16; 512];
        let mut next_code = [0u32; MAX_BITS + 1];
        let mut code = 0u32;
        for bits in 1..=MAX_BITS {
            code = (code + counts[bits - 1] as u32) << 1;
            next_code[bits] = code;
        }

        for (sym, &len) in lengths.iter().enumerate() {
            let l = len as usize;
            if l == 0 {
                continue;
            }
            let pos = offsets[l] as usize;
            symbols[pos] = sym as u16;
            offsets[l] += 1;

            let c = next_code[l];
            next_code[l] += 1;

            if l <= 9 {
                let rev = (c.reverse_bits() >> (32 - l)) as usize;
                let entry = ((l as u16) << 12) | (sym as u16);
                let step = 1usize << l;
                let mut i = rev;
                while i < 512 {
                    fast[i] = entry;
                    i += step;
                }
            }
        }

        Some(Self {
            fast,
            counts,
            symbols,
        })
    }

    #[inline]
    fn decode(&self, br: &mut BitReader<'_>) -> Option<u16> {
        if br.bit_cnt < 15 {
            br.refill();
        }
        if br.bit_cnt >= 9 {
            let entry = self.fast[(br.bit_buf & 0x1FF) as usize];
            if entry != 0 {
                let len = (entry >> 12) as u32;
                br.bit_buf >>= len;
                br.bit_cnt -= len;
                return Some(entry & 0x0FFF);
            }
        }
        let mut code: i32 = 0;
        let mut first: i32 = 0;
        let mut index: i32 = 0;
        for bits in 1..=MAX_BITS {
            let b = br.read_bits(1)? as i32;
            code |= b;
            let count = self.counts[bits] as i32;
            if code - count < first {
                return self.symbols.get((index + (code - first)) as usize).copied();
            }
            index += count;
            first = (first + count) << 1;
            code <<= 1;
        }
        None
    }
}

fn fixed_tables() -> (HuffTable, HuffTable) {
    let mut lit = [0u8; 288];
    lit[..144].fill(8);
    lit[144..256].fill(9);
    lit[256..280].fill(7);
    lit[280..288].fill(8);
    let dist = [5u8; 32];
    (
        HuffTable::build(&lit).expect("valid fixed lit table"),
        HuffTable::build(&dist).expect("valid fixed dist table"),
    )
}

fn decode_dynamic_tables(br: &mut BitReader<'_>) -> Option<(HuffTable, HuffTable)> {
    let hlit = br.read_bits(5)? as usize + 257;
    let hdist = br.read_bits(5)? as usize + 1;
    let hclen = br.read_bits(4)? as usize + 4;
    if hlit > 286 || hdist > 32 {
        return None;
    }

    let mut cl_lens = [0u8; 19];
    for i in 0..hclen {
        cl_lens[CL_ORDER[i]] = br.read_bits(3)? as u8;
    }
    let cl_table = HuffTable::build(&cl_lens)?;

    let total = hlit + hdist;
    let mut lens = vec![0u8; total];
    let mut idx = 0usize;
    while idx < total {
        let sym = cl_table.decode(br)? as usize;
        match sym {
            0..=15 => {
                lens[idx] = sym as u8;
                idx += 1;
            }
            16 => {
                if idx == 0 {
                    return None;
                }
                let prev = lens[idx - 1];
                let rep = br.read_bits(2)? as usize + 3;
                if idx + rep > total {
                    return None;
                }
                lens[idx..idx + rep].fill(prev);
                idx += rep;
            }
            17 => {
                let rep = br.read_bits(3)? as usize + 3;
                if idx + rep > total {
                    return None;
                }
                idx += rep;
            }
            18 => {
                let rep = br.read_bits(7)? as usize + 11;
                if idx + rep > total {
                    return None;
                }
                idx += rep;
            }
            _ => return None,
        }
    }

    let lit_table = HuffTable::build(&lens[..hlit])?;
    let dist_table = HuffTable::build(&lens[hlit..])?;
    Some((lit_table, dist_table))
}

/// Decompresses a raw RFC 1951 DEFLATE stream into `out`.
pub fn inflate_raw_into(compressed: &[u8], out: &mut [u8]) -> bool {
    let mut br = BitReader::new(compressed);
    let mut written = 0usize;

    loop {
        let Some(bfinal) = br.read_bits(1) else {
            return false;
        };
        let Some(btype) = br.read_bits(2) else {
            return false;
        };

        match btype {
            0 => {
                let Some(len) = br.read_u16_le() else {
                    return false;
                };
                let Some(nlen) = br.read_u16_le() else {
                    return false;
                };
                if len != !nlen {
                    return false;
                }
                let len = len as usize;
                if written + len > out.len() {
                    return false;
                }
                if !br.read_exact_bytes(&mut out[written..written + len]) {
                    return false;
                }
                written += len;
            }
            1 | 2 => {
                let (lit_table, dist_table) = if btype == 1 {
                    fixed_tables()
                } else {
                    match decode_dynamic_tables(&mut br) {
                        Some(t) => t,
                        None => return false,
                    }
                };

                loop {
                    let Some(sym) = lit_table.decode(&mut br) else {
                        return false;
                    };
                    if sym < 256 {
                        if written >= out.len() {
                            return false;
                        }
                        out[written] = sym as u8;
                        written += 1;
                    } else if sym == 256 {
                        break;
                    } else {
                        let len_idx = (sym - 257) as usize;
                        if len_idx >= LEN_BASE.len() {
                            return false;
                        }
                        let extra_l = LEN_EXTRA[len_idx] as u32;
                        let Some(extra_l_val) = br.read_bits(extra_l) else {
                            return false;
                        };
                        let length = LEN_BASE[len_idx] as usize + extra_l_val as usize;

                        let Some(dist_sym) = dist_table.decode(&mut br) else {
                            return false;
                        };
                        let dist_idx = dist_sym as usize;
                        if dist_idx >= DIST_BASE.len() {
                            return false;
                        }
                        let extra_d = DIST_EXTRA[dist_idx] as u32;
                        let Some(extra_d_val) = br.read_bits(extra_d) else {
                            return false;
                        };
                        let dist = DIST_BASE[dist_idx] as usize + extra_d_val as usize;

                        if dist == 0 || dist > written || written + length > out.len() {
                            return false;
                        }
                        for src in (written - dist..).take(length) {
                            out[written] = out[src];
                            written += 1;
                        }
                    }
                }
            }
            _ => return false,
        }

        if bfinal != 0 {
            break;
        }
    }

    written == out.len()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn inflate_stored_block() {
        let stream = [0x01, 0x05, 0x00, 0xFA, 0xFF, b'h', b'e', b'l', b'l', b'o'];
        let mut out = [0u8; 5];
        assert!(inflate_raw_into(&stream, &mut out));
        assert_eq!(&out, b"hello");
    }

    #[test]
    fn inflate_fixed_huffman_and_overlap() {
        let stream: &[u8] = &[
            0xcb, 0x48, 0xcd, 0xc9, 0xc9, 0x57, 0x28, 0xcf, 0x2f, 0xca, 0x49, 0x51, 0x54, 0xc8,
            0x40, 0xe2, 0x00, 0x00,
        ];
        let mut out = vec![0u8; 25];
        assert!(inflate_raw_into(stream, &mut out));
        assert_eq!(&out, b"hello world! hello world!");

        let a50: &[u8] = &[0x73, 0x74, 0x24, 0x15, 0x00, 0x00];
        let mut out_a = vec![0u8; 50];
        assert!(inflate_raw_into(a50, &mut out_a));
        assert_eq!(out_a, vec![b'A'; 50]);
    }

    #[test]
    fn inflate_dynamic_huffman_zlib_vector() {
        let mut expected = Vec::new();
        let chunk = b"MTermux pure Rust core engine: VT100/xterm parser, PTY session manager, \
SSH/SFTP transport, OKLCH color generator, SVG path parser, RFC 1951 inflate. \
Zero C++ runtime, zero libz.so, zero external Cargo crates! \
Testing dynamic Huffman trees with code-length RLE 16, 17, 18 and back-references. ";
        for _ in 0..4 {
            expected.extend_from_slice(chunk);
        }
        for _ in 0..3 {
            for b in 32u8..127u8 {
                expected.push(b);
            }
        }
        let dyn_stream: &[u8] = &[
            0xed, 0x90, 0xf9, 0x4e, 0xc2, 0x40, 0x10, 0xc6, 0x5f, 0x65, 0xf0, 0x56, 0xca, 0x51,
            0x95, 0xd3, 0xdb, 0xca, 0xa1, 0x80, 0x20, 0x54, 0x14, 0x3c, 0x97, 0x32, 0x2d, 0x2b,
            0xed, 0x2e, 0xee, 0x6e, 0xe5, 0xf0, 0x78, 0x76, 0x97, 0xc4, 0xf8, 0x08, 0x26, 0x26,
            0xfc, 0x31, 0xc9, 0x37, 0x93, 0xc9, 0x6f, 0xbe, 0xf9, 0x6a, 0x36, 0x8a, 0x20, 0x9c,
            0xc0, 0x28, 0x14, 0x08, 0xcd, 0x50, 0x2a, 0x70, 0xb8, 0x56, 0xc8, 0x3c, 0xca, 0x30,
            0x0f, 0x6d, 0xdb, 0x4c, 0x26, 0x13, 0x13, 0xa5, 0x97, 0x60, 0x44, 0x84, 0x44, 0x61,
            0x40, 0xc3, 0xee, 0x80, 0x44, 0x29, 0x29, 0x67, 0x10, 0x10, 0x46, 0xbc, 0xf9, 0xb0,
            0xd5, 0x2a, 0x27, 0x5a, 0x45, 0xbb, 0x01, 0x4a, 0x10, 0x26, 0x47, 0x5c, 0x28, 0x03,
            0xea, 0x95, 0xaa, 0x55, 0xd6, 0x3c, 0x9f, 0x0b, 0xf0, 0x90, 0xa1, 0x20, 0x8a, 0xcf,
            0x57, 0xdb, 0x25, 0xcd, 0x52, 0x83, 0x5f, 0x60, 0xb3, 0x68, 0x81, 0x99, 0x4b, 0x99,
            0x40, 0x99, 0xeb, 0x13, 0x85, 0x71, 0xe8, 0xa2, 0xe0, 0x60, 0x45, 0xa3, 0x20, 0x42,
            0xa6, 0x68, 0x80, 0x06, 0xcc, 0xe6, 0x13, 0x9f, 0xf6, 0x66, 0x71, 0xc9, 0x7f, 0x3a,
            0x9c, 0xdb, 0x62, 0xc4, 0x07, 0x8b, 0x08, 0x8f, 0x83, 0xa3, 0xf1, 0x28, 0x23, 0x60,
            0xa3, 0x54, 0x94, 0x79, 0xd0, 0x9f, 0x32, 0x12, 0x50, 0x07, 0xca, 0xa1, 0xeb, 0x6a,
            0x9b, 0xda, 0x18, 0xa2, 0x84, 0x31, 0xd5, 0x87, 0x1d, 0xde, 0xc7, 0x98, 0xaf, 0x7f,
            0xd4, 0xba, 0x59, 0x2d, 0x80, 0x99, 0x36, 0xc0, 0xcc, 0xe8, 0xca, 0x02, 0x61, 0x7d,
            0xe8, 0x11, 0x67, 0x18, 0x13, 0xe8, 0xa2, 0x40, 0xe6, 0xa0, 0x8c, 0x43, 0x6d, 0x11,
            0xd2, 0x22, 0xa4, 0x45, 0x48, 0x7f, 0x15, 0x12, 0x44, 0x96, 0x96, 0x57, 0x56, 0xd7,
            0xd6, 0x37, 0x36, 0xb7, 0xa2, 0x46, 0x2c, 0x9e, 0x48, 0x9a, 0xdb, 0x3b, 0xbb, 0xa9,
            0x74, 0x26, 0x9b, 0xcb, 0xef, 0xed, 0x1f, 0x1c, 0x1e, 0x1d, 0x9f, 0x9c, 0x5a, 0x67,
            0x85, 0x62, 0xa9, 0x7c, 0x7e, 0x51, 0xa9, 0xd6, 0x2e, 0xeb, 0x8d, 0xab, 0x66, 0xcb,
            0xbe, 0x6e, 0xdf, 0xdc, 0x76, 0xba, 0x77, 0xf7, 0x0f, 0x8f, 0x4f, 0xcf, 0xa4, 0xe7,
            0xf4, 0xd1, 0xf5, 0x06, 0xf4, 0x65, 0xe8, 0x07, 0x8c, 0x8f, 0x5e, 0x85, 0x54, 0xe1,
            0xdb, 0x78, 0x32, 0x9d, 0xbd, 0x7f, 0x7c, 0x7e, 0xfd, 0x6f, 0xfc, 0x37,
        ];
        let mut out = vec![0u8; expected.len()];
        assert!(inflate_raw_into(dyn_stream, &mut out));
        assert_eq!(out, expected);
    }
}
