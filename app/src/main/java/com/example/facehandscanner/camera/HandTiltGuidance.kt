package com.example.facehandscanner.camera

/** 2026-12-10: a cupped palm reads as tilt. When the pose is not OPEN, one message covers both causes. Message only. */
internal object HandTiltMessage {
    const val CUP_OR_TILT_MESSAGE = "แบมือให้ตรง ไม่งุ้มมือ กางนิ้วทั้งห้า แล้วหันฝ่ามือตรงเข้ากล้อง"

    fun forTiltFirst(pose: HandPose?, angleCorrection: String): String =
        if (pose == HandPose.OPEN) angleCorrection else CUP_OR_TILT_MESSAGE
}

/** 2026-12-08: live tilt clearly over the limit for N fresh frames in a row -> tilt message ranks first. Message order only. */
internal class HandTiltGuidance(private val framesRequired: Int = 3) {
    private var count = 0
    var active = false; private set

    fun update(handCount: Int, error: Boolean, tiltDegrees: Float?): Boolean {
        if (error || handCount != 1 || tiltDegrees == null || !tiltDegrees.isFinite() || tiltDegrees < 0f) {
            reset()
            return false
        }

        if (!HandPalmAngleRules.ready(tiltDegrees)) count++ else count = 0
        active = count >= framesRequired
        return active
    }

    fun reset() {
        count = 0
        active = false
    }
}
