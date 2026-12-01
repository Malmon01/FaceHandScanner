package com.example.facehandscanner.camera

import kotlin.math.hypot

/**
 * Head-cover policy 2026-11-13 (P'Off via the user): a hijab, hat or hood passes when the parts that face
 * comparison uses are visible: both eyes, nose, mouth/lips and the jaw/cheek outline on both sides.
 * Measured on the parser grid (CelebAMask-HQ labels: 1 skin, 10 nose, 11 mouth, 12/13 lips, 16 cloth,
 * 17 hair, 18 hat). Boxes are placed from the two eye centres; d is the eye distance in grid cells.
 * Fractions are of each box's cells. Left/right are in image order. The portrait is stretched to a square grid,
 * so [yPerX] (= portrait width / height) converts a horizontal distance into the same distance in grid rows.
 */
internal data class FaceVisibility(
    val nose: Double, val mouth: Double,
    val cheekSkinLeft: Double, val cheekSkinRight: Double, val cheekCoverLeft: Double, val cheekCoverRight: Double,
    val jawSkinLeft: Double, val jawSkinRight: Double, val chinSkin: Double,
    val jawCoverLeft: Double = 0.0, val jawCoverRight: Double = 0.0
)

internal object FaceVisibilityRules {
    private const val SKIN = 1
    private val COVER = setOf(16, 17, 18)
    private val MOUTH = setOf(11, 12, 13)

    // Device replay 2026-11-13 (build/head-cover-20261113/replay-measure.json), face visible:
    // bare head (3) nose 0.63-0.68, mouth 0.34-0.36, cover on cheeks 0-0.04;
    // hijab (5) and the user's hood (1) nose 0.46-0.69, mouth 0.15-0.36, cover on cheeks 0-0.30.
    // Cover boxes sit inside the face (outer boxes caught collars, necks and fabric under the chin on visible faces):
    // visible faces cheek cover 0-0.14, jaw cover 0-0.20 (hood); fabric drawn over a hijab cheek 0.955 / 0.465.
    // Few samples: re-check with more licensed photos and live captures before trusting the margins.
    const val NOSE_MIN = .20
    const val MOUTH_MIN = .08
    const val CHEEK_COVER_MAX = .45
    const val JAW_COVER_MAX = .35

    fun issue(v: FaceVisibility): FaceHairIssue? = when {
        v.nose < NOSE_MIN || v.mouth < MOUTH_MIN -> FaceHairIssue.LOWER_FACE
        maxOf(v.cheekCoverLeft, v.cheekCoverRight) > CHEEK_COVER_MAX ||
            maxOf(v.jawCoverLeft, v.jawCoverRight) > JAW_COVER_MAX -> FaceHairIssue.OUTLINE
        else -> null
    }

    /** [first]/[second] are eye centres in grid cells; order does not matter. Null when the eyes are unusable. */
    fun measure(labels: ByteArray, size: Int, first: Pair<Double, Double>, second: Pair<Double, Double>,
                yPerX: Double = 1.0): FaceVisibility? {
        if (size <= 0 || labels.size != size * size || !yPerX.isFinite() || yPerX <= 0) return null
        val (a, b) = if (first.first <= second.first) first to second else second to first
        val d = hypot(b.first - a.first, (b.second - a.second) / yPerX)
        if (!d.isFinite() || d < 8) return null
        val eyeY = (a.second + b.second) / 2
        val cx = (a.first + b.first) / 2
        val v = d * yPerX // the eye distance measured in grid rows
        fun box(x0: Double, x1: Double, y0: Double, y1: Double, match: (Int) -> Boolean): Double {
            val xs = maxOf(0, x0.toInt()); val xe = minOf(size, x1.toInt())
            val ys = maxOf(0, y0.toInt()); val ye = minOf(size, y1.toInt())
            var n = 0; var hit = 0
            for (y in ys until ye) for (x in xs until xe) { n++; if (match(labels[y * size + x].toInt() and 255)) hit++ }
            return if (n == 0) 0.0 else hit.toDouble() / n
        }
        val skin = { c: Int -> c == SKIN }
        val cover = { c: Int -> c in COVER }
        val cheekY0 = eyeY + .35 * v; val cheekY1 = eyeY + 1.0 * v
        val jawY0 = eyeY + 1.1 * v; val jawY1 = eyeY + 1.55 * v
        return FaceVisibility(
            nose = box(cx - .3 * d, cx + .3 * d, eyeY + .2 * v, eyeY + .9 * v) { it == 10 },
            mouth = box(cx - .45 * d, cx + .45 * d, eyeY + .8 * v, eyeY + 1.5 * v) { it in MOUTH },
            cheekSkinLeft = box(a.first - .55 * d, a.first - .05 * d, cheekY0, cheekY1, skin),
            cheekSkinRight = box(b.first + .05 * d, b.first + .55 * d, cheekY0, cheekY1, skin),
            cheekCoverLeft = box(a.first - .45 * d, a.first - .05 * d, cheekY0, cheekY1, cover),
            cheekCoverRight = box(b.first + .05 * d, b.first + .45 * d, cheekY0, cheekY1, cover),
            jawSkinLeft = box(a.first - .45 * d, a.first + .1 * d, jawY0, jawY1, skin),
            jawSkinRight = box(b.first - .1 * d, b.first + .45 * d, jawY0, jawY1, skin),
            chinSkin = box(cx - .35 * d, cx + .35 * d, eyeY + 1.5 * v, eyeY + 1.85 * v, skin),
            jawCoverLeft = box(a.first - .3 * d, a.first + .1 * d, eyeY + 1.0 * v, eyeY + 1.35 * v, cover),
            jawCoverRight = box(b.first - .1 * d, b.first + .3 * d, eyeY + 1.0 * v, eyeY + 1.35 * v, cover)
        )
    }
}
