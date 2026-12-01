package com.example.facehandscanner.camera

import android.graphics.PointF
import android.util.Log
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs

enum class HandPlacementStatus(val message: String) {

    NO_HAND("ไม่พบมือ กรุณายกมือเข้ากรอบ"),

    MULTIPLE_HANDS("กรุณาสแกนทีละมือ"),

    UNKNOWN("กำลังตรวจตำแหน่งมือ"),

    OUTSIDE(
        "ถอยมือเล็กน้อย ให้ปลายนิ้วและข้อมืออยู่ในกรอบ"
    ),

    OFF_CENTER("เลื่อนมือเข้ากลางกรอบ"),

    INSIDE("มืออยู่ในกรอบ กรุณาค้างมือนิ่ง")
}

object HandPlacementRules {

    /** Display direction in mapped preview coordinates, including front-camera mirror.
     * This only explains OFF_CENTER; it never changes acceptance or crop margins.
     */
    fun guidance(status: HandPlacementStatus, hands: List<List<PointF>>?, guide: Rect): String {
        if (status != HandPlacementStatus.OFF_CENTER || guide.width <= 0f || guide.height <= 0f)
            return status.message
        val points = hands?.singleOrNull()?.takeIf { it.size == 21 &&
            it.all { p -> p.x.isFinite() && p.y.isFinite() } } ?: return status.message
        val dx = ((points.minOf { it.x } + points.maxOf { it.x }) * 0.5f - guide.center.x) / guide.width
        val dy = ((points.minOf { it.y } + points.maxOf { it.y }) * 0.5f - guide.center.y) / guide.height
        return if (abs(dx) >= abs(dy)) {
            if (dx > 0f) "เลื่อนมือไปทางซ้ายของหน้าจออีกเล็กน้อย" else "เลื่อนมือไปทางขวาของหน้าจออีกเล็กน้อย"
        } else {
            if (dy > 0f) "เลื่อนมือขึ้นอีกเล็กน้อย" else "เลื่อนมือลงอีกเล็กน้อย"
        }
    }

    // The cropper and placement use HandCropGeometry as their single source of bounds.

