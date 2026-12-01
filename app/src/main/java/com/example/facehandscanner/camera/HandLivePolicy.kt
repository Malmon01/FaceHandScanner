package com.example.facehandscanner.camera

internal object HandLivePolicy {
    const val MAX_IMAGE_AGE_MS = 800L
    const val MIN_SAMPLE_INTERVAL_MS = 100L

    fun isFresh(imageAtMs: Long, nowMs: Long): Boolean =
        imageAtMs > 0L &&
                nowMs >= imageAtMs &&
                nowMs - imageAtMs <= MAX_IMAGE_AGE_MS

    fun nextDelayMs(
        imageAtMs: Long,
        finishedAtMs: Long
    ): Long =
        (
                MIN_SAMPLE_INTERVAL_MS -
                        (finishedAtMs - imageAtMs).coerceAtLeast(0L)
                ).coerceAtLeast(0L)
}

data class HandDetectionTiming(
    val inputCopyMs: Double,
    val modelMs: Double,
    val ownershipTransferred: Boolean
)

data class HandLiveTiming(
    val sample: Long,
    val previewCopyMs: Double,
    val queueMs: Double,
    val resizeMs: Double,
    val mirrorMs: Double,
    val detectorCopyMs: Double,
    val modelMs: Double,
    val rulesMs: Double,
    val readyAtNanos: Long
)