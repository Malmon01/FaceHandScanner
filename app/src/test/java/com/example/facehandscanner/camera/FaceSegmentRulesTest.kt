package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Values are real segmenter fractions (order bg, hair, bodySkin, faceSkin, clothes, accessory). */
class FaceSegmentRulesTest {
    private val skin = doubleArrayOf(0.0, 0.0, 0.0, 1.0, 0.0, 0.0)
    private fun box(hair: Double = 0.0, cloth: Double = 0.0, acc: Double = 0.0) =
        doubleArrayOf(0.0, hair, 0.0, 1.0 - hair - cloth - acc, cloth, acc)
    private fun m(cheekL: DoubleArray = skin, cheekR: DoubleArray = skin, jawL: DoubleArray = skin, jawR: DoubleArray = skin,
                  nose: DoubleArray = skin, mouth: DoubleArray = skin) =
        FaceSegmentMeasure(skin, skin, nose, mouth, cheekL, cheekR, jawL, jawR, skin)

    @Test fun hoodHighestPassingSampleStillPasses() {
        // hood_user_padded.jpg: cheek cloth 0.14, jaw cloth 0.18.
        assertNull(FaceSegmentRules.issue(m(cheekL = box(cloth = .14), jawL = box(cloth = .18))))
    }

    @Test fun hijabSamplesPass() {
        assertNull(FaceSegmentRules.issue(m(cheekR = box(acc = .08), jawL = box(cloth = .07), jawR = box(cloth = .08))))
    }

    @Test fun realClothOnOneCheekIsRejected() {
        // Live 2026-11-18 (ba4c5e6b): cheekL cloth 0.502, jawL cloth 0.477.
        assertEquals(FaceHairIssue.OUTLINE, FaceSegmentRules.issue(m(cheekL = box(cloth = .502), jawL = box(cloth = .477))))
    }

    @Test fun smallerClothPatchNowRejected() {
        // Would have passed the combined 0.45 rule.
        assertEquals(FaceHairIssue.OUTLINE, FaceSegmentRules.issue(m(cheekR = box(cloth = .35))))
        assertEquals(FaceHairIssue.OUTLINE, FaceSegmentRules.issue(m(jawR = box(acc = .31))))
    }

    @Test fun hairAloneKeepsTheCombinedLimit() {
        // A beard labelled hair is not rejected more easily than before.
        assertNull(FaceSegmentRules.issue(m(jawL = box(hair = .40), jawR = box(hair = .40))))
        assertEquals(FaceHairIssue.OUTLINE, FaceSegmentRules.issue(m(jawL = box(hair = .46))))
    }

    private fun lid(l: DoubleArray, r: DoubleArray) = FaceSegmentMeasure(skin, skin, skin, skin, skin, skin, skin, skin, skin, l, r)

    @Test fun hairOnTheUpperEyelidIsRejected() {
        // Live Tecno 2026-11-20: fringe on the lid 0.11/0.00, 0.05/0.12, 0.17/0.29; eye cores <= 0.04.
        assertEquals(FaceEyeStatus.HAIR, FaceSegmentRules.eyes(lid(box(hair = .11), skin)))
        assertEquals(FaceEyeStatus.HAIR, FaceSegmentRules.eyes(lid(box(hair = .05), box(hair = .12))))
        assertEquals(FaceEyeStatus.HAIR, FaceSegmentRules.eyes(lid(box(hair = .17), box(hair = .29))))
        // hood_user_padded: fringe reaches the right lid
        assertEquals(FaceEyeStatus.HAIR, FaceSegmentRules.eyes(lid(skin, box(hair = .14))))
    }

    @Test fun clearLidsPass() {
        // Hair up, glasses, and 34 replay photos (brows, frames, hijab edges) all read 0.00.
        assertEquals(FaceEyeStatus.READY, FaceSegmentRules.eyes(lid(skin, skin)))
        assertEquals(FaceEyeStatus.READY, FaceSegmentRules.eyes(lid(box(hair = .049), box(acc = .2))))
        // Older measurements without lid boxes keep the eye-core rule only.
        assertEquals(FaceEyeStatus.READY, FaceSegmentRules.eyes(m()))
        assertEquals(true, lid(box(hair = .9), skin).describe().contains("lidL=0.000,0.900"))
    }

    private fun both(l: Double?, r: Double?) = FaceSegmentMeasure(skin, skin, skin, skin, skin, skin, skin, skin, skin, skin, skin, l, r)

    @Test fun hairModelAloneCanRejectALid() {
        // Hair Segmenter sees the fringe on the lid while SelfieMulticlass lid bands read 0.
        assertEquals(FaceEyeStatus.HAIR, FaceSegmentRules.eyes(both(0.0, .22)))
        assertEquals(FaceEyeStatus.HAIR, FaceSegmentRules.eyes(both(.05, 0.0)))
    }

    @Test fun hairModelClearOrUnavailableDoesNotReject() {
        // Live and replay good photos read 0 on both models.
        assertEquals(FaceEyeStatus.READY, FaceSegmentRules.eyes(both(0.0, .049)))
        assertEquals(FaceEyeStatus.READY, FaceSegmentRules.eyes(both(null, null)))
    }

    @Test fun maskStillLowerFace() {
        // Live 3539a7a5: mouth face skin 0.00, nose 0.39.
        assertEquals(FaceHairIssue.LOWER_FACE, FaceSegmentRules.issue(m(
            nose = doubleArrayOf(0.0, 0.0, 0.0, .39, .275, .335), mouth = box(cloth = .997))))
    }
}
