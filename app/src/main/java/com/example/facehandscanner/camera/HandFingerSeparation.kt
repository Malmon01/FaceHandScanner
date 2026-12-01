package com.example.facehandscanner.camera

import kotlin.math.abs
import kotlin.math.hypot

internal data class FingerImagePoint(val x: Double, val y: Double)

/** Compare finger centre lines at matching longitudinal positions, not unequal tip heights. */
internal object HandFingerSeparation {
    val pairNames = listOf("index_middle", "middle_ring", "ring_little")

    fun gapRatios(points: List<FingerImagePoint>): List<Double?> {
        val invalid = List<Double?>(3) { null }
        if (points.size != 21 || points.any { !it.x.isFinite() || !it.y.isFinite() }) return invalid
        val bases = listOf(5, 9, 13, 17)
        val dx = bases.sumOf { points[it].x } / 4.0 - points[0].x
        val dy = bases.sumOf { points[it].y } / 4.0 - points[0].y
        val length = hypot(dx, dy)
        val width = hypot(points[17].x - points[5].x, points[17].y - points[5].y)
        if (!length.isFinite() || !width.isFinite() || length <= 0.0 || width <= 0.0) return invalid
        val ux = dx / length
        val uy = dy / length
        // Longitudinal coordinate first, transverse coordinate second.
        val projected = points.map { FingerImagePoint(it.x * ux + it.y * uy, -it.x * uy + it.y * ux) }
        val chains = bases.map { base -> listOf(projected[base + 1], projected[base + 2], projected[base + 3]) }

        fun at(chain: List<FingerImagePoint>, position: Double): Double? {
            for (i in 0..1) {
                val a = chain[i]
                val b = chain[i + 1]
                if (position >= a.x && position <= b.x && b.x > a.x) {
                    return a.y + (b.y - a.y) * (position - a.x) / (b.x - a.x)
                }
            }
            return null
        }

        return (0..2).map pairLoop@ { pair ->
            val a = chains[pair]
            val b = chains[pair + 1]
            // No fabricated gap for folded/crossing/foreshortened or non-overlapping projections.
            if ((a.zipWithNext() + b.zipWithNext()).any { (p, q) -> q.x <= p.x }) return@pairLoop null
            val low = maxOf(a.first().x, b.first().x)
            val high = minOf(a.last().x, b.last().x)
            if (high <= low) return@pairLoop null
            // Every polyline breakpoint is needed: endpoints alone can miss touching/crossing at a DIP.
            val positions = listOf(low, high, a[1].x, b[1].x).filter { it >= low && it <= high }.distinct().sorted()
            val gaps = positions.map { position ->
                val first = at(a, position) ?: return@pairLoop null
                val second = at(b, position) ?: return@pairLoop null
                first - second
            }
            if (gaps.any { !it.isFinite() } || gaps.any { it == 0.0 } || gaps.any { (it > 0.0) != (gaps.first() > 0.0) }) {
                null
            } else {
                gaps.minOf { abs(it) } / width
            }
        }
    }
}
