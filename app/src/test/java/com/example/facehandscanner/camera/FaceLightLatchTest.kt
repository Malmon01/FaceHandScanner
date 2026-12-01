package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class FaceLightLatchTest {
    private val B = FaceLightingStatus.BACKLIT
    private val R = FaceLightingStatus.READY

    @Test fun readyWithoutBacklightStaysReady() { assertEquals(R, FaceLightLatch().update(R, 1000L)) }
    @Test fun flickerHoldsBacklit() {
        val l = FaceLightLatch()
        assertEquals(B, l.update(B, 0L)); assertEquals(B, l.update(R, 300L)); assertEquals(B, l.update(B, 600L))
        assertEquals(B, l.update(R, 2000L)); assertEquals(R, l.update(R, 2100L))
    }
    @Test fun otherStatusesPassThrough() {
        val l = FaceLightLatch(); l.update(B, 0L)
        assertEquals(FaceLightingStatus.TOO_DARK, l.update(FaceLightingStatus.TOO_DARK, 100L))
        assertEquals(FaceLightingStatus.UNKNOWN, l.update(FaceLightingStatus.UNKNOWN, 200L))
    }
    @Test fun resetClears() { val l = FaceLightLatch(); l.update(B, 0L); l.reset(); assertEquals(R, l.update(R, 100L)) }
}
