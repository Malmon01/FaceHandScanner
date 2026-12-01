package com.example.facehandscanner.camera

/** Main-thread state for one scan screen. A retry invalidates callbacks from the old session. */
internal class HandCameraOpenAttempt(initialProfile: HandExposureProfile) {
    var profile = initialProfile
        private set
    var generation = 0
        private set
    private var cancelled = false
    var isOpening = true
        private set

    fun isCurrent(generation: Int): Boolean = !cancelled && this.generation == generation

    fun onOpenFailure(): Boolean {
        if (!isOpening || profile != HandExposureProfile.FIXED_30) return false
        profile = HandExposureProfile.NORMAL
        generation++
        return true
    }

    fun markReady(hasCurrentFrame: Boolean, streaming: Boolean) {
        if (hasCurrentFrame && streaming) isOpening = false
    }

    fun cancel() {
        cancelled = true
        isOpening = false
    }
}
