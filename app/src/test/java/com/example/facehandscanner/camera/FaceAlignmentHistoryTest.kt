package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceAlignmentHistoryTest {
    @Test fun geometrySlackSurvivesPoseAndLightingFailureAtSlowFrameCadence() {
        val h=FaceAlignmentHistory(); h.track(1)
        h.record(true,true,true,1000)
        assertTrue(h.continuingPlacement(1600))
        h.record(true,false,true,1600) // valid size/center; pitch or light is blocked
        assertTrue(h.continuingPlacement(2200))
        assertFalse(h.recentlyQualified(2200)) // geometry does not authorize quality pause
        h.record(true,false,true,2200)
        assertTrue(h.continuingPlacement(2800))
    }
    @Test fun invalidGeometryStaleFramesAndNewPersonCannotKeepTheOldSlack() {
        val h=FaceAlignmentHistory();h.track(1);h.record(true,true,true,1000)
        h.record(false,false,true,1200)
        assertFalse(h.continuingPlacement(1300))
        h.record(true,true,true,1500);h.track(2)
        assertFalse(h.continuingPlacement(1600));assertFalse(h.recentlyQualified(1600))
        h.record(true,true,true,2000);h.record(true,true,false,2100)
        assertFalse(h.continuingPlacement(2200));assertFalse(h.recentlyQualified(2200))
    }
    @Test fun expiryClockReversalAndResetNeverReuseHistory() {
        val h=FaceAlignmentHistory();h.record(true,true,true,1000)
        assertFalse(h.continuingPlacement(999));assertFalse(h.recentlyQualified(1801))
        h.reset();assertFalse(h.continuingPlacement(1100))
    }
}
