package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class HandCameraOpenAttemptTest {
    @Test fun openingErrorFallsBackOnceThenFinishes() {
        val attempt = HandCameraOpenAttempt(HandExposureProfile.FIXED_30)
        val first = attempt.generation
        assertTrue(attempt.onOpenFailure())
        assertEquals(HandExposureProfile.NORMAL, attempt.profile)
        assertFalse(attempt.isCurrent(first))
        assertTrue(attempt.isCurrent(attempt.generation))
        assertFalse(attempt.onOpenFailure())
        attempt.cancel()
        assertFalse(attempt.isCurrent(attempt.generation))
    }

    @Test fun normalReadyAndCancelledAttemptsNeverFallBack() {
        assertFalse(HandCameraOpenAttempt(HandExposureProfile.NORMAL).onOpenFailure())
        assertFalse(HandCameraOpenAttempt(HandExposureProfile.FIXED_30).apply { markReady(true, true) }.onOpenFailure())
        assertFalse(HandCameraOpenAttempt(HandExposureProfile.FIXED_30).apply { cancel() }.onOpenFailure())
    }

    @Test fun cachedStreamingCannotDisableFallbackWithoutCurrentFrame() {
        val attempt = HandCameraOpenAttempt(HandExposureProfile.FIXED_30)
        attempt.markReady(hasCurrentFrame = false, streaming = true)
        assertTrue(attempt.onOpenFailure())
    }
}
