package com.example.facehandscanner.camera

import androidx.compose.ui.geometry.Rect

/** 2026-11-26 C10-3: Camera2 only; the CameraX OutputTransform mappings were removed. */
object FaceCoordinateMapper {

    /**
     * 2026-11-24 step C2b-2 (user approved): the same mapping without CameraX — upright analysis image to the preview
     * view with FILL_CENTER crop and the front-camera mirror (Camera2Rules.mapToView, checked on device in C2a).
     * Log-only for now: CameraPreview compares it with [mapToPreview] before anything uses it.
     */
    internal fun ownMapToPreview(result: FaceDetectionResult, viewW: Float, viewH: Float, mirror: Boolean): List<Rect>? =
        result.faceBounds.map { b ->
            val r = com.example.facehandscanner.core.Camera2Rules.mapToView(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(),
                b.bottom.toFloat(), result.imageWidth, result.imageHeight, viewW, viewH, mirror) ?: return null
            Rect(r[0], r[1], r[2], r[3])
        }

    /** C2b-2: own inverse, compared with [guideToSource]. */
    internal fun ownGuideToSource(result: FaceDetectionResult, viewW: Float, viewH: Float, mirror: Boolean, guide: Rect): FaceHandRules.Box? {
        val r = com.example.facehandscanner.core.Camera2Rules.mapFromView(guide.left, guide.top, guide.right, guide.bottom,
            result.imageWidth, result.imageHeight, viewW, viewH, mirror) ?: return null
        return FaceHandRules.Box(r[0].toDouble() / result.imageWidth, r[1].toDouble() / result.imageHeight,
            r[2].toDouble() / result.imageWidth, r[3].toDouble() / result.imageHeight).takeIf { it.valid() }
    }
}
