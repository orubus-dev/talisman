//! Talisman native glass engine: heavy gaussian-style blur + refraction for the
//! liquid-glass lock screen. Called over JNI from app.orubus.talisman.ui.NativeBlur.
//! The Kotlin side downscales bitmaps before calling, so simple clamped
//! sampling keeps this fast even at full gaussian-equivalent radii.

use jni::objects::{JByteArray, JClass};
use jni::sys::{jfloat, jint};
use jni::JNIEnv;

/// Three-pass separable blur: visually equivalent to a gaussian.
#[no_mangle]
pub extern "system" fn Java_app_orubus_talisman_ui_NativeBlur_blurRgba<'local>(
    env: &mut JNIEnv<'local>,
    _class: JClass<'local>,
    input: JByteArray<'local>,
    width: jint,
    height: jint,
    radius: jint,
) -> JByteArray<'local> {
    let w = width.max(1) as usize;
    let h = height.max(1) as usize;
    let len = env.get_array_length(&input).unwrap_or(0) as usize;

    let raw: Vec<u8> = env.convert_byte_array(input).unwrap_or_default();
    let mut buf: Vec<u8> = raw.into_iter().map(|b| b as u8).collect();

    if buf.len() >= w * h * 4 && len >= w * h * 4 {
        let r = (radius.max(1) as usize).min(w.max(h) / 2);
        let mut tmp = vec![0u8; buf.len()];
        box_axis(&buf, &mut tmp, w, h, r, true);
        box_axis(&tmp, &mut buf, w, h, r, false);
        box_axis(&buf, &mut tmp, w, h, r, true);
        buf.copy_from_slice(&tmp);
    }

    env.byte_array_from_slice(&buf)
        .unwrap_or_else(|_| env.new_byte_array(0).expect("jni byte array"))
}

/// Glass refraction: radial barrel displacement with center falloff.
/// strength clamped to [-1.0, 1.0].
#[no_mangle]
pub extern "system" fn Java_app_orubus_talisman_ui_NativeBlur_refractRgba<'local>(
    env: &mut JNIEnv<'local>,
    _class: JClass<'local>,
    input: JByteArray<'local>,
    width: jint,
    height: jint,
    strength: jfloat,
) -> JByteArray<'local> {
    let w = width.max(1) as usize;
    let h = height.max(1) as usize;
    let len = env.get_array_length(&input).unwrap_or(0) as usize;

    let raw: Vec<u8> = env.convert_byte_array(input).unwrap_or_default();
    let src: Vec<u8> = raw.into_iter().map(|b| b as u8).collect();
    let mut out = vec![0u8; src.len()];

    if src.len() >= w * h * 4 && len >= w * h * 4 {
        let s = strength.clamp(-1.0, 1.0) as f32;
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
    } else {
        out.copy_from_slice(&src);
    }

    env.byte_array_from_slice(&out)
        .unwrap_or_else(|_| env.new_byte_array(0).expect("jni byte array"))
}

/// One axis of a box blur with clamped edge sampling: for each output pixel,
/// average the window around it. horizontal=true slides along x.
fn box_axis(src: &[u8], out: &mut [u8], w: usize, h: usize, r: usize, horizontal: bool) {
    if horizontal {
        for y in 0..h {
            for x in 0..w {
                let di = (y * w + x) * 4;
                let (mut s0, mut s1, mut s2, mut s3, mut n) = (0u32, 0u32, 0u32, 0u32, 0u32);
                let x0 = (x as isize - r as isize).max(0) as usize;
                let x1 = (x + r).min(w - 1);
                for xx in x0..=x1 {
                    let si = (y * w + xx) * 4;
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
                let y0 = (y as isize - r as isize).max(0) as usize;
                let y1 = (y + r).min(h - 1);
                for yy in y0..=y1 {
                    let si = (yy * w + x) * 4;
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
