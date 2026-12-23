package com.example.facehandscanner.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Camera2RulesTest {
    @Test fun photoFpsRangeAcceptsOnlyListedValidRanges() {
        val available = listOf(12 to 30, 15 to 30, 25 to 30, 30 to 30)
        assertEquals(25 to 30, Camera2Rules.photoFpsRange("25,30", available))
        assertEquals(30 to 30, Camera2Rules.photoFpsRange(" 30,30 \n", available))
        listOf("24,30", "30,25", "0,30", "abc", "30", "", null, "25,30,1").forEach {
            assertNull(Camera2Rules.photoFpsRange(it, available))
        }
    }

    @Test fun facePhotoFpsRangeSelects24Or25Minimum() {
        assertEquals(24 to 24, Camera2Rules.facePhotoFpsRange(listOf(15 to 15, 15 to 20, 20 to 20, 24 to 24, 12 to 30, 15 to 30, 30 to 30)))
        assertEquals(24 to 30, Camera2Rules.facePhotoFpsRange(listOf(24 to 24, 24 to 30, 30 to 30)))
        assertEquals(24 to 30, Camera2Rules.facePhotoFpsRange(listOf(25 to 30, 24 to 30)))
        assertNull(Camera2Rules.facePhotoFpsRange(listOf(15 to 30, 30 to 30)))
        assertNull(Camera2Rules.facePhotoFpsRange(emptyList()))
        assertNull(Camera2Rules.facePhotoFpsRange(listOf(24 to 20)))
    }

    @Test fun aeCompensationEvMapsToClampedSteps() {
        assertEquals(3, Camera2Rules.aeCompSteps(.5f, 1, 6, -12, 12))
        assertEquals(3, Camera2Rules.aeCompSteps(1f, 1, 3, -12, 12))
        assertEquals(12, Camera2Rules.aeCompSteps(2f, 1, 6, -12, 12))
        assertEquals(12, Camera2Rules.aeCompSteps(5f, 1, 6, -12, 12))
        assertEquals(0, Camera2Rules.aeCompSteps(Float.NaN, 1, 6, -12, 12))
        assertEquals(-6, Camera2Rules.aeCompSteps(-1f, 1, 6, -12, 12))
        assertEquals(-10, Camera2Rules.aeCompSteps(-1f, 1, 10, -20, 20))
        assertEquals(-12, Camera2Rules.aeCompSteps(-5f, 1, 6, -12, 12))
        assertEquals(0, Camera2Rules.aeCompSteps(-1f, 1, 6, 0, 0))
        assertEquals(0, Camera2Rules.aeCompSteps(0f, 1, 6, -12, 12))
        assertEquals(0, Camera2Rules.aeCompSteps(1f, 1, 6, 2, 1))
        assertEquals(0, Camera2Rules.aeCompSteps(1f, 0, 1, -12, 12))
        assertEquals(0, Camera2Rules.aeCompSteps(1f, 1, 0, -12, 12))
    }

    @Test fun picksLargestFourByThreeWithinLimit() {
        val sizes = listOf(1920 to 1080, 1600 to 1200, 1280 to 960, 1280 to 720, 640 to 480, 320 to 240)
        assertEquals(1280 to 960, Camera2Rules.previewSize(sizes))
        assertEquals(640 to 480, Camera2Rules.previewSize(sizes, maxLong = 1000))
    }

    @Test fun fallsBackWhenNoFourByThree() {
        assertEquals(1280 to 720, Camera2Rules.previewSize(listOf(1920 to 1080, 1280 to 720)))
        assertEquals(1920 to 1080, Camera2Rules.previewSize(listOf(2560 to 1440, 1920 to 1080)))
        assertNull(Camera2Rules.previewSize(emptyList()))
        assertNull(Camera2Rules.previewSize(listOf(0 to 0)))
    }

    @Test fun hardwareRankMatchesCameraChoiceOrder() {
        // CameraCharacteristics: LIMITED 0, FULL 1, LEGACY 2, LEVEL_3 3, EXTERNAL 4.
        assertEquals(0, Camera2Rules.hardwareRank(0)); assertEquals(2, Camera2Rules.hardwareRank(1))
        assertEquals(1, Camera2Rules.hardwareRank(2)); assertEquals(3, Camera2Rules.hardwareRank(3))
        assertEquals(-1, Camera2Rules.hardwareRank(4)); assertEquals(-1, Camera2Rules.hardwareRank(null))
    }

    @Test fun portraitCropCoversTheView() {
        // 1280x960 preview -> portrait content 960x1280 (0.75). Tall view 1080x2000 (0.54): stretch x.
        val (sx, sy) = Camera2Rules.portraitCropScale(1080f, 2000f, 1280, 960)
        assertEquals(.75f / .54f, sx, 1e-3f); assertEquals(1f, sy, 0f)
        // Wide view 1080x1080: stretch y.
        val (wx, wy) = Camera2Rules.portraitCropScale(1080f, 1080f, 1280, 960)
        assertEquals(1f, wx, 0f); assertEquals(1f / .75f, wy, 1e-3f)
    }

    @Test fun boxMapsToViewWithMirrorAndCrop() {
        // Upright analysis 480x640 (3:4) on a 720x960 view (also 3:4): no crop, plain 1.5x scale.
        val r = Camera2Rules.mapToView(100f, 200f, 200f, 300f, 480, 640, 720f, 960f, mirror = false)!!
        assertEquals(150f, r[0], 1e-3f); assertEquals(300f, r[1], 1e-3f); assertEquals(300f, r[2], 1e-3f); assertEquals(450f, r[3], 1e-3f)
        // Mirrored: x flips around the centre.
        val m = Camera2Rules.mapToView(100f, 200f, 200f, 300f, 480, 640, 720f, 960f, mirror = true)!!
        assertEquals(420f, m[0], 1e-3f); assertEquals(570f, m[2], 1e-3f)
        // Taller view 720x1509 (C1 screen): content is stretched in x to cover, centre stays put.
        val t = Camera2Rules.mapToView(240f, 320f, 240f, 320f, 480, 640, 720f, 1509f, mirror = false)!!
        assertEquals(360f, t[0], 1e-3f); assertEquals(754.5f, t[1], 1e-3f)
    }

    @Test fun frontRotation() {
        assertEquals(270, Camera2Rules.frontAnalysisRotation(270, 0))
        assertEquals(0, Camera2Rules.frontAnalysisRotation(270, 90))
    }

    @Test fun mapFromViewInvertsMapToView() {
        for (mirror in listOf(false, true)) for ((vw, vh) in listOf(720f to 960f, 720f to 1509f, 1080f to 1080f)) {
            val v = Camera2Rules.mapToView(100f, 150f, 300f, 400f, 480, 640, vw, vh, mirror)!!
            val s = Camera2Rules.mapFromView(v[0], v[1], v[2], v[3], 480, 640, vw, vh, mirror)!!
            assertEquals(100f, s[0], 1e-2f); assertEquals(150f, s[1], 1e-2f); assertEquals(300f, s[2], 1e-2f); assertEquals(400f, s[3], 1e-2f)
        }
    }

    // 2026-11-25 C3-1
    @Test fun stillSizeMatchesCameraXRule() {
        // Tecno front camera: no 1920x1440, CameraX chose 1600x1200.
        val tecno = listOf(2560 to 1920, 2304 to 1728, 1920 to 1080, 1600 to 1200, 1440 to 1080, 1280 to 960, 640 to 480)
        assertEquals(1600 to 1200, Camera2Rules.stillSize(tecno))
        assertEquals(1920 to 1440, Camera2Rules.stillSize(listOf(4000 to 3000, 1920 to 1440, 1600 to 1200)))
    }

    @Test fun stillSizeFallsBackAboveOrToOtherRatios() {
        // Nothing 4:3 within the limit with a 720 short side: smallest 4:3 above it.
        assertEquals(2560 to 1920, Camera2Rules.stillSize(listOf(4000 to 3000, 2560 to 1920, 640 to 480)))
        // No 4:3 at all: same rule on what exists.
        assertEquals(1920 to 1080, Camera2Rules.stillSize(listOf(3840 to 2160, 1920 to 1080, 1280 to 720)))
        // Only tiny sizes: the largest one.
        assertEquals(640 to 480, Camera2Rules.stillSize(listOf(640 to 480, 320 to 240)))
        assertNull(Camera2Rules.stillSize(emptyList()))
    }

    @Test fun viewportFullForThreeByFourBox() {
        assertEquals(listOf(0, 0, 1600, 1200), Camera2Rules.viewportInRaw(720f, 960f, 1600, 1200, 270).toList())
    }

    @Test fun viewportTallScreenCropsRawHeight() {
        // Upright 1200x1600 shown in 720x1600: 60% of the upright width = 60% of the raw height when rotated.
        assertEquals(listOf(0, 240, 1600, 960), Camera2Rules.viewportInRaw(720f, 1600f, 1600, 1200, 270).toList())
        // Same without rotation: crop the width.
        assertEquals(listOf(0, 0, 1600, 1200), Camera2Rules.viewportInRaw(1600f, 1200f, 1600, 1200, 0).toList())
        assertEquals(listOf(260, 0, 1340, 1200), Camera2Rules.viewportInRaw(900f, 1000f, 1600, 1200, 0).toList())
    }

    // 2026-11-25 face metering box (same size as CameraX: 0.15 of 2592x1944 = 389x292)
    @Test fun meteringBoxCentreAndSize() {
        // Face in the middle of the upright 480x640 image -> middle of the sensor.
        assertEquals(listOf(1102, 826, 389, 292), Camera2Rules.meteringBox(240f, 320f, 480, 640, 270, 2592, 1944)!!.toList())
    }

    @Test fun meteringBoxUndoesRotation270() {
        // Upright (u, v) -> raw (640 - v, u). Face high in the upright image (v = 160) is at raw x = 480 (right side).
        val box = Camera2Rules.meteringBox(240f, 160f, 480, 640, 270, 2592, 1944)!!
        assertEquals(480f / 640 * 2592, box[0] + box[2] / 2f, 1.5f)
        assertEquals(240f / 480 * 1944, box[1] + box[3] / 2f, 1.5f)
    }

    @Test fun meteringBoxOtherRotationsAndClamp() {
        // 90: raw = (v, rawH - u); upright 480x640 -> raw 640x480.
        val b90 = Camera2Rules.meteringBox(100f, 200f, 480, 640, 90, 2592, 1944)!!
        assertEquals(200f / 640 * 2592, b90[0] + b90[2] / 2f, 1.5f)
        assertEquals((480 - 100f) / 480 * 1944, b90[1] + b90[3] / 2f, 1.5f)
        // 0: same coordinates scaled; a corner face is clamped inside the crop region.
        assertEquals(listOf(0, 0, 389, 292), Camera2Rules.meteringBox(0f, 0f, 640, 480, 0, 2592, 1944)!!.toList())
        assertNull(Camera2Rules.meteringBox(1f, 1f, 0, 480, 0, 2592, 1944))
    }

    // 2026-11-25 C5-2: rotation by camera side (Tecno: back 90, front 270, portrait display).
    @Test fun analysisRotationBySide() {
        assertEquals(270, Camera2Rules.analysisRotation(270, 0, front = true))
        assertEquals(90, Camera2Rules.analysisRotation(90, 0, front = false))
        assertEquals(0, Camera2Rules.analysisRotation(270, 90, front = true))
        assertEquals(0, Camera2Rules.analysisRotation(90, 90, front = false))
        assertEquals(180, Camera2Rules.analysisRotation(90, 270, front = false))
        assertEquals(90, Camera2Rules.analysisRotation(270, 180, front = true))
    }

    @Test fun photoTimerValidForSamePhotoAndMatchingState() {
        assertTrue(Camera2Rules.photoTimerValid(7L, 7L, stateMatches = true))
    }

    @Test fun photoTimerRejectsOlderPhotoEvenWhenStateMatches() {
        assertFalse(Camera2Rules.photoTimerValid(6L, 7L, stateMatches = true))
    }

    @Test fun photoTimerRejectsSamePhotoWhenStateDoesNotMatch() {
        assertFalse(Camera2Rules.photoTimerValid(7L, 7L, stateMatches = false))
    }

    @Test fun photoTimerRejectsNewerPhoto() {
        assertFalse(Camera2Rules.photoTimerValid(8L, 7L, stateMatches = true))
    }
}
