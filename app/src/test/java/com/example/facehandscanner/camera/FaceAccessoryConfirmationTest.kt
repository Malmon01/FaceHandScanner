package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceAccessoryConfirmationTest {
    private val clear = FaceAccessoryEvidence(.1f,.1f,.1f)
    private val glasses = FaceAccessoryEvidence(.1f,.9f,.1f)
    private val hat = FaceAccessoryEvidence(.9f,.1f,.1f)
    private val mask = FaceAccessoryEvidence(.1f,.1f,.9f)

    @Test fun consistentPositiveKeepsSpecificReason() {
        for ((e,status) in listOf(hat to FaceAccessoryStatus.HAT, glasses to FaceAccessoryStatus.SUNGLASSES,
            mask to FaceAccessoryStatus.MASK))
            assertEquals(status,FaceAccessoryConfirmation.assess(e,listOf(e,e)))
    }
    @Test fun conflictingOrMissingEvidenceNeverBecomesClearOrSpecificAccusation() {
        for (checks in listOf(emptyList(),listOf(clear),listOf(clear,clear),listOf(glasses,clear),listOf(hat,hat)))
            assertEquals(FaceAccessoryStatus.UNCERTAIN,FaceAccessoryConfirmation.assess(glasses,checks))
    }
    @Test fun invalidConfirmationBlocks() {
        assertEquals(FaceAccessoryStatus.UNAVAILABLE,FaceAccessoryConfirmation.assess(glasses,
            listOf(glasses,FaceAccessoryEvidence(Float.NaN,.1f,.1f))))
    }
    @Test fun clearUncertainAndUnavailableRulesRemainUnchanged() {
        for (e in listOf(clear,FaceAccessoryEvidence(.1f,.6f,.1f),FaceAccessoryEvidence(.1f,Float.NaN,.1f)))
            assertEquals(FaceAccessoryRules.assess(e),FaceAccessoryConfirmation.assess(e,emptyList()))
    }
    @Test fun translationsPreserveHeadSizeAndStayInsideSource() {
        val h = FacePixelRegion(20,10,220,310)
        val regions = FaceAccessoryConfirmation.regions(h,300,400)
        assertEquals(listOf(FacePixelRegion(18,10,218,310),FacePixelRegion(22,10,222,310)),regions)
        assertTrue(regions.all { it.width()==h.width() && it.height()==h.height() })
        assertTrue(FaceAccessoryConfirmation.regions(h.copy(left=0),300,400).isEmpty())
        assertTrue(FaceAccessoryConfirmation.regions(h.copy(right=301),300,400).isEmpty())
        assertTrue(FaceAccessoryConfirmation.regions(FacePixelRegion(0,0,20,20),300,400).isEmpty())
    }
}
