package com.example.facehandscanner.camera

/** Immutable evidence from ONE analyzed image, shared by the guide and final shutter gate. */
internal data class FaceShutterFrame(
    val sequence: Long, val imageAt: Long, val pose: FaceFeatureEvidence?,
    val positioned: Boolean, val sharp: Boolean,
    val handCheck: FaceHandRules.Permit? = null, val requireHandCheck: Boolean = false
)
internal data class FaceShutterDecision(val allowed: Boolean, val reason: String, val message: String)

internal object FaceShutterRules {
    fun assess(frame: FaceShutterFrame?, latestSequence: Long?, now: Long): FaceShutterDecision {
        fun stop(reason: String, message: String) = FaceShutterDecision(false, reason, message)
        if (frame == null || frame.sequence <= 0L) return stop("missing_frame", "รอผลใบหน้าใหม่ กรุณาค้างนิ่ง")
        if (frame.sequence != latestSequence) return stop("newer_analysis_pending", "รอผลใบหน้าใหม่ กรุณาค้างนิ่ง")
        if (!FaceCaptureRules.isFresh(frame.imageAt, now)) return stop("stale_frame", "รอผลใบหน้าใหม่ กรุณาค้างนิ่ง")
        if(frame.requireHandCheck) {
            val hand=FaceHandRules.live(frame.handCheck,frame.sequence,frame.imageAt,now)
            if(!hand.allowed) return stop(hand.reason,hand.message)
        }
        val pose = frame.pose ?: return stop("pose_unknown", "ยังประเมินองศาไม่ได้ กรุณาตั้งหน้าตรง")
        val status = FacePoseRules.assess(pose.yaw, pose.pitch, pose.roll)
        if (status != FacePoseRules.Status.READY)
            return stop("pose_${status.name.lowercase()}", FacePoseRules.guidance(pose.yaw, pose.pitch, pose.roll))
        if (!frame.positioned) return stop("quality_blocked", "จัดใบหน้าและแสงตามคำแนะนำ")
        if (!frame.sharp) return stop("sharpness_blocked", "ภาพยังไม่ชัด เช็ดเลนส์และค้างนิ่ง")
        return FaceShutterDecision(true, "fresh_frame_ready", FaceAttentionCue.INSTRUCTION)
    }
}