    // คง thumbOnLeft ไว้ให้จุดเรียกเดิมใช้งานได้
    // การอยู่ในกรอบนอกไม่ขึ้นกับทิศนิ้วโป้ง
    @Suppress("UNUSED_PARAMETER")
    fun assess(
        handCount: Int,
        mappedHands: List<List<PointF>>?,
        guide: Rect,
        captureArea: Rect,
        cornerRadius: Float,
        thumbOnLeft: Boolean = true
    ): HandPlacementStatus {
        if (handCount < 0) {
            return HandPlacementStatus.UNKNOWN
        }

        if (handCount == 0) {
            return HandPlacementStatus.NO_HAND
        }

        if (handCount > 1) {
            return HandPlacementStatus.MULTIPLE_HANDS
        }

        if (
            !guide.left.isFinite() ||
            !guide.top.isFinite() ||
            !guide.right.isFinite() ||
            !guide.bottom.isFinite() ||
            !guide.width.isFinite() ||
            !guide.height.isFinite() ||
            guide.width <= 0f ||
            guide.height <= 0f ||
            !cornerRadius.isFinite() ||
            cornerRadius < 0f
        ) {
            return HandPlacementStatus.UNKNOWN
        }

        val points = mappedHands?.singleOrNull()
            ?: return HandPlacementStatus.UNKNOWN

        if (
            points.size != 21 ||
            points.any {
                !it.x.isFinite() || !it.y.isFinite()
            }
        ) {
            return HandPlacementStatus.UNKNOWN
        }

        val handLeft = points.minOf { it.x.toDouble() }
        val handRight = points.maxOf { it.x.toDouble() }
        val handTop = points.minOf { it.y.toDouble() }
        val handBottom = points.maxOf { it.y.toDouble() }

        val handWidth = handRight - handLeft
        val handHeight = handBottom - handTop

        if (
            !handWidth.isFinite() ||
            !handHeight.isFinite() ||
            handWidth <= 0.0 ||
            handHeight <= 0.0
        ) {
            return HandPlacementStatus.UNKNOWN
        }

        val bounds = try {
            HandCropGeometry.captureBounds(points.map { CropPoint(it.x.toDouble(), it.y.toDouble()) })
        } catch (error: IllegalArgumentException) {
            return HandPlacementStatus.UNKNOWN
        }
        val paddedLeft = bounds.left
        val paddedTop = bounds.top
        val paddedRight = bounds.right
        val paddedBottom = bounds.bottom

        val sourceArea = CropBounds(captureArea.left.toDouble(), captureArea.top.toDouble(),
            captureArea.right.toDouble(), captureArea.bottom.toDouble())
        val guideArea = CropBounds(guide.left.toDouble(), guide.top.toDouble(),
            guide.right.toDouble(), guide.bottom.toDouble())
        if (!guideArea.fitsWithin(sourceArea)) return HandPlacementStatus.UNKNOWN

        val radius = minOf(
            cornerRadius.toDouble(),
            guide.width.toDouble() / 2.0,
            guide.height.toDouble() / 2.0
        )

        val landmarksInside = points.all {
            containsPoint(
                x = it.x.toDouble(),
                y = it.y.toDouble(),
                guide = guide,
                radius = radius
            )
        }

        // Diagnostic only: the JPEG background/wrist envelope need not fit the
        // decorative rounded guide. Real hand landmarks still must fit below.
        val paddedInsideGuide =
            containsPoint(
                paddedLeft,
                paddedTop,
                guide,
                radius
            ) &&
                    containsPoint(
                        paddedRight,
                        paddedTop,
                        guide,
                        radius
                    ) &&
                    containsPoint(
                        paddedLeft,
                        paddedBottom,
                        guide,
                        radius
                    ) &&
                    containsPoint(
                        paddedRight,
                        paddedBottom,
                        guide,
                        radius
                    )

        // Reserve all original pixels needed by both crops, without forcing
        // empty bounding-box corners into the guide's rounded corners.
        val paddedInside = bounds.fitsWithin(sourceArea)

        // ใช้กลางมือเต็มเป็นจุดจัดกลาง
        val centerX = handLeft + handWidth / 2.0
        val centerY = handTop + handHeight / 2.0

        val guideCenterX =
            (guide.left.toDouble() +
                    guide.right.toDouble()) / 2.0

        val guideCenterY =
            (guide.top.toDouble() +
                    guide.bottom.toDouble()) / 2.0

        val offsetX =
            (centerX - guideCenterX) / guide.width.toDouble()

        val offsetY =
            (centerY - guideCenterY) / guide.height.toDouble()

        val tolerance =
            HandGuideGeometry.CENTER_TOLERANCE_FRACTION.toDouble()

        val centered =
            abs(offsetX) <= tolerance &&
                    abs(offsetY) <= tolerance

        val status = when {
            !landmarksInside || !paddedInside -> HandPlacementStatus.OUTSIDE
            !centered -> HandPlacementStatus.OFF_CENTER
            else -> HandPlacementStatus.INSIDE
        }

        Log.i(
            "HandPlacement",
            "method=guide_landmarks_source_margin_v5 " +
                    "status=$status " +
                    "landmarksInside=$landmarksInside " +
                    "paddedInside=$paddedInside " +
                    "paddedInsideGuide=$paddedInsideGuide " +
                    "captureArea=(${captureArea.left},${captureArea.top})-(${captureArea.right},${captureArea.bottom}) " +
                    "centered=$centered " +
                    "offsetX=$offsetX offsetY=$offsetY " +
                    "paddingRatio=${HandCropGeometry.PADDING_RATIO} " +
                    "wristExtension=${HandCropGeometry.WRIST_EXTENSION_RATIO} " +
                    "palmWristExtension=${HandCropGeometry.PALM_WRIST_EXTENSION_RATIO} " +
                    "paddedBounds=($paddedLeft,$paddedTop)-" +
                    "($paddedRight,$paddedBottom) " +
                    "guide=${guide.width}x${guide.height}"
        )

        return status
    }

    private fun containsPoint(
        x: Double,
        y: Double,
        guide: Rect,
        radius: Double
    ): Boolean {
        if (!x.isFinite() || !y.isFinite()) {
            return false
        }

        val left = guide.left.toDouble()
        val top = guide.top.toDouble()
        val right = guide.right.toDouble()
        val bottom = guide.bottom.toDouble()

        if (
            x < left ||
            x > right ||
            y < top ||
            y > bottom
        ) {
            return false
        }

        if (radius == 0.0) {
            return true
        }

        val closestX = x.coerceIn(
            left + radius,
            right - radius
        )

        val closestY = y.coerceIn(
            top + radius,
            bottom - radius
        )

        val dx = x - closestX
        val dy = y - closestY

        return dx * dx + dy * dy <= radius * radius
    }
}