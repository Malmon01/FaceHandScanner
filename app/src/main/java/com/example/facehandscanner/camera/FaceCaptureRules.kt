package com.example.facehandscanner.camera

import kotlin.math.abs

/** Feature availability is a capture-quality guard, NOT an occlusion classifier or PAD. */
data class FaceFeatureEvidence(
    val yaw: Float,
    val pitch: Float,
    val roll: Float,
    val eyesAvailable: Boolean,
    val noseAvailable: Boolean,
    val mouthAvailable: Boolean,
    val cheeksAvailable: Boolean,
    val leftEyeOpen: Float?,
    val rightEyeOpen: Float?
)

internal enum class FaceFeatureStatus(val message: String) {
    READY("ข้อมูลส่วนสำคัญของใบหน้าพร้อม"),
    TURN_FORWARD("ตั้งศีรษะให้ตรง ไม่ก้มหรือเงยหน้า"),
    EYES_UNAVAILABLE("กรุณาเปิดดวงตาและนำสิ่งที่บังตาออก"),
    LOWER_FACE_UNAVAILABLE("ยังตรวจจมูกหรือปากได้ไม่ครบ กรุณานำสิ่งปิดบังออก"),
    FACE_UNAVAILABLE("ยังตรวจแนวแก้มได้ไม่ครบ กรุณาเปิดใบหน้าให้ชัดเจน"),
    UNKNOWN("กำลังตรวจข้อมูลใบหน้า")
}

internal object FaceCaptureRules {
    const val MAX_RESULT_AGE_MS = 800L
    const val MIN_EYE_OPEN_PROBABILITY = 0.5f
    /** Live capture only needs pose; occlusion/eye/landmark checks use the actual photo. */
    fun previewStatus(e: FaceFeatureEvidence?): FaceFeatureStatus {
        if (e == null) return FaceFeatureStatus.UNKNOWN
        return when (FacePoseRules.assess(e.yaw, e.pitch, e.roll)) {
            FacePoseRules.Status.READY -> FaceFeatureStatus.READY
            FacePoseRules.Status.UNKNOWN -> FaceFeatureStatus.UNKNOWN
            else -> FaceFeatureStatus.TURN_FORWARD
        }
    }
    fun featureStatus(e: FaceFeatureEvidence?, eyeOpennessCorroborated: Boolean = false): FaceFeatureStatus {
        if (e == null || !e.yaw.isFinite() || !e.pitch.isFinite() || !e.roll.isFinite()) {
            return FaceFeatureStatus.UNKNOWN
        }
        if (FacePoseRules.assess(e.yaw, e.pitch, e.roll) != FacePoseRules.Status.READY) {
            return FaceFeatureStatus.TURN_FORWARD
        }
        val left = e.leftEyeOpen
        val right = e.rightEyeOpen
        if (!e.eyesAvailable || left == null || right == null ||
            !left.isFinite() || !right.isFinite() || left !in 0f..1f || right !in 0f..1f) return FaceFeatureStatus.EYES_UNAVAILABLE
        if(!eyeOpennessCorroborated && (left < MIN_EYE_OPEN_PROBABILITY || right < MIN_EYE_OPEN_PROBABILITY))
            return FaceFeatureStatus.EYES_UNAVAILABLE
        if (!e.noseAvailable || !e.mouthAvailable) return FaceFeatureStatus.LOWER_FACE_UNAVAILABLE
        if (!e.cheeksAvailable) return FaceFeatureStatus.FACE_UNAVAILABLE
        return FaceFeatureStatus.READY
    }

    fun isFresh(imageAt: Long, now: Long): Boolean =
        imageAt > 0 && now >= imageAt && now - imageAt <= MAX_RESULT_AGE_MS
}

/** Normalized geometry from the same preview result; no Bitmap retention. */
internal data class FaceHoldSample(
    val centerX: Float, val centerY: Float, val width: Float, val height: Float,
    val trackingId: Int?
)

internal class FaceAutoCaptureGate(private val requiredHoldMs: Long = HOLD_DURATION_MS) {
    companion object {
        // 2026-12-02 option A: shoot at "2" of the 1-2-3 count
        const val HOLD_DURATION_MS = 1000L
    }
    init {require(requiredHoldMs>0)}
    private var anchor: FaceHoldSample? = null
    private var since = 0L
    private var lastAt = 0L
    private var samples = 0
    private var heldMs = 0L
    private var paused = false
    private var pausedAt = 0L
    var reason: String = "empty"; private set
    var progress: Float = 0f
        private set
    fun reset() { reason = "reset"; progress = 0f; anchor = null; since = 0L; lastAt = 0L; samples = 0; heldMs = 0L; paused = false; pausedAt = 0L }
    /** Pause a short borderline result. Invalid time never counts toward stillness. */
    fun pause(imageAt: Long, now: Long) {
        if (imageAt <= lastAt) return
        if (!FaceCaptureRules.isFresh(imageAt, now) || anchor == null || imageAt - lastAt > 800L ||
            (paused && imageAt-pausedAt > 800L)) {
            reset(); reason = "pause_expired_or_missing_anchor"; return
        }
        if (!paused) pausedAt = imageAt
        paused = true
        reason = "paused_invalid_interval_not_counted"
        // Remember this observation to tolerate the phone's 300–600ms analysis cadence.
        // The interval into and out of this invalid observation never counts as good time.
        lastAt = imageAt
    }
    fun update(sample: FaceHoldSample?, eligible: Boolean, imageAt: Long, now: Long): Boolean {
        if (!eligible || sample == null || !FaceCaptureRules.isFresh(imageAt, now) ||
            !listOf(sample.centerX, sample.centerY, sample.width, sample.height).all { it.isFinite() } ||
            sample.width <= 0f || sample.height <= 0f) {
            reset(); reason = "invalid_or_stale_sample"; return false
        }
        if (imageAt <= lastAt) { reason = "duplicate_or_old"; return false } // cannot advance hold
        val previous = anchor
        val moved = previous != null && (
            abs(previous.centerX - sample.centerX) > 0.035f ||
            abs(previous.centerY - sample.centerY) > 0.035f ||
            abs(previous.width - sample.width) > previous.width * 0.08f ||
            abs(previous.height - sample.height) > previous.height * 0.08f ||
            (previous.trackingId != null && sample.trackingId != previous.trackingId))
        if (previous == null || imageAt - lastAt > 800L ||
            (paused && imageAt-pausedAt > 800L) || moved) {
            reason = when {
                previous == null -> "first_good_sample"
                imageAt-lastAt>800L -> "restart_source_gap"
                paused && imageAt-pausedAt>800L -> "restart_long_pause"
                previous.trackingId != null && sample.trackingId != previous.trackingId -> "restart_tracking"
                else -> "restart_motion"
            }
            anchor = sample; since = imageAt; samples = 1; heldMs = 0L
        } else {
            reason = if(paused) "resume_without_counting_gap" else "good_interval"
            samples++
            if (!paused) heldMs += imageAt - lastAt
        }
        paused = false
        pausedAt = 0L
        lastAt = imageAt
        progress = (heldMs.toFloat() / requiredHoldMs).coerceIn(0f, 1f)
        return samples >= 3 && heldMs >= requiredHoldMs
    }
}
