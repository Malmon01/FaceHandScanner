package com.example.facehandscanner.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CameraChoiceRulesTest {
    private fun c(id: String, px: Long, logical: Boolean = false, hw: Int = 3) = CameraCandidate(id, px, logical, hw)

    @Test fun redmi9cBackPicksMainCamera() {
        // Measured 2026-11-17: 0 = 3264x2448 LEVEL_3, 20 = 1440x1080 LIMITED, 22 = 1440x1080 LEVEL_3,
        // 61 = logical (0 + 20) 3264x2448 FULL.
        val back = listOf(c("20", 1555200, hw = 0), c("22", 1555200), c("61", 7990272, logical = true, hw = 2), c("0", 7990272))
        assertEquals("0", CameraChoiceRules.choose(back)?.id)
    }

    @Test fun listOrderDoesNotMatter() {
        val back = listOf(c("0", 7990272), c("61", 7990272, logical = true, hw = 2), c("22", 1555200), c("20", 1555200, hw = 0))
        assertEquals("0", CameraChoiceRules.choose(back)?.id)
        assertEquals("0", CameraChoiceRules.choose(back.reversed())?.id)
    }

    @Test fun secondaryLensListedFirstIsNotChosen() {
        assertEquals("5", CameraChoiceRules.choose(listOf(c("2", 2_000_000), c("5", 12_000_000)))?.id)
    }

    @Test fun onlyLogicalCameraIsStillUsable() {
        assertEquals("3", CameraChoiceRules.choose(listOf(c("3", 12_000_000, logical = true)))?.id)
    }

    @Test fun tiesUseHardwareLevelThenSmallestId() {
        assertEquals("4", CameraChoiceRules.choose(listOf(c("2", 8_000_000, hw = 0), c("4", 8_000_000, hw = 3)))?.id)
        assertEquals("2", CameraChoiceRules.choose(listOf(c("10", 8_000_000), c("2", 8_000_000)))?.id)
    }

    @Test fun unknownSizesFallBackToSystemDefault() {
        assertNull(CameraChoiceRules.choose(listOf(c("0", 0))))
        assertNull(CameraChoiceRules.choose(emptyList()))
    }
}
