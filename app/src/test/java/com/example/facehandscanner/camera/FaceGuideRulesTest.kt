package com.example.facehandscanner.camera

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test

class FaceGuideRulesTest {
    @Test fun visibleOvalIsCenteredInsteadOfShiftingDownForHeadroom() {
        for ((w,h) in listOf(368f to 654f, 360f to 520f, 720f to 960f, 640f to 480f, 240f to 180f)) {
            val guide = FaceGuideGeometry.calculate(w,h)
            assertEquals(w/2, guide.center.x, .001f)
            assertEquals(h/2, guide.center.y, .001f)
        }
    }
    @Test fun instructionSitsAboveOvalWithoutOverlappingOrChangingItsPosition() {
        for ((w,h) in listOf(368f to 654f, 640f to 480f, 240f to 180f)) {
            val guide = FaceGuideGeometry.calculate(w,h)
            for (requested in listOf(72f, 120f, 240f)) {
                val text = FaceGuideGeometry.guidanceBounds(w,h,requested,8f,12f)
                assertEquals(guide.top-8, text.bottom, .001f)
                assertTrue(text.top >= 0 && text.left >= 0 && text.right <= w)
                assertTrue(text.height > 0 && text.height <= requested)
                assertEquals(guide, FaceGuideGeometry.calculate(w,h))
            }
        }
        assertEquals(Rect.Zero, FaceGuideGeometry.guidanceBounds(0f,0f,72f,8f,12f))
        assertEquals(Rect.Zero, FaceGuideGeometry.guidanceBounds(368f,654f,Float.NaN,8f,12f))
    }
    @Test fun previewThreeByFourOvalFitsComfortableFace() {
        // F1 2026-11-23: Tecno 720x960 preview. Relaxed hold = face ~410 px wide; it should be READY near mid-range.
        val g = FaceGuideGeometry.calculate(720f, 960f)
        assertEquals(482.4f, g.width, .5f); assertTrue(g.top > 100f && g.bottom < 860f)
        val face = Rect(g.center.x - 205f, g.center.y - 215f, g.center.x + 205f, g.center.y + 215f)
        assertEquals(FacePlacementStatus.READY, FacePlacementRules.assess(listOf(face), g, false, Rect(0f, 0f, 720f, 960f)))
    }
    @Test fun anyReadyFaceUpToTheNewLimitKeepsTheHeadOnScreen() {
        // 2026-11-23: faces up to 0.95 (+0.04 continuing) pass only when the head envelope fits the preview.
        var ready = 0; var blocked = 0
        for ((w,h) in listOf(720 to 960, 720 to 1280, 480 to 854, 480 to 640, 640 to 480, 240 to 320)) {
            val g = FaceGuideGeometry.calculate(w.toFloat(),h.toFloat()); val preview = Rect(0f,0f,w.toFloat(),h.toFloat())
            for (cont in listOf(false,true)) for (wr in listOf(.60f,.75f,.86f,.90f,.95f,.99f)) for (hr in listOf(.6f,.75f,.9f))
                for (ox in listOf(-.1f,-.05f,0f,.05f,.1f)) for (oy in listOf(-.09f,0f,.09f)) {
                    val fw = g.width*wr; val fh = g.height*hr
                    val cx = g.center.x + ox*g.width; val cy = g.center.y + oy*g.height
                    val face = Rect(cx-fw/2, cy-fh/2, cx+fw/2, cy+fh/2)
                    if (FacePlacementRules.assess(listOf(face), g, cont, preview) != FacePlacementStatus.READY) { blocked++; continue }
                    ready++
                    assertNotNull("$w x $h wr=$wr hr=$hr ox=$ox oy=$oy", FacePixelSampling.headCrop(FacePixelRegion(
                        kotlin.math.ceil(face.left).toInt(), kotlin.math.ceil(face.top).toInt(),
                        face.right.toInt(), face.bottom.toInt()), w, h))
                }
        }
        assertTrue(ready > 0 && blocked > 0)
    }
    @Test fun tecnoTooCloseFrameNowPassesWhenHeadFits() {
        // Tecno 2026-11-23 live: preview 720x1280, guide 112.1,305.4,607.9,974.6; a centred face 0.92 of the guide width.
        val g = Rect(112.1f, 305.4f, 607.9f, 974.6f); val preview = Rect(0f, 0f, 720f, 1280f)
        val fw = g.width * .92f; val face = Rect(g.center.x - fw/2, g.center.y - 250f, g.center.x + fw/2, g.center.y + 250f)
        assertEquals(FacePlacementStatus.READY, FacePlacementRules.assess(listOf(face), g, false, preview))
        // The same size shifted sideways puts the head off screen: not READY.
        val shifted = Rect(face.left + 60f, face.top, face.right + 60f, face.bottom)
        assertTrue(FacePlacementRules.assess(listOf(shifted), g, false, preview) != FacePlacementStatus.READY)
    }
    private fun moved(r: Rect, dx: Float = 0f, dy: Float = 0f) =
        Rect(r.left + dx, r.top + dy, r.right + dx, r.bottom + dy)

