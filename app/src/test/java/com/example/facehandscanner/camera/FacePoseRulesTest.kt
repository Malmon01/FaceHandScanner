package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FacePoseRulesTest {
    @Test fun pitchInstructionsCorrectTheSignedMlKitEstimateOnBothCameras() {
        assertEquals("เงยหน้ามากเกินไป กรุณาก้มหน้าลงเล็กน้อย",FacePoseRules.guidance(0f,26f,0f))
        assertEquals("ก้มหน้ามากเกินไป กรุณาเงยหน้าขึ้นเล็กน้อย",FacePoseRules.guidance(0f,-26f,0f))
        assertEquals(FacePoseRules.Status.READY.message,FacePoseRules.guidance(0f,25f,0f))
        assertEquals(FacePoseRules.Status.UNKNOWN.message,FacePoseRules.guidance(0f,Float.NaN,0f))
    }
    @Test fun borderlineMarginCanPauseButCannotPassPhotoQuality() {
        assertTrue(FacePoseRules.isBorderline(26f,26f,26f))
        assertNotEquals(FacePoseRules.Status.READY,FacePoseRules.assess(26f,26f,26f))
        for (e in listOf(Triple(28f,0f,0f),Triple(0f,28f,0f),Triple(0f,0f,28f),Triple(Float.NaN,0f,0f)))
            assertFalse(FacePoseRules.isBorderline(e.first,e.second,e.third))
    }
    @Test fun frontalAndInclusiveBoundariesAreReadyOnBothSides() {
        assertEquals(FacePoseRules.Status.READY, FacePoseRules.assess(0f, 0f, 0f))
        for (sign in listOf(-1, 1)) assertEquals(FacePoseRules.Status.READY,
            FacePoseRules.assess(sign * FacePoseRules.MAX_YAW, sign * FacePoseRules.MAX_PITCH, sign * FacePoseRules.MAX_ROLL))
    }
    @Test fun eachAxisOutsideLimitIsRejectedOnBothSides() {
        for (sign in listOf(-1, 1)) {
            assertEquals(FacePoseRules.Status.YAW, FacePoseRules.assess(sign * (FacePoseRules.MAX_YAW+.01f), 0f, 0f))
            assertEquals(FacePoseRules.Status.PITCH, FacePoseRules.assess(0f, sign * (FacePoseRules.MAX_PITCH+.01f), 0f))
            assertEquals(FacePoseRules.Status.ROLL, FacePoseRules.assess(0f, 0f, sign * (FacePoseRules.MAX_ROLL+.01f)))
        }
    }
    @Test fun nonFiniteEstimatesNeverPass() {
        for (bad in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            assertEquals(FacePoseRules.Status.UNKNOWN, FacePoseRules.assess(bad, 0f, 0f))
            assertEquals(FacePoseRules.Status.UNKNOWN, FacePoseRules.assess(0f, bad, 0f))
            assertEquals(FacePoseRules.Status.UNKNOWN, FacePoseRules.assess(0f, 0f, bad))
        }
    }
}
