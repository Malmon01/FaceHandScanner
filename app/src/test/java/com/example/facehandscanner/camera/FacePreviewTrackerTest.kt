package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FacePreviewTrackerTest {
    private fun box(l: Int, t: Int, r: Int, b: Int) = FaceBox(l.toFloat(), t.toFloat(), r.toFloat(), b.toFloat())

    @Test fun samePersonMovingKeepsTheId() {
        val t = FacePreviewTracker()
        val a = t.update(box(100, 200, 300, 420), 1000)
        assertEquals(a, t.update(box(110, 205, 312, 428), 1150))
        assertEquals(a, t.update(box(125, 210, 330, 440), 1300))
    }

    @Test fun jumpGapOrNoFaceGivesANewId() {
        val t = FacePreviewTracker()
        val a = t.update(box(100, 200, 300, 420), 1000)
        val b = t.update(box(320, 220, 460, 380), 1100) // another place: IoU 0
        assertNotEquals(a, b)
        val c = t.update(box(320, 220, 460, 380), 1100 + FacePreviewTracker.MAX_GAP_MS + 1) // long gap
        assertNotEquals(b, c)
        assertNull(t.update(null, 2000))
    }
}
