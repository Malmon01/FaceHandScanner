package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class HandLivePolicyTest {
    // Display and shutter permission share the same image-age deadline.
    @Test fun currentPolicyIsExplicit() {
        assertEquals(800L, HandLivePolicy.MAX_IMAGE_AGE_MS)
        assertEquals(100L, HandLivePolicy.MIN_SAMPLE_INTERVAL_MS)
    }
    @Test fun ageIsFromImageNotDelivery() {
        assertTrue(HandLivePolicy.isFresh(1000, 1700))
        assertFalse(HandLivePolicy.isFresh(1000, 1801))
        // Receiving an old frame at 2501 does not grant another display period.
        assertFalse(HandLivePolicy.isFresh(1000, 2600))
    }
    @Test fun noImageOrFutureTimestampIsNeverEligible() {
        assertFalse(HandLivePolicy.isFresh(0, 1000))
        assertFalse(HandLivePolicy.isFresh(1001, 1000))
    }
    @Test fun exactDeadlineIsSharedByDisplayAndCapture() {
        assertTrue(HandLivePolicy.isFresh(1000, 1800))
        assertFalse(HandLivePolicy.isFresh(1000, 1801))
    }
    @Test fun slowInferenceDoesNotGetExtraIdle() {
        assertEquals(0L, HandLivePolicy.nextDelayMs(1000, 1600))
        assertEquals(0L, HandLivePolicy.nextDelayMs(1000, 2000))
    }
    @Test fun fastNoHandResultsStillHaveAProcessingRateLimit() {
        assertEquals(50L, HandLivePolicy.nextDelayMs(1000, 1050))
        assertEquals(0L, HandLivePolicy.nextDelayMs(1000, 1500))
    }
}
