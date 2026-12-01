package com.example.facehandscanner.camera

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

/**
 * 2026-11-20 speed change: the measure loops now visit only nearby grid cells. These tests keep the old
 * full-grid scan as a reference and require bit-identical fractions on random label maps, portraits and eyes.
 */
class FaceSegmentMeasureSpeedTest {
    private fun referenceMeasure(labels: ByteArray, portrait: FacePixelRegion, eyes: FaceEyeRegions): FaceSegmentMeasure? {
        val size = FaceSegmentation.SIZE
        fun gx(x: Float) = (x - portrait.left).toDouble() / portrait.width() * size
        fun gy(y: Float) = (y - portrait.top).toDouble() / portrait.height() * size
        val yPerX = portrait.width().toDouble() / portrait.height()
        val (pa, pb) = if (eyes.first.x <= eyes.second.x) eyes.first to eyes.second else eyes.second to eyes.first
        val a = gx(pa.x) to gy(pa.y); val b = gx(pb.x) to gy(pb.y)
        val d = kotlin.math.hypot(b.first - a.first, (b.second - a.second) / yPerX)
        if (!d.isFinite() || d < 4) return null
        val eyeY = (a.second + b.second) / 2; val cx = (a.first + b.first) / 2; val v = d * yPerX
        fun hist(accept: (Int, Int) -> Boolean): DoubleArray {
            val counts = IntArray(6); var n = 0
            for (y in 0 until size) for (x in 0 until size) if (accept(x, y)) { n++; counts[labels[y * size + x].toInt() and 255]++ }
            return DoubleArray(6) { if (n == 0) 0.0 else counts[it].toDouble() / n }
        }
        fun box(x0: Double, x1: Double, y0: Double, y1: Double) = hist { x, y -> x + .5 in x0..x1 && y + .5 in y0..y1 }
        fun core(c: FaceEyePoint) = hist { x, y ->
            eyes.contains(c, (portrait.left + (x + .5) * portrait.width() / size).toFloat(),
                (portrait.top + (y + .5) * portrait.height() / size).toFloat(), true)
        }
        return FaceSegmentMeasure(
            eyeLeft = core(pa), eyeRight = core(pb),
            nose = box(cx - .3 * d, cx + .3 * d, eyeY + .2 * v, eyeY + .9 * v),
            mouth = box(cx - .45 * d, cx + .45 * d, eyeY + .8 * v, eyeY + 1.5 * v),
            cheekLeft = box(a.first - .45 * d, a.first - .05 * d, eyeY + .35 * v, eyeY + 1.0 * v),
            cheekRight = box(b.first + .05 * d, b.first + .45 * d, eyeY + .35 * v, eyeY + 1.0 * v),
            jawLeft = box(a.first - .3 * d, a.first + .1 * d, eyeY + 1.0 * v, eyeY + 1.35 * v),
            jawRight = box(b.first - .1 * d, b.first + .3 * d, eyeY + 1.0 * v, eyeY + 1.35 * v),
            whole = hist { _, _ -> true },
            lidLeft = box(a.first - .22 * d, a.first + .22 * d, a.second - .20 * v, a.second - .03 * v),
            lidRight = box(b.first - .22 * d, b.first + .22 * d, b.second - .20 * v, b.second - .03 * v)
        )
    }

    private fun referenceLids(labels: ByteArray, size: Int, portrait: FacePixelRegion, eyes: FaceEyeRegions): Pair<Double, Double> {
        fun gx(x: Float) = (x - portrait.left).toDouble() / portrait.width() * size
        fun gy(y: Float) = (y - portrait.top).toDouble() / portrait.height() * size
        val yPerX = portrait.width().toDouble() / portrait.height()
        val (pa, pb) = if (eyes.first.x <= eyes.second.x) eyes.first to eyes.second else eyes.second to eyes.first
        val a = gx(pa.x) to gy(pa.y); val b = gx(pb.x) to gy(pb.y)
        val d = kotlin.math.hypot(b.first - a.first, (b.second - a.second) / yPerX); val v = d * yPerX
        fun frac(cx: Double, cy: Double): Double {
            var n = 0; var hair = 0
            for (y in 0 until size) for (x in 0 until size)
                if (x + .5 in (cx - .22 * d)..(cx + .22 * d) && y + .5 in (cy - .20 * v)..(cy - .03 * v)) { n++; if (labels[y * size + x].toInt() == 1) hair++ }
            return if (n == 0) 0.0 else hair.toDouble() / n
        }
        return frac(a.first, a.second) to frac(b.first, b.second)
    }

    private fun sameArrays(e: DoubleArray?, a: DoubleArray?) = assertArrayEquals(e, a, 0.0)

    @Test fun fasterMeasureIsIdenticalToTheFullScan() {
        val rnd = Random(20261120)
        var compared = 0
        repeat(300) {
            val w = 300 + rnd.nextInt(900); val h = 300 + rnd.nextInt(1300)
            val left = rnd.nextInt(200); val top = rnd.nextInt(200)
            val portrait = FacePixelRegion(left, top, left + w, top + h)
            val cy = top + h * (.25f + rnd.nextFloat() * .3f); val cx = left + w * (.4f + rnd.nextFloat() * .2f)
            val half = w * (.08f + rnd.nextFloat() * .2f); val tilt = (rnd.nextFloat() - .5f) * half * .6f
            val eyes = FaceEyeRegions.create(FaceEyePoint(cx - half, cy - tilt), FaceEyePoint(cx + half, cy + tilt), portrait, portrait) ?: return@repeat
            val labels = ByteArray(FaceSegmentation.SIZE * FaceSegmentation.SIZE) { rnd.nextInt(6).toByte() }
            val expected = checkNotNull(referenceMeasure(labels, portrait, eyes))
            val actual = checkNotNull(FaceSegmentMeasureRules.measure(labels, portrait, eyes))
            sameArrays(expected.eyeLeft, actual.eyeLeft); sameArrays(expected.eyeRight, actual.eyeRight)
            sameArrays(expected.nose, actual.nose); sameArrays(expected.mouth, actual.mouth)
            sameArrays(expected.cheekLeft, actual.cheekLeft); sameArrays(expected.cheekRight, actual.cheekRight)
            sameArrays(expected.jawLeft, actual.jawLeft); sameArrays(expected.jawRight, actual.jawRight)
            sameArrays(expected.whole, actual.whole)
            sameArrays(expected.lidLeft, actual.lidLeft); sameArrays(expected.lidRight, actual.lidRight)

            val hairLabels = ByteArray(FaceHairSegmentation.SIZE * FaceHairSegmentation.SIZE) { rnd.nextInt(2).toByte() }
            val ref = referenceLids(hairLabels, FaceHairSegmentation.SIZE, portrait, eyes)
            val got = checkNotNull(FaceHairLidRules.lids(hairLabels, FaceHairSegmentation.SIZE, 1, portrait, eyes))
            assertEquals(ref.first, got.first, 0.0); assertEquals(ref.second, got.second, 0.0)
            compared++
        }
        check(compared > 200) { "too few valid random cases: $compared" }
    }
}
