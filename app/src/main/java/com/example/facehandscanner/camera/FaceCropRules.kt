package com.example.facehandscanner.camera

import kotlin.math.ceil
import kotlin.math.floor

internal data class FaceCropPlan(val face: FacePixelRegion)

/** Coordinates are upright source pixels. No resize, stretch or fixed screenshot offsets. */
internal object FaceCropRules {
    fun plan(face: FacePixelRegion, head: FacePixelRegion, viewport: FacePixelRegion): FaceCropPlan? {
        fun valid(r: FacePixelRegion) = r.width() > 0 && r.height() > 0
        fun contains(a: FacePixelRegion, b: FacePixelRegion) = b.left >= a.left && b.top >= a.top && b.right <= a.right && b.bottom <= a.bottom
        // The head box already carries the hair/chin margin (FaceHeadGeometry), so it must be fully visible.
        if (!valid(face) || !valid(head) || !valid(viewport) || !contains(viewport,face) || !contains(viewport,head)) return null
        val base = FacePixelRegion(minOf(face.left,head.left), minOf(face.top,head.top),
            maxOf(face.right,head.right), maxOf(face.bottom,head.bottom))
        val side = maxOf(4.0,base.width()*.10)
        val top = maxOf(4.0,base.height()*.10)
        val bottom = maxOf(4.0,base.height()*.12)
        // Extra padding beyond the head is cosmetic: trim it at the visible frame instead of rejecting (2026-11-18).
        val padded = FacePixelRegion(maxOf(viewport.left,floor(base.left-side).toInt()),maxOf(viewport.top,floor(base.top-top).toInt()),
            minOf(viewport.right,ceil(base.right+side).toInt()),minOf(viewport.bottom,ceil(base.bottom+bottom).toInt()))
        return FaceCropPlan(padded)
    }

    fun uprightRegion(raw: FacePixelRegion, width: Int, height: Int, rotation: Int): FacePixelRegion {
        require(raw.left >= 0 && raw.top >= 0 && raw.right <= width && raw.bottom <= height && raw.width()>0 && raw.height()>0)
        return when (rotation) {
            0 -> raw
            90 -> FacePixelRegion(height-raw.bottom,raw.left,height-raw.top,raw.right)
            180 -> FacePixelRegion(width-raw.right,height-raw.bottom,width-raw.left,height-raw.top)
            270 -> FacePixelRegion(raw.top,width-raw.right,raw.bottom,width-raw.left)
            else -> error("Unsupported photo rotation")
        }
    }
}
