package com.example.facehandscanner.camera

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 2026-11-20 step D1 (log only, no decision): iris measurements from the FaceMesh iris points, to find out whether
 * a hazy lens reflection (user's glasses sheet: shots 3 and 4 must fail) can be separated from clear eyes.
 * Luma 0..255. All regions are in photo pixels around the iris centre, radius r = mean centre-to-contour distance.
 *  - irisMean: disc |d| <= 0.8 r
 *  - scleraMean: left and right of the iris, 1.3 r..2.2 r horizontally, |dy| <= 0.4 r (white of the eye)
 *  - contrast = scleraMean - irisMean; a haze lifts the iris and flattens this
 *  - edge: mean |horizontal luma step| across the iris border (x = +-r), |dy| <= 0.4 r; a haze softens it
 *  - irisP10 / irisP90 inside the disc
 */
internal data class FaceIrisMeasure(
    val radius: Float, val irisMean: Float, val scleraMean: Float, val contrast: Float,
    val edge: Float, val irisP10: Int, val irisP90: Int, val irisCount: Int, val scleraCount: Int
) {
    override fun toString() = "r=%.1f iris=%.1f sclera=%.1f contrast=%.1f edge=%.1f p10=%d p90=%d n=%d/%d".format(
        radius, irisMean, scleraMean, contrast, edge, irisP10, irisP90, irisCount, scleraCount)
}

internal object FaceIrisStudy {
    fun measure(luma: (Int, Int) -> Int, width: Int, height: Int, centre: FaceEyePoint, contour: List<FaceEyePoint>): FaceIrisMeasure? {
        if (contour.isEmpty() || width <= 0 || height <= 0) return null
        val r = contour.map { hypot(it.x - centre.x, it.y - centre.y) }.average().toFloat()
        if (!r.isFinite() || r < 2f) return null
        val cx = centre.x; val cy = centre.y
        fun inside(x: Int, y: Int) = x in 0 until width && y in 0 until height
        val iris = ArrayList<Int>(); var scleraSum = 0L; var scleraN = 0
        val x0 = (cx - 2.3f * r).toInt(); val x1 = (cx + 2.3f * r).roundToInt()
        val y0 = (cy - r).toInt(); val y1 = (cy + r).roundToInt()
        for (y in y0..y1) for (x in x0..x1) {
            if (!inside(x, y)) continue
            val dx = x + .5f - cx; val dy = y + .5f - cy
            if (hypot(dx, dy) <= .8f * r) iris += luma(x, y)
            else if (abs(dy) <= .4f * r && abs(dx) in (1.3f * r)..(2.2f * r)) { scleraSum += luma(x, y); scleraN++ }
        }
        if (iris.size < 4 || scleraN < 4) return null
        var edgeSum = 0.0; var edgeN = 0
        val step = maxOf(1, (.15f * r).roundToInt())
        for (y in (cy - .4f * r).toInt()..(cy + .4f * r).roundToInt()) for (side in intArrayOf(-1, 1)) {
            val xb = (cx + side * r).roundToInt()
            val xi = xb - side * step; val xo = xb + side * step
            if (inside(xi, y) && inside(xo, y)) { edgeSum += abs(luma(xo, y) - luma(xi, y)); edgeN++ }
        }
        iris.sort()
        val irisMean = iris.average().toFloat(); val scleraMean = scleraSum.toFloat() / scleraN
        return FaceIrisMeasure(r, irisMean, scleraMean, scleraMean - irisMean,
            if (edgeN == 0) Float.NaN else (edgeSum / edgeN).toFloat(),
            iris[(iris.size - 1) / 10], iris[(iris.size - 1) * 9 / 10], iris.size, scleraN)
    }
}

/**
 * 2026-11-23 step D3-1 (log only, no decision): a lens reflection lying across one iris.
 * glare = iris p90 - sclera mean. Corrected labels (build/d3-20261123): fail glasses_n6 70 / -8 and photo C 73 / 2;
 * every passing glasses photo <= 22. One eye high AND the other eye normal, because squinting eyes and some stock
 * photos lift both eyes (beard_11800909 83 / 54, saved correctly). Fitted on 2 photos: collect more before any use.
 */
internal object FaceIrisGlareRules {
    const val HIGH_MIN = 60f
    const val GAP_MIN = 55f
    fun glare(m: FaceIrisMeasure?): Float? = m?.let { it.irisP90 - it.scleraMean }
    fun wouldReject(left: FaceIrisMeasure?, right: FaceIrisMeasure?): Boolean {
        val l = glare(left) ?: return false; val r = glare(right) ?: return false
        val high = maxOf(l, r); val low = minOf(l, r)
        return high >= HIGH_MIN && high - low >= GAP_MIN
    }
}

/**
 * 2026-11-24 step D3-2 (log only, no decision, user approved): is the eye sharp behind the lens?
 * User labels on the 14:49 live set: a faint smear over the upper eyelid (#15-#18) must fail, though the iris glare
 * stays normal. Per eye, from the FaceMesh upper-lid points:
 *  - lidEdge: mean over lid points of the strongest vertical luma step |L(y+s) - L(y-s)| within +-2s of the point,
 *    s = max(1, 2% of the eye width)
 *  - lidSharp = lidEdge(s) / lidEdge(3s): about 1 for a crisp lid line, lower when a haze spreads it
 *  - catchlight = iris p98 - p50 inside the iris disc (radius r): the light's reflection in the eye fades under a haze
 */
internal data class FaceEyeClarity(val eyeWidth: Float, val lidEdge: Float, val lidSharp: Float, val catchlight: Int, val points: Int) {
    override fun toString() = "w=%.0f lidEdge=%.1f lidSharp=%.2f catch=%d pts=%d".format(eyeWidth, lidEdge, lidSharp, catchlight, points)
}

internal object FaceEyeClarityStudy {
    /** Image-left eye pairs with iris 468, image-right with 473. Corners first, then the upper-lid points. */
    val LEFT_CORNERS = 33 to 133
    val LEFT_LID = listOf(246, 161, 160, 159, 158, 157, 173)
    val RIGHT_CORNERS = 263 to 362
    val RIGHT_LID = listOf(466, 388, 387, 386, 385, 384, 398)

    fun lidEdge(luma: (Int, Int) -> Int, width: Int, height: Int, lid: List<FaceEyePoint>, s: Int): Pair<Float, Int> {
        var sum = 0.0; var n = 0
        for (p in lid) {
            val x = p.x.toInt(); val yc = p.y.toInt()
            if (x !in 0 until width) continue
            var best = -1
            for (y in (yc - 2 * s)..(yc + 2 * s)) {
                if (y - s < 0 || y + s >= height) continue
                best = maxOf(best, abs(luma(x, y + s) - luma(x, y - s)))
            }
            if (best >= 0) { sum += best; n++ }
        }
        return (if (n == 0) Float.NaN else (sum / n).toFloat()) to n
    }

    fun measure(luma: (Int, Int) -> Int, width: Int, height: Int, cornerA: FaceEyePoint, cornerB: FaceEyePoint,
                lid: List<FaceEyePoint>, centre: FaceEyePoint, contour: List<FaceEyePoint>): FaceEyeClarity? {
        val eyeWidth = hypot(cornerA.x - cornerB.x, cornerA.y - cornerB.y)
        if (!eyeWidth.isFinite() || eyeWidth < 8f || lid.isEmpty() || contour.isEmpty()) return null
        val s = maxOf(1, (.02f * eyeWidth).roundToInt())
        val (fine, n) = lidEdge(luma, width, height, lid, s)
        val (coarse, _) = lidEdge(luma, width, height, lid, 3 * s)
        if (n < 3 || !fine.isFinite() || !coarse.isFinite()) return null
        val r = contour.map { hypot(it.x - centre.x, it.y - centre.y) }.average().toFloat()
        val disc = ArrayList<Int>()
        if (r.isFinite() && r >= 2f) for (y in (centre.y - r).toInt()..(centre.y + r).roundToInt())
            for (x in (centre.x - r).toInt()..(centre.x + r).roundToInt())
                if (x in 0 until width && y in 0 until height && hypot(x + .5f - centre.x, y + .5f - centre.y) <= r) disc += luma(x, y)
        if (disc.size < 4) return null
        disc.sort()
        val catchlight = disc[(disc.size - 1) * 98 / 100] - disc[(disc.size - 1) / 2]
        return FaceEyeClarity(eyeWidth, fine, if (coarse > 0f) fine / coarse else Float.NaN, catchlight, n)
    }
}
