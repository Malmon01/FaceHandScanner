package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.util.Properties
import java.util.concurrent.CancellationException

internal class FaceOccJpegGateTest {
    @get:Rule val temp=TemporaryFolder()
    private val evidence=Properties().apply {
        checkNotNull(FaceOccJpegGateTest::class.java.getResourceAsStream("/faceocc_gate_evidence.properties")).use { load(it) }
    }
    private fun rows(key: String)=checkNotNull(evidence.getProperty(key+".regions")).split('|').map {
        val (name,samples,hidden)=it.split(':');FaceOccRules.Region(name,samples.toInt(),hidden.toInt())
    }
    private fun clearRows()=FaceOccRules.limits.keys.map { FaceOccRules.Region(it,10000,0) }
    private fun clear()=FaceOccRules.assess(clearRows())

    @Test fun pairedMobileNormalAndBothKindsOfOcclusionAreClassified() {
        assertEquals(FaceOccRules.State.CLEAR,FaceOccRules.assess(rows("real.normal")).state)
        for(name in listOf("cheek","finger")) {
            val d=FaceOccRules.assess(rows("real."+name))
            assertEquals(name,FaceOccRules.State.OCCLUDED,d.state)
            assertEquals("cheek_image_left_patch",d.region)
        }
    }
    @Test fun allRegionalBoundariesAndUncertainBandsAreExplicit() {
        for((name,limits) in FaceOccRules.limits) {
            val low=Math.round(limits.clearMax*10000).toInt();val high=Math.round(limits.occludedMin*10000).toInt()
            fun result(n: Int)=FaceOccRules.assess(clearRows().map { if(it.name==name) it.copy(nonvisible=n) else it }).state
            assertEquals(name,FaceOccRules.State.CLEAR,result(low-1));assertEquals(name,FaceOccRules.State.CLEAR,result(low))
            assertEquals(name,FaceOccRules.State.UNAVAILABLE,result(low+1))
            assertEquals(name,FaceOccRules.State.UNAVAILABLE,result(high-1))
            assertEquals(name,FaceOccRules.State.OCCLUDED,result(high));assertEquals(name,FaceOccRules.State.OCCLUDED,result(high+1))
        }
    }
    @Test fun missingDuplicateUnknownOrInvalidCountsAreNotClear() {
        val r=clearRows()
        val bad=listOf(emptyList(),r.dropLast(1),r.dropLast(1)+r.first(),r.dropLast(1)+r.last().copy(name="jaw"),
            r.dropLast(1)+r.last().copy(samples=0),r.dropLast(1)+r.last().copy(samples=63),
            r.dropLast(1)+r.last().copy(samples=65537),r.dropLast(1)+r.last().copy(nonvisible=-1),
            r.dropLast(1)+r.last().copy(nonvisible=10001))
        bad.forEach { assertEquals(FaceOccRules.State.UNAVAILABLE,FaceOccRules.assess(it).state) }
        assertEquals(FaceOccRules.State.CLEAR,FaceOccRules.regionState(r.first().copy(samples=64)))
    }
    @Test fun priorNoHandAndNearHandAvailablePatchesRemainClearWithoutInventingCheeks() {
        for(name in listOf("normal_glasses","synthetic_near_no_occlusion")) {
            val r=rows("legacy."+name)
            r.forEach { assertEquals(name+it.name,FaceOccRules.State.CLEAR,FaceOccRules.regionState(it)) }
            assertEquals(FaceOccRules.State.UNAVAILABLE,FaceOccRules.assess(r).state)
        }
    }
    @Test fun cachedEyeNoseMouthAndPartialHandPositivesRetainLocalSignal() {
        val selected=mapOf("synthetic_eyes" to "eye_image_left_core","synthetic_nose" to "nose_bridge_base_patch",
            "synthetic_mouth" to "mouth_corner_patch","synthetic_partial_hand" to "eye_image_right_core")
        for((name,region) in selected) assertEquals(name,FaceOccRules.State.OCCLUDED,
            FaceOccRules.regionState(rows("legacy."+name).single { it.name==region }))
        val legacyNames=evidence.stringPropertyNames().filter { it.startsWith("legacy.") }
        assertEquals(12,legacyNames.size)
        legacyNames.forEach { assertEquals(FaceOccRules.State.UNAVAILABLE,FaceOccRules.assess(rows(it.removeSuffix(".regions"))).state) }
    }
    @Test fun pairedRejectedAndUnavailableRequestsNeverEnterActualCommit() {
        for(decision in listOf(FaceOccRules.assess(rows("real.cheek")),FaceOccRules.assess(rows("real.finger")),
            FaceOccRules.unavailable("inference_error"),FaceOccRules.assess(clearRows().dropLast(1)))) {
            val root=temp.newFolder();val permit=FaceSavePermit();var saveCalls=0
            val error=assertThrows(FacePhotoRejected::class.java) {
                FaceOccJpegGate.verifyThenSave(permit,{decision}) {
                    saveCalls++;FaceCaptureFiles.commit(root,permit) { _,file -> file.writeBytes(byteArrayOf(1,2,3)) }
                }
            }
            assertEquals(0,saveCalls);assertFalse(root.walkTopDown().any { it.isFile })
            assertEquals(if(decision.state==FaceOccRules.State.OCCLUDED) FaceOccRules.OCCLUDED_MESSAGE else FaceOccRules.UNAVAILABLE_MESSAGE,error.message)
        }
    }
    @Test fun inferenceFailureDoesNotFallBackToClearOrReachCommit() {
        val root=temp.newFolder();val permit=FaceSavePermit();var called=false
        val error=assertThrows(FacePhotoRejected::class.java) {
            FaceOccJpegGate.verifyThenSave(permit,{throw IllegalStateException("model error")}) {
                called=true;FaceCaptureFiles.commit(root,permit) { _,file -> file.writeBytes(byteArrayOf(1)) }
            }
        }
        assertFalse(called);assertEquals(FaceOccRules.UNAVAILABLE_MESSAGE,error.message)
        assertFalse(root.walkTopDown().any { it.isFile })
    }
    @Test fun normalRunsAssessmentOnceAndReachesActualCommitOnce() {
        val root=temp.newFolder();val permit=FaceSavePermit();var assessments=0;var writes=0
        val saved=FaceOccJpegGate.verifyThenSave(permit,{assessments++;FaceOccRules.assess(rows("real.normal"))}) {
            FaceCaptureFiles.commit(root,permit) { _,file -> writes++;file.writeBytes(byteArrayOf(1,2,3)) }
        }
        assertEquals(1,assessments);assertEquals(1,writes);assertTrue(saved.face.isFile)
    }
    @Test fun cancelledBeforeOrDuringAssessmentNeverCallsSave() {
        for(before in listOf(true,false)) {
            val root=temp.newFolder();val permit=FaceSavePermit();var calls=0
            if(before) permit.cancel()
            assertThrows(CancellationException::class.java) {
                FaceOccJpegGate.verifyThenSave(permit,{permit.cancel();clear()}) {
                    calls++;FaceCaptureFiles.commit(root,permit) { _,file -> file.writeBytes(byteArrayOf(1)) }
                }
            }
            assertEquals(0,calls);assertFalse(root.walkTopDown().any { it.isFile })
        }
    }
    @Test fun thrownCancellationIsNotConvertedIntoQualityFailure() {
        var called=false
        assertThrows(CancellationException::class.java) {
            FaceOccJpegGate.verifyThenSave(FaceSavePermit(),{throw CancellationException()}) {called=true}
        }
        assertFalse(called)
    }
    @Test fun cancelDuringActualCommitRemovesUncommittedImage() {
        val root=temp.newFolder();val permit=FaceSavePermit()
        assertThrows(CancellationException::class.java) {
            FaceOccJpegGate.verifyThenSave(permit,{clear()}) {
                FaceCaptureFiles.commit(root,permit) { _,file -> file.writeBytes(byteArrayOf(1,2));permit.cancel() }
            }
        }
        assertFalse(root.walkTopDown().any { it.isFile })
    }
    @Test fun clearDoesNotSwallowExistingSaveOrQualityFailure() {
        val error=assertThrows(FacePhotoRejected::class.java) {
            FaceOccJpegGate.verifyThenSave(FaceSavePermit(),{clear()}) {throw FacePhotoRejected("existing quality failure")}
        }
        assertEquals("existing quality failure",error.message)
    }
}
