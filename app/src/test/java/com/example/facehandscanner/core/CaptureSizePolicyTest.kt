package com.example.facehandscanner.core

import androidx.compose.ui.geometry.Rect
import com.example.facehandscanner.camera.FaceGuideGeometry
import com.example.facehandscanner.camera.FacePlacementRules
import com.example.facehandscanner.camera.FacePlacementStatus
import com.example.facehandscanner.camera.HandCaptureRules
import org.junit.Assert.*
import org.junit.Test

class CaptureSizePolicyTest {
    @Test fun savedFilesMustBeBetween720And1920() {
        assertEquals(CaptureSizePolicy.Verdict.MOVE_CLOSER, CaptureSizePolicy.check(583, 842, 1200, 1600))
        assertEquals(CaptureSizePolicy.Verdict.OK, CaptureSizePolicy.check(720, 1000, 1440, 1920))
        assertEquals(CaptureSizePolicy.Verdict.OK, CaptureSizePolicy.check(1000, 720, 1920, 1440))
        assertEquals(CaptureSizePolicy.Verdict.TOO_LARGE, CaptureSizePolicy.check(1500, 2100, 3000, 4000))
    }
    @Test fun aPhotoSmallerThan720CanNeverPassWithoutUpscaling() {
        assertEquals(CaptureSizePolicy.Verdict.CAMERA_TOO_SMALL, CaptureSizePolicy.check(480, 600, 480, 640))
        // Widening stops at the photo edge, so the verdict stays CAMERA_TOO_SMALL rather than inventing pixels.
        val w = CaptureSizePolicy.widenCrop(100, 100, 300, 400, 480, 640)
        assertArrayEquals(intArrayOf(0, 0, 480, 640), w)
    }
    @Test fun liveRedmiFaceCropIsWidenedTo720AroundTheSameCenter() {
        // 2026-11-13 live capture: tight crop 594x813 from a 1200x1600 photo was rejected; it must now save at 720 wide.
        val w = CaptureSizePolicy.widenCrop(300, 400, 894, 1213, 1200, 1600)
        assertArrayEquals(intArrayOf(237, 400, 957, 1213), w)
        assertEquals(CaptureSizePolicy.Verdict.OK, CaptureSizePolicy.check(w[2] - w[0], w[3] - w[1], 1200, 1600))
    }
    @Test fun widenedCropsShiftInsideThePhotoInsteadOfLeavingIt() {
        assertArrayEquals(intArrayOf(0, 0, 720, 720), CaptureSizePolicy.widenCrop(0, 0, 300, 300, 1200, 1600))
        assertArrayEquals(intArrayOf(480, 880, 1200, 1600), CaptureSizePolicy.widenCrop(1000, 1500, 1200, 1600, 1200, 1600))
        // Already large enough: unchanged.
        assertArrayEquals(intArrayOf(10, 20, 900, 1100), CaptureSizePolicy.widenCrop(10, 20, 900, 1100, 1200, 1600))
    }
    @Test fun faceMinimumIsLargeEnoughToBeSharp() {
        assertEquals(0.75f, FaceGuideGeometry.minWidthRatio(), 1e-6f)
        assertEquals(0.50f, HandCaptureRules.minHandSpanRatio(), 1e-6f)
    }
    @Test fun aSquareFaceCanAlwaysReachReady() {
        // Redmi 9C 2026-11-13: a 0.72 height minimum once made READY impossible ("closer"/"farther" in turn).
        val guide = Rect(106.2f, 288.7f, 574.8f, 921.3f) // logged PreviewView guide, 468.6 x 632.6
        fun square(widthRatio: Float): Rect { val s = guide.width * widthRatio
            return Rect(guide.center.x - s / 2, guide.center.y - s / 2, guide.center.x + s / 2, guide.center.y + s / 2) }
        val min = FaceGuideGeometry.minWidthRatio()
        assertEquals(FacePlacementStatus.READY, FacePlacementRules.assess(listOf(square(min + 0.005f)), guide))
        assertEquals(FacePlacementStatus.READY, FacePlacementRules.assess(listOf(square(FaceGuideGeometry.MAX_WIDTH_RATIO)), guide))
        assertEquals(FacePlacementStatus.TOO_FAR, FacePlacementRules.assess(listOf(square(min - 0.005f)), guide))
        // A logged face that the 2026-11-13 first pass called TOO_FAR (width 0.848, height 0.628) passes.
        assertEquals(FacePlacementStatus.READY, FacePlacementRules.assess(listOf(Rect(151.3f, 429.2f, 548.6f, 826.2f)), guide))
    }
    @Test fun armLengthSquareFaceIsTooFarButComfortableDistanceIsReady() {
        val guide = Rect(106.2f, 288.7f, 574.8f, 921.3f) // logged PreviewView guide, 468.6 x 632.6
        fun square(widthRatio: Float): Rect {
            val s = guide.width * widthRatio
            return Rect(guide.center.x - s / 2, guide.center.y - s / 2,
                guide.center.x + s / 2, guide.center.y + s / 2)
        }
        assertEquals(FacePlacementStatus.TOO_FAR, FacePlacementRules.assess(listOf(square(0.68f)), guide))
        assertEquals(FacePlacementStatus.READY, FacePlacementRules.assess(listOf(square(0.80f)), guide))
    }
}
