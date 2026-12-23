package com.example.facehandscanner.camera

import java.util.Locale

/** Explain the image actually rejected, without borrowing the preview decision. */
internal object HandCaptureFailureExplanation {
    /** 2026-12-23: 11 of 13 front-camera palms this bright failed on palm detail, so do not ask for more light. */
    const val BRIGHT_PALM_MEDIAN = 190

    fun describe(v: HandCaptureVerification, source: String, palmMedian: Int? = null): String {
        val prefix = "$source: "
        if (v.status == HandCaptureStatus.PALM_TILTED) {
            val tilt=v.frame.palmTiltDegrees.singleOrNull()
            if (tilt!=null && tilt.isFinite()) return prefix + String.format(Locale.US,
                "ระบบวัดมุมได้ %.1f° เกินเกณฑ์ %.0f° กรุณาหันฝ่ามือตรงเข้ากล้อง",
                tilt,HandPalmAngleRules.MAX_TILT_DEGREES)
        }
        if (v.status == HandCaptureStatus.HAND_ROTATED) {
            val roll = HandRollRules.rollDegrees(v.frame.handPoints.singleOrNull() ?: emptyList())
            if (roll != null) return prefix + String.format(Locale.US,
                "ระบบวัดมือหมุนได้ %.0f° เกินเกณฑ์ %.0f° กรุณาหมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน",
                kotlin.math.abs(roll), HandRollRules.MAX_ROLL_DEGREES)
        }
        val detail=v.qualityDetail.orEmpty()
        if (v.status == HandCaptureStatus.QUALITY_UNCERTAIN) {
            val clear=Regex("นิ้วผ่าน=(\\d+)").find(detail)?.groupValues?.get(1)
            if (clear!=null) return prefix + "หันฝ่ามือเข้าหาแสง ให้เห็นขอบนิ้วชัด แล้วค้างนิ่ง (วัดขอบนิ้วชัดได้ $clear จาก 4 นิ้ว ต้องได้อย่างน้อย 3)"
            if (detail.contains("เล็กเกินไป")) return prefix + "ฝ่ามือเล็กเกินไปสำหรับวัดรายละเอียด ขยับเข้าใกล้โดยให้มืออยู่ครบในภาพ"
        }
        if (v.status == HandCaptureStatus.IMAGE_UNCLEAR && detail.contains("รายละเอียดฝ่ามือไม่พอ"))
            return prefix + if (palmMedian != null && palmMedian >= BRIGHT_PALM_MEDIAN) HandCaptureStatus.PALM_TOO_BRIGHT.message
            else "รายละเอียดลายฝ่ามือไม่พอ กรุณาเพิ่มแสงด้านหน้าและค้างมือให้นิ่ง"
        return prefix + v.status.message
    }
}