    @Test fun visibleTargetPassesOnPortraitLandscapeAndSmallWindows() {
        for ((w, h) in listOf(360f to 520f, 720f to 960f, 960f to 480f, 240f to 180f)) {
            val guide = FaceGuideGeometry.calculate(w, h)
            val target = FaceGuideGeometry.faceTarget(guide)
            assertTrue(guide.left >= 0f && guide.top >= 0f && guide.right <= w && guide.bottom <= h)
            assertEquals(1.35f, guide.height / guide.width, 0.0001f)
            assertEquals(FacePlacementStatus.READY, FacePlacementRules.assess(listOf(target), guide))
        }
    }
    @Test fun eyeBandStaysInsideTheSameVisibleFaceTargetAcrossSizes() {
        for ((w, h) in listOf(360f to 520f, 960f to 480f, 240f to 180f)) {
            val guide = FaceGuideGeometry.calculate(w, h)
            val target = FaceGuideGeometry.faceTarget(guide)
            val eyeY = FaceGuideGeometry.eyeBandY(guide)
            assertTrue(eyeY > target.top && eyeY < target.bottom)
            assertEquals(0.40f, (eyeY - target.top) / target.height, 0.0001f)
        }
    }
    @Test fun boundedPortraitAndLandscapeTargetsMeetTheUnchangedJpegSizeRatio() {
        for ((w,h) in listOf(300f to 400f,400f to 300f)) {
            val target = FaceGuideGeometry.faceTarget(FaceGuideGeometry.calculate(w,h))
            assertTrue(target.width/w >= 0.15f)
            assertTrue(target.height/h >= 0.15f)
        }
    }

    @Test fun visibleTargetLeavesTheExistingAccessoryHeadCropAvailable() {
        for ((w,h) in listOf(480 to 640,640 to 480,240 to 320)) {
            val guide = FaceGuideGeometry.calculate(w.toFloat(),h.toFloat())
            val target = FaceGuideGeometry.faceTarget(guide)
            val face = FacePixelRegion(target.left.toInt(),target.top.toInt(),target.right.toInt(),target.bottom.toInt())
            assertNotNull("Visible target must permit the unchanged head crop at "+w+"x"+h,
                FacePixelSampling.headCrop(face,w,h))
        }
    }

    @Test fun zeroSizeCannotProduceAnOffscreenEyeBand() {
        assertEquals(0f, FaceGuideGeometry.eyeBandY(Rect.Zero), 0f)
    }
    @Test fun tooLowAndTooHighGiveTheCorrectDirection() {
        val guide = FaceGuideGeometry.calculate(720f, 960f)
        val target = FaceGuideGeometry.faceTarget(guide)
        assertEquals(FacePlacementStatus.MOVE_UP,
            FacePlacementRules.assess(listOf(moved(target, dy = guide.height * 0.09f)), guide))
        assertEquals(FacePlacementStatus.MOVE_DOWN,
            FacePlacementRules.assess(listOf(moved(target, dy = -guide.height * 0.09f)), guide))
    }
    @Test fun smallAndLargeFacesCannotPassEvenWhenCentered() {
        val guide = FaceGuideGeometry.calculate(720f, 960f)
        fun sized(w: Float, h: Float) = Rect(guide.center.x - guide.width*w/2,
            guide.center.y - guide.height*h/2, guide.center.x + guide.width*w/2,
            guide.center.y + guide.height*h/2)
        assertEquals(FacePlacementStatus.TOO_FAR,
            FacePlacementRules.assess(listOf(sized(0.4f, 0.5f)), guide))
        assertEquals(FacePlacementStatus.TOO_CLOSE,
            FacePlacementRules.assess(listOf(sized(0.95f, 0.95f)), guide))
    }
    @Test fun lateralOffsetAndMultipleFacesCannotPass() {
        val guide = FaceGuideGeometry.calculate(720f, 960f)
        val target = FaceGuideGeometry.faceTarget(guide)
        assertEquals(FacePlacementStatus.OFF_CENTER,
            FacePlacementRules.assess(listOf(moved(target, dx = guide.width * 0.1f)), guide))
        assertEquals(FacePlacementStatus.MULTIPLE_FACES,
            FacePlacementRules.assess(listOf(target, target), guide))
        assertEquals(FacePlacementStatus.NO_FACE, FacePlacementRules.assess(emptyList(), guide))
    }
    @Test fun invalidGeometryNeverReturnsReady() {
        assertEquals(Rect.Zero, FaceGuideGeometry.calculate(0f, 960f))
        assertEquals(Rect.Zero, FaceGuideGeometry.calculate(Float.NaN, 960f))
        assertNotEquals(FacePlacementStatus.READY,
            FacePlacementRules.assess(listOf(Rect.Zero), Rect.Zero))
        assertNotEquals(FacePlacementStatus.READY,
            FacePlacementRules.assess(listOf(Rect(Float.NaN, 0f, 1f, 1f)), Rect(0f, 0f, 10f, 10f)))
    }
    @Test fun holdProgressOnlyAdvancesWithValidStableDistinctFrames() {
        val gate = FaceAutoCaptureGate(requiredHoldMs = 1000L)
        val sample = FaceHoldSample(0.5f, 0.5f, 0.4f, 0.5f, 1)
        assertFalse(gate.update(sample, true, 1000L, 1000L))
        gate.update(sample, true, 1500L, 1500L)
        assertEquals(0.5f, gate.progress, 0.001f)
        gate.update(sample, true, 1500L, 1800L)
        assertEquals(0.5f, gate.progress, 0.001f)
        gate.update(sample.copy(centerY = 0.7f), true, 1700L, 1800L)
        assertEquals(0f, gate.progress, 0.001f)
        gate.update(sample, false, 1800L, 1800L)
        assertEquals(0f, gate.progress, 0.001f)
        gate.update(sample, true, 2000L, 2000L)
        gate.update(sample, true, 2500L, 2500L)
        assertTrue(gate.update(sample, true, 3000L, 3000L))
        assertEquals(1f, gate.progress, 0.001f)
        gate.reset()
        assertEquals(0f, gate.progress, 0.001f)
    }
}
