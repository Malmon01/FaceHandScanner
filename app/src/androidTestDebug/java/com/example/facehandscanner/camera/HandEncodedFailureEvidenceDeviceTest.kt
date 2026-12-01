package com.example.facehandscanner.camera

import android.content.ContextWrapper
import android.graphics.PointF
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class HandEncodedFailureEvidenceDeviceTest {
    @Test fun recordsExactRejectedJpegOnceWithoutConsumingOnSuccess() {
        val target=InstrumentationRegistry.getInstrumentation().targetContext
        val isolated=File(target.cacheDir,"hand_encoded_evidence_test").apply {check(isDirectory||mkdirs())}
        val context=object: ContextWrapper(target) {override fun getCacheDir()=isolated}
        val jpeg=File(target.cacheDir,"hand_edge_replay/hand.jpg")
        assertTrue(jpeg.isFile)
        val frame=HandFrameResult(handCount=1,imageWidth=640,imageHeight=480,
            handSides=listOf(HandSide.RIGHT),handPoses=listOf(HandPose.OPEN),handFacings=listOf(HandFacing.PALM),
            palmTiltDegrees=listOf(10f),handPoints=listOf((0..20).map {PointF(100f+it*5,100f+it*6)}))
        val passed=HandCaptureVerification(frame,HandCaptureStatus.PASSED_HAND_CHECKS)
        val failed=passed.copy(status=HandCaptureStatus.QUALITY_UNCERTAIN,checkStage="image_quality",qualityDetail="test only")
        val root=File(isolated,"hand_encoded_failure").apply {check(isDirectory||mkdirs())}
        val arm=File(root,"arm").apply {writeText("")}
        assertFalse(HandEncodedFailureEvidence.record(context,jpeg,frame,passed))
        assertTrue(arm.isFile)
        assertTrue(HandEncodedFailureEvidence.record(context,jpeg,frame,failed))
        assertFalse(arm.exists())
        assertArrayEquals(jpeg.readBytes(),File(root,"latest/capture.jpg").readBytes())
        assertEquals("QUALITY_UNCERTAIN",JSONObject(File(root,"latest/result.json").readText()).getString("status"))
        assertFalse(HandEncodedFailureEvidence.record(context,jpeg,frame,failed))
        arm.writeText("");assertTrue(arm.setLastModified(System.currentTimeMillis()-31*60*1000L))
        assertFalse(HandEncodedFailureEvidence.record(context,jpeg,frame,failed))
        arm.delete()
    }
}
