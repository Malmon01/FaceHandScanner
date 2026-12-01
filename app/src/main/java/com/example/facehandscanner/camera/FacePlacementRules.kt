package com.example.facehandscanner.camera

import androidx.compose.ui.geometry.Rect
import kotlin.math.abs

enum class FacePlacementStatus(val message: String) {
    NO_FACE("ไม่พบใบหน้า กรุณาวางใบหน้าในกรอบ"),
    MULTIPLE_FACES("กรุณาอยู่หน้ากล้องเพียงคนเดียว"),
    TOO_FAR("ขยับเข้าใกล้กล้องอีกเล็กน้อย"),
    TOO_CLOSE("ขยับออกจากกล้องอีกเล็กน้อย"),
    MOVE_UP("ขยับใบหน้าขึ้นอีกเล็กน้อย"),
    MOVE_DOWN("ขยับใบหน้าลงอีกเล็กน้อย"),
    OFF_CENTER("จัดใบหน้าให้อยู่กลางกรอบ"),
    READY("ตำแหน่งและขนาดใบหน้าเหมาะสม")
}

object FacePlacementRules {
    fun assess(faceBounds: List<Rect>, guide: Rect, continuing: Boolean = false, preview: Rect? = null): FacePlacementStatus {
        if (faceBounds.isEmpty()) return FacePlacementStatus.NO_FACE
        if (faceBounds.size > 1) return FacePlacementStatus.MULTIPLE_FACES
        val face = faceBounds.single()
        if (!listOf(guide.left, guide.top, guide.right, guide.bottom,
                face.left, face.top, face.right, face.bottom).all { it.isFinite() } ||
            guide.width <= 0f || guide.height <= 0f || face.width <= 0f || face.height <= 0f) {
            return FacePlacementStatus.OFF_CENTER
        }
        val sizeSlack = if (continuing) FaceGuideGeometry.CONTINUING_SIZE_SLACK else 0f
        val centerSlack = if (continuing) FaceGuideGeometry.CONTINUING_CENTER_SLACK else 0f
        val widthRatio = face.width / guide.width
        val heightRatio = face.height / guide.height
        if (widthRatio > FaceGuideGeometry.MAX_WIDTH_RATIO + sizeSlack ||
            heightRatio > FaceGuideGeometry.MAX_HEIGHT_RATIO + sizeSlack) return FacePlacementStatus.TOO_CLOSE
        if (widthRatio < FaceGuideGeometry.minWidthRatio() - sizeSlack ||
            heightRatio < FaceGuideGeometry.minHeightRatio() - sizeSlack) return FacePlacementStatus.TOO_FAR
        val dx = (face.center.x - guide.center.x) / guide.width
        val dy = (face.center.y - guide.center.y) / guide.height
        if (dy > FaceGuideGeometry.MAX_VERTICAL_OFFSET + centerSlack) return FacePlacementStatus.MOVE_UP
        if (dy < -FaceGuideGeometry.MAX_VERTICAL_OFFSET - centerSlack) return FacePlacementStatus.MOVE_DOWN
        if (abs(dx) > FaceGuideGeometry.MAX_HORIZONTAL_OFFSET + centerSlack ||
            face.left < guide.left || face.right > guide.right ||
            face.top < guide.top || face.bottom > guide.bottom) return FacePlacementStatus.OFF_CENTER
        // 2026-11-23: with the larger size limit, also require the head envelope used for the saved crop
        // (FacePixelSampling.headCrop margins) to be on screen, so a READY preview cannot lead to a clipped head.
        if (preview != null) {
            val head = Rect(face.left - face.width * FaceHeadGeometry.SIDE, face.top - face.height * FaceHeadGeometry.TOP,
                face.right + face.width * FaceHeadGeometry.SIDE, face.bottom + face.height * FaceHeadGeometry.BOTTOM)
            if (head.left < preview.left || head.top < preview.top || head.right > preview.right || head.bottom > preview.bottom)
                // Larger than the screen: only moving back helps. Otherwise re-centering does.
                return if (head.width > preview.width || head.height > preview.height) FacePlacementStatus.TOO_CLOSE
                    else FacePlacementStatus.OFF_CENTER
        }
        return FacePlacementStatus.READY
    }
}
