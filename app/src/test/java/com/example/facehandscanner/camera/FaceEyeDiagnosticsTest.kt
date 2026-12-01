package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceEyeDiagnosticsTest {
    private fun evidence() = FaceFeatureEvidence(0f,0f,0f,true,true,true,true,.9f,.9f)
    private fun trace(lines: MutableList<String>) = checkNotNull(FacePoseCaptureTrace.create(true,7) { lines += it })
    private fun eyes(): FaceEyeRegions = checkNotNull(FaceEyeRegions.create(
        FaceEyePoint(180f,256f),FaceEyePoint(330f,256f),FacePixelRegion(0,0,512,512),FacePixelRegion(0,0,512,512)))

    @Test fun mlkitMissingInvalidAndBelowThresholdRemainDistinctAndBlocked() {
        for((value,state) in listOf(null to "MISSING",Float.NaN to "NON_FINITE",Float.POSITIVE_INFINITY to "NON_FINITE",
            -0.1f to "OUT_OF_RANGE",1.1f to "OUT_OF_RANGE",.499f to "BELOW_OPEN_THRESHOLD")) {
            for(left in listOf(true,false)) {
                val e=if(left) evidence().copy(leftEyeOpen=value) else evidence().copy(rightEyeOpen=value)
                val lines=mutableListOf<String>();FaceEyeDiagnostics.mlkit(trace(lines),e)
                assertEquals(FaceFeatureStatus.EYES_UNAVAILABLE,FaceCaptureRules.featureStatus(e))
                assertTrue(lines.single().contains("${if(left) "left" else "right"}State=$state"))
                assertTrue(lines.single().contains("closedEyeClaim=false"))
            }
        }
        assertEquals(FaceFeatureStatus.EYES_UNAVAILABLE,FaceCaptureRules.featureStatus(evidence().copy(eyesAvailable=false)))
        assertEquals(FaceFeatureStatus.READY,FaceCaptureRules.featureStatus(evidence().copy(leftEyeOpen=.5f,rightEyeOpen=.5f)))
    }

    @Test fun parserReadyDoesNotOverrideUnavailableMlkitAndBothOutcomesKeepCaptureId() {
        for(e in listOf(evidence(),evidence().copy(rightEyeOpen=null))) {
            val lines=mutableListOf<String>();val t=trace(lines)
            FaceEyeDiagnostics.mlkit(t,e)
            val feature=FaceCaptureRules.featureStatus(e)
            val reason=FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,FaceEyeStatus.READY,feature)
            FaceEyeDiagnostics.decision(t,feature,FaceEyeStatus.READY,reason)
            assertEquals(if(e.rightEyeOpen==null) "FEATURE_EYES_UNAVAILABLE" else null,reason?.code)
            assertTrue(lines.all { it.contains("capture=${t.captureId}") })
            assertTrue(lines.last().contains("finalRule=${reason?.code ?: "PHOTO_READY"}"))
            assertTrue(lines.last().contains("featureFallback=none"))
        }
    }

    @Test fun unknownSpatialEvidenceKeepsItsOwnRejectionPriority() {
        val feature=FaceFeatureStatus.EYES_UNAVAILABLE
        assertEquals("EYE_UNKNOWN",FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,null,feature)?.code)
        assertEquals("EYE_HAIR",FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,FaceEyeStatus.HAIR,feature)?.code)
        val lines=mutableListOf<String>();FaceEyeDiagnostics.mlkit(trace(lines),null)
        assertTrue(lines.single().contains("evidenceMissing=true"))
        assertTrue(lines.single().contains("featureStatus=UNKNOWN"))
    }

    @Test fun parserReportsBothEyeCoresWithoutChangingClassification() {
        val e=eyes();val portrait=FacePixelRegion(0,0,512,512);val labels=ByteArray(512*512){4}
        val lines=mutableListOf<String>();val t=trace(lines)
        assertEquals(FaceEyeQuality.visibility(labels,portrait,e),FaceEyeQuality.visibility(labels,portrait,e,false,t))
        assertEquals(2,lines.count { it.contains("stage=eye_parser ") })
        assertTrue(lines.any { it.contains("landmark=MLKIT_LEFT") && it.contains("eyeRatio=1.0") })
        assertTrue(lines.any { it.contains("landmark=MLKIT_RIGHT") && it.contains("status=READY") })
        for(y in 0 until 512) for(x in 0 until 512)
            if(e.contains(e.first,x+.5f,y+.5f,true)) labels[y*512+x]=17
        lines.clear()
        assertEquals(FaceEyeStatus.HAIR,FaceEyeQuality.visibility(labels,portrait,e,false,t))
        assertTrue(lines.single().contains("nextEye=NOT_EVALUATED_EARLY_RETURN"))
        assertTrue(lines.single().contains("hairRatio=1.0"))
    }

    @Test fun exposureAndGlassesFallbackKeepExistingOutcomesWithTrace() {
        val e=eyes();val portrait=FacePixelRegion(0,0,512,512)
        val source=object: FacePixelSource {
            override val width=512;override val height=512
            override fun rgb(x: Int,y: Int)=0x606060
        }
        val lines=mutableListOf<String>();val t=trace(lines)
        assertEquals(FaceEyeQuality.exposure(source,e,110f),FaceEyeQuality.exposure(source,e,110f,t))
        assertEquals(2,lines.count { it.contains("stage=eye_exposure ") && it.contains("status=READY") })
        val lenses=ByteArray(512*512){6}
        assertEquals(FaceEyeStatus.UNCLEAR,FaceEyeQuality.visibility(lenses,portrait,e,false,t))
        assertEquals(FaceEyeStatus.READY,FaceEyeQuality.visibility(lenses,portrait,e,true,t))
        assertEquals(FaceEyeStatus.UNKNOWN,FaceEyeQuality.visibility(ByteArray(0),portrait,e,false,t))
    }

    @Test fun disabledOrFailedLoggingCannotAuthorizeOrRejectAnImage() {
        val e=eyes();val labels=ByteArray(512*512){4};val portrait=FacePixelRegion(0,0,512,512)
        val disabled=FacePoseCaptureTrace.create(false,7) { fail("release log") }
        FaceEyeDiagnostics.mlkit(disabled,evidence())
        assertNull(disabled)
        val broken=FacePoseCaptureTrace.create(true,7) { throw IllegalStateException("sink unavailable") }
        FaceEyeDiagnostics.mlkit(broken,evidence().copy(leftEyeOpen=null))
        assertEquals(FaceEyeStatus.READY,FaceEyeQuality.visibility(labels,portrait,e,false,broken))
        FaceEyeDiagnostics.decision(broken,FaceFeatureStatus.READY,FaceEyeStatus.READY,null)
    }
}
