package com.example.facehandscanner.camera
import org.junit.Assert.*
import org.junit.Test
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Measurement

class FaceOccBoundaryEvidenceTest {
    private fun m(n:Int,h:Int)=Measurement("cheek_image_left_patch/edge",n,h)
    @Test fun bothNonClearBandsRequireCompleteDepthEvidence() {
        assertEquals(m(900,9),FaceOccBoundaryEvidence.resolve(m(1000,20),m(900,9)))
        assertEquals(m(900,10),FaceOccBoundaryEvidence.resolve(m(1000,20),m(900,10)))
        assertEquals(m(900,0),FaceOccBoundaryEvidence.resolve(m(1000,50),m(900,0)))
        assertEquals(m(1000,10),FaceOccBoundaryEvidence.resolve(m(1000,10),m(900,0)))
    }
    @Test fun deepOcclusionAndUncertaintyRemainBlockedBeforeSave() {
        for (deep in listOf(m(900,45),m(900,10),m(0,0))) {
            val effective=FaceOccBoundaryEvidence.resolve(m(1000,100),deep)
            val decision=FaceOccCheekGeometry.regionAssessment(effective)
            assertEquals(if(deep.nonvisible==45) FaceOccRules.State.OCCLUDED else FaceOccRules.State.UNAVAILABLE,decision.state)
            var saved=false
            assertThrows(FacePhotoRejected::class.java) {
                FaceOccJpegGate.verifyThenSave(FaceSavePermit(), { decision }, { saved=true })
            }
            assertFalse(saved)
        }
    }
    @Test fun absentInvalidOrInconsistentEvidenceCannotClear() {
        for(d in listOf(m(0,0),m(63,0),m(1001,0),m(900,21),m(990,0),m(900,-1)))
            assertEquals(0,FaceOccBoundaryEvidence.resolve(m(1000,20),d).samples)
    }
    @Test fun cancelledOrInvalidMaskCannotReachSaveContinuation() {
        val permit=FaceSavePermit()
        var saved=false
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            FaceOccJpegGate.verifyThenSave(permit, {
                permit.cancel();permit.requireActive()
                FaceOccRules.Decision(FaceOccRules.State.CLEAR,"unreachable")
            }, { saved=true })
        }
        assertFalse(saved)
        assertThrows(FacePhotoRejected::class.java) {
            FaceOccJpegGate.verifyThenSave(FaceSavePermit(), {
                FaceOccBoundaryEvidence.adjust(emptyList(),FloatArray(65536){Float.NaN},
                    com.example.facehandscanner.camera.FaceOccShadowGeometry.Alignment(1.0,0.0,0.0),emptyList(),
                    FaceOccCheekGeometry.Outline(emptyList(),emptyList(),emptyList(),emptyList()),256,256)
                FaceOccRules.Decision(FaceOccRules.State.CLEAR,"unreachable")
            }, { saved=true })
        }
        assertFalse(saved)
    }
}
