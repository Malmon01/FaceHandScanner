package com.example.facehandscanner.camera

/** A reading-to-lens grace period, NOT a gaze detector. Only new camera frames advance it. */
internal class FaceLookAtLensGate {
    companion object { const val GRACE_MS = 1000L }
    private var startedAt: Long? = null
    private var lastAt = 0L
    private var anchor: FaceHoldSample? = null

    fun reset() { startedAt = null; lastAt = 0L; anchor = null }

    fun update(sample: FaceHoldSample?, eligible: Boolean, imageAt: Long, now: Long): Boolean {
        if (!eligible || sample == null || !FaceCaptureRules.isFresh(imageAt, now) ||
            !listOf(sample.centerX, sample.centerY, sample.width, sample.height).all { it.isFinite() } ||
            sample.width <= 0f || sample.height <= 0f) {
            reset(); return false
        }
        if (imageAt <= lastAt) return false
        val previous = anchor
        // Re-positioning or a different tracked face starts a new instruction period.
        val changed = previous != null && (
            kotlin.math.abs(previous.centerX - sample.centerX) > 0.08f ||
            kotlin.math.abs(previous.centerY - sample.centerY) > 0.08f ||
            kotlin.math.abs(previous.width - sample.width) > previous.width * 0.2f ||
            kotlin.math.abs(previous.height - sample.height) > previous.height * 0.2f ||
            (previous.trackingId != null && sample.trackingId != previous.trackingId))
        if (previous == null || imageAt - lastAt > FaceCaptureRules.MAX_RESULT_AGE_MS || changed) {
            startedAt = now // start when UI can actually display the instruction
            anchor = sample
        }
        lastAt = imageAt
        return imageAt - checkNotNull(startedAt) >= GRACE_MS
    }
}
