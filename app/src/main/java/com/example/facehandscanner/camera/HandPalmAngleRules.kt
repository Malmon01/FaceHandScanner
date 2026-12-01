package com.example.facehandscanner.camera
import kotlin.math.*

/** Estimated camera-relative tilt, not a calibrated physical measurement.
 * A single 3-D plane-normal angle handles combined pitch/yaw, independent of roll.
 */
object HandPalmAngleRules {
    // Trial limit on the model estimate, not a calibrated physical angle.
    const val PROFILE = "estimated_total_tilt_30_trial_v2"
    const val MAX_TILT_DEGREES=30f
    fun fromNormalCosine(cosine: Float?): Float? {
        if(cosine==null || !cosine.isFinite() || cosine !in -1f..1f) return null
        return Math.toDegrees(acos(abs(cosine).toDouble())).toFloat()
    }
    /**
     * 2026-11-26 (user approved fix 1): the saved JPEG is the same photo that already passed at <= [MAX_TILT_DEGREES],
     * but the estimate on the smaller re-encoded file moved by up to ~2.5 degrees (live Tecno: photo 28.8, file 31.3,
     * build/c10-live-20261126). The file check allows [FILE_RECHECK_TOLERANCE_DEGREES] so it cannot contradict the
     * photo result. Photo and live checks are unchanged.
     */
    const val FILE_RECHECK_TOLERANCE_DEGREES = 3f
    fun assess(angle: Float?, toleranceDegrees: Float = 0f): HandCaptureStatus = when {
        angle == null || !angle.isFinite() || angle !in 0f..90f -> HandCaptureStatus.PALM_ANGLE_UNKNOWN
        angle > MAX_TILT_DEGREES + toleranceDegrees + 0.0001f -> HandCaptureStatus.PALM_TILTED
        else -> HandCaptureStatus.PASSED_HAND_CHECKS
    }
    fun ready(angle: Float?): Boolean = angle!=null && angle.isFinite() && angle >= 0f && angle <= MAX_TILT_DEGREES+0.0001f
}
