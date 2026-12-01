package com.example.facehandscanner.camera

import android.content.ContextWrapper
import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** Validates evidence IO/JSON in an isolated cache with simulated gate metadata, not model accuracy. */
class FaceEyeEvidenceDeviceTest {
    @Test fun handRecorderKeepsOneExactJpegInAnIsolatedNamespace() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val sandbox=File(instrumentation.targetContext.cacheDir,"hand_evidence_test_${UUID.randomUUID()}")
        check(sandbox.mkdirs())
        val context=object:ContextWrapper(instrumentation.targetContext) { override fun getCacheDir()=sandbox }
        try {
            val bytes=instrumentation.context.assets.open("faceocc_overlay/normal57.jpg").use { it.readBytes() }
            val expected=bytes.copyOf()
            val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
            val captured=FaceCapturedJpeg(bytes,bounds.outWidth,bounds.outHeight,0,
                FacePixelRegion(0,0,bounds.outWidth,bounds.outHeight))
            val trace=checkNotNull(FacePoseCaptureTrace.create(true,2) {})
            FaceHandCaptureEvidence.record(context,captured,trace)
            assertTrue(sandbox.list()!!.isEmpty())
            val marker=File(sandbox,"face_hand_evidence/arm").apply { checkNotNull(parentFile).mkdirs();writeText("one-shot") }
            FaceHandCaptureEvidence.record(context,captured,trace)
            assertFalse(marker.exists())
            assertArrayEquals(expected,File(sandbox,"face_hand_evidence/latest/capture.jpg").readBytes())
            val report=JSONObject(File(sandbox,"face_hand_evidence/latest/result.json").readText())
            val sha=MessageDigest.getInstance("SHA-256").digest(expected).joinToString("") { "%02x".format(it.toInt() and 255) }
            assertEquals(sha,report.getString("inputSha256"));assertEquals(trace.captureId,report.getString("captureId"))
            assertFalse(File(sandbox,"face_eye_evidence").exists())
            assertArrayEquals(expected,bytes)
        } finally { sandbox.deleteRecursively() }
    }
    @Test fun writesOneExactJpegOnlyWhenExplicitlyArmed() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val sandbox=File(instrumentation.targetContext.cacheDir,"eye_evidence_test_${UUID.randomUUID()}")
        check(sandbox.mkdirs())
        val context=object: ContextWrapper(instrumentation.targetContext) {
            override fun getCacheDir()=sandbox
        }
        try {
            val bytes=instrumentation.context.assets.open("faceocc_overlay/eyes_closed_real.jpg").use { it.readBytes() }
            val expected=bytes.copyOf()
            val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
            val jpeg=FaceCapturedJpeg(bytes,bounds.outWidth,bounds.outHeight,0,
                FacePixelRegion(0,0,bounds.outWidth,bounds.outHeight),receivedAtMs=1234)
            val trace=checkNotNull(FacePoseCaptureTrace.create(true,1) {})
            val accessory=FaceAccessoryCheck(FaceAccessoryStatus.CLEAR,eyes=FaceEyeStatus.READY,
                leftEyeOpenAttribute=.99f,rightEyeOpenAttribute=.99f)
            val rejected=FaceRejectionReason("FEATURE_EYES_UNAVAILABLE","simulated gate metadata")
            FaceEyeCaptureEvidence.record(context,jpeg,trace,accessory,rejected,.9f,.01f,null)
            assertTrue(sandbox.list()!!.isEmpty())
            val marker=File(sandbox,"face_eye_evidence/arm").apply { checkNotNull(parentFile).mkdirs();writeText("one-shot") }
            FaceEyeCaptureEvidence.record(context,jpeg,trace,accessory,null,.9f,.9f,null)
            assertTrue(marker.isFile)
            FaceEyeCaptureEvidence.record(context,jpeg,trace,accessory,rejected,.9f,.01f,null)
            assertFalse(marker.exists())
            val latest=File(sandbox,"face_eye_evidence/latest")
            assertArrayEquals(expected,File(latest,"capture.jpg").readBytes())
            assertArrayEquals(expected,bytes)
            val metadata=JSONObject(File(latest,"result.json").readText())
            val sha=MessageDigest.getInstance("SHA-256").digest(expected).joinToString("") { "%02x".format(it.toInt() and 255) }
            assertEquals(sha,metadata.getString("inputSha256"))
            assertEquals(trace.captureId,metadata.getString("captureId"))
            assertEquals("FEATURE_EYES_UNAVAILABLE",metadata.getString("rejectionCode"))
            val original=File(latest,"result.json").readText()
            FaceEyeCaptureEvidence.record(context,jpeg,trace,accessory,rejected,.8f,.02f,null)
            assertEquals(original,File(latest,"result.json").readText())
        } finally { sandbox.deleteRecursively() }
    }
}
