package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class HandExposurePolicyTest {
    @Test fun fixed30RequiresFrontSupportAndNoOverride() {
        assertEquals(HandExposureProfile.FIXED_30, HandExposurePolicy.select(true, true, false))
        assertEquals(HandExposureProfile.NORMAL, HandExposurePolicy.select(false, true, false))
        assertEquals(HandExposureProfile.NORMAL, HandExposurePolicy.select(true, false, false))
        assertEquals(HandExposureProfile.NORMAL, HandExposurePolicy.select(true, true, true))
    }
}
