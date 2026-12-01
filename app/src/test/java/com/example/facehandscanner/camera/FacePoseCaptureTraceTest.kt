package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FacePoseCaptureTraceTest {
    @Test fun releaseNeverCreatesTraceOrEvaluatesFields() {
        val trace=FacePoseCaptureTrace.create(false,1) { fail("release log") }
        assertNull(trace);trace?.event("jpeg") { error("must not run") }
    }
    @Test fun oneCaptureKeepsIdAcrossShutterJpegAndFinalReason() {
        val lines=mutableListOf<String>()
        val trace=checkNotNull(FacePoseCaptureTrace.create(true,3,lines::add))
        trace.event("shutter") { "pitch=20.24 frame=12" }
        trace.event("jpeg_pose") { "pitch=28.0 rotationApplied=90" }
        trace.event("final") { "outcome=rejected rule=pose" }
        assertEquals(3,lines.size)
        assertTrue(lines.all { it.contains("capture=${trace.captureId} token=3") })
        val other=checkNotNull(FacePoseCaptureTrace.create(true,3) {})
        assertNotEquals(trace.captureId,other.captureId)
    }
    @Test fun failedLoggerOrFieldsCannotEscapeIntoDecision() {
        checkNotNull(FacePoseCaptureTrace.create(true,1) { throw IllegalStateException() }).event("final") { "test" }
        checkNotNull(FacePoseCaptureTrace.create(true,1) {}).event("jpeg") { throw OutOfMemoryError("test") }
    }
}
