//! Talisman native glass engine: heavy gaussian-style blur + refraction for the
//! liquid-glass lock screen. Called over JNI from app.orubus.talisman.ui.NativeBlur.
//! The Kotlin side downscales bitmaps before calling, so simple clamped
//! sampling keeps this fast even at full gaussian-equivalent radii.

use jni::objects::{JByteArray, JClass};
use jni::sys::{jfloat, jint};
use jni::JNIEnv;

/// Three-pass separable blur: visually equivalent to a gaussian.
#[no_mangle]
pub extern "system" fn Java_app_orubus_talisman_ui_NativeBlur_blurRgba(
    mut env: JNIEnv,
    _class: JClass,
    input: JByteArray,
    width: jint,
    height: jint,
    radius: jint,
) -> JByteArray {
    let mut buf = match env.convert_byte_array(&input) {
        Ok(b) => b,
        Err(_) => return input,
    };
    let w = width.max(1) as usize;
    let h = height.max(1) as usize;
    if buf.len() < w * h * 4 {
        return input;
    }

    let r = (radius.max(1) as usize).min(w.max(h) / 2);
    let mut tmp = vec![0u8; buf.len()];
    box_axis(&buf, &mut tmp, w, h, r, true);
    box_axis(&tmp, &mut buf, w, h, r, false);
    box_axis(&buf, &mut tmp, w, h, r, true);
    buf.copy_from_slice(&tmp);

    match env.byte_array_from_slice(&buf) {
        Ok(out) => out,
        Err(_) => input,
    }
}

/// Glass refraction: radial barrel displacement with center falloff.
/// strength clamped to [-1.0, 1.0].
#[no_mangle]
pub extern "system" fn Java_app_orubus_talisman_ui_NativeBlur_refractRgba(
    mut env: JNIEnv,
    _class: JClass,
    input: JByteArray,
    width: jint,
    height: jint,
    strength: jfloat,
) -> JByteArray {
    let src = match env.convert_byte_array(&input) {
        Ok(b) => b,
        Err(_) => return input,
    };
    let w = width.max(1) as usize;
    let h = height.max(1) as usize;
    if src.len() < w * h * 4 {
        return input;
    }

    let s = strength.clamp(-1.0, 1.0) as f32;
    let mut out = vec![0u8; src.len()];
    let cx = (w - 1) as f32 / 2.0;
    let cy = (h - 1) as f32 / 2.0;
    let max_d = (cx * cx + cy * cy).sqrt().max(0.0001);

    for y in 0..h {
        for x in 0..w {
            let dx = x as f32 - cx;
            let dy = y as f32 - cy;
            let d = (dx * dx + dy * dy).sqrt();
            let k = 1.0 - s * (1.0 - d / max_d) * 0.35;
            let sx = (cx + dx * k).round().clamp(0.0, (w - 1) as f32) as usize;
            let sy = (cy + dy * k).round().clamp(0.0, (h - 1) as f32) as usize;
            let di = (y * w + x) * 4;
            let si = (sy * w + sx) * 4;
            out[di] = src[si];
            out[di + 1] = src[si + 1];
            out[di + 2] = src[si + 2];
            out[di + 3] = src[si + 3];
        }
    }

    match env.byte_array_from_slice(&out) {
        Ok(o) => o,
        Err(_) => input,
    }
}

/// One axis of a box blur with clamped edge sampling: for each output pixel,
/// average the window around it. horizontal=true slides along x.
fn box_axis(src: &[u8], out: &mut [u8], w: usize, h: usize, r: usize, horizontal: bool) {
    if horizontal {
        for y in 0..h {
            for x in 0..w {
                let di = (y * w + x) * 4;
                let (mut s0, mut s1, mut s2, mut s3, mut n) = (0u32, 0u32, 0u32, 0u32, 0u32);
                for dx in (x as isize - r as isize).max(0) as usize
                    ..=((x + r).min(w - 1))
                {
                    let si = (y * w + dx) * 4;
                    s0 += src[si] as u32;
                    s1 += src[si + 1] as u32;
                    s2 += src[si + 2] as u32;
                    s3 += src[si + 3] as u32;
                    n += 1;
                }
                out[di] = (s0 / n) as u8;
                out[di + 1] = (s1 / n) as u8;
                out[di + 2] = (s2 / n) as u8;
                out[di + 3] = (s3 / n) as u8;
            }
        }
    } else {
        for y in 0..h {
            for x in 0..w {
                let di = (y * w + x) * 4;
                let (mut s0, mut s1, mut s2, mut s3, mut n) = (0u32, 0u32, 0u32, 0u32, 0u32);
                for dy in (y as isize - r as isize).max(0) as usize..=((y + r).min(h - 1)) {
                    let si = (dy * w + x) * 4;
                    s0 += src[si] as u32;
                    s1 += src[si + 1] as u32;
                    s2 += src[si + 2] as u32;
                    s3 += src[si + 3] as u32;
                    n += 1;
                }
                out[di] = (s0 / n) as u8;
                out[di + 1] = (s1 / n) as u8;
                out[di + 2] = (s2 / n) as u8;
                out[di + 3] = (s3 / n) as u8;
            }
        }
    }
}
