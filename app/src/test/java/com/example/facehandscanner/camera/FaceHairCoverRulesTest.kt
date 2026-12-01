package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceHairCoverRulesTest {
    private fun vis(nose: Double=.6, mouth: Double=.34, cheekCoverL: Double=0.0, cheekCoverR: Double=0.0,
                    jawCoverL: Double=0.0, jawCoverR: Double=0.0) =
        FaceVisibility(nose,mouth,.8,.8,cheekCoverL,cheekCoverR,.5,.5,.8,jawCoverL,jawCoverR)

    // Values from the device replay of 2026-11-13 (build/head-cover-20261113/replay-measure.json).
    @Test fun hijabAndHoodWithAVisibleFacePass() {
        assertNull(FaceVisibilityRules.issue(vis(.591,.317,.120,.095)))   // black hijab, formerly HEAD_COVER_HOOD
        assertNull(FaceVisibilityRules.issue(vis(.455,.150)))             // white hijab and clear glasses
        assertNull(FaceVisibilityRules.issue(vis(.687,.356,.139,.023,.201,.038)))   // the user's hood
        assertNull(FaceVisibilityRules.issue(vis(.629,.356,0.0,.037)))    // bare head
    }
    @Test fun coveredNoseOrMouthAsksToUncoverThem() {
        assertEquals(FaceHairIssue.LOWER_FACE,FaceVisibilityRules.issue(vis(nose=.1)))
        assertEquals(FaceHairIssue.LOWER_FACE,FaceVisibilityRules.issue(vis(mouth=.02)))
    }
    @Test fun coverOverACheekOrJawAsksToAdjustIt() {
        assertEquals(FaceHairIssue.OUTLINE,FaceVisibilityRules.issue(vis(cheekCoverL=.6)))
        assertEquals(FaceHairIssue.OUTLINE,FaceVisibilityRules.issue(vis(jawCoverR=.5)))
        assertNull(FaceVisibilityRules.issue(vis(cheekCoverL=.45,jawCoverR=.35)))
        assertEquals(FaceHairIssue.OUTLINE,FaceVisibilityRules.issue(vis(.578,.308,.014,.955,.091,.465))) // fabric drawn over a hijab cheek
    }
    @Test fun measureAccountsForTheStretchedPortrait() {
        val size=100
        val labels=ByteArray(size*size)
        fun fill(x0: Int,y0: Int,x1: Int,y1: Int,v: Int) { for(y in y0 until y1) for(x in x0 until x1) labels[y*size+x]=v.toByte() }
        // Portrait 720x1000 stretched to 100x100: rows are 0.72 of a column, so the face below the eyes is shorter.
        fill(20,20,80,90,1)                // skin
        fill(45,45,55,58,10)               // nose
        fill(40,60,60,66,12)               // lips
        fill(15,45,38,75,17)               // hair over the left cheek and jaw
        val v=checkNotNull(FaceVisibilityRules.measure(labels,size,40.0 to 40.0,60.0 to 40.0,.72))
        assertTrue(v.nose>.2); assertTrue(v.mouth>.08)
        assertTrue(v.cheekCoverLeft>.45); assertEquals(0.0,v.cheekCoverRight,1e-9)
        assertEquals(FaceHairIssue.OUTLINE,FaceVisibilityRules.issue(v))
        assertNull(FaceVisibilityRules.measure(labels,size,40.0 to 40.0,41.0 to 40.0,.72))
        assertNull(FaceVisibilityRules.measure(labels,size,40.0 to 40.0,60.0 to 40.0,0.0))
    }
    @Test fun hairMeasurementsStayAvailableForDiagnostics() {
        val size=100
        val labels=ByteArray(size*size)
        fun fill(x0: Int,y0: Int,x1: Int,y1: Int,v: Int) { for(y in y0 until y1) for(x in x0 until x1) labels[y*size+x]=v.toByte() }
        fill(0,0,size,size,17); fill(30,30,70,80,1)
        val c=checkNotNull(FaceHairCoverRules.measure(labels,size,40.0 to 50.0,60.0 to 50.0))
        assertEquals(0,c.earPixels); assertEquals(1.0,c.hairBottom,1e-9)
    }
    @Test fun eyesAreJudgedBeforeWhatACoverHides() {
        fun code(eye: FaceEyeStatus,hair: FaceHairIssue?)=FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,eye,
            FaceFeatureStatus.READY,hair=hair)?.code
        assertEquals("EYE_HAIR",code(FaceEyeStatus.HAIR,FaceHairIssue.OUTLINE))
        assertEquals("FACE_OUTLINE_COVERED",code(FaceEyeStatus.READY,FaceHairIssue.OUTLINE))
        assertEquals("LOWER_FACE_COVERED",code(FaceEyeStatus.READY,FaceHairIssue.LOWER_FACE))
        assertEquals("FACE_VISIBILITY_UNKNOWN",code(FaceEyeStatus.READY,FaceHairIssue.UNMEASURED))
        assertNull(code(FaceEyeStatus.READY,null))
    }
}
