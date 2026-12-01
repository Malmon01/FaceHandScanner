package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceInspectionTrackerTest {
    private val clear = FaceAccessoryCheck(FaceAccessoryStatus.CLEAR)
    private fun frame(at: Long, id: Int? = 1) = FaceInspectionFrame(at, 480, 640, id, .5f, .5f, .5f, .6f, 0f, 0f, 0f)
    private fun start(t: FaceInspectionTracker, at: Long = 1000): FaceInspectionTracker.Ticket {
        t.observe(frame(at), at); return checkNotNull(t.reserve(at))
    }
    private fun maintain(t: FaceInspectionTracker, until: Long) {
        for (at in 1100L..until step 100L) t.observe(frame(at), at)
    }
    @Test fun slowInferenceDoesNotAgeTheCurrentFastPoseFrame() {
        val t = FaceInspectionTracker(); val ticket = start(t)
        maintain(t, 3000)
        assertTrue(t.complete(ticket, clear, 3000))
        assertEquals(1000L, ticket.sourceAt) // never relabel old pixels as a new frame
        assertEquals(FaceAccessoryStatus.CLEAR, t.current(3000).status)
    }
    @Test fun missingOrChangedPersonCannotReuseACompletedOrRunningCheck() {
        for (kind in 0..2) {
            val t = FaceInspectionTracker(); val ticket = start(t)
            t.observe(if (kind == 0) null else frame(1200, if (kind == 1) 2 else null), 1200)
            assertFalse(t.complete(ticket, clear, 1200))
            assertEquals(FaceAccessoryStatus.PENDING, t.current(1200).status)
        }
    }
    @Test fun movementPoseResolutionAndFrameGapsInvalidateTheTicket() {
        val changed = listOf(frame(1200).copy(centerX=.54f), frame(1200).copy(faceWidth=.55f),
            frame(1200).copy(yaw=6f), frame(1200).copy(pitch=11f), frame(1200).copy(width=640), frame(1900))
        for (next in changed) {
            val t = FaceInspectionTracker(); val ticket = start(t)
            t.observe(next, next.at)
            assertFalse(t.complete(ticket, clear, next.at))
        }
    }
    @Test fun cachedResultHasABoundedAgeAndCannotOutliveFreshFaceFrames() {
        val t = FaceInspectionTracker(); val ticket = start(t); maintain(t, 2000)
        assertTrue(t.complete(ticket, clear, 2000))
        maintain(t, 3500)
        assertEquals(FaceAccessoryStatus.CLEAR, t.current(3500).status)
        t.observe(frame(3600), 3600)
        assertEquals(FaceAccessoryStatus.PENDING, t.current(3600).status) // completion is >1500ms old
        val stopped = FaceInspectionTracker(); val running = start(stopped); maintain(stopped, 2000)
        assertTrue(stopped.complete(running, clear, 2000))
        assertEquals(FaceAccessoryStatus.PENDING, stopped.current(2801).status) // no new fast frames
    }
    @Test fun aVerySlowCheckCanNeverReturnClearEvenWithContinuousTracking() {
        val t = FaceInspectionTracker(); val ticket = start(t); maintain(t, 6100)
        assertTrue(t.complete(ticket, clear, 6100))
        assertEquals(FaceAccessoryStatus.SLOW, t.current(6100).status)
    }
    @Test fun resetDoesNotAllowAnUnboundedQueueAndOldWorkerCannotOverwriteNewState() {
        val t = FaceInspectionTracker(); val old = start(t)
        t.reset(); t.observe(frame(1200), 1200)
        assertNull(t.reserve(1200))
        assertFalse(t.complete(old, clear, 1200))
        val fresh = checkNotNull(t.reserve(1200))
        assertFalse(t.complete(old, clear, 1200))
        assertTrue(t.complete(fresh, FaceAccessoryCheck(FaceAccessoryStatus.HAT), 1200))
        assertEquals(FaceAccessoryStatus.HAT, t.current(1200).status)
    }
    @Test fun duplicateOrOldFrameCannotExtendAResultOrReplaceCurrentIdentity() {
        val t = FaceInspectionTracker(); val ticket = start(t); t.observe(frame(1200), 1200)
        assertTrue(t.complete(ticket, clear, 1200))
        t.observe(frame(1000, 2), 1300)
        assertEquals(FaceAccessoryStatus.CLEAR, t.current(1300).status)
        assertEquals(FaceAccessoryStatus.PENDING, t.current(2100).status)
    }
    @Test fun totalSourceAgeIsBoundedEvenIfCompletionWasRecent() {
        val t = FaceInspectionTracker(); val ticket = start(t); maintain(t, 5500)
        assertTrue(t.complete(ticket, clear, 5500))
        maintain(t, 6100)
        assertEquals(FaceAccessoryStatus.PENDING, t.current(6100).status)
    }
    @Test fun staleOrInvalidGeometryCannotStartAnInspection() {
        val t = FaceInspectionTracker()
        for (f in listOf(frame(1000), frame(2000).copy(centerX=Float.NaN), frame(2000).copy(faceHeight=0f))) {
            t.observe(f, 2000); assertNull(t.reserve(2000))
        }
    }
}
