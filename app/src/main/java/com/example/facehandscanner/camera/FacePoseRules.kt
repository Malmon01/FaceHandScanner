package com.example.facehandscanner.camera

import kotlin.math.abs

/** Trial capture profile, shared by preview and JPEG checks.
 * These limits require validation with the receiving verification service.
 * Euler angles describe head pose; they do not measure gaze direction.
 */
internal object FacePoseRules {
    const val PROFILE = "requested_per_axis_25_v1"
    const val MAX_YAW = 25f
    const val MAX_PITCH = 25f
    const val MAX_ROLL = 25f

    enum class Status(val message: String) {
        READY("ตำแหน่งศีรษะเหมาะสม"),
        UNKNOWN("กำลังตรวจองศาใบหน้า"),
        YAW("หันหน้าให้ตรงกับกล้อง"),
        PITCH("ปรับหน้าให้ตรง ไม่ก้มหรือเงย"),
        ROLL("ตั้งศีรษะตรง ไม่เอียงซ้ายหรือขวา")
    }

    fun assess(yaw: Float, pitch: Float, roll: Float): Status = when {
        !yaw.isFinite() || !pitch.isFinite() || !roll.isFinite() -> Status.UNKNOWN
        abs(yaw) > MAX_YAW -> Status.YAW
        abs(pitch) > MAX_PITCH -> Status.PITCH
        abs(roll) > MAX_ROLL -> Status.ROLL
        else -> Status.READY
    }

    /** ML Kit Euler X is positive for looking UP, also on the front camera.
     * Source: https://developers.google.com/android/reference/com/google/mlkit/vision/face/Face
     * Yaw/roll use neutral wording because the preview may be mirrored.
     */
    fun guidance(yaw: Float, pitch: Float, roll: Float): String = when (assess(yaw,pitch,roll)) {
        Status.PITCH -> if (pitch > 0f) "เงยหน้ามากเกินไป กรุณาก้มหน้าลงเล็กน้อย" else "ก้มหน้ามากเกินไป กรุณาเงยหน้าขึ้นเล็กน้อย"
        else -> assess(yaw,pitch,roll).message
    }

    /** Pause only. This NEVER makes an out-of-limit frame eligible for capture or saving. */
    fun isBorderline(yaw: Float, pitch: Float, roll: Float): Boolean =
        listOf(yaw,pitch,roll).all { it.isFinite() } &&
            abs(yaw) <= MAX_YAW+2f && abs(pitch) <= MAX_PITCH+2f && abs(roll) <= MAX_ROLL+2f
}
