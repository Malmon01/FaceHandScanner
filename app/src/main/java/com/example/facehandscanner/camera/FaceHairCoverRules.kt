package com.example.facehandscanner.camera

import kotlin.math.hypot

/** Head covers and hair the parser labels as hair (17); skin=1, brows=2/3, ears=7/8 in CelebAMask-HQ.
 * A black hood is labelled hair end to end (docs/face/FACE_HOOD_ANALYSIS_2026-11-09.md), so the hat label
 * alone cannot catch it. Since 2026-11-13 these numbers are diagnostics only: head covers pass when the face is
 * visible (FaceVisibilityRules); the hood thresholds below are kept to explain past logs.
 * P'Off 2026-11-12: a fringe may cover the forehead or brows when the eyes, nose and mouth are visible, so the
 * former HAIR_BROW rule was removed on 2026-11-13. Hair over the eyes is still rejected by the eye checks (EYE_HAIR). */
/** 2026-11-13: a hat, hood or hijab passes when the face is visible, so a cover is never a reason by itself.
 * These issues come from FaceVisibilityRules and name what to uncover. */
enum class FaceHairIssue(val code: String, val message: String) {
    LOWER_FACE("LOWER_FACE_COVERED","ยังเห็นจมูกหรือปากไม่ชัด กรุณาเปิดให้เห็นจมูกและปากครบ แล้วถ่ายใหม่"),
    OUTLINE("FACE_OUTLINE_COVERED","กรุณาปรับผ้าคลุม หมวก หรือผม ให้เห็นแก้มและกรามทั้งสองข้าง แล้วถ่ายใหม่"),
    /** The parser ran but the eye geometry was too small to place the face boxes: never pass unmeasured. */
    UNMEASURED("FACE_VISIBILITY_UNKNOWN","ยังตรวจจมูก ปาก และแก้มไม่ได้ กรุณาหันหน้าตรงเข้าหากล้องแล้วถ่ายใหม่")
}

/** Fractions of the parser grid; brow and edge values are per side, left/right in image order. */
internal data class FaceHairCover(
    val hairBelowEye: Double, val hairBottom: Double, val earPixels: Int,
    val browLeft: Double, val browHairLeft: Double, val browRight: Double, val browHairRight: Double,
    val edgeHairLeft: Double?, val edgeHairRight: Double?
)

internal object FaceHairCoverRules {
    private const val SKIN = 1
    private const val HAIR = 17

    // Saved crops 2026-11-09: hood 10.4% hair below the eye line, 25% in the bottom band, 0 ear cells;
    // seven bare-head crops of the same short-haired person stayed ≤0.54%, 0% and ≥2,515 ear cells.
    const val HOOD_BELOW_EYE_MIN = .03
    const val HOOD_BOTTOM_MIN = .05
    const val HOOD_EAR_MAX = 200
    // Brow coverage is still measured and logged (visible brows 3.2-20% brow cells; fringe-covered <0.5%, ≥73% hair)
    // but no longer rejects: P'Off 2026-11-12 allows a fringe over the brows.
    // Hair just outside the cheek between the eye line and mouth: bare head ≤21%, hood side 100%.
    const val EDGE_HAIR_MIN = .5

    /** [first]/[second] are eye centres in grid cells; order does not matter. */
    fun measure(labels: ByteArray, size: Int, first: Pair<Double, Double>, second: Pair<Double, Double>): FaceHairCover? {
        if (size <= 0 || labels.size != size * size) return null
        val (a, b) = if (first.first <= second.first) first to second else second to first
        val d = hypot(b.first - a.first, b.second - a.second)
        if (!d.isFinite() || d < 8) return null
        fun at(x: Int, y: Int) = labels[y * size + x].toInt() and 255
        val eyeRow = ((a.second + b.second) / 2).toInt().coerceIn(0, size)
        var below = 0; var ears = 0
        for (y in 0 until size) for (x in 0 until size) {
            val v = at(x, y)
            if (v == HAIR && y >= eyeRow) below++
            if (v == 7 || v == 8) ears++
        }
        val bottomStart = (size * .85).toInt()
        var bottom = 0
        for (y in bottomStart until size) for (x in 0 until size) if (at(x, y) == HAIR) bottom++

        fun brow(eye: Pair<Double, Double>): Pair<Double, Double> {
            val x0 = maxOf(0, (eye.first - .35 * d).toInt()); val x1 = minOf(size, (eye.first + .35 * d).toInt())
            val y0 = maxOf(0, (eye.second - .55 * d).toInt()); val y1 = minOf(size, maxOf(0, (eye.second - .15 * d).toInt()))
            var n = 0; var brows = 0; var hair = 0
            for (y in y0 until y1) for (x in x0 until x1) {
                n++
                when (at(x, y)) { 2, 3 -> brows++; HAIR -> hair++ }
            }
            return if (n == 0) 1.0 to 0.0 else brows.toDouble() / n to hair.toDouble() / n
        }

        val band = maxOf(4, (.15 * d).toInt())
        fun edge(left: Boolean): Double? {
            var hits = 0; var n = 0
            for (y in eyeRow until minOf(size, (eyeRow + .9 * d).toInt())) {
                var lo = -1; var hi = -1
                for (x in 0 until size) if (at(x, y) == SKIN) { if (lo < 0) lo = x; hi = x }
                if (lo < 0) continue
                val xs = if (left) (lo - band) until lo else (hi + 1)..(hi + band)
                for (x in xs) if (x in 0 until size) { n++; if (at(x, y) == HAIR) hits++ }
            }
            return if (n == 0) null else hits.toDouble() / n
        }

        val total = size.toDouble() * size
        val (browL, browHairL) = brow(a)
        val (browR, browHairR) = brow(b)
        return FaceHairCover(below / total, bottom.toDouble() / ((size - bottomStart) * size), ears,
            browL, browHairL, browR, browHairR, edge(true), edge(false))
    }
}
