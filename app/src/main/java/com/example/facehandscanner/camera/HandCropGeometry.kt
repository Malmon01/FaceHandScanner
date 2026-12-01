package com.example.facehandscanner.camera

import kotlin.math.abs
import kotlin.math.hypot

internal data class CropPoint(val x: Double, val y: Double)

internal data class CropBounds(
    val left: Double, val top: Double, val right: Double, val bottom: Double
) {
    fun fitsWithin(area: CropBounds): Boolean =
        listOf(left, top, right, bottom, area.left, area.top, area.right, area.bottom)
            .all { it.isFinite() } &&
                left < right && top < bottom &&
                area.left < area.right && area.top < area.bottom &&
                left >= area.left && top >= area.top &&
                right <= area.right && bottom <= area.bottom
}

internal object HandCropGeometry {
    const val PADDING_RATIO = 0.18
    const val WRIST_EXTENSION_RATIO = 0.25
    private const val WRIST_HALF_WIDTH_RATIO = 0.40
    // Extra clearance beyond the thumb landmark, in palm-width units.
    private const val HAND_THUMB_EXTRA_RATIO = 0.12

    const val PALM_PADDING_RATIO = 0.08
    const val PALM_SIDE_PADDING_RATIO = 0.16
    const val PALM_WRIST_EXTENSION_RATIO = 0.15
    private const val PALM_FINGER_EXTENSION_RATIO = 0.50
    private const val PALM_SIDE_FINGER_EXTENSION_RATIO = 0.75
    private const val PALM_THUMB_EXTENSION_RATIO = 0.15

    fun bounds(points: List<CropPoint>): CropBounds = calculate(points, false)
    fun palmBounds(points: List<CropPoint>): CropBounds = calculate(points, true)

    fun captureBounds(points: List<CropPoint>): CropBounds {
        val hand = bounds(points)
        val palm = palmBounds(points)
        return CropBounds(
            minOf(hand.left, palm.left), minOf(hand.top, palm.top),
            maxOf(hand.right, palm.right), maxOf(hand.bottom, palm.bottom)
        )
    }

    private fun interpolate(start: CropPoint, end: CropPoint, fraction: Double) = CropPoint(
        start.x + (end.x - start.x) * fraction,
        start.y + (end.y - start.y) * fraction
    )

    private fun calculate(points: List<CropPoint>, palmOnly: Boolean): CropBounds {
        require(points.size == 21 && points.all { it.x.isFinite() && it.y.isFinite() }) {
            "ต้องมีจุดมือครบ 21 จุดและพิกัดถูกต้อง"
        }
        val palmWidth = hypot(points[17].x - points[5].x, points[17].y - points[5].y)
        require(palmWidth.isFinite() && palmWidth > 0.0)
        val bases = listOf(5, 9, 13, 17)
        val baseX = bases.sumOf { points[it].x } / 4.0
        val baseY = bases.sumOf { points[it].y } / 4.0
        val wrist = points[0]
        val length = hypot(wrist.x - baseX, wrist.y - baseY)
        require(length.isFinite() && length > 0.0)
        val extension = if (palmOnly) PALM_WRIST_EXTENSION_RATIO else WRIST_EXTENSION_RATIO
        val wristX = wrist.x + (wrist.x - baseX) * extension
        val wristY = wrist.y + (wrist.y - baseY) * extension
        val halfX = (points[17].x - points[5].x) * WRIST_HALF_WIDTH_RATIO
        val halfY = (points[17].y - points[5].y) * WRIST_HALF_WIDTH_RATIO
        val padding = palmWidth * if (palmOnly) PALM_PADDING_RATIO else PADDING_RATIO
        val sidePadding = if (palmOnly) palmWidth * PALM_SIDE_PADDING_RATIO else padding

        var trimmedFingerEdge: List<CropPoint> = emptyList()
        val included = if (palmOnly) {
            val lower = listOf(0, 1, 2, 3, 5, 6, 9, 10, 13, 14, 17, 18).map { points[it] }
            val joints = listOf(6 to 7, 10 to 11, 14 to 15, 18 to 19)
            val upper = joints.map { (a, b) ->
                interpolate(points[a], points[b], PALM_SIDE_FINGER_EXTENSION_RATIO)
            }
            val thumb = interpolate(points[3], points[4], PALM_THUMB_EXTENSION_RATIO)
            trimmedFingerEdge = lower + listOf(thumb) + joints.map { (a, b) ->
                interpolate(points[a], points[b], PALM_FINGER_EXTENSION_RATIO)
            }
            lower + upper + listOf(thumb)
        } else {
            // Reserve a disc around the thumb tip before applying the existing hand padding.
            // Symmetric in x/y: the same clearance works for either hand, mirror and rotation.
            val thumb = points[4]
            val extra = palmWidth * HAND_THUMB_EXTRA_RATIO
            points + listOf(
                CropPoint(thumb.x - extra, thumb.y - extra),
                CropPoint(thumb.x + extra, thumb.y + extra)
            )
        }

        val fingerX = baseX - wrist.x
        val fingerY = baseY - wrist.y
        val horizontal = abs(fingerX) > abs(fingerY)
        val leftPoints = if (palmOnly && horizontal && fingerX < 0) trimmedFingerEdge else included
        val rightPoints = if (palmOnly && horizontal && fingerX > 0) trimmedFingerEdge else included
        val topPoints = if (palmOnly && !horizontal && fingerY < 0) trimmedFingerEdge else included
        val bottomPoints = if (palmOnly && !horizontal && fingerY > 0) trimmedFingerEdge else included
        val result = CropBounds(
            minOf(leftPoints.minOf { it.x }, wristX - halfX, wristX + halfX) - sidePadding,
            minOf(topPoints.minOf { it.y }, wristY - halfY, wristY + halfY) - padding,
            maxOf(rightPoints.maxOf { it.x }, wristX - halfX, wristX + halfX) + sidePadding,
            maxOf(bottomPoints.maxOf { it.y }, wristY - halfY, wristY + halfY) + padding
        )
        require(listOf(result.left, result.top, result.right, result.bottom).all { it.isFinite() } &&
                result.left < result.right && result.top < result.bottom) {
            "คำนวณพื้นที่ตัดภาพไม่สำเร็จ"
        }
        // Never clip requested bounds: callers must reject insufficient source area.
        return result
    }
}
