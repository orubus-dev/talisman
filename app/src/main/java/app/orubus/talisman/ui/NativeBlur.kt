package app.orubus.talisman.ui

import android.graphics.Bitmap
import android.graphics.Color as AndColor
import java.nio.IntBuffer

/**
 * Talisman glass engine: heavy blur + refraction.
 * Uses the Rust JNI library (libtalisman_native.so) when packaged; falls back
 * to a pure-Kotlin box blur on devices/CI builds without the native lib so
 * the lock screen never breaks.
 */
object NativeBlur {

    @JvmStatic
    external fun blurRgba(input: ByteArray, width: Int, height: Int, radius: Int): ByteArray

    @JvmStatic
    external fun refractRgba(input: ByteArray, width: Int, height: Int, strength: Float): ByteArray

    val nativeLoaded: Boolean by lazy {
        try {
            System.loadLibrary("talisman_native")
            true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Downscales, blurs heavily, refracts, and returns a reusable bitmap.
     * [maxDim] keeps the pixel work tiny so live refresh stays cheap.
     */
    fun glass(
        src: Bitmap,
        radius: Int = 28,
        refraction: Float = 0.85f,
        maxDim: Int = 320
    ): Bitmap {
        val scale = (maxDim.toFloat() / src.width.coerceAtLeast(1)).coerceAtMost(
            maxDim.toFloat() / src.height.coerceAtLeast(1)
        ).coerceAtMost(1f)
        val w = (src.width * scale).toInt().coerceAtLeast(1)
        val h = (src.height * scale).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(src, w, h, true)

        val out: Bitmap
        if (nativeLoaded) {
            val px = ByteArray(w * h * 4)
            val ints = IntArray(w * h)
            small.copyPixelsToBuffer(IntBuffer.wrap(ints))
            for (i in ints.indices) {
                val c = ints[i]
                px[i * 4] = ((c shr 16) and 0xFF).toByte()     // R
                px[i * 4 + 1] = ((c shr 8) and 0xFF).toByte()  // G
                px[i * 4 + 2] = (c and 0xFF).toByte()          // B
                px[i * 4 + 3] = ((c shr 24) and 0xFF).toByte() // A
            }
            var bytes = blurRgba(px, w, h, radius)
            if (refraction != 0f) {
                bytes = refractRgba(bytes, w, h, refraction)
            }
            val outInts = IntArray(w * h)
            for (i in outInts.indices) {
                val r = bytes[i * 4].toInt() and 0xFF
                val g = bytes[i * 4 + 1].toInt() and 0xFF
                val b = bytes[i * 4 + 2].toInt() and 0xFF
                val a = bytes[i * 4 + 3].toInt() and 0xFF
                outInts[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
            out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.copyPixelsFromBuffer(IntBuffer.wrap(outInts))
        } else {
            out = kotlinBlur(small, radius)
        }
        if (small != src) small.recycle()
        return out
    }

    /** Pure-Kotlin fallback: three-pass box blur on ARGB ints. */
    private fun kotlinBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        val r = radius.coerceIn(1, w.coerceAtLeast(h) / 2)

        fun pass(srcArr: IntArray, outArr: IntArray, horizontal: Boolean) {
            for (y in 0 until h) {
                for (x in 0 until w) {
                    var aL = 0L; var rL = 0L; var gL = 0L; var bL = 0L; var n = 0L
                    for (d in -r..r) {
                        val sx = if (horizontal) (x + d).coerceIn(0, w - 1) else x
                        val sy = if (horizontal) y else (y + d).coerceIn(0, h - 1)
                        val c = srcArr[sy * w + sx]
                        aL += (c ushr 24) and 0xFF
                        rL += (c ushr 16) and 0xFF
                        gL += (c ushr 8) and 0xFF
                        bL += c and 0xFF
                        n++
                    }
                    outArr[y * w + x] = ((aL / n).toInt() shl 24) or
                            ((rL / n).toInt() shl 16) or
                            ((gL / n).toInt() shl 8) or (bL / n).toInt()
                }
            }
        }

        pass(px, tmp, true)
        pass(tmp, px, false)
        pass(px, tmp, true)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(tmp, 0, w, 0, 0, w, h)
        return out
    }
}
