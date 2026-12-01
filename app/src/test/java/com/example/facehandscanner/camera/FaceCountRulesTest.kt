package com.example.facehandscanner.camera

import com.example.facehandscanner.camera.FaceCountRules.Outcome
import org.junit.Assert.assertEquals
import org.junit.Test

class FaceCountRulesTest {
    private fun box(l: Int, t: Int, r: Int, b: Int) = FaceBox(l.toFloat(), t.toFloat(), r.toFloat(), b.toFloat())
    // Live Tecno 2026-11-20 17:53:41: mlBox=418,582,803,1096 mpBox=424,630,790,1067
    private val ml = box(418, 582, 803, 1096)
    private val mp = box(424, 630, 790, 1067)

    @Test fun oneFaceBothAgree() {
        val r = FaceCountRules.select(listOf(ml), listOf(mp))
        assertEquals(Outcome.ONE, r.outcome); assertEquals(0, r.mlkitIndex); assertEquals("mediapipe", r.source)
    }

    @Test fun mlkitDuplicateBoxesOnTheSameFaceAreIgnored() {
        // Closed eyes / beard: ML Kit returned extra boxes on the same face; MediaPipe saw one.
        val r = FaceCountRules.select(listOf(box(600, 700, 700, 800), ml, box(380, 560, 840, 1120)), listOf(mp))
        assertEquals(Outcome.ONE, r.outcome); assertEquals(1, r.mlkitIndex)
    }

    @Test fun keepsTheBestFittingBoxNotASmallInnerOne() {
        // beard_11092039 replay 2026-11-22: three ML Kit boxes, one MediaPipe face.
        val r = FaceCountRules.select(listOf(box(127, 347, 1070, 1536), box(160, 655, 895, 1367), box(304, 782, 1073, 1510)),
            listOf(box(146, 558, 1038, 1552)))
        assertEquals(Outcome.ONE, r.outcome); assertEquals(0, r.mlkitIndex)
    }

    @Test fun separateSecondPersonStillRejectedWhenMediaPipeMissesIt() {
        val r = FaceCountRules.select(listOf(ml, box(950, 300, 1100, 460)), listOf(mp))
        assertEquals(Outcome.MULTIPLE, r.outcome)
    }

    @Test fun wallPicturesOnThePhotoAreNotASecondPerson() {
        // Tecno 2026-11-23 10:31:47, photo 1200x1600: ML Kit kept two small boxes from pictures on the wall.
        val r = FaceCountRules.select(listOf(box(354, 620, 774, 1172), box(939, 265, 971, 307), box(1073, 280, 1102, 319)),
            listOf(box(370, 671, 755, 1162)), 1200, 1600)
        assertEquals(Outcome.ONE, r.outcome); assertEquals(0, r.mlkitIndex)
        // Index still refers to the original list when a filtered box comes first.
        val r2 = FaceCountRules.select(listOf(box(939, 265, 971, 307), box(354, 620, 774, 1172)), listOf(box(370, 671, 755, 1162)), 1200, 1600)
        assertEquals(Outcome.ONE, r2.outcome); assertEquals(1, r2.mlkitIndex)
        // A large second face (>= 10% of the short side) is still a second person.
        assertEquals(Outcome.MULTIPLE, FaceCountRules.select(listOf(box(354, 620, 774, 1172), box(850, 100, 1050, 330)),
            listOf(box(370, 671, 755, 1162)), 1200, 1600).outcome)
    }

    @Test fun twoMediaPipeFacesAreMultiple() {
        assertEquals(Outcome.MULTIPLE, FaceCountRules.select(listOf(ml), listOf(mp, box(900, 300, 1100, 520))).outcome)
    }

    @Test fun mediaPipeFaceWithoutMlkitBoxIsNoFace() {
        // hijab_wm_gambian / niqab_19298222: ML Kit none; the box-based checks still need an ML Kit box (step E2).
        assertEquals(Outcome.NO_FACE, FaceCountRules.select(emptyList(), listOf(mp)).outcome)
        assertEquals(Outcome.NO_FACE, FaceCountRules.select(listOf(box(950, 300, 1100, 460)), listOf(mp)).outcome)
    }

    @Test fun fallsBackToMlkitWhenMediaPipeFailedOrSawNobody() {
        assertEquals(Outcome.ONE, FaceCountRules.select(listOf(ml), null).outcome)
        assertEquals(Outcome.MULTIPLE, FaceCountRules.select(listOf(ml, ml), null).outcome)
        assertEquals(Outcome.NO_FACE, FaceCountRules.select(emptyList(), null).outcome)
        val none = FaceCountRules.select(listOf(ml), emptyList())
        assertEquals(Outcome.ONE, none.outcome); assertEquals("mlkit_fallback_mediapipe_none", none.source)
    }
}
