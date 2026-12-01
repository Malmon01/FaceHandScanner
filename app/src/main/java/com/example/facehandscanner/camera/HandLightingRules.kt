package com.example.facehandscanner.camera

/** Full-range palm luma. Dark limits use the existing capture-light baseline,
 * not a calibrated identity-verification standard; validate on the target device.
 * Existing overexposure limits are supplied by the palm sampler unchanged.
 */
internal object HandLightingRules {
    fun assess(mean: Double, median: Double, darkRatio: Double, brightRatio: Double,
               brightMeanLimit: Double, brightRatioLimit: Double): HandCaptureStatus {
        if (!mean.isFinite() || mean !in 0.0..255.0 ||
            !median.isFinite() || median !in 0.0..255.0 ||
            !darkRatio.isFinite() || darkRatio !in 0.0..1.0 ||
            !brightRatio.isFinite() || brightRatio !in 0.0..1.0)
            return HandCaptureStatus.PALM_LIGHT_UNKNOWN
        if (mean >= brightMeanLimit && brightRatio >= brightRatioLimit)
            return HandCaptureStatus.PALM_TOO_BRIGHT
        if (mean < 65.0 || median < 60.0 || darkRatio >= 0.45)
            return HandCaptureStatus.PALM_TOO_DARK
        return HandCaptureStatus.PASSED_HAND_CHECKS
    }
}
