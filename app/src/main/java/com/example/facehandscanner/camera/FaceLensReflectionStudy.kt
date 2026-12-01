package com.example.facehandscanner.camera

import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 2026-11-24 step D3-3 (log only, no decision, user approved). New user rule: no reflection anywhere on a glasses
 * lens, even above the eye (labelled set build/eye-clarity-20261124, fails #8-#14 #21). A box over each lens is
 * taken from FaceMesh points: eyebrow lower line down to eye centre + 0.9 eye width, eye corners +-0.25 eye width.
 * A pixel is bright when luma >= box p75 + [DELTA] (p75 = the skin: the median was pulled down by the dark brow and
 * iris, so on the first replay 25-40% of every box counted as bright). Thin bright lines (the metal frame, nose pads) are removed
 * by a morphological opening with a k x k square, k = 6% of the eye width, so only filled patches such as a window
 * reflection remain. Reports, per lens:
 *  - brightPct: bright pixels before opening (% of box)
 *  - openPct:   bright pixels left after opening
 *  - blobPct:   largest 4-connected patch after opening
 * 2026-11-24 D3-4 (log only, user approved): rule B (user chose B+C+D) rejects only a reflection over the eye or
 * eyelid, so the same opened mask is also read inside an eye band: eye centre - 0.45 eye width (upper lid) down to
 * centre + 0.30 eye width, same x range. Labelled set build/ruleb-set-20261124: whole-lens blob mixed fails (0-2.77)
 * with passes whose reflection is above the eye (C13 1.35, C14 1.52).
 *  - bandOpen / bandBlob: opened bright pixels / largest patch inside the band (% of band)
 *  - bandNoEye: bandOpen with the eye opening removed (ellipse 0.55 x 0.18 eye width at the corner midpoint), so the
 *    white of the eye cannot count
 */
internal data class FaceLensReflection(val boxW: Int, val boxH: Int, val k: Int, val ref: Int, val brightPct: Float, val openPct: Float, val blobPct: Float,
                                       val bandOpen: Float = Float.NaN, val bandBlob: Float = Float.NaN, val bandNoEye: Float = Float.NaN) {
    override fun toString() = "box=%dx%d k=%d ref=%d bright=%.2f open=%.2f blob=%.2f bandOpen=%.2f bandBlob=%.2f bandNoEye=%.2f".format(
        boxW, boxH, k, ref, brightPct, openPct, blobPct, bandOpen, bandBlob, bandNoEye)
}

internal object FaceLensReflectionStudy {
    const val DELTA = 35
    const val REF_QUANTILE = .75f
    /** Image-left eye (iris 468): corners 33/133, eyebrow lower line. Image-right eye (iris 473): 263/362. */
    val LEFT_BROW = listOf(46, 53, 52, 65, 55)
    val RIGHT_BROW = listOf(276, 283, 282, 295, 285)

    fun measure(luma: (Int, Int) -> Int, width: Int, height: Int, cornerA: FaceEyePoint, cornerB: FaceEyePoint,
                brow: List<FaceEyePoint>, centre: FaceEyePoint): FaceLensReflection? {
        val eyeW = hypot(cornerA.x - cornerB.x, cornerA.y - cornerB.y)
        if (!eyeW.isFinite() || eyeW < 8f || brow.isEmpty()) return null
        val x0 = (minOf(cornerA.x, cornerB.x) - .25f * eyeW).toInt().coerceAtLeast(0)
        val x1 = (maxOf(cornerA.x, cornerB.x) + .25f * eyeW).roundToInt().coerceAtMost(width - 1)
        val y0 = brow.map { it.y }.average().toFloat().toInt().coerceAtLeast(0)
        val y1 = (centre.y + .9f * eyeW).roundToInt().coerceAtMost(height - 1)
        val w = x1 - x0 + 1; val h = y1 - y0 + 1
        if (w < 8 || h < 8) return null
        val v = IntArray(w * h) { luma(x0 + it % w, y0 + it / w) }
        val ref = v.copyOf().also { it.sort() }[((v.size - 1) * REF_QUANTILE).toInt()]
        val bright = BooleanArray(v.size) { v[it] >= ref + DELTA }
        val k = maxOf(2, (.06f * eyeW).roundToInt())
        val opened = open(bright, w, h, k)
        val n = v.size.toFloat()
        // Eye band (D3-4), read from the same opened mask so the frame lines are already gone.
        val by0 = ((centre.y - .45f * eyeW).toInt() - y0).coerceIn(0, h - 1)
        val by1 = ((centre.y + .30f * eyeW).roundToInt() - y0).coerceIn(0, h - 1)
        val bh = by1 - by0 + 1
        val band = BooleanArray(w * bh) { opened[(by0 + it / w) * w + it % w] }
        val mx = (cornerA.x + cornerB.x) / 2f - x0; val my = (cornerA.y + cornerB.y) / 2f - y0
        val ax = .55f * eyeW; val ay = .18f * eyeW
        var noEye = 0; var noEyeN = 0
        for (i in band.indices) {
            val dx = (i % w + .5f - mx) / ax; val dy = (by0 + i / w + .5f - my) / ay
            if (dx * dx + dy * dy <= 1f) continue
            noEyeN++; if (band[i]) noEye++
        }
        val bn = band.size.toFloat()
        return FaceLensReflection(w, h, k, ref, 100f * bright.count { it } / n, 100f * opened.count { it } / n,
            100f * largestBlob(opened, w, h) / n, 100f * band.count { it } / bn, 100f * largestBlob(band, w, bh) / bn,
            if (noEyeN == 0) Float.NaN else 100f * noEye / noEyeN)
    }

    /** Erosion then dilation with a k x k square; each is done as a horizontal then a vertical pass. */
    fun open(mask: BooleanArray, w: Int, h: Int, k: Int): BooleanArray = dilate(erode(mask, w, h, k), w, h, k)

    private fun pass(m: BooleanArray, w: Int, h: Int, k: Int, all: Boolean, horizontal: Boolean): BooleanArray {
        val out = BooleanArray(m.size); val lo = (k - 1) / 2; val hi = k - 1 - lo
        for (y in 0 until h) for (x in 0 until w) {
            var r = all
            for (d in -lo..hi) {
                val xx = if (horizontal) x + d else x; val yy = if (horizontal) y else y + d
                val inside = xx in 0 until w && yy in 0 until h
                val b = inside && m[yy * w + xx]
                if (all && !b) { r = false; break }
                if (!all && b) { r = true; break }
            }
            out[y * w + x] = r
        }
        return out
    }
    fun erode(m: BooleanArray, w: Int, h: Int, k: Int) = pass(pass(m, w, h, k, true, true), w, h, k, true, false)
    fun dilate(m: BooleanArray, w: Int, h: Int, k: Int) = pass(pass(m, w, h, k, false, true), w, h, k, false, false)

    fun largestBlob(m: BooleanArray, w: Int, h: Int): Int {
        val seen = BooleanArray(m.size); val stack = IntArray(m.size); var best = 0
        for (i in m.indices) if (m[i] && !seen[i]) {
            var top = 0; var size = 0; stack[top++] = i; seen[i] = true
            while (top > 0) {
                val p = stack[--top]; size++; val x = p % w; val y = p / w
                if (x > 0 && m[p - 1] && !seen[p - 1]) { seen[p - 1] = true; stack[top++] = p - 1 }
                if (x < w - 1 && m[p + 1] && !seen[p + 1]) { seen[p + 1] = true; stack[top++] = p + 1 }
                if (y > 0 && m[p - w] && !seen[p - w]) { seen[p - w] = true; stack[top++] = p - w }
                if (y < h - 1 && m[p + w] && !seen[p + w]) { seen[p + w] = true; stack[top++] = p + w }
            }
            best = maxOf(best, size)
        }
        return best
    }
}

/**
 * 2026-11-24 D3-5 (user approved, cautious first step of rule B): reject when a filled reflection patch inside the eye
 * band of either lens is >= [BAND_BLOB_MIN] % AND FaceAttribNet is confident the person wears glasses (>= [GLASSES_MIN]).
 * Labelled set build/ruleb-set-20261124 + 49 replay photos (build/eye-band-20261124): catches C09 3.29, C10 2.99,
 * D07 3.31 that passed before; 0 wrong on 89 photos. Closest pass: C13 2.81 (reflection above the eye), margin 0.09.
 * The glasses gate keeps stock photos without glasses (aswan 9.83, cap 4.57, glasses scores <= 0.00004) out.
 * One person, one pair of glasses: lower the threshold only after the friends' photos are labelled.
 */
internal object FaceLensReflectionRules {
    const val BAND_BLOB_MIN = 2.9f
    const val GLASSES_MIN = .65f
    fun bandBlob(left: FaceLensReflection?, right: FaceLensReflection?): Float? =
        listOfNotNull(left?.bandBlob, right?.bandBlob).filter { it.isFinite() }.maxOrNull()
    // 2026-11-25 (user approved, option A, docs/face/GLASSES_FAINT_REFLECTION_BRIEF_2026-11-25.md): a second path for
    // a large glare on the lens that also touches the eye band. Six "should fail" shots that passed had bright
    // 4.96-11.47 % with band 0.30-3.15 and glasses 0.44-0.99; the highest passing glasses shot (C13, reflection
    // above the eye) had bright 4.50 %; no-glasses faces 0.22 % or less. Thin margins, data from 1-2 people.
    const val BRIGHT_MIN = 4.7f
    // 2026-11-25 (user approved) .40 -> .10: a strong glare also lowers the glasses score (live CameraX shots
    // 14:37:19 / 14:37:30 scored .37 / .16 with bright 8.18 / 12.20); no-glasses replay faces with bright >= 4.7 and
    // band >= 0.2 (beard/cap) scored .00004-.0124, so a gate is still needed.
    const val BRIGHT_GLASSES_MIN = .10f
    const val BRIGHT_BAND_MIN = .2f
    fun bright(left: FaceLensReflection?, right: FaceLensReflection?): Float? =
        listOfNotNull(left?.brightPct, right?.brightPct).filter { it.isFinite() }.maxOrNull()

    /** Which path rejects: "band" (rule B), "bright" (large glare touching the eye band), or null. */
    fun reason(left: FaceLensReflection?, right: FaceLensReflection?, glasses: Float?): String? {
        val band = bandBlob(left, right) ?: return null
        if (glasses == null || !glasses.isFinite()) return null
        if (glasses >= GLASSES_MIN && band >= BAND_BLOB_MIN) return "band"
        val glare = bright(left, right) ?: return null
        if (glasses >= BRIGHT_GLASSES_MIN && glare >= BRIGHT_MIN && band >= BRIGHT_BAND_MIN) return "bright"
        return null
    }

    fun rejects(left: FaceLensReflection?, right: FaceLensReflection?, glasses: Float?): Boolean = reason(left, right, glasses) != null
}
